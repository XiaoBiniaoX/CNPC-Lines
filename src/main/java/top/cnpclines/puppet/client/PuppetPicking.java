package top.cnpclines.puppet.client;

import java.util.*;
import java.io.InputStream;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import top.cnpclines.puppet.SkeletonDefinition;

/** Screen-space picking owns its mesh samples and texture alpha cache. */
final class PuppetPicking {
    private final List<float[][]> quads=new ArrayList<>();
    private final List<SkeletonDefinition> bones=new ArrayList<>();
    private final List<ResourceLocation> textures=new ArrayList<>();
    private final Map<ResourceLocation,boolean[][]> alpha=new HashMap<>();
    void clear(){quads.clear();bones.clear();textures.clear();}
    void add(SkeletonDefinition bone,float[][] quad,ResourceLocation texture){quads.add(quad);bones.add(bone);textures.add(texture);}
    void outline(top.cnpclines.puppet.client.legacy.GuiGraphics graphics,Set<SkeletonDefinition> selected,int color){for(int n=0;n<quads.size();n++)if(selected.contains(bones.get(n))){float[][] q=quads.get(n);graphics.line(q[0],q[3],color,1);graphics.line(q[1],q[2],color,1);}}
    SkeletonDefinition pick(double x,double y){float nearest=Float.POSITIVE_INFINITY;SkeletonDefinition hit=null;for(int n=0;n<quads.size();n++){float[][] q=quads.get(n);ResourceLocation texture=textures.get(n);float z=Math.min(depth(x,y,q[0],q[1],q[2],texture),depth(x,y,q[0],q[2],q[3],texture));if(z<nearest){nearest=z;hit=bones.get(n);}}return hit;}
    private float depth(double x,double y,float[] a,float[] b,float[] c,ResourceLocation texture){
        double area=(b[1]-c[1])*(a[0]-c[0])+(c[0]-b[0])*(a[1]-c[1]);if(Math.abs(area)<.001)return Float.POSITIVE_INFINITY;
        double wa=((b[1]-c[1])*(x-c[0])+(c[0]-b[0])*(y-c[1]))/area,wb=((c[1]-a[1])*(x-c[0])+(a[0]-c[0])*(y-c[1]))/area,wc=1-wa-wb;if(wa<0||wb<0||wc<0)return Float.POSITIVE_INFINITY;
        if(texture!=null){boolean[][] mask=alpha.computeIfAbsent(texture,key->{try(InputStream stream=Minecraft.getMinecraft().getResourceManager().getResource(key).getInputStream()){
            BufferedImage image=ImageIO.read(stream);if(image==null)return new boolean[0][];boolean[][] pixels=new boolean[image.getHeight()][image.getWidth()];for(int py=0;py<pixels.length;py++)for(int px=0;px<pixels[py].length;px++)pixels[py][px]=(image.getRGB(px,py)>>>24)>=26;return pixels;
        }catch(java.io.IOException error){return new boolean[0][];}});
            if(mask.length>0){int tx=MathHelper.clamp((int)((wa*a[3]+wb*b[3]+wc*c[3])*mask[0].length),0,mask[0].length-1),ty=MathHelper.clamp((int)((wa*a[4]+wb*b[4]+wc*c[4])*mask.length),0,mask.length-1);if(!mask[ty][tx])return Float.POSITIVE_INFINITY;}}
        return(float)(wa*a[2]+wb*b[2]+wc*c[2]);
    }
}
