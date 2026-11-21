package harvesttrade.cooking;

import java.util.*;

public final class LayoutRules {
    public static void validate(List<Integer> binding,boolean[] ingredients){
        if(binding.size()!=9)throw new IllegalArgumentException("A cooking layout must have exactly nine cells");
        boolean[] used=new boolean[ingredients.length];
        for(int index:binding){
            if(index==-1)continue;
            if(index<0 || index>=ingredients.length || !ingredients[index] || used[index])throw new IllegalArgumentException("Layout must use each actual ingredient exactly once");
            used[index]=true;
        }
        if(!Arrays.equals(used,ingredients))throw new IllegalArgumentException("Layout omitted an ingredient or serving container");
    }
    public static int available(int[] counts,boolean[] occupied,int yield,int skillLimit){
        if(counts.length!=9 || occupied.length!=9 || yield<1 || yield>64 || skillLimit<1 || skillLimit>64)return 0;
        int crafts=64;boolean any=false;
        for(int i=0;i<9;i++)if(occupied[i]){any=true;if(counts[i]<1)return 0;crafts=Math.min(crafts,counts[i]);}else if(counts[i]!=0)return 0;
        return any?Math.min(crafts,skillLimit/yield)*yield:0;
    }
    private LayoutRules() { }
}
