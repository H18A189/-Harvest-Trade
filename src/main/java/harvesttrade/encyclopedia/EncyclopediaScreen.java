package harvesttrade.encyclopedia;
import static harvesttrade.encyclopedia.EncyclopediaData.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.registries.ForgeRegistries;
public final class EncyclopediaScreen extends AbstractContainerScreen<Encyclopedias.Menu> {
 public static final int W=400,H=240;public int selected,variant,indexPage;public String filter="all";
 private float scale,ox,oy;private int tick;private final List<Hit> hits=new ArrayList<>();private List<Component> tooltip;
 private int descriptionScroll,recipeScroll,descriptionLines;
 private record Hit(int x,int y,int w,int h,Runnable action){}
 private static final List<String> FILTERS=List.of("contents","all","crafting","pot","board","frying","keg","other");
 private static final List<String> DRINK_FILTERS=List.of("contents","all","wine","beer","cider","mead","other_drinks","keg");
 private static final List<String> ICONS=List.of("minecraft:bookshelf","minecraft:book","minecraft:crafting_table","farmersdelight:cooking_pot","farmersdelight:cutting_board","farmersdelight:skillet","brewinandchewin:keg","create:basin");
 public EncyclopediaScreen(Encyclopedias.Menu menu,Inventory inv,Component title){super(menu,inv,title);imageWidth=W;imageHeight=H;}
 @Override protected void init(){super.init();scale=Math.min(1f,Math.min((width-12f)/(W+42),(height-8f)/H));ox=(width-W*scale)/2+8*scale;oy=(height-H*scale)/2;}
 @Override public boolean isPauseScreen(){return false;}
 @Override protected void renderBg(GuiGraphics g,float dt,int mx,int my){}
 @Override protected void renderLabels(GuiGraphics g,int x,int y){}
 @Override protected void containerTick(){super.containerTick();tick++;if(tick%10==0 && (menu.contents==null || selected>0 && (menu.page==null || menu.page.number()!=selected)))request(menu.contents==null?0:selected);}
 private void request(int n){Encyclopedias.CHANNEL.sendToServer(new Encyclopedias.Request(menu.containerId,menu.token,n));}
 public void select(int number){selected=number;variant=0;descriptionScroll=recipeScroll=0;menu.page=null;request(number);turn();}
 private void turn(){Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN,1f,.45f));}
 private int ink(){return 0x392c32;}
 private void text(GuiGraphics g,Component c,int x,int y,int width){String value=font.plainSubstrByWidth(c.getString(),width);g.fill(x-1,y-1,x+font.width(value)+1,y+9,0x68f7ecd5);g.drawString(font,value,x+1,y+1,0xf1e2c3,false);g.drawString(font,value,x,y,ink(),false);}
 private void wrap(GuiGraphics g,Component c,int x,int y,int width,int max){var lines=font.split(c,width);for(int i=0;i<Math.min(max,lines.size());i++){g.fill(x-1,y+i*10-1,x+font.width(lines.get(i))+1,y+i*10+9,0x68f7ecd5);g.drawString(font,lines.get(i),x+1,y+i*10+1,0xf1e2c3,false);g.drawString(font,lines.get(i),x,y+i*10,ink(),false);}}
 private static ItemStack stack(String id){var key=ResourceLocation.tryParse(id);return key!=null && ForgeRegistries.ITEMS.containsKey(key)?new ItemStack(ForgeRegistries.ITEMS.getValue(key)):ItemStack.EMPTY;}
 private void arrow(GuiGraphics g,int x,int y,boolean forward,boolean enabled,Runnable action,int mx,int my){if(!enabled)return;var b=new net.minecraft.client.gui.screens.inventory.PageButton(x,y,forward,ignored->action.run(),true);b.render(g,mx,my,0);hits.add(new Hit(x,y,23,13,()->b.mouseClicked(x+11,y+6,0)));}
 public List<String> availableFilters(){var candidates=menu.region.equals("winemaking")?DRINK_FILTERS:FILTERS;return candidates.stream().filter(id->id.equals("contents") || id.equals("all") || menu.contents!=null && menu.contents.rows().stream().anyMatch(r->r.equipment().contains(id))).toList();}
 private Component filterName(String id){return Component.translatable("encyclopedia.harvesttrade.filter."+(menu.region.equals("winemaking")&&id.equals("all")?"all_drinks":id));}
 private String icon(String id){int index=FILTERS.indexOf(id);if(index>=0)return ICONS.get(index);return switch(id){case "wine"->"croptopia:wine";case "beer"->"brewinandchewin:beer";case "cider"->"farmersdelight:apple_cider";case "mead"->"croptopia:mead";default->"brewinandchewin:tankard";};}
 public List<Row> visibleRows(){if(menu.contents==null)return List.of();return menu.contents.rows().stream().filter(r->filter.equals("all") || r.equipment().contains(filter)).toList();}
 private void tabs(GuiGraphics g,int mx,int my){var filters=availableFilters();for(int i=0;i<filters.size();i++){String id=filters.get(i);int y=16+i*25;boolean active=id.equals("contents")?selected==0&&filter.equals("all"):selected==0&&filter.equals(id)&&!id.equals("all");boolean over=mx>=-23&&mx<7&&my>=y&&my<y+23;String state=active?"selected":over?"hover":"normal";g.blit(new ResourceLocation("harvesttrade","textures/gui/tab_"+menu.region+"_"+state+".png"),-23,y,0,0,30,23,30,23);var icon=stack(icon(id));if(icon.isEmpty())icon=new ItemStack(Items.BOOK);g.renderItem(icon,-16,y+3);hits.add(new Hit(-23,y,30,23,()->{selected=0;indexPage=0;filter=id.equals("contents")?"all":id;turn();}));if(over)tooltip=List.of(filterName(id));}}
 private void pageNumber(GuiGraphics g,int number,int total){Component c=Component.translatable("encyclopedia.harvesttrade.page",number,total);text(g,c,200-font.width(c)/2,10,380);}
 @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partial){renderBackground(g);hits.clear();tooltip=null;int mx=(int)((mouseX-ox)/scale),my=(int)((mouseY-oy)/scale);g.pose().pushPose();g.pose().translate(ox,oy,0);g.pose().scale(scale,scale,1);g.blit(new ResourceLocation("harvesttrade","textures/gui/encyclopedia_"+menu.region+".png"),0,0,0,0,W,H,512,256);tabs(g,mx,my);
  if(menu.contents==null)wrap(g,Component.translatable("encyclopedia.harvesttrade.loading"),28,40,160,3);
  else if(selected==0)contents(g,mx,my);else detail(g,mx,my);
  if(tooltip!=null)g.renderComponentTooltip(font,tooltip,mx,my);g.pose().popPose();
 }
 private void contents(GuiGraphics g,int mx,int my){wrap(g,title,20,28,150,3);text(g,Component.translatable("encyclopedia.harvesttrade.progress",menu.contents.learned(),menu.contents.rows().size()),20,60,164);text(g,filterName(filter),222,33,159);
  var rows=visibleRows();int pages=Math.max(1,(rows.size()+11)/12);indexPage=Math.min(indexPage,pages-1);pageNumber(g,indexPage+1,pages);for(int i=0;i<12;i++){int n=indexPage*12+i;if(n>=rows.size())break;var row=rows.get(n);int x=i<6?20:222,y=76+(i%6)*22;var label=row.known()?stack(row.item()).getHoverName():Component.literal("???????");boolean over=mx>=x&&mx<x+159&&my>=y&&my<y+21;if(over){g.fill(x,y,x+159,y+21,0x284b6334);if(row.known())tooltip=List.of(label);}text(g,Component.literal(row.number()+"."),x+3,y+6,27);text(g,label,x+30,y+6,129);hits.add(new Hit(x,y,159,21,()->select(row.number())));}
  arrow(g,24,216,false,indexPage>0,()->indexPage--,mx,my);arrow(g,353,216,true,indexPage<pages-1,()->indexPage++,mx,my);
  if(rows.isEmpty())wrap(g,Component.translatable("encyclopedia.harvesttrade.no_methods"),222,58,155,4);
 }
 private void detail(GuiGraphics g,int mx,int my){var page=menu.page;if(page==null || page.number()!=selected){wrap(g,Component.translatable("encyclopedia.harvesttrade.loading"),24,40,155,3);return;}
  int ordinal=1;for(var row:menu.contents.rows()){if(row.number()==selected)break;ordinal++;}pageNumber(g,ordinal,menu.contents.rows().size());
  if(!page.known()){wrap(g,Component.translatable("encyclopedia.harvesttrade.unknown"),23,35,156,3);g.pose().pushPose();g.pose().translate(91,83,0);g.pose().scale(3,3,1);g.drawString(font,"?",0,0,0xe9ddbf,false);g.pose().popPose();wrap(g,Component.translatable("encyclopedia.harvesttrade.unknown_hint"),222,56,156,10);return;}
  ItemStack result=stack(page.item());wrap(g,result.getHoverName(),23,30,158,3);g.pose().pushPose();g.pose().translate(74,65,0);g.pose().scale(3,3,1);g.renderItem(result,0,0);g.pose().popPose();String key="encyclopedia.harvesttrade.flavor."+page.item().replace(':','.');var flavorLines=font.split(Component.translatable(I18n.exists(key)?key:"encyclopedia.harvesttrade.neutral"),154);descriptionLines=flavorLines.size();descriptionScroll=Math.max(0,Math.min(descriptionScroll,Math.max(0,flavorLines.size()-8)));for(int n=0;n<8&&n+descriptionScroll<flavorLines.size();n++){g.drawString(font,flavorLines.get(n+descriptionScroll),24,120+n*10,0xf1e2c3,false);g.drawString(font,flavorLines.get(n+descriptionScroll),23,119+n*10,ink(),false);}if(flavorLines.size()>8)text(g,Component.translatable("encyclopedia.harvesttrade.scroll_description"),23,204,154);
  if(page.variants().isEmpty()){wrap(g,Component.translatable("encyclopedia.harvesttrade.unsupported"),222,40,158,8);return;}
  variant=Math.min(variant,page.variants().size()-1);var recipe=page.variants().get(variant);text(g,filterName(recipe.equipment()),222,29,156);if(page.variants().size()>1){arrow(g,224,42,false,variant>0,()->{variant--;recipeScroll=0;},mx,my);arrow(g,358,42,true,variant<page.variants().size()-1,()->{variant++;recipeScroll=0;},mx,my);text(g,Component.translatable("encyclopedia.harvesttrade.variant",variant+1,page.variants().size()),251,44,102);}
  if(!recipe.status().equals("supported")){wrap(g,Component.translatable("encyclopedia.harvesttrade.unsupported"),222,53,154,10);return;}
  String layout=recipe.layout();int bottom=155;
  if(layout.equals("keg")||layout.equals("pouring")){brewing(g,recipe,mx,my);return;}
  if(layout.equals("shaped") || layout.equals("pot")){
   int rows=layout.equals("pot")?2:3;for(int cell=0;cell<rows*3;cell++){int x=224+cell%3*23,y=62+cell/3*23;g.fill(x,y,x+20,y+20,0xff9b8e79);g.fill(x+1,y+1,x+19,y+19,0xffd7c6a3);int source=cell%3<recipe.width() && cell/3<recipe.height()?cell/3*recipe.width()+cell%3:-1;if(source>=0 && source<recipe.inputs().size())input(g,recipe.inputs().get(source),x+2,y+2,mx,my);}
   if(layout.equals("pot")){text(g,Component.translatable("encyclopedia.harvesttrade.no_order"),224,114,157);if(!recipe.container().isEmpty()){g.renderItem(stack(recipe.container()),330,66);if(mx>=330 && mx<346 && my>=66 && my<82)tooltip=List.of(stack(recipe.container()).getHoverName(),Component.translatable("encyclopedia.harvesttrade.per_serving"));}}
   text(g,Component.translatable("encyclopedia.harvesttrade.output",recipe.output()),303,138,78);
  }else if(layout.equals("shapeless")){
   text(g,Component.translatable("encyclopedia.harvesttrade.no_order"),224,61,156);int i=0;for(var in:recipe.inputs()){int x=224+(i%3)*23,y=77+(i/3)*23;i++;g.fill(x,y,x+20,y+20,0x55816e51);input(g,in,x+2,y+2,mx,my);}text(g,Component.translatable("encyclopedia.harvesttrade.output",recipe.output()),224,151,157);bottom=165;
  }else{
   text(g,Component.translatable(layout.equals("shapeless")?"encyclopedia.harvesttrade.no_order":"encyclopedia.harvesttrade.inputs"),224,62,154);int i=0;for(var in:recipe.inputs()){int y=77+i++*17;input(g,in,224,y,mx,my);if(!in.alternatives().isEmpty())text(g,Component.literal(in.count()+" × ").append(stack(in.alternatives().get(0)).getHoverName()),245,y+4,136);}
   bottom=Math.max(154,77+i*17);text(g,Component.translatable("encyclopedia.harvesttrade.output",recipe.output()),224,bottom,157);bottom+=13;
  }
  if(!recipe.tool().isEmpty()){wrap(g,Component.translatable("encyclopedia.harvesttrade.tool"),224,bottom,156,2);bottom+=23;try{var tool=net.minecraft.world.item.crafting.Ingredient.fromJson(com.google.gson.JsonParser.parseString(recipe.tool()));if(tool.getItems().length>0){g.renderItem(tool.getItems()[0],356,bottom-23);if(mx>=352 && mx<377 && my>=bottom-23 && my<bottom)tooltip=List.of(tool.getItems()[0].getHoverName(),Component.translatable("encyclopedia.harvesttrade.tool"));}}catch(RuntimeException ignored){}}
  if(recipe.ticks()>0){wrap(g,Component.translatable("encyclopedia.harvesttrade.heat",recipe.ticks()),224,bottom,155,3);bottom+=31;}
  if(mx>=224 && mx<382 && my>=210 && my<230 && !recipe.byproducts().isEmpty()){var lines=new ArrayList<Component>();for(String raw:recipe.byproducts())try{var o=com.google.gson.JsonParser.parseString(raw).getAsJsonObject();lines.add(Component.literal((o.has("count")?o.get("count").getAsInt():1)+" x ").append(stack(o.get("item").getAsString()).getHoverName()).append(" ("+Math.round((o.has("chance")?o.get("chance").getAsDouble():1)*100)+"%)"));}catch(RuntimeException ignored){}tooltip=lines;}
  if(!recipe.byproducts().isEmpty())text(g,Component.translatable("encyclopedia.harvesttrade.results_hint"),224,222,156);
  if(recipe.chance()<1)text(g,Component.translatable("encyclopedia.harvesttrade.chance",Math.round(recipe.chance()*100)),224,211,156);
 }
 private void brewing(GuiGraphics g,Variant r,int mx,int my){int i=0;for(var in:r.inputs()){int x=224+(i%2)*23,y=65+(i/2)*23;i++;g.fill(x,y,x+20,y+20,0x55816e51);input(g,in,x+2,y+2,mx,my);}int y=114;for(var fluid:r.fluids()){var f=ForgeRegistries.FLUIDS.getValue(ResourceLocation.tryParse(fluid.id()));Component name=f==null?Component.literal(fluid.id()):Component.translatable(f.getFluidType().getDescriptionId());text(g,Component.translatable(fluid.output()?"encyclopedia.harvesttrade.fluid_out":"encyclopedia.harvesttrade.fluid_in",fluid.amount()).append(name),222,y,159);if(mx>=222&&mx<381&&my>=y&&my<y+11)tooltip=List.of(name,Component.literal(fluid.amount()+" mB"));y+=12;}if(r.ticks()>0){text(g,Component.translatable("encyclopedia.harvesttrade.ferment_time",r.ticks()/20),222,y,159);y+=12;text(g,Component.translatable("encyclopedia.harvesttrade.temperature",r.temperature()),222,y,159);y+=12;}if(!r.container().isEmpty()){g.renderItem(stack(r.container()),224,y);text(g,Component.translatable("encyclopedia.harvesttrade.output",r.output()),245,y+4,134);if(mx>=224&&mx<240&&my>=y&&my<y+16)tooltip=List.of(stack(r.container()).getHoverName(),Component.translatable("encyclopedia.harvesttrade.per_serving"));y+=20;}wrap(g,Component.translatable("encyclopedia.harvesttrade.keg_authorship"),222,y,159,4);}
 private void input(GuiGraphics g,Input in,int x,int y,int mx,int my){if(in.alternatives().isEmpty())return;String id=in.alternatives().get((tick/30)%in.alternatives().size());g.renderItem(stack(id),x,y);if(in.count()>1)g.drawString(font,""+in.count(),x+10,y+10,0xffffff,true);if(mx>=x && mx<x+17 && my>=y && my<17+y){var lines=new ArrayList<Component>();lines.add(Component.translatable("encyclopedia.harvesttrade.alternatives",in.count(),in.totalAlternatives()));for(var a:in.alternatives().stream().limit(8).toList())lines.add(stack(a).getHoverName());if(in.totalAlternatives()>8)lines.add(Component.translatable("encyclopedia.harvesttrade.more",in.totalAlternatives()-8));for(var r:in.remainders())lines.add(Component.translatable("encyclopedia.harvesttrade.remainder",stack(r).getHoverName()));tooltip=lines;}}
 @Override public boolean mouseClicked(double x,double y,int button){if(button==0){int mx=(int)((x-ox)/scale),my=(int)((y-oy)/scale);for(var hit:List.copyOf(hits))if(mx>=hit.x && mx<hit.x+hit.w && my>=hit.y && my<hit.y+hit.h){hit.action.run();return true;}}return super.mouseClicked(x,y,button);}
 @Override public boolean mouseScrolled(double x,double y,double amount){if(selected>0 && x>=ox+20*scale && x<ox+190*scale){descriptionScroll=Math.max(0,Math.min(Math.max(0,descriptionLines-8),descriptionScroll+(amount<0?1:-1)));return true;}if(selected==0){int pages=(visibleRows().size()+11)/12;indexPage=Math.max(0,Math.min(Math.max(0,pages-1),indexPage+(amount<0?1:-1)));return true;}return super.mouseScrolled(x,y,amount);}
 @Mod.EventBusSubscriber(modid="harvesttrade",bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)public static class Setup{@SubscribeEvent public static void setup(FMLClientSetupEvent e){e.enqueueWork(()->net.minecraft.client.gui.screens.MenuScreens.register(Encyclopedias.MENU.get(),EncyclopediaScreen::new));}}
 @Mod.EventBusSubscriber(modid="harvesttrade",value=Dist.CLIENT)public static class Events{@SubscribeEvent public static void received(Encyclopedias.Received e){var mc=Minecraft.getInstance();var d=e.data;if(mc.player==null || !(mc.player.containerMenu instanceof Encyclopedias.Menu menu) || menu.containerId!=d.container() || menu.token!=d.token())return;boolean first=menu.contents==null;if(d.contents())menu.contents=Encyclopedias.GSON.fromJson(d.json(),Contents.class);else menu.page=Encyclopedias.GSON.fromJson(d.json(),Page.class);if(first && d.contents()){var sound=switch(menu.region){case "ocean"->SoundEvents.AMBIENT_UNDERWATER_ENTER;case "nether"->SoundEvents.FIRE_AMBIENT;case "end"->SoundEvents.AMETHYST_BLOCK_CHIME;default->SoundEvents.BOOK_PAGE_TURN;};mc.getSoundManager().play(SimpleSoundInstance.forUI(sound,1f,.18f));}}}
}
