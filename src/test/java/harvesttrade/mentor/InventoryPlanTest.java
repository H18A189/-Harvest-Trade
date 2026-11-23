package harvesttrade.mentor;

import java.util.*;

public final class InventoryPlanTest {
    public static void main(String[] args){
        int checks=0;
        for(int free=9;free<36;free++){
            int[] counts=new int[36],limits=new int[36];Arrays.fill(counts,64);Arrays.fill(limits,64);counts[free]=0;
            int[] plan=SupplyMath.plan(counts,new boolean[36],limits,64,64);
            if(plan==null || plan[free]!=64 || Arrays.stream(plan).sum()!=64)throw new AssertionError("full hotbar / free main slot "+free);checks++;
        }
        var random=new Random(0x102411);
        for(int test=0;test<10000;test++){
            int limit=new int[]{1,16,64}[random.nextInt(3)],quantity=1+random.nextInt(64);int room=0;
            int[] counts=new int[36],limits=new int[36];boolean[] compatible=new boolean[36];
            for(int slot=0;slot<36;slot++){
                limits[slot]=new int[]{1,16,64}[random.nextInt(3)];counts[slot]=random.nextInt(limits[slot]+1);compatible[slot]=random.nextBoolean();
                room+=counts[slot]==0?limit:compatible[slot]?Math.max(0,Math.min(limit,limits[slot])-counts[slot]):0;
            }
            var original=counts.clone();var plan=SupplyMath.plan(counts,compatible,limits,quantity,limit);
            if((plan!=null)!=(room>=quantity) || !Arrays.equals(counts,original))throw new AssertionError("capacity or mutation");checks++;
            if(plan!=null){
                if(Arrays.stream(plan).sum()!=quantity)throw new AssertionError("partial quantity");checks++;
                for(int slot=0;slot<36;slot++){
                    int max=counts[slot]==0?limit:compatible[slot]?Math.max(0,Math.min(limit,limits[slot])-counts[slot]):0;
                    if(plan[slot]<0 || plan[slot]>max)throw new AssertionError("invalid target stack");checks++;
                }
            }
        }
        if(SupplyMath.plan(new int[1],new boolean[2],new int[1],16,64)!=null || SupplyMath.plan(new int[]{-1},new boolean[1],new int[1],1,64)!=null)throw new AssertionError("malformed input");checks++;
        System.out.println("INVENTORY_PLAN PASS checks="+checks);
    }
}
