package harvesttrade.cooking;

import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;

/** A tooltip can request a verdict for an actual server-owned slot, never submit item NBT. */
public final class FoodVerification {
    private static final Map<ServerPlayer,Long> lastInspection=new WeakHashMap<>();
    public record Inspect(int container,int slot){
        static void write(Inspect packet,FriendlyByteBuf buf){buf.writeInt(packet.container);buf.writeInt(packet.slot);}
        static Inspect read(FriendlyByteBuf buf){return new Inspect(buf.readInt(),buf.readInt());}
    }
    public record Verdict(String fingerprint,int quality,int origin){
        static void write(Verdict packet,FriendlyByteBuf buf){buf.writeUtf(packet.fingerprint,64);buf.writeInt(packet.quality);buf.writeInt(packet.origin);}
        static Verdict read(FriendlyByteBuf buf){return new Verdict(buf.readUtf(64),buf.readInt(),buf.readInt());}
    }
    public static final class Verified extends Event {
        public final Verdict verdict;
        Verified(Verdict verdict){this.verdict=verdict;}
    }
    public static void register(SimpleChannel channel){
        channel.registerMessage(1,Inspect.class,Inspect::write,Inspect::read,(packet,context)->{
            var ctx=context.get();ctx.enqueueWork(()->{
                var player=ctx.getSender();if(player==null || !player.isAlive())return;
                var menu=player.containerMenu;
                if(packet.container!=menu.containerId || packet.slot<0 || packet.slot>=menu.slots.size() || !menu.stillValid(player))return;
                long now=player.serverLevel().getGameTime();if(lastInspection.getOrDefault(player,Long.MIN_VALUE)==now)return;lastInspection.put(player,now);
                var stack=menu.getSlot(packet.slot).getItem();if(stack.isEmpty())return;
                var assessment=FoodProvenance.get(player.serverLevel()).assess(stack);int quality=assessment.quality().map(Enum::ordinal).orElse(-1);
                channel.send(PacketDistributor.PLAYER.with(()->player),new Verdict(FoodProvenance.fingerprint(stack),quality,assessment.origin().ordinal()));
            });ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_SERVER));
        channel.registerMessage(2,Verdict.class,Verdict::write,Verdict::read,(packet,context)->{
            var ctx=context.get();ctx.enqueueWork(()->MinecraftForge.EVENT_BUS.post(new Verified(packet)));ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    private FoodVerification() { }
}
