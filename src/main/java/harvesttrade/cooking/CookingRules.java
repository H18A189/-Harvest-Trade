package harvesttrade.cooking;

import harvesttrade.economy.food.FoodMarket;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** Pure server rules. Experience is accumulated in millionths, never rounded per batch. */
public final class CookingRules {
    public static final long XP_SCALE=1_000_000L;
    public record Rank(long xp,int portions) { }
    public record Config(List<Rank> ranks,Map<String,BigDecimal> difficulty,Map<FoodMarket.Quality,BigDecimal> qualityXp) {
        public Config {
            ranks=List.copyOf(ranks);difficulty=Map.copyOf(difficulty);qualityXp=Map.copyOf(qualityXp);
            if(ranks.size()!=7 || ranks.get(0).xp()!=0)throw new IllegalArgumentException("Seven chef ranks must start at zero XP");
            long previous=-1;int portions=0;
            for(var rank:ranks){
                if(rank.xp()<=previous || rank.xp()>Long.MAX_VALUE/XP_SCALE || rank.portions()<=portions || rank.portions()>64)throw new IllegalArgumentException("Chef thresholds and limits must increase, at most 64 portions");
                previous=rank.xp();portions=rank.portions();
            }
            for(var product:FoodMarket.Product.values())if(!difficulty.containsKey(product.id))throw new IllegalArgumentException("Missing pilot difficulty: "+product.id);
            difficulty.values().forEach(CookingRules::factor);
            for(var quality:FoodMarket.Quality.values())factor(qualityXp.get(quality));
        }
    }
    public static Config defaults(){return new Config(List.of(new Rank(0,4),new Rank(80,8),new Rank(250,16),new Rank(600,24),new Rank(1100,32),new Rank(2000,48),new Rank(3500,64)),
        Map.of("farmersdelight:egg_sandwich",new BigDecimal("1.0"),"farmersdelight:mixed_salad",new BigDecimal("1.0"),"farmersdelight:chicken_sandwich",new BigDecimal("1.5"),"farmersdelight:beef_stew",new BigDecimal("2.0")),
        Map.of(FoodMarket.Quality.S,new BigDecimal("1.5"),FoodMarket.Quality.A,new BigDecimal("1.25"),FoodMarket.Quality.B,new BigDecimal("1.0"),FoodMarket.Quality.C,new BigDecimal("0.75"),FoodMarket.Quality.D,new BigDecimal("0.5")));}
    private static long factor(BigDecimal value){
        if(value==null || value.signum()<0 || value.compareTo(new BigDecimal("1000"))>0)throw new IllegalArgumentException("XP coefficient must be 0..1000, at most three decimal places");
        return value.movePointRight(3).longValueExact();
    }
    public static long xp(Config config,String product,FoodMarket.Quality quality,int portions){
        if(portions<1 || portions>64)throw new IllegalArgumentException("Invalid actual portion count");
        return Math.multiplyExact(Math.multiplyExact(portions,factor(config.difficulty().get(product))),factor(config.qualityXp().get(quality)));
    }
    public static long add(long current,long awarded){
        if(current<0 || awarded<0)throw new IllegalArgumentException("Negative XP");
        return current>Long.MAX_VALUE-awarded?Long.MAX_VALUE:current+awarded;
    }
    public static int rank(Config config,long xp){
        if(xp<0)throw new IllegalArgumentException("Negative XP");
        int level=0;while(level+1<config.ranks().size() && xp>=config.ranks().get(level+1).xp()*XP_SCALE)level++;return level;
    }
    public static int progress(Config config,long xp){
        int level=rank(config,xp);if(level==config.ranks().size()-1)return 1000;
        long start=config.ranks().get(level).xp()*XP_SCALE,end=config.ranks().get(level+1).xp()*XP_SCALE;
        return new BigDecimal(xp-start).multiply(new BigDecimal(1000)).divideToIntegralValue(new BigDecimal(end-start)).intValueExact();
    }
    public static String formatXp(long micro){return BigDecimal.valueOf(micro,6).stripTrailingZeros().toPlainString();}
    public static List<Integer> stacks(int portions,int maxStack){
        if(portions<1 || portions>64 || maxStack<1 || maxStack>64)throw new IllegalArgumentException("Invalid output plan");
        List<Integer> sizes=new ArrayList<>();for(int left=portions;left>0;left-=Math.min(left,maxStack))sizes.add(Math.min(left,maxStack));return List.copyOf(sizes);
    }
    public static byte[] signature(byte[] key,String item,String canonicalTag){
        try{var mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec(key,"HmacSHA256"));return mac.doFinal(("HarvestTrade/Food/v1\n"+item+"\n"+canonicalTag).getBytes(StandardCharsets.UTF_8));}
        catch(java.security.GeneralSecurityException failure){throw new IllegalStateException(failure);}
    }
    public static boolean signatureMatches(byte[] key,String item,String canonicalTag,byte[] signature){return MessageDigest.isEqual(signature(key,item,canonicalTag),signature);}
    private CookingRules() { }
}
