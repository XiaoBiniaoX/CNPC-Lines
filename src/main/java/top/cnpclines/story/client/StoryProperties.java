package top.cnpclines.story.client;

import java.util.ArrayList;
import java.util.List;
import top.cnpclines.story.client.legacy.Graphics;
import top.cnpclines.story.client.legacy.Widget;
import top.cnpclines.story.StoryGraph.Edge;
import top.cnpclines.story.StoryGraph.Relation;
import top.cnpclines.story.StoryReference;

/** The outer inspector only handles references; resource fields belong to the native editor. */
final class StoryProperties {
    private static final int X=720,Y=170,W=164,BOTTOM=460;
    private final StoryWorkbench owner;
    private final List<Widget> widgets=new ArrayList<>();
    private final List<Line> lines=new ArrayList<>();
    private static final class Line {
public final int y; public final String text; public final int color;
public Line(int y,String text,int color) {this.y=y;this.text=text;this.color=color;}
public int y(){return y;} public String text(){return text;} public int color(){return color;}
@Override public boolean equals(Object obj){if(this==obj)return true;if(!(obj instanceof Line))return false;Line other=(Line)obj;return this.y==other.y && java.util.Objects.equals(this.text,other.text) && this.color==other.color;}
@Override public int hashCode(){return java.util.Objects.hash(y,text,color);}}
    private int scroll,total,y;
    StoryProperties(StoryWorkbench owner){this.owner=owner;}
    private String tr(String key,Object...args){return StoryWorkbench.tr("cnpclines.story."+key,args);}
    void rebuild() {
        widgets.forEach(owner::removePropertyWidget);widgets.clear();lines.clear();y=Y-scroll;
        top.cnpclines.story.StoryDraft draft=owner.currentDraft();
        if(draft==null){note(tr("pick_node"));total=0;return;}
        Edge edge=owner.currentEdge();
        if(edge!=null) {
            heading(StoryWorkbench.tr(edge.relation().key()));
            note(owner.resourceTitle(edge.from()));note("→ "+owner.resourceTitle(edge.to()));
            StoryReference ref=new StoryReference(edge.relation(),edge.slot(),edge.to().quest());
            action(tr("open_target"),()->owner.jumpTo(edge.to()),false);
            action(tr("replace_target"),()->owner.chooseReference(ref),true);
            action(tr(edge.relation()==Relation.JUMP?"remove_jump":"remove_link"),()->owner.clearReference(ref),true);
        } else {
            action(tr(owner.resourceView()?"locate_in_graph":"view.edit"),owner.resourceView()?owner::showRelatedGraph:()->owner.jumpTo(owner.activeKey()),false);
            action(tr("connect"),owner::connect,true);
            heading(tr("outgoing")+" ("+owner.outgoing().size()+")");
            links(owner.outgoing(),true);
            heading(tr("incoming")+" ("+owner.incoming().size()+")");
            links(owner.incoming(),false);
        }
        total=Math.max(0,y+scroll-Y);
        int maximum=Math.max(0,total-(BOTTOM-Y));
        if(scroll>maximum){scroll=maximum;rebuild();}
    }
    private void links(List<Edge> edges,boolean outgoing) {
        if(edges.isEmpty())note(tr("no_links"));
        for(Edge edge:edges) {
            String slot=edge.slot()<0?"":" ["+(edge.slot()+1)+"]";
            note(StoryWorkbench.tr(edge.relation().key())+slot);
            top.cnpclines.story.StoryGraph.Key key=outgoing?edge.to():edge.from();
            action(owner.resourceTitle(key),()->owner.jumpTo(key),false);
        }
    }
    private void heading(String text) {
        y+=8;lines.add(new Line(y,text,0xFF303638));y+=18;
    }
    private void note(String text) {
        for(String part:owner.uiFont().listFormattedStringToWidth(text,W)) {
            lines.add(new Line(y,part,0xFF555555));y+=12;
        }
        y+=4;
    }
    private void action(String label,Runnable run,boolean mutation) {
        top.cnpclines.story.client.legacy.Button button=owner.propertyButton(X,y,W,20,label,run);
        button.active=!mutation||!owner.editLocked();widgets.add(button);y+=26;
    }
    void render(Graphics g,int mx,int my,float partial) {
        owner.clipUi(g,X-2,Y,X+W+2,BOTTOM);
        for(Line line:lines)if(line.y>=Y&&line.y<BOTTOM)g.drawString(owner.uiFont(),line.text,X,line.y,line.color,false);
        for(Widget widget:widgets)if(widget.getY()+widget.getHeight()>Y&&widget.getY()<BOTTOM)widget.render(g,mx,my,partial);
        g.disableScissor();
        if(total>BOTTOM-Y) {
            int track=BOTTOM-Y,thumb=Math.max(16,track*track/total);
            int pos=Y+(track-thumb)*scroll/Math.max(1,total-track);
            g.fill(X+W+2,Y,X+W+4,BOTTOM,0xFF8A8A8A);g.fill(X+W+2,pos,X+W+4,pos+thumb,0xFF404040);
        }
    }
    boolean click(double mx,double my,int button) {
        if(mx<X||mx>=X+W||my<Y||my>=BOTTOM)return false;
        for(Widget widget:widgets)if(widget.active&&my>=Math.max(Y,widget.getY())&&my<Math.min(BOTTOM,widget.getY()+widget.getHeight())&&widget.mouseClicked(mx,my,button)) {
            owner.focusPropertyWidget(widget);return true;
        }
        return false;
    }
    void scroll(double amount){scroll=Math.max(0,Math.min(Math.max(0,total-(BOTTOM-Y)),scroll-(int)(amount*30)));rebuild();}
    void resetScroll(){scroll=0;}
    List<Widget> focusableWidgets(){return widgets.stream().filter(w->w.active&&w.visible&&w.getY()>=Y&&w.getY()+w.getHeight()<=BOTTOM).collect(java.util.stream.Collectors.toList());}
}
