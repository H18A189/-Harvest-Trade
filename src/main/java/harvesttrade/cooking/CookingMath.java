package harvesttrade.cooking;

public final class CookingMath {
    private CookingMath() { }
    public static int crafts(int portions,int yield,int limit) {
        return yield>0 && portions>0 && portions<=limit && portions%yield==0 ? portions/yield : 0;
    }
    public static int pointer(long elapsed,int cycle) {
        long phase=Math.floorMod(elapsed,cycle);
        return (int)(phase*2000/cycle<=1000 ? phase*2000/cycle : 2000-phase*2000/cycle);
    }
    public static int score(long elapsed,int cycle) {
        return score(elapsed,cycle,500);
    }
    public static int score(long elapsed,int cycle,int target){return Math.max(0,100-Math.abs(pointer(elapsed,cycle)-target)/5);}
    public static boolean request(long expectedToken,int expectedSequence,long token,int sequence,boolean valid) {
        return valid && expectedSequence>=0 && expectedSequence<Integer.MAX_VALUE && token==expectedToken && sequence==expectedSequence;
    }
}
