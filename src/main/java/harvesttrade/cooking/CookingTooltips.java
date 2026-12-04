package harvesttrade.cooking;

import harvesttrade.economy.food.FoodMarket;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid="harvesttrade",value=Dist.CLIENT)
public final class CookingTooltips {
    private record Cached(int quality,int origin,long until) { }
    private static final Map<String,Cached> verified=new LinkedHashMap<>();
    private static final Map<String,Long> requested=new HashMap<>();
    public static ChatFormatting color(FoodMarket.Quality quality){return switch(quality){case S->ChatFormatting.GOLD;case A->ChatFormatting.LIGHT_PURPLE;case B->ChatFormatting.BLUE;case C->ChatFormatting.GREEN;case D->ChatFormatting.GRAY;};}
    public static Component qualityText(FoodMarket.Quality quality){return Component.translatable("cooking.harvesttrade.quality."+quality.name()).withStyle(color(quality));}
    @SubscribeEvent public static void verdict(FoodVerification.Verified event){
        if(verified.size()>256){verified.clear();requested.clear();}
        verified.put(event.verdict.fingerprint(),new Cached(event.verdict.quality(),event.verdict.origin(),System.nanoTime()+15_000_000_000L));requested.remove(event.verdict.fingerprint());
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event){verified.clear();requested.clear();}
    @SubscribeEvent public static void login(ClientPlayerNetworkEvent.LoggingIn event){verified.clear();requested.clear();}
    @SubscribeEvent public static void tooltip(ItemTooltipEvent event){
        ItemStack stack=event.getItemStack();if(FoodProvenance.product(stack).isEmpty() && (stack.getTag()==null || !stack.getTag().contains(FoodProvenance.TAG)))return;
        String fingerprint=FoodProvenance.fingerprint(stack);long now=System.nanoTime();var cached=verified.get(fingerprint);
        if(cached!=null && cached.until>now){
            if(cached.quality>=0 && cached.quality<5)event.getToolTip().add(qualityText(FoodMarket.Quality.values()[cached.quality]));
            else event.getToolTip().add(Component.translatable("cooking.harvesttrade.unverified").withStyle(ChatFormatting.GRAY));
            if(cached.origin>=0 && cached.origin<5)event.getToolTip().add(Component.translatable("cooking.harvesttrade.origin."+cached.origin).withStyle(ChatFormatting.DARK_GRAY));return;
        }
        event.getToolTip().add(Component.translatable("cooking.harvesttrade.verifying").withStyle(ChatFormatting.GRAY));
        var player=Minecraft.getInstance().player;if(player==null || requested.getOrDefault(fingerprint,0L)>now)return;
        for(int slot=0;slot<player.containerMenu.slots.size();slot++){
            var actual=player.containerMenu.getSlot(slot).getItem();
            if(!actual.isEmpty() && ItemStack.isSameItemSameTags(actual,stack)){
                Cooking.CHANNEL.sendToServer(new FoodVerification.Inspect(player.containerMenu.containerId,slot));requested.put(fingerprint,now+500_000_000L);break;
            }
        }
    }
}
