package harvesttrade.mentor;

import java.util.*;
import java.nio.file.*;
import net.minecraft.nbt.*;

public final class MentorRulesTest {
    static int checks;
    static void check(boolean ok){checks++;if(!ok)throw new AssertionError("Mentor check "+checks);}
    public static void main(String[] args) throws Exception {
        check(Arrays.equals(MentorRules.debit(171,0,1710000),new long[]{0,0}));
        check(Arrays.equals(MentorRules.debit(70,1234,700000),new long[]{0,1234}));
        check(Arrays.equals(MentorRules.debit(120,0,1200000),new long[]{0,0}));
        check(Arrays.equals(MentorRules.debit(1,0,1),new long[]{0,9999}));
        check(MentorRules.debit(69,9999,700000)==null);
        check(MentorRules.debit(-1,0,1)==null);
        check(MentorRules.debit(100,10000,1)==null);
        check(MentorRules.debit(100,0,-1)==null);
        check(MentorRules.debit(Long.MAX_VALUE,0,700000)[0]==Long.MAX_VALUE-70);
        var alice=new CompoundTag();var bob=new CompoundTag();
        check(!MentorRules.knows(alice,"farmersdelight:egg_sandwich"));
        check(!MentorRules.knows(alice,"farmersdelight:mixed_salad"));
        MentorRules.migrateKnowledge(alice,true);check(MentorRules.knows(alice,"farmersdelight:egg_sandwich"));
        var migrated=alice.copy();MentorRules.migrateKnowledge(alice,true);check(alice.equals(migrated));
        MentorRules.migrateKnowledge(bob,false);check(!MentorRules.knows(bob,"farmersdelight:egg_sandwich"));
        var foreign=new CompoundTag();MentorRules.learn(foreign,List.of("othermod:old_recipe"));MentorRules.migrateKnowledge(foreign,true);check(MentorRules.knows(foreign,"othermod:old_recipe"));
        List<String> ids=List.of("farmersdelight:chicken_sandwich","farmersdelight:beef_stew");
        MentorRules.learn(alice,ids);var original=alice.copy();MentorRules.learn(alice,ids);check(alice.equals(original));
        check(!MentorRules.knows(bob,ids.get(0)));MentorRules.learn(bob,ids);check(MentorRules.knows(bob,ids.get(1)));
        byte[] secret=new byte[32];new java.security.SecureRandom().nextBytes(secret);
        byte[] signature=MentorRules.sign(secret,"bundle",ids);
        check(java.security.MessageDigest.isEqual(signature,MentorRules.sign(secret,"bundle",ids)));
        check(!java.security.MessageDigest.isEqual(signature,MentorRules.sign(secret,"fake",ids)));
        check(!java.security.MessageDigest.isEqual(signature,MentorRules.sign(secret,"bundle",List.of("fake:recipe"))));
        Path file=Files.createTempFile("mentor-knowledge-", ".dat");
        try {NbtIo.writeCompressed(alice,file.toFile());check(MentorRules.knows(NbtIo.readCompressed(file.toFile()),ids.get(0)));}
        finally{Files.delete(file);}
        check(MentorRules.sessionMatches(1,7,0,1,7,0,true));
        check(!MentorRules.sessionMatches(1,7,1,1,7,0,true));
        check(!MentorRules.sessionMatches(1,7,0,2,7,0,true));
        check(!MentorRules.sessionMatches(1,7,0,1,8,0,true));
        check(!MentorRules.sessionMatches(1,7,0,1,7,0,false));
        check(MentorRules.freeSlot(36, slot -> false)==-1);
        check(MentorRules.freeSlot(36, slot -> slot==35)==35);
        System.out.println("MENTOR_P2 PASS checks="+checks);
    }
}
