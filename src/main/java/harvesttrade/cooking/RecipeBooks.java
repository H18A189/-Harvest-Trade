package harvesttrade.cooking;

import harvesttrade.mentor.Mentor;
import harvesttrade.mentor.MentorRules;
import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.network.*;

public final class RecipeBooks {
    public record View(List<Cooking.Choice> pages,List<String> difficulty,String normalXp,String carefulXp){
        static void write(View data,FriendlyByteBuf buf){buf.writeInt(data.pages.size());for(int i=0;i<data.pages.size();i++){data.pages.get(i).write(buf);buf.writeUtf(data.difficulty.get(i),32);}buf.writeUtf(data.normalXp,32);buf.writeUtf(data.carefulXp,32);}
        static View read(FriendlyByteBuf buf){int n=buf.readInt();if(n<1 || n>4)throw new IllegalArgumentException("Invalid book pages");List<Cooking.Choice> pages=new ArrayList<>();List<String> difficulty=new ArrayList<>();for(int i=0;i<n;i++){pages.add(Cooking.Choice.read(buf));difficulty.add(buf.readUtf(32));}return new View(pages,difficulty,buf.readUtf(32),buf.readUtf(32));}
    }
    public record ReadKnown(int container,long token,int row){
        static void write(ReadKnown packet,FriendlyByteBuf buf){buf.writeInt(packet.container);buf.writeLong(packet.token);buf.writeInt(packet.row);}
        static ReadKnown read(FriendlyByteBuf buf){return new ReadKnown(buf.readInt(),buf.readLong(),buf.readInt());}
    }
    public static final class Opened extends Event {public final View view;Opened(View view){this.view=view;}}
    public static void register(){
        var channel=Cooking.CHANNEL;
        channel.registerMessage(3,ReadKnown.class,ReadKnown::write,ReadKnown::read,(packet,context)->{
            var ctx=context.get();ctx.enqueueWork(()->{var player=ctx.getSender();if(player!=null && player.containerMenu instanceof Mentor.Menu menu && menu.containerId==packet.container && menu.token==packet.token && menu.stillValid(player) && packet.row>=0 && packet.row<menu.rows.size()){
                var families=menu.rows.get(packet.row).recipes();
                if(!families.isEmpty() && families.stream().allMatch(family->MentorRules.knows(player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG),family)))open(player,families);
            }});ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_SERVER));
        channel.registerMessage(4,View.class,View::write,View::read,(packet,context)->{var ctx=context.get();ctx.enqueueWork(()->MinecraftForge.EVENT_BUS.post(new Opened(packet)));ctx.setPacketHandled(true);},Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    public static void open(ServerPlayer player,List<String> families){
        var persisted=player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        var pages=Cooking.choices(player).stream().filter(c->{String id=String.valueOf(net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(c.result().getItem()));return families.contains(id) && MentorRules.knows(persisted,id);}).toList();
        if(pages.isEmpty()){player.displayClientMessage(Component.translatable("book.harvesttrade.unavailable"),true);return;}
        List<String> difficulty=pages.stream().map(c->ChefProgress.config.difficulty().get(String.valueOf(net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(c.result().getItem()))).stripTrailingZeros().toPlainString()).toList();
        player.closeContainer();Cooking.CHANNEL.send(PacketDistributor.PLAYER.with(()->player),new View(pages,difficulty,CulinaryLayouts.config.normalXp().toPlainString(),CulinaryLayouts.config.carefulXp().toPlainString()));
    }
    private RecipeBooks() { }
}
