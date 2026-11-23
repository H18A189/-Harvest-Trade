package harvesttrade.mentor;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.TreeSet;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import net.minecraft.nbt.*;

public final class MentorRules {
    public static final List<String> STARTERS=List.of("farmersdelight:egg_sandwich","farmersdelight:mixed_salad");
    private MentorRules() { }
    public static boolean knows(CompoundTag persisted,String family) {
        return persisted.getList("harvesttrade_knowledge",Tag.TAG_STRING).stream().anyMatch(tag -> tag.getAsString().equals(family));
    }
    public static void learn(CompoundTag persisted,List<String> families) {
        var known=new TreeSet<String>();
        persisted.getList("harvesttrade_knowledge",Tag.TAG_STRING).forEach(tag -> known.add(tag.getAsString()));
        known.addAll(families);
        var list=new ListTag();known.forEach(id -> list.add(StringTag.valueOf(id)));persisted.put("harvesttrade_knowledge",list);
    }
    public static void migrateKnowledge(CompoundTag persisted,boolean legacy){
        if(persisted.contains("harvesttrade_knowledge_schema"))return;
        if(legacy)learn(persisted,STARTERS);
        persisted.putInt("harvesttrade_knowledge_schema",1);
    }
    public static byte[] sign(byte[] secret,String id,List<String> recipes) {
        try {var mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec(secret,"HmacSHA256"));return mac.doFinal((id+"\n"+String.join("\n",recipes)).getBytes(StandardCharsets.UTF_8));}
        catch(Exception failure) {throw new IllegalStateException(failure);}
    }
    public static boolean sessionMatches(int container,long token,int sequence,int suppliedContainer,long suppliedToken,int suppliedSequence,boolean valid) {
        return valid && sequence >= 0 && sequence < Integer.MAX_VALUE && container == suppliedContainer && token == suppliedToken && sequence == suppliedSequence;
    }
    public static int freeSlot(int slots,java.util.function.IntPredicate empty) {
        for(int slot=0;slot<slots;slot++) if(empty.test(slot))return slot;
        return -1;
    }
    public static long[] debit(long coins,int fraction,long price){
        if(coins<0 || fraction<0 || fraction>=10000 || price<=0)return null;
        long whole=price/10000;int rem=(int)(price%10000);
        if(fraction<rem){whole++;fraction+=10000;}
        if(coins<whole)return null;
        return new long[]{coins-whole,fraction-rem};
    }
}
