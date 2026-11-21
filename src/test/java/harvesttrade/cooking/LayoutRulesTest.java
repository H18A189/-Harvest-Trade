package harvesttrade.cooking;
import java.util.*;
import java.math.BigDecimal;
import harvesttrade.economy.food.FoodMarket;
public final class LayoutRulesTest {
    static int checks;
    static void check(boolean value){checks++;if(!value)throw new AssertionError("Layout rules check "+checks);}
    static void reject(Runnable action){boolean rejected=false;try{action.run();}catch(IllegalArgumentException expected){rejected=true;}check(rejected);}
    public static void main(String[] args){
        var defaultConfig=CulinaryLayouts.defaults();
        for(var layout:defaultConfig.layouts()){
            boolean[] actual=new boolean[layout.recipe().contains("egg_")?3:4];Arrays.fill(actual,true);LayoutRules.validate(layout.cells(),actual);check(true);
            int[] counts=new int[9];boolean[] occupied=new boolean[9];for(int i=0;i<9;i++)if(layout.cells().get(i)>=0){occupied[i]=true;counts[i]=64;}
            for(int yield=1;yield<=4;yield++)for(int skill:new int[]{4,8,16,24,32,48,64})check(LayoutRules.available(counts,occupied,yield,skill)==skill/yield*yield);
            int slot=0;while(!occupied[slot])slot++;counts[slot]=3;check(LayoutRules.available(counts,occupied,2,64)==6);counts[slot]=0;check(LayoutRules.available(counts,occupied,1,64)==0);
            for(int i=0;i<9;i++)if(!occupied[i]){counts[i]=1;check(LayoutRules.available(counts,occupied,1,64)==0);break;}
        }
        reject(()->LayoutRules.validate(List.of(0,0,1,-1,-1,-1,-1,-1,-1),new boolean[]{true,true}));
        reject(()->LayoutRules.validate(List.of(0,-1,-1,-1,-1,-1,-1,-1,-1),new boolean[]{true,true}));
        var grades=new FoodMarket.Quality[]{FoodMarket.Quality.C,FoodMarket.Quality.C,FoodMarket.Quality.B,FoodMarket.Quality.B,FoodMarket.Quality.B,FoodMarket.Quality.A,FoodMarket.Quality.A};
        for(int i=0;i<7;i++)check(defaultConfig.normalQuality().get(i)==grades[i]);
        for(var product:FoodMarket.Product.values())for(var grade:FoodMarket.Quality.values()){
            long unit=new BigDecimal(CookingRules.xp(CookingRules.defaults(),product.id,grade,1)).multiply(defaultConfig.normalXp()).longValueExact();
            for(int n=1;n<=64;n++)check(new BigDecimal(CookingRules.xp(CookingRules.defaults(),product.id,grade,n)).multiply(defaultConfig.normalXp()).longValueExact()==unit*n);
        }
        check(new BigDecimal(CookingRules.xp(CookingRules.defaults(),FoodMarket.Product.EGG.id,FoodMarket.Quality.C,1)).multiply(defaultConfig.normalXp()).longValueExact()==450000);
        check(CulinaryLayouts.careful(94)==FoodMarket.Quality.A && CulinaryLayouts.careful(95)==FoodMarket.Quality.S);
        long original=FoodMarket.price(FoodMarket.Product.EGG,FoodMarket.Quality.S,0);
        var prices=new java.util.EnumMap<FoodMarket.Quality,Integer>(CulinaryLayouts.defaultPrices());prices.put(FoodMarket.Quality.S,280);FoodMarket.configureQualityPrices(prices);check(FoodMarket.price(FoodMarket.Product.EGG,FoodMarket.Quality.S,0)==original*2);
        prices.remove(FoodMarket.Quality.A);reject(()->FoodMarket.configureQualityPrices(prices));FoodMarket.configureQualityPrices(CulinaryLayouts.defaultPrices());check(FoodMarket.price(FoodMarket.Product.EGG,FoodMarket.Quality.S,0)==original);
        System.out.println("LAYOUT27 PASS checks="+checks);
    }
}
