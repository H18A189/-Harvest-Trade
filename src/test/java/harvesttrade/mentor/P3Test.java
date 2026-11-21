package harvesttrade.mentor;
import java.util.*;
public final class P3Test {
    public static void main(String[] args) {
        check(Arrays.equals(SupplyMath.plan(new int[]{60,0},new boolean[]{true,false},new int[]{64,64},32,64),new int[]{4,28}));
        check(SupplyMath.plan(new int[]{64},new boolean[]{true},new int[]{64},16,64)==null);
        check(Arrays.equals(SupplyMath.plan(new int[]{0},new boolean[]{false},new int[]{64},64,64),new int[]{64}));
        check(SupplyMath.plan(new int[]{0},new boolean[]{false},new int[]{1},2,1)==null);
        var config=new RecipeRestrictions.Config(true,List.of("minecraft:bowl","farmersdelight:stove"),List.of(),List.of("fruitsdelight:durian_upper_to_bowl"));
        check(RecipeRestrictions.shouldDisable("minecraft:bowl","minecraft:crafting_shaped",Set.of("minecraft:bowl"),false,config));
        check(RecipeRestrictions.shouldDisable("fruitsdelight:durian_upper_to_bowl","minecraft:crafting_shapeless",Set.of("minecraft:bowl"),false,config));
        check(!RecipeRestrictions.shouldDisable("fruit:empty","create:emptying",Set.of("minecraft:bowl"),false,config));
        check(!RecipeRestrictions.shouldDisable("minecraft:bucket","minecraft:crafting_shaped",Set.of("minecraft:bucket"),false,config));
        check(RecipeRestrictions.shouldDisable("addon:stove","create:compacting",Set.of("farmersdelight:stove"),false,config));
        check(!RecipeRestrictions.shouldDisable("addon:recover","addon:unknown",Set.of("minecraft:bowl"),false,config));
        check(RecipeRestrictions.shouldDisable("fruitsdelight:durian_upper_to_bowl","addon:unknown",Set.of(),false,config));
        System.out.println("P3_RULES PASS checks=11");
    }
    static void check(boolean ok){if(!ok)throw new AssertionError("P3");}
}
