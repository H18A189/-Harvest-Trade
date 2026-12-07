package harvesttrade.loot;

import java.util.*;

/** Platform-independent selection; pool weights are applied independently per dish. */
public final class LootSelection {
    public record Rule(String id,int chance,int minimum,int maximum,Map<String,Integer> weights,List<String> tables) {
        public Rule {weights=Map.copyOf(weights);tables=List.copyOf(tables);if(chance<0||chance>100||minimum<1||maximum<minimum||maximum>16||weights.isEmpty()||weights.values().stream().anyMatch(w->w<=0)||weights.values().stream().mapToInt(Integer::intValue).sum()!=100)throw new IllegalArgumentException("Invalid loot rule "+id);}
    }
    public record Food(String id,int count,String pool) { }
    public static List<Food> roll(Rule rule,Map<String,List<String>> pools,Random random){
        var available=new TreeMap<String,List<String>>();
        for(String name:rule.weights.keySet()){
            var ids=new ArrayList<>(new TreeSet<>(pools.getOrDefault(name,List.of())));
            if(name.equals("overworld") && rule.weights.containsKey("underground"))ids.removeAll(pools.getOrDefault("underground",List.of()));
            if(ids.size()<rule.maximum)throw new IllegalArgumentException("Insufficient verified pool "+name+" for "+rule.id);
            available.put(name,ids);
        }
        if(random.nextInt(100)>=rule.chance)return List.of();
        int amount=rule.minimum+random.nextInt(rule.maximum-rule.minimum+1);var out=new ArrayList<Food>();
        for(int i=0;i<amount;i++){
            int pick=random.nextInt(100);String selected=null;
            for(String name:available.keySet()){pick-=rule.weights.get(name);if(pick<0){selected=name;break;}}
            var ids=available.get(selected);String id=ids.get(random.nextInt(ids.size()));
            out.add(new Food(id,1+random.nextInt(2),selected));for(var pool:available.values())pool.remove(id);
        }
        return List.copyOf(out);
    }
    private LootSelection() { }
}
