package harvesttrade.production;

import java.util.*;

/** Explicit curated categories, never inferred from an item's name or food properties. */
public final class ProductionRules {
    public enum Category { AGRICULTURAL_RAW, BASIC_INGREDIENT, SEMI_FINISHED, AUTOMATABLE_FOOD, MANUAL_FOOD, PURCHASED_SUPPLY, REQUIRES_REVIEW }
    public record Config(int schema,boolean enabled,Map<String,Category> items,Set<String> restrictedIntermediates,Set<String> restrictedFluids,Set<String> preserveRecipeIds,Set<String> disableRecipeIds) {
        public Config {
            if(schema!=1)throw new IllegalArgumentException("Unsupported production configuration");
            items=Map.copyOf(items);restrictedIntermediates=Set.copyOf(restrictedIntermediates);restrictedFluids=Set.copyOf(restrictedFluids);preserveRecipeIds=Set.copyOf(preserveRecipeIds);disableRecipeIds=Set.copyOf(disableRecipeIds);
            var ids=new HashSet<String>(items.keySet());ids.addAll(restrictedIntermediates);ids.addAll(restrictedFluids);ids.addAll(preserveRecipeIds);ids.addAll(disableRecipeIds);
            if(ids.stream().anyMatch(id->!id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")))throw new IllegalArgumentException("Registry IDs are required");
            if(!Collections.disjoint(preserveRecipeIds,disableRecipeIds))throw new IllegalArgumentException("Contradictory recipe overrides");
        }
        public Category category(String id){return items.getOrDefault(id,Category.REQUIRES_REVIEW);}
        public boolean externalAllowed(String id){return category(id)==Category.AUTOMATABLE_FOOD;}
    }
    public static Config defaults(){return new Config(1,true,Map.ofEntries(
        Map.entry("farmersdelight:egg_sandwich",Category.AUTOMATABLE_FOOD),Map.entry("farmersdelight:mixed_salad",Category.MANUAL_FOOD),Map.entry("farmersdelight:chicken_sandwich",Category.MANUAL_FOOD),Map.entry("farmersdelight:beef_stew",Category.MANUAL_FOOD),
        Map.entry("minecraft:wheat",Category.AGRICULTURAL_RAW),Map.entry("minecraft:carrot",Category.AGRICULTURAL_RAW),Map.entry("minecraft:potato",Category.AGRICULTURAL_RAW),Map.entry("minecraft:beef",Category.AGRICULTURAL_RAW),
        Map.entry("create:wheat_flour",Category.BASIC_INGREDIENT),Map.entry("create:dough",Category.SEMI_FINISHED),Map.entry("farmersdelight:wheat_dough",Category.SEMI_FINISHED),Map.entry("minecraft:bread",Category.BASIC_INGREDIENT),Map.entry("farmersdelight:minced_beef",Category.SEMI_FINISHED),Map.entry("farmersdelight:fried_egg",Category.BASIC_INGREDIENT),
        Map.entry("minecraft:bowl",Category.PURCHASED_SUPPLY),Map.entry("farmersdelight:cutting_board",Category.PURCHASED_SUPPLY),Map.entry("farmersdelight:skillet",Category.PURCHASED_SUPPLY),Map.entry("farmersdelight:cooking_pot",Category.PURCHASED_SUPPLY),Map.entry("farmersdelight:stove",Category.PURCHASED_SUPPLY),Map.entry("brewinandchewin:keg",Category.PURCHASED_SUPPLY)),
        Set.of("create_central_kitchen:incomplete_chicken_sandwich"),Set.of(),Set.of(),Set.of());}
    public static boolean blocked(Config config,String recipe,Set<String> itemOutputs,Set<String> fluidOutputs){
        if(!config.enabled() || config.preserveRecipeIds().contains(recipe))return false;
        if(config.disableRecipeIds().contains(recipe))return true;
        return itemOutputs.stream().anyMatch(id->config.category(id)==Category.MANUAL_FOOD || config.restrictedIntermediates().contains(id)) || !Collections.disjoint(fluidOutputs,config.restrictedFluids());
    }
    private ProductionRules() { }
}
