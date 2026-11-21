package harvesttrade.cooking;

import harvesttrade.client.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

public final class CookbookScreen extends Screen {
    public final RecipeBooks.View book;public int page;public boolean contents;
    private int x,y,w,h,half;private final List<UiButton> entries=new ArrayList<>();
    public CookbookScreen(RecipeBooks.View book){super(Component.translatable("book.harvesttrade.title"));this.book=book;contents=book.pages().size()>1;}
    @Override public boolean isPauseScreen(){return false;}
    @Override protected void init(){w=Math.min(384,width-8);h=Math.min(238,height-4);x=(width-w)/2;y=(height-h)/2;half=w/2;entries.clear();addRenderableWidget(new UiButton(x+14,y+h-26,24,18,Component.literal("<"),b->{page=Math.floorMod(page-1,book.pages().size());contents=false;}));addRenderableWidget(new UiButton(x+w-38,y+h-26,24,18,Component.literal(">"),b->{page=(page+1)%book.pages().size();contents=false;}));addRenderableWidget(new UiButton(x+half-48,y+h-26,96,18,Component.translatable("book.harvesttrade.contents"),b->contents=!contents));for(int i=0;i<book.pages().size();i++){final int selected=i;entries.add(addRenderableWidget(new UiButton(x+22,y+61+i*31,half-42,27,book.pages().get(i).result().getHoverName(),b->{page=selected;contents=false;})));}}
    private void wrap(GuiGraphics g,Component text,int tx,int ty,int width,int maxLines){var lines=font.split(text,width);for(int i=0;i<Math.min(maxLines,lines.size());i++)g.drawString(font,lines.get(i),tx,ty+i*9,UiArt.INK,false);}
    private static ItemStack alternative(net.minecraft.world.item.crafting.Ingredient ingredient){var items=ingredient.getItems();return items.length==0?ItemStack.EMPTY:items[(int)(System.currentTimeMillis()/1300%items.length)];}
    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partial){
        renderBackground(g);UiArt.book(g,x,y,w,h);entries.forEach(b->b.visible=contents);super.render(g,mouseX,mouseY,partial);
        if(contents){UiArt.text(g,Component.translatable("book.harvesttrade.contents"),x+22,y+29,half-38,UiArt.INK);wrap(g,Component.translatable("book.harvesttrade.collection_hint"),x+half+18,y+63,half-36,9);UiArt.icon(g,"seal",x+w-59,y+151,20,20);return;}
        var choice=book.pages().get(page);String family=Objects.requireNonNull(ForgeRegistries.ITEMS.getKey(choice.result().getItem())).getPath();wrap(g,choice.result().getHoverName(),x+22,y+26,half-42,2);g.pose().pushPose();g.pose().translate(x+half/2-24,y+51,0);g.pose().scale(3,3,1);g.renderItem(choice.result(),0,0);g.pose().popPose();wrap(g,Component.translatable("book.harvesttrade.flavor."+family),x+22,y+108,half-42,4);UiArt.text(g,Component.translatable("book.harvesttrade.difficulty",book.difficulty().get(page)),x+22,y+150,half-42,UiArt.MUTED);
        for(int i=0;i<choice.equipment().size();i++){var item=ForgeRegistries.ITEMS.getValue(ResourceLocation.tryParse(choice.equipment().get(i)));var stack=new ItemStack(item==null?Items.CRAFTING_TABLE:item);int ey=y+168+i*18;g.renderItem(stack,x+22,ey);UiArt.text(g,stack.getHoverName(),x+42,ey+4,half-62,UiArt.INK);if(mouseX>=x+22 && mouseX<x+half-18 && mouseY>=ey && mouseY<ey+17)g.renderTooltip(font,stack,mouseX,mouseY);}
        int rx=x+half;UiArt.text(g,Component.translatable("book.harvesttrade.layout"),rx+16,y+26,half-30,UiArt.INK);
        for(int cell=0;cell<9;cell++){int sx=rx+16+cell%3*20,sy=y+44+cell/3*20;UiArt.slot(g,sx,sy);var stack=alternative(choice.inputs().get(cell));if(!stack.isEmpty())g.renderItem(stack,sx,sy);if(!stack.isEmpty() && mouseX>=sx && mouseX<sx+16 && mouseY>=sy && mouseY<sy+16)renderAlternatives(g,choice.inputs().get(cell),mouseX,mouseY);}
        var groups=new LinkedHashMap<String,List<Integer>>();for(int i=0;i<9;i++)if(!choice.inputs().get(i).isEmpty())groups.computeIfAbsent(choice.inputs().get(i).toJson().toString(),k->new ArrayList<>()).add(i);int line=0;
        for(var cells:groups.values()){var ingredient=choice.inputs().get(cells.get(0));var stack=alternative(ingredient);int iy=y+44+line++*13;UiArt.text(g,Component.literal(cells.size()+"× ").append(stack.getHoverName()),rx+83,iy+2,half-99,UiArt.INK);if(mouseX>=rx+82 && mouseX<x+w-14 && mouseY>=iy && mouseY<iy+13)renderAlternatives(g,ingredient,mouseX,mouseY);}
        UiArt.text(g,Component.translatable("book.harvesttrade.output",choice.result().getCount()),rx+16,y+116,half-32,UiArt.GOLD);wrap(g,Component.translatable(choice.pot()?"book.harvesttrade.heat":"book.harvesttrade.cold"),rx+16,y+131,half-32,2);wrap(g,Component.translatable("book.harvesttrade.instructions"),rx+16,y+154,half-32,4);UiArt.text(g,Component.literal("XP ×"+book.normalXp()+" / ×"+book.carefulXp()),rx+16,y+195,half-32,UiArt.MUTED);UiArt.text(g,Component.literal((page+1)+" / "+book.pages().size()),x+w-66,y+13,48,UiArt.MUTED);
    }
    private void renderAlternatives(GuiGraphics g,net.minecraft.world.item.crafting.Ingredient ingredient,int mx,int my){List<Component> lines=new ArrayList<>();lines.add(Component.translatable("book.harvesttrade.alternatives"));for(var item:ingredient.getItems())lines.add(item.getHoverName());g.renderComponentTooltip(font,lines,mx,my);}
    @Mod.EventBusSubscriber(modid="harvesttrade",value=Dist.CLIENT) public static class Events{@SubscribeEvent public static void open(RecipeBooks.Opened event){Minecraft.getInstance().setScreen(new CookbookScreen(event.view));}}
}
