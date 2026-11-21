package harvesttrade.production;
import java.util.*;
public final class ProductionRulesTest {
    static int checks;
    static void check(boolean value){checks++;if(!value)throw new AssertionError("Production check "+checks);}
    public static void main(String[] args){
        var cfg=ProductionRules.defaults();
        for(String dish:List.of("mixed_salad","chicken_sandwich","beef_stew")){
            String id="farmersdelight:"+dish;check(!cfg.externalAllowed(id));
            for(String path:List.of("crafting","cooking","mixing","deploying","mechanical_crafting","cutting","filling","unknown_dynamic"))check(ProductionRules.blocked(cfg,"test:"+path,Set.of(id),Set.of()));
        }
        for(String id:List.of("farmersdelight:egg_sandwich","minecraft:bread","create:wheat_flour","create:dough","minecraft:bowl","minecraft:bucket","minecraft:glass_bottle","minecraft:furnace","minecraft:campfire","farmersdelight:minced_beef"))check(!ProductionRules.blocked(cfg,"test:recipe",Set.of(id),Set.of()));
        check(ProductionRules.blocked(cfg,"test:weighted_secondary",Set.of("minecraft:stone","farmersdelight:beef_stew"),Set.of()));
        check(cfg.externalAllowed("farmersdelight:egg_sandwich"));check(cfg.category("other:unknown")==ProductionRules.Category.REQUIRES_REVIEW);
        check(ProductionRules.blocked(cfg,"test:assembly",Set.of("create_central_kitchen:incomplete_chicken_sandwich"),Set.of()));
        var extended=new ProductionRules.Config(1,true,cfg.items(),cfg.restrictedIntermediates(),Set.of("test:beef_stew_fluid"),Set.of("test:preserved"),Set.of("test:disabled"));
        check(ProductionRules.blocked(extended,"test:filling",Set.of(),Set.of("test:beef_stew_fluid")));check(!ProductionRules.blocked(extended,"test:preserved",Set.of("farmersdelight:beef_stew"),Set.of()));check(ProductionRules.blocked(extended,"test:disabled",Set.of(),Set.of()));
        check(!ProductionRules.blocked(extended,"test:milk",Set.of(),Set.of("minecraft:water","minecraft:milk")));
        boolean rejected=false;try{new ProductionRules.Config(1,true,cfg.items(),Set.of(),Set.of(),Set.of("test:a"),Set.of("test:a"));}catch(IllegalArgumentException expected){rejected=true;}check(rejected);
        System.out.println("PRODUCTION_P6 PASS checks="+checks);
    }
}
