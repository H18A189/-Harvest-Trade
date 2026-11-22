package harvesttrade.client;

import harvesttrade.config.ClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.npc.Villager;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod.EventBusSubscriber(modid="harvesttrade",value=Dist.CLIENT)
public final class ProfessionLabels {
    @SubscribeEvent public static void render(RenderLivingEvent.Post<?,?> event){
        if(!(event.getEntity() instanceof Villager villager))return;
        var mc=Minecraft.getInstance();if(mc.player==null || mc.options.hideGui)return;
        String id=String.valueOf(ForgeRegistries.VILLAGER_PROFESSIONS.getKey(villager.getVillagerData().getProfession()));
        double distance=mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(villager.position());
        if(!ProfessionLabelRules.visible(ClientConfig.PROFESSION_LABELS.get(),id,villager.isInvisibleTo(mc.player),distance))return;
        var label=Component.translatable(ProfessionLabelRules.key(id));var pose=event.getPoseStack();pose.pushPose();
        pose.translate(0,villager.getBbHeight()+(villager.hasCustomName()?0.95:0.65),0);
        pose.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());pose.scale(-0.025f,-0.025f,0.025f);
        // NORMAL uses depth testing. Deliberately no SEE_THROUGH pass and no custom entity name.
        mc.font.drawInBatch(label,-mc.font.width(label)/2f,0,ProfessionLabelRules.color(id),false,pose.last().pose(),event.getMultiBufferSource(),Font.DisplayMode.NORMAL,0x40000000,0xf000f0);
        pose.popPose();
    }
    private ProfessionLabels() { }
}
