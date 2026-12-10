package harvesttrade.mixin;
import java.util.*;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.*;
public final class NativeMixinPlugin implements IMixinConfigPlugin {
 public void onLoad(String pkg){harvesttrade.nativecooking.NativeMixinStatus.ready=true;}
 public String getRefMapperConfig(){return null;}
 public boolean shouldApplyMixin(String target,String mixin){return !(target.startsWith("vectorwing.") || target.startsWith("io.github.mortuusars.wares.")) || Thread.currentThread().getContextClassLoader().getResource(target.replace('.','/')+".class")!=null;}
 public void acceptTargets(Set<String>a,Set<String>b){}public List<String>getMixins(){return null;}
 public void preApply(String a,ClassNode b,String c,IMixinInfo d){}public void postApply(String a,ClassNode b,String c,IMixinInfo d){}
}
