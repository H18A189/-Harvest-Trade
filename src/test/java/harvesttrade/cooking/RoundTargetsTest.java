package harvesttrade.cooking;
import java.util.*;
public final class RoundTargetsTest {
    public static void main(String[] args){int checks=0;var distinct=new HashSet<Integer>();
        for(int width:new int[]{1,160,500,999,1000})for(long index=0;index<10000;index++){
            int center=RoundTargets.center(42341,index,width),margin=(width+1)/2;
            if(center-margin<0 || center+margin>1000)throw new AssertionError("zone outside bar");checks++;
            if(center!=RoundTargets.center(42341,index,width))throw new AssertionError("reopen rerolled target");checks++;
            if(RoundTargets.advance(index)!=index+1)throw new AssertionError("accepted-hit index");checks++;
            if(RoundTargets.nextBatch(index)!=index+4)throw new AssertionError("completed batch index");checks++;
            if(width==500)distinct.add(center);
            for(int tick:new int[]{0,4,10,20,29,39,40,80}){int score=CookingMath.score(tick,40,center);if(score<0 || score>100)throw new AssertionError("score bounds");checks++;}
        }
        if(distinct.size()<100)throw new AssertionError("not varied");checks++;
        if(CookingMath.score(5,40,250)!=100 || CookingMath.score(5,40,750)!=0)throw new AssertionError("score ignores target");checks++;
        try{RoundTargets.advance(Long.MAX_VALUE);throw new AssertionError("index overflow");}catch(ArithmeticException expected){checks++;}
        System.out.println("ROUND_TARGETS PASS checks="+checks);
    }
}
