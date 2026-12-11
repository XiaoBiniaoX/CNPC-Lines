package top.cnpclines.puppet.client.legacy;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;

public final class Font {
    public FontRenderer nativeFont(){return Minecraft.getMinecraft().fontRenderer;}
    public int width(Component text){return width(text.getString());}
    public int width(String text){return nativeFont().getStringWidth(text);}
    public String plainSubstrByWidth(String text,int width){return nativeFont().trimStringToWidth(text,width);}
    public List<String> split(Component text,int width){return nativeFont().listFormattedStringToWidth(text.getString(),width);}
}
