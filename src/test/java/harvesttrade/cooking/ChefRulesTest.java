package harvesttrade.cooking;

import harvesttrade.economy.food.FoodMarket;
import java.math.BigDecimal;
import java.util.*;

public final class ChefRulesTest {
    static int checks;
    static void check(boolean value,String message){checks++;if(!value)throw new AssertionError(message);}
    static void rejects(Runnable work){boolean rejected=false;try{work.run();}catch(IllegalArgumentException|ArithmeticException expected){rejected=true;}check(rejected,"invalid input accepted");}
    public static void main(String[] args){
        var config=CookingRules.defaults();
        int[] points={0,34,35,59,60,79,80,94,95,100};
        var expected=new FoodMarket.Quality[]{FoodMarket.Quality.D,FoodMarket.Quality.D,FoodMarket.Quality.C,FoodMarket.Quality.C,FoodMarket.Quality.B,FoodMarket.Quality.B,FoodMarket.Quality.A,FoodMarket.Quality.A,FoodMarket.Quality.S,FoodMarket.Quality.S};
        for(int i=0;i<points.length;i++)check(FoodMarket.Quality.fromAccuracy(points[i])==expected[i],"quality boundary "+points[i]);
        rejects(()->FoodMarket.Quality.fromAccuracy(-1));rejects(()->FoodMarket.Quality.fromAccuracy(101));
        for(var product:FoodMarket.Product.values())for(var quality:FoodMarket.Quality.values()){
            long unit=CookingRules.xp(config,product.id,quality,1);
            for(int n=1;n<=64;n++)check(CookingRules.xp(config,product.id,quality,n)==n*unit,"XP batch splitting exploit");
            for(int stock:new int[]{0,32,64,96,128,192}){
                int percent=switch(stock){case 0->110;case 32->100;case 64->90;case 96->80;case 128->70;default->35;};
                long reference=(long)product.baseMicrocoins*quality.percent()*percent/10000;
                check(FoodMarket.price(product,quality,stock)==reference,"P1 quality applied more than once");
            }
        }
        check(CookingRules.xp(config,FoodMarket.Product.CHICKEN.id,FoodMarket.Quality.A,1)==1_875_000,"fractional chicken XP");
        check(CookingRules.xp(config,FoodMarket.Product.EGG.id,FoodMarket.Quality.C,1)==750_000,"fractional egg XP");
        long accumulated=0;for(int i=0;i<10000;i++)accumulated=CookingRules.add(accumulated,750_000);check(accumulated==7_500*CookingRules.XP_SCALE,"cumulative fractions");
        for(int level=0;level<7;level++){
            long boundary=config.ranks().get(level).xp()*CookingRules.XP_SCALE;
            check(CookingRules.rank(config,boundary)==level,"rank threshold");
            if(level>0)check(CookingRules.rank(config,boundary-1)==level-1,"rank just below threshold");
        }
        check(CookingRules.progress(config,40_000_000)==500,"rank progress");check(CookingRules.progress(config,Long.MAX_VALUE)==1000,"master progress");
        check(CookingRules.stacks(64,16).equals(List.of(16,16,16,16)),"soup multiple stacks");
        check(CookingRules.stacks(63,16).equals(List.of(16,16,16,15)),"last output stack");
        check(CookingRules.stacks(64,1).size()==64,"unstackable output plan");
        check(CookingMath.crafts(64,2,64)==32,"multi-yield multiplied twice");check(CookingMath.crafts(63,2,64)==0,"inexact recipe output count");
        check(CookingRules.add(Long.MAX_VALUE-2,3)==Long.MAX_VALUE,"XP overflow");
        rejects(()->CookingRules.xp(config,FoodMarket.Product.EGG.id,FoodMarket.Quality.S,65));rejects(()->CookingRules.stacks(0,16));
        var bad=new HashMap<>(config.qualityXp());bad.put(FoodMarket.Quality.A,new BigDecimal("1.0001"));rejects(()->new CookingRules.Config(config.ranks(),config.difficulty(),bad));
        rejects(()->new CookingRules.Config(List.of(new CookingRules.Rank(0,64)),config.difficulty(),config.qualityXp()));
        byte[] key=new byte[32],other=new byte[32];other[0]=1;
        byte[] proof=CookingRules.signature(key,"food:egg","quality=S;source=manual");
        check(CookingRules.signatureMatches(key,"food:egg","quality=S;source=manual",proof),"valid HMAC");
        check(!CookingRules.signatureMatches(key,"food:egg","quality=A;source=manual",proof),"forged quality");
        check(!CookingRules.signatureMatches(key,"food:egg","quality=S;source=machine",proof),"forged origin");
        check(!CookingRules.signatureMatches(key,"food:beef","quality=S;source=manual",proof),"different item");
        check(!CookingRules.signatureMatches(other,"food:egg","quality=S;source=manual",proof),"foreign world");
        System.out.println("P5_RULES PASS checks="+checks);
    }
}
