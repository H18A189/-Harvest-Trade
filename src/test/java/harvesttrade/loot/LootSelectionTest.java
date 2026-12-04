package harvesttrade.loot;
import java.util.*;
public final class LootSelectionTest {
 static int checks;static void check(boolean b){checks++;if(!b)throw new AssertionError("loot selection #"+checks);}
 public static void main(String[] args) throws Exception {
  Map<String,List<String>> pools=Map.of("underground",List.of("a","b","c","d"),"overworld",List.of("a","b","c","d","e","f","g","h","i","j"));
  var rule=new LootSelection.Rule("mineshaft",90,2,4,Map.of("underground",80,"overworld",20),List.of());var random=new Random(20261204);int hits=0,themed=0,all=0;
  for(int n=0;n<20000;n++){var foods=LootSelection.roll(rule,pools,random);if(foods.isEmpty())continue;hits++;check(foods.size()>=2&&foods.size()<=4);check(foods.stream().map(LootSelection.Food::id).distinct().count()==foods.size());for(var f:foods){all++;check(f.count()>=1&&f.count()<=2);check(f.pool().equals("underground")==pools.get("underground").contains(f.id()));if(f.pool().equals("underground"))themed++;}}
  check(hits>17600&&hits<18400);check(Math.abs(themed/(double)all-.8)<.015);
  var seeded=LootSelection.roll(rule,pools,new Random(42));check(seeded.equals(LootSelection.roll(rule,pools,new Random(42))));
  try{LootSelection.roll(rule,Map.of("overworld",pools.get("overworld")),random);throw new AssertionError("missing theme accepted");}catch(IllegalArgumentException expected){checks++;}
  for(int chance:List.of(0,100)){var edge=new LootSelection.Rule("edge",chance,3,3,Map.of("overworld",100),List.of());for(int n=0;n<100;n++)check(LootSelection.roll(edge,pools,random).size()==(chance==0?0:3));}
  // Check every shipped family and its approved balance, independently of container capacity.
  var json=com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(java.nio.file.Path.of("src/main/resources/data/harvesttrade/harvesttrade_loot/regions.json"))).getAsJsonObject();
  var actual=new TreeMap<String,List<String>>();json.getAsJsonObject("pools").entrySet().forEach(e->{var ids=new ArrayList<String>();e.getValue().getAsJsonArray().forEach(id->ids.add(id.getAsString()));actual.put(e.getKey(),ids);});
  var expected=Map.of("village",List.of(65,1,3),"dungeon",List.of(85,2,4),"mineshaft",List.of(90,2,4),"shipwreck",List.of(90,2,4),"underwater_ruins",List.of(85,1,3),"buried_treasure",List.of(100,3,5),"nether_fortress",List.of(90,2,4),"bastion",List.of(100,3,5),"end_city",List.of(100,3,5));
  check(json.getAsJsonArray("structures").size()==9);int tableCount=0;
  var observed=new TreeMap<String,Double>();
  for(var entry:json.getAsJsonArray("structures")){
   var o=entry.getAsJsonObject();String id=o.get("id").getAsString();var count=o.getAsJsonObject("distinctDishes");var weights=new TreeMap<String,Integer>();o.getAsJsonObject("poolWeights").entrySet().forEach(e->weights.put(e.getKey(),e.getValue().getAsInt()));
   var actualRule=new LootSelection.Rule(id,o.get("chancePercent").getAsInt(),count.get("min").getAsInt(),count.get("max").getAsInt(),weights,List.of());check(expected.get(id).equals(List.of(actualRule.chance(),actualRule.minimum(),actualRule.maximum())));tableCount+=o.getAsJsonArray("lootTableIds").size();
   int generated=0;var rng=new Random(20261204L+id.hashCode());
   for(int n=0;n<10000;n++){var foods=LootSelection.roll(actualRule,actual,rng);if(foods.isEmpty())continue;generated++;check(foods.size()>=actualRule.minimum()&&foods.size()<=actualRule.maximum());check(foods.stream().map(LootSelection.Food::id).distinct().count()==foods.size());for(var food:foods){check(food.count()>=1&&food.count()<=2);check(actual.get(food.pool()).contains(food.id()));}}
   double ratio=generated/10000.;check(Math.abs(ratio-actualRule.chance()/100.)<.025);observed.put(id,ratio);
  }
  check(tableCount==30);
  System.out.println("LOOT_SELECTION PASS "+checks+" checks; themed ratio="+themed/(double)all+"; actual-family chances="+observed);
 }
}
