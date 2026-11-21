package harvesttrade.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

public final class UiButton extends Button {
    public boolean chosen;
    public boolean bookmark;
    public boolean paperEntry;
    public UiButton(int x,int y,int width,int height,Component text,OnPress press){super(x,y,width,height,text,press,DEFAULT_NARRATION);}
    @Override protected void renderWidget(GuiGraphics g,int mouseX,int mouseY,float partial){
        boolean highlight=isHoveredOrFocused() || chosen;UiArt.button(g,!active?"button_disabled":paperEntry?"button":bookmark?(highlight?"tab_active":"tab"):highlight?"button_active":"button",getX(),getY(),width,height);
        if(paperEntry && highlight)g.renderOutline(getX()+1,getY()+1,width-2,height-2,0xffac843d);
        var font=Minecraft.getInstance().font;var lines=font.split(getMessage(),Math.max(1,width-10));int count=Math.min(2,lines.size());
        for(int i=0;i<count;i++){var line=lines.get(i);g.drawString(font,line,getX()+(width-font.width(line))/2,getY()+(height-count*9)/2+i*9,!active?0xff7f745f:(bookmark || highlight && !paperEntry)?0xfff8e8bb:UiArt.INK,false);}
    }
}
