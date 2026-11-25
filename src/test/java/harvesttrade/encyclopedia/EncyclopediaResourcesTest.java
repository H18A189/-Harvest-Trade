package harvesttrade.encyclopedia;
import com.google.gson.*;
import java.util.*;
import javax.imageio.ImageIO;
public final class EncyclopediaResourcesTest {
 static int checks;static void check(boolean ok,String why){checks++;if(!ok)throw new AssertionError(why);}
 static java.io.InputStream resource(String path){return Objects.requireNonNull(EncyclopediaResourcesTest.class.getResourceAsStream("/"+path),path);}
 static JsonObject json(String path)throws Exception{try(var r=new java.io.InputStreamReader(resource(path),java.nio.charset.StandardCharsets.UTF_8)){return JsonParser.parseReader(r).getAsJsonObject();}}
 public static void main(String[] args)throws Exception{
  var knowledge=json("data/harvesttrade/culinary_knowledge.json");var regions=json("data/harvesttrade/encyclopedia_regions.json");Set<String> ids=new HashSet<>();knowledge.getAsJsonArray("dishes").forEach(v->ids.add(v.getAsString()));check(regions.keySet().equals(ids),"region metadata must reference the same knowledge catalog");Set<String> names=Set.of("overworld","ocean","nether","end","requires_review");var counts=new HashMap<String,Integer>();for(var id:ids){String region=regions.get(id).getAsString();check(names.contains(region),"unknown/ambiguous region "+id);counts.merge(region,1,Integer::sum);}for(String r:Set.of("overworld","ocean","nether","end"))check(counts.getOrDefault(r,0)>0,"empty regional volume "+r);
  check(regions.get("fruitsdelight:chorus_jelly").getAsString().equals("end"),"verified chorus ingredient exception");check(regions.get("farmersdelight:mixed_salad").getAsString().equals("overworld"),"ordinary crops must not inherit a regional alternative from a broad tag");
  check(regions.get("mynethersdelight:hot_cream").getAsString().equals("nether"),"magma/lava dish must not become ordinary due to container packing cycles");
  check(regions.get("ends_delight:chorus_cookie").getAsString().equals("end"),"original chorus recipe omission");
  check(regions.get("oceansdelight:seagrass_salad").getAsString().equals("ocean"),"aquatic ingredient omission");
  check(!ids.contains("ends_delight:raw_dragon_meat") && !ids.contains("ends_delight:shulker_omelette_mixture"),"raw materials must not be promoted with prepared recipes");
  var drinks=json("data/harvesttrade/encyclopedia_drinks.json");check(drinks.size()==33,"reviewed alcohol/cider set");check(ids.size()==442,"416 original +26 accessible BnC drinks");check(!drinks.has("croptopia:limeade")&&!drinks.has("croptopia:rum_raisin_ice_cream")&&!drinks.has("brewinandchewin:kombucha"),"ambiguous or unavailable products must not be blindly promoted");
  var numbers=json("data/harvesttrade/encyclopedia_numbers.json");check(numbers.keySet().equals(ids),"all entries need stable folio numbers");
  var ru=json("assets/harvesttrade/lang/ru_ru.json");var en=json("assets/harvesttrade/lang/en_us.json");Set<Integer> coverHashes=new HashSet<>();
  for(String r:Set.of("overworld","ocean","nether","end","winemaking")){String key="item.harvesttrade."+r+"_encyclopedia";check(ru.has(key)&&en.has(key),"missing book locale "+r);var model=json("assets/harvesttrade/models/item/"+r+"_encyclopedia.json");check(model.getAsJsonObject("textures").get("layer0").getAsString().equals("harvesttrade:item/"+r+"_encyclopedia"),"wrong cover model");try(var in=resource("assets/harvesttrade/textures/item/"+r+"_encyclopedia.png")){var image=ImageIO.read(in);check(image.getWidth()==16&&image.getHeight()==16,"item texture must be true 16x16");int transparent=0,opaque=0,hash=1;for(int y=0;y<16;y++)for(int x=0;x<16;x++){int pixel=image.getRGB(x,y);hash=hash*31+pixel;if(pixel>>>24==0)transparent++;if((pixel>>>24)>=200)opaque++;}check(transparent>0&&opaque>100,"cover needs transparent background and visible pixel art");check(coverHashes.add(hash),"duplicate cover texture");}try(var in=resource("assets/harvesttrade/textures/gui/encyclopedia_"+r+".png")){var image=ImageIO.read(in);check(image.getWidth()==512&&image.getHeight()==256,"theme atlas dimensions");}}
  for(var e:en.entrySet())if(e.getKey().startsWith("encyclopedia.harvesttrade."))check(ru.has(e.getKey()),"missing Russian UI/description key "+e.getKey());
  for(String id:ids)if(!drinks.has(id) || !id.startsWith("brewinandchewin:")&&!id.startsWith("delightful:")&&!id.startsWith("create_winery:"))check(ru.has("encyclopedia.harvesttrade.flavor."+id.replace(':','.')),"provided flavor missing "+id);
  check(ru.get("encyclopedia.harvesttrade.unknown_hint").getAsString().contains("не изучен"),"unknown page needs an honest hint");System.out.println("ENCYCLOPEDIA_RESOURCES PASS checks="+checks);
 }
}
