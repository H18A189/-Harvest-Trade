package harvesttrade.cooking;

/** Deterministic per private server seed and persistent accepted-hit index; reopening cannot reroll. */
public final class RoundTargets {
    public static int center(long seed,long index,int yellowWidth){
        if(index<0 || yellowWidth<1 || yellowWidth>1000)throw new IllegalArgumentException("Invalid round target");
        long value=seed+index*0x9e3779b97f4a7c15L;
        value=(value^(value>>>30))*0xbf58476d1ce4e5b9L;value=(value^(value>>>27))*0x94d049bb133111ebL;value^=value>>>31;
        int margin=(yellowWidth+1)/2;return margin+(int)Math.floorMod(value,1001L-2*margin);
    }
    public static long advance(long index){if(index<0)throw new IllegalArgumentException("Invalid round index");return Math.addExact(index,1);}
    public static long nextBatch(long index){if(index<0)throw new IllegalArgumentException("Invalid round index");return Math.addExact(index,4);}
    private RoundTargets() { }
}
