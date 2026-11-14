package top.cnpclines.story.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;

/** Triangle ribbons with a one-physical-pixel coverage fringe, independent of GL line smoothing. */
final class GraphInk {
    static void stroke(GuiGraphics g, float[] points, float width, int color, float pixel) {
        if (points.length < 4) return;
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        Matrix4f pose = g.pose().last().pose();
        int count = points.length / 2;
        boolean closed=points[0]==points[points.length-2]&&points[1]==points[points.length-1];
        float[][] normals = new float[count][2];
        for (int i = 0; i < count; i++) {
            int prev = Math.max(0, i - 1), next = Math.min(count - 1, i + 1);
            if(closed&&(i==0||i==count-1)){prev=count-2;next=1;}
            float dx = points[next * 2] - points[prev * 2];
            float dy = points[next * 2 + 1] - points[prev * 2 + 1];
            float len = (float)Math.hypot(dx, dy);
            if (len > 0) { normals[i][0] = -dy / len; normals[i][1] = dx / len; }
        }
        float half = width / 2, outer = half + pixel;
        for (int i = 0; i < count - 1; i++) {
            float x = points[i * 2], y = points[i * 2 + 1];
            float nx = points[i * 2 + 2], ny = points[i * 2 + 3];
            float a = normals[i][0], c = normals[i][1];
            float d = normals[i + 1][0], e = normals[i + 1][1];
            quad(b, pose, x+a*half,y+c*half, nx+d*half,ny+e*half,
                nx-d*half,ny-e*half, x-a*half,y-c*half, color, color);
            quad(b, pose, x+a*outer,y+c*outer, nx+d*outer,ny+e*outer,
                nx+d*half,ny+e*half, x+a*half,y+c*half, color & 0xFFFFFF, color);
            quad(b, pose, x-a*half,y-c*half, nx-d*half,ny-e*half,
                nx-d*outer,ny-e*outer, x-a*outer,y-c*outer, color, color & 0xFFFFFF);
        }
        if(!closed) {
            cap(b,pose,points[0],points[1],points[2],points[3],half,pixel,color);
            int n=points.length;
            cap(b,pose,points[n-2],points[n-1],points[n-4],points[n-3],half,pixel,color);
        }
        BufferUploader.drawWithShader(b.end());
        RenderSystem.enableCull();
    }

    private static void cap(BufferBuilder b,Matrix4f m,float x,float y,float ix,float iy,float half,float pixel,int color) {
        float len=(float)Math.hypot(x-ix,y-iy);if(len==0)return;
        float dx=(x-ix)/len,dy=(y-iy)/len,nx=-dy,ny=dx;
        quad(b,m,x+nx*half,y+ny*half,x-nx*half,y-ny*half,
            x-nx*half+dx*pixel,y-ny*half+dy*pixel,x+nx*half+dx*pixel,y+ny*half+dy*pixel,color,color&0xFFFFFF);
    }

    private static void quad(BufferBuilder b, Matrix4f m, float x1,float y1,float x2,float y2,
                             float x3,float y3,float x4,float y4,int c1,int c2) {
        vertex(b,m,x1,y1,c1); vertex(b,m,x2,y2,c1); vertex(b,m,x3,y3,c2);
        vertex(b,m,x1,y1,c1); vertex(b,m,x3,y3,c2); vertex(b,m,x4,y4,c2);
    }
    private static void vertex(BufferBuilder b, Matrix4f m, float x,float y,int color) {
        b.vertex(m,x,y,0).color((color>>16)&255,(color>>8)&255,color&255,(color>>>24)&255).endVertex();
    }
    static void box(GuiGraphics g, float x,float y,float w,float h,int color,float pixel) {
        stroke(g, new float[]{x,y, x+w,y, x+w,y+h, x,y+h, x,y}, 1.2f, color, pixel);
    }
    static float[] curve(float x,float y,float ex,float ey) {
        float bend = Math.max(45, Math.abs(ex-x)*0.45f);
        float direction=ex>=x?1:-1;
        return bezier(x,y,x+direction*bend,y,ex-direction*bend,ey,ex,ey);
    }
    static float[] bezier(float x,float y,float cx,float cy,float ecx,float ecy,float ex,float ey) {
        int samples = Math.max(24, Math.min(128, (int)(Math.hypot(ex-x,ey-y)/6)));
        float[] p = new float[(samples+1)*2];
        for (int i=0;i<=samples;i++) {
            float t=(float)i/samples, u=1-t;
            p[2*i]=u*u*u*x+3*u*u*t*cx+3*u*t*t*ecx+t*t*t*ex;
            p[2*i+1]=u*u*u*y+3*u*u*t*cy+3*u*t*t*ecy+t*t*t*ey;
        }
        return p;
    }
    static float[] arrowPoints(float[] path,float length,float offset) {
        int n=path.length;float x=path[n-2],y=path[n-1],dx=0,dy=0;
        for(int i=n-4;i>=0;i-=2) {
            dx=x-path[i];dy=y-path[i+1];
            if(dx*dx+dy*dy>0.0001f)break;
        }
        float norm=(float)Math.hypot(dx,dy);if(norm==0)return new float[]{x,y,x,y,x,y};
        dx/=norm;dy/=norm;x-=dx*offset;y-=dy*offset;
        float half=length*.6f;
        return new float[]{x-dx*length-dy*half,y-dy*length+dx*half,x,y,
            x-dx*length+dy*half,y-dy*length-dx*half};
    }
    static void arrow(GuiGraphics g,float[] path,int color,boolean twice,float pixel) {
        stroke(g,arrowPoints(path,7,0),1.5f,color,pixel);
        if(twice)stroke(g,arrowPoints(path,7,5),1.5f,color,pixel);
    }
    static float distance(float[] p, double x, double y) {
        double best=Double.MAX_VALUE;
        for(int i=0;i<p.length-2;i+=2) {
            double dx=p[i+2]-p[i],dy=p[i+3]-p[i+1],len=dx*dx+dy*dy;
            double t=len==0?0:Math.max(0,Math.min(1,((x-p[i])*dx+(y-p[i+1])*dy)/len));
            best=Math.min(best,Math.hypot(x-p[i]-t*dx,y-p[i+1]-t*dy));
        }
        return (float)best;
    }
    private GraphInk() {}
}
