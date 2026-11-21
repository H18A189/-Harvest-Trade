package harvesttrade.trading;

import java.util.Optional;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;

public final class BuyerProtocol {
    public static final SimpleChannel CHANNEL=NetworkRegistry.newSimpleChannel(ResourceLocation.tryParse("harvesttrade:buyer"),()->"1","1"::equals,"1"::equals);
    public record Sell(int container,long token,int sequence,int offer,boolean stack){
        static void write(Sell packet,FriendlyByteBuf buf){buf.writeInt(packet.container);buf.writeLong(packet.token);buf.writeInt(packet.sequence);buf.writeInt(packet.offer);buf.writeBoolean(packet.stack);}
        static Sell read(FriendlyByteBuf buf){return new Sell(buf.readInt(),buf.readLong(),buf.readInt(),buf.readInt(),buf.readBoolean());}
    }
    public static void register(){CHANNEL.registerMessage(0,Sell.class,Sell::write,Sell::read,(packet,context)->{var ctx=context.get();ctx.enqueueWork(()->{var player=ctx.getSender();if(player!=null && player.containerMenu instanceof BuyerMenu menu)menu.sell(player,packet);});ctx.setPacketHandled(true);},Optional.of(NetworkDirection.PLAY_TO_SERVER));}
    private BuyerProtocol() { }
}
