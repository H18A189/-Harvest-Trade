package harvesttrade.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public final class UiArt {
    public static final int INK=0xff493422,MUTED=0xff806643,GOLD=0xff96662c,GREEN=0xff4f682d;
    private static ResourceLocation texture(String name){return ResourceLocation.tryParse("harvesttrade:textures/gui/"+name+".png");}
    public static void panel(GuiGraphics g,String name,int x,int y,int w,int h){g.blitNineSliced(texture(name),x,y,w,h,4,32,32,0,0);}
    public static void button(GuiGraphics g,String name,int x,int y,int w,int h){g.blitNineSliced(texture(name),x,y,w,h,3,32,20,0,0);}
    public static void icon(GuiGraphics g,String name,int x,int y,int w,int h){g.blit(texture(name),x,y,0,0,w,h);}
    public static void slot(GuiGraphics g,int x,int y){icon(g,"slot",x-1,y-1,18,18);}
    public static void book(GuiGraphics g,int x,int y,int w,int h){
        panel(g,"wood_frame",x,y,w,h);int half=w/2;
        panel(g,"page",x+7,y+6,half-8,h-12);panel(g,"page",x+half+1,y+6,w-half-8,h-12);
        g.blitNineSliced(texture("spine"),x+half-4,y+11,8,h-22,3,16,32,0,0);
        icon(g,"sprig",x+w-30,y+h-31,24,24);
    }
    public static void wood(GuiGraphics g,int x,int y,int w,int h){panel(g,"wood_frame",x,y,w,h);panel(g,"parchment",x+8,y+8,w-16,h-16);icon(g,"sprig",x+w-33,y+10,24,24);}
    public static void text(GuiGraphics g,Component text,int x,int y,int width,int color){var font=Minecraft.getInstance().font;g.drawString(font,net.minecraft.locale.Language.getInstance().getVisualOrder(font.substrByWidth(text,width)),x,y,color,false);}
    public static void scroll(GuiGraphics g,int x,int y,int h,int offset,int total,int visible){
        g.blitNineSliced(texture("scroll_track"),x,y,6,h,2,8,32,0,0);int thumb=Math.max(9,h*visible/Math.max(visible,total));int top=total<=visible?0:(h-thumb)*offset/(total-visible);g.blitNineSliced(texture("scroll_thumb"),x,y+top,6,thumb,2,8,12,0,0);
    }
    private UiArt() { }
}
