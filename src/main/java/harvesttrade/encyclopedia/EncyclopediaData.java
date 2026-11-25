package harvesttrade.encyclopedia;
import java.util.*;
/** Read-only wire model. Unknown rows contain no item IDs, recipe IDs, icons or inputs. */
public final class EncyclopediaData {
 public record Input(List<String> alternatives,int count,int totalAlternatives,List<String> remainders){}
 public record Fluid(String id,int amount,boolean output){}
 public record Variant(String equipment,String layout,int width,int height,List<Input> inputs,String tool,String container,int output,double chance,int ticks,List<String> byproducts,String status,List<Fluid> fluids,int temperature){}
 public record Row(int number,String item,List<String> equipment) {public boolean known(){return !item.isEmpty();}}
 public record Contents(String region,List<Row> rows,int learned){}
 public record Page(int number,String item,List<Variant> variants) {public boolean known(){return !item.isEmpty();}}
 private EncyclopediaData(){}
}
