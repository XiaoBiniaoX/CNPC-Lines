package top.cnpclines.story.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import top.cnpclines.story.client.legacy.Graphics;
import top.cnpclines.story.client.legacy.Button;
import top.cnpclines.story.client.legacy.Widget;
import net.minecraft.client.gui.FontRenderer;
import top.cnpclines.story.client.legacy.EditBox;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.nbt.NBTTagCompound;
import noppes.npcs.NoppesUtilServer;
import noppes.npcs.client.gui.global.GuiNPCManageQuest;
import noppes.npcs.client.gui.util.GuiNPCInterface;
import noppes.npcs.controllers.DialogController;
import noppes.npcs.controllers.QuestController;
import noppes.npcs.controllers.data.Dialog;
import noppes.npcs.controllers.data.DialogCategory;
import noppes.npcs.controllers.data.Quest;
import noppes.npcs.controllers.data.QuestCategory;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.quests.QuestDialog;
import noppes.npcs.client.gui.util.SubGuiInterface;
import noppes.npcs.client.gui.util.GuiNpcTextField;
import top.cnpclines.network.NetworkHandler;
import top.cnpclines.story.StoryDraft;
import top.cnpclines.story.StoryGraph;
import top.cnpclines.story.StoryGraph.Diagnostic;
import top.cnpclines.story.StoryGraph.Edge;
import top.cnpclines.story.StoryGraph.Key;
import top.cnpclines.story.StoryGraph.Relation;
import top.cnpclines.story.StoryGraph.Resource;
import top.cnpclines.story.StoryPackets;
import top.cnpclines.story.StoryReference;
import noppes.npcs.controllers.data.DialogOption;

/** A shared native draft workspace with a full resource editor and linked graph views. */
public final class StoryWorkbench extends GuiNPCInterface {

    private final List<Widget> uiWidgets=new ArrayList<>();
    private Widget focused;
    private double lastMouseX,lastMouseY;
    private <T extends Widget>T addWidget(T w){uiWidgets.add(w);return w;}
    private void removeWidget(Widget w){uiWidgets.remove(w);}
    private void clearWidgets(){uiWidgets.clear();}
    private List<Widget> children(){return uiWidgets;}
    private Widget getFocused(){return focused;}
    private void setFocused(Widget w){focused=w;}
    @Override public void close(){onClose();}
    @Override public void onGuiClosed(){GuiNpcTextField.unfocus();org.lwjgl.input.Keyboard.enableRepeatEvents(false);}
    @Override public void drawScreen(int mx,int my,float partial){render(new Graphics(),mx,my,partial);}
    @Override public void mouseClicked(int mx,int my,int button){lastMouseX=mx;lastMouseY=my;mouseClicked((double)mx,(double)my,button);}
    @Override public void mouseClickMove(int mx,int my,int button,long held){mouseDragged(mx,my,button,mx-lastMouseX,my-lastMouseY);lastMouseX=mx;lastMouseY=my;}
    @Override public void mouseReleased(int mx,int my,int button){mouseReleased((double)mx,(double)my,button);}
    private int heldButton=-1;
    private long heldSince;
    @Override public void handleMouseInput() throws java.io.IOException {
        int mx=org.lwjgl.input.Mouse.getEventX()*width/mc.displayWidth;
        int my=height-org.lwjgl.input.Mouse.getEventY()*height/mc.displayHeight-1;
        int button=org.lwjgl.input.Mouse.getEventButton();
        if(org.lwjgl.input.Mouse.getEventButtonState()){
            heldButton=button;heldSince=net.minecraft.client.Minecraft.getSystemTime();mouseClicked(mx,my,button);
        }else if(button>=0){heldButton=-1;mouseReleased(mx,my,button);}
        else if(heldButton>=0){mouseClickMove(mx,my,heldButton,net.minecraft.client.Minecraft.getSystemTime()-heldSince);}
        int delta=org.lwjgl.input.Mouse.getEventDWheel();
        if(delta!=0)mouseScrolled(mx,my,delta/120.0);
        org.lwjgl.input.Mouse.getDWheel();
    }
    @Override public void keyTyped(char c,int key){
        if(prompt==null&&choices==null&&editor!=null&&!editLocked()
            && (editor.hasSubGui()||resourceView()&&nativeFocused&&key!=1&&key!=15
                && !(GuiScreen.isCtrlKeyDown()&&(key==31||key==33||key==17||key==15)))){editor.keyTyped(c,key);return;}
        if(!keyPressed(key,0,0)&&c>=32)charTyped(c,0);
    }

    private static final int W=900,H=500, EX=184,EY=126, EW=520,EH=340;
    private static final int INSPECTOR_X=712,INSPECTOR_W=180;
    private static final int TAB_Y=36,TAB_H=28,TAB_END=864,TAB_SPACE=TAB_END-EX;
    private static final int TREE_Y=188,TREE_ROWS=12,ROW_H=20;
    private static final int DIALOG_COLOR=0xFF26777D,QUEST_COLOR=0xFF997329;
    private static int nextToken;
    private static StoryWorkbench receiving;
    private final GuiScreen returnTo;
    private final Map<Key,StoryDraft> tabs=new LinkedHashMap<>();
    private final Map<Key,SubGuiInterface> editors=new HashMap<>();
    private final Map<Key,float[]> positions=new HashMap<>();
    private final Set<String> collapsed=new HashSet<>();
    private final List<Button> buttons=new ArrayList<>();
    private final List<DocumentTab> documentTabs=new ArrayList<>();
    private final List<TreeRow> rows=new ArrayList<>();
    private static final class TreeRow {
public final String label; public final Key key; public final boolean quest; public final int category; public final String folder;
public TreeRow(String label,Key key,boolean quest,int category,String folder) {this.label=label;this.key=key;this.quest=quest;this.category=category;this.folder=folder;}
public String label(){return label;} public Key key(){return key;} public boolean quest(){return quest;} public int category(){return category;} public String folder(){return folder;}
@Override public boolean equals(Object obj){if(this==obj)return true;if(!(obj instanceof TreeRow))return false;TreeRow other=(TreeRow)obj;return java.util.Objects.equals(this.label,other.label) && java.util.Objects.equals(this.key,other.key) && this.quest==other.quest && this.category==other.category && java.util.Objects.equals(this.folder,other.folder);}
@Override public int hashCode(){return java.util.Objects.hash(label,key,quest,category,folder);}}
    private StoryGraph graph=new StoryGraph(java.util.Arrays.asList());
    private Key active, selected, dragging;
    private Key graphFocus;
    private Edge selectedEdge;
    private int view=0, treeScroll, inspectorScroll, tabOffset, localId=-1000;
    private int selectedSlot=-1;
    private int dialogCategory=-1, questCategory=-1;
    private float scale=1, left,top,zoom=1,panX=12,panY=16;
    private StoryClip.Viewport nativeViewport=new StoryClip.Viewport(EX,EY,1);
    private boolean panning,sidebarQuest,folderSelected,nativeFocused;
    private boolean revealActiveTab=true;
    private boolean removing;
    private int removeToken;
    private List<Key> removeKeys=java.util.Arrays.asList();
    private SubGuiInterface editor;
    private EditBox search,name;
    private String filter="",status="",promptLabel="",saveError="";
    private Consumer<String> prompt;
    private Boolean createAfterCategory;
    private StoryDraft linkOrigin;
    private final List<PendingReference> pendingReferences=new ArrayList<>();
    private static final class PendingReference {
public final StoryDraft owner; public final StoryReference reference; public final StoryDraft target; public final QuestDialog targetConfig; public final NBTTagCompound nativeState;
public PendingReference(StoryDraft owner,StoryReference reference,StoryDraft target,QuestDialog targetConfig,NBTTagCompound nativeState) {this.owner=owner;this.reference=reference;this.target=target;this.targetConfig=targetConfig;this.nativeState=nativeState;}
public StoryDraft owner(){return owner;} public StoryReference reference(){return reference;} public StoryDraft target(){return target;} public QuestDialog targetConfig(){return targetConfig;} public NBTTagCompound nativeState(){return nativeState;}
@Override public boolean equals(Object obj){if(this==obj)return true;if(!(obj instanceof PendingReference))return false;PendingReference other=(PendingReference)obj;return java.util.Objects.equals(this.owner,other.owner) && java.util.Objects.equals(this.reference,other.reference) && java.util.Objects.equals(this.target,other.target) && java.util.Objects.equals(this.targetConfig,other.targetConfig) && java.util.Objects.equals(this.nativeState,other.nativeState);}
@Override public int hashCode(){return java.util.Objects.hash(owner,reference,target,targetConfig,nativeState);}
        boolean current(){return targetConfig==null||owner.quest.questInterface==targetConfig;}
        NBTTagCompound state() {
            if(targetConfig==null)return reference.state(owner.snapshot());
            NBTTagCompound result=new NBTTagCompound();result.setInteger("Id",targetConfig.dialogs.getOrDefault(reference.slot(),-1));result.setInteger("Mode",0);return result;
        }
    }
    private final Set<StoryDraft> saveIntent=java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
    private final StoryProperties properties=new StoryProperties(this);
    private List<String> choices;
    private java.util.function.IntConsumer choiceAction;
    private int choiceScroll;
    private StoryReference createReference;
    private GuiScreen previousQuestManager;
    private boolean nativeContainer;
    private int ticks;

    public StoryWorkbench(GuiScreen returnTo,EntityNPCInterface npc) {
        super(npc); this.returnTo=returnTo; receiving=this;
        drawDefaultBackground=false;
        closeOnEsc=false;
        changed();
    }

    static String tr(String key,Object...args) { return I18n.format(key,args); }
    private String title(Key key) {
        Resource r=graph.resources.get(key);
        return tr(key.quest()?"cnpclines.story.kind_quest":"cnpclines.story.kind_dialog")+" "+(key.id()<0?tr("cnpclines.story.draft"):"#"+key.id())+" · "+(r==null?tr("cnpclines.story.missing_short"):r.title());
    }
    @Override public void initGui() {
        org.lwjgl.input.Keyboard.enableRepeatEvents(true);
        StoryClip.WHEEL.remove();
        GuiNpcTextField.unfocus();setFocused(null);nativeFocused=false;clearWidgets();
        scale=Math.min((float)Math.max(1,width-16)/W,(float)Math.max(1,height-16)/H);
        left=(width-W*scale)/2;top=(height-H*scale)/2;
        buttons.clear();documentTabs.clear();
        selectedButton(EX+EW-244,472,80,20,tr("cnpclines.story.save_current"),this::saveActive,true,0xFF477A45).active=active!=null&&!editLocked();
        button(buttons,EX+EW-158,472,90,20,tr("cnpclines.story.save_all"),this::saveAll).active=!removing;
        button(buttons,EX+EW-62,472,62,20,tr("gui.back"),this::onClose);
        selectedButton(16,62,72,20,tr("cnpclines.story.kind_dialog"),()->setKind(false),!sidebarQuest,DIALOG_COLOR);
        selectedButton(92,62,76,20,tr("cnpclines.story.kind_quest"),()->setKind(true),sidebarQuest,QUEST_COLOR);
        search=new EditBox(fontRenderer,16,90,152,20,tr("cnpclines.story.search"));
        search.setMaxLength(256);search.setValue(filter);
        search.setHint(tr("cnpclines.story.search"));
        search.setResponder(v->{filter=v;treeScroll=0;rebuildRows();});addWidget(search);
        Button newResource=button(buttons,16,118,152,20,tr(sidebarQuest?"cnpclines.story.create_quest_resource":"cnpclines.story.create_dialog_resource"),()->create(sidebarQuest));
        newResource.active=!removing;
        newResource.setTooltip((tr(sidebarQuest?"cnpclines.story.create_quest_tip":"cnpclines.story.create_dialog_tip")));
        Button newFolder=button(buttons,16,144,152,20,tr(sidebarQuest?"cnpclines.story.create_quest_folder":"cnpclines.story.create_dialog_folder"),()->category(sidebarQuest));
        newFolder.active=!removing;
        newFolder.setTooltip((tr(sidebarQuest?"cnpclines.story.create_quest_folder_tip":"cnpclines.story.create_dialog_folder_tip")));
        button(buttons,16,448,72,20,tr("cnpclines.story.rename_folder"),this::renameCategory).active=hasCategory()&&!removing;
        button(buttons,92,448,76,20,tr("cnpclines.story.delete_folder"),this::deleteCategory).active=hasCategory()&&!removing;
        buildDocumentTabs();
        button(buttons,868,TAB_Y,24,TAB_H,"▾",this::chooseDocument).active=!tabs.isEmpty();
        String[] modes={"edit","flow","quests","overview"};
        int vx=EX;
        for(int i=0;i<modes.length;i++) {
            int target=i;String label=tr("cnpclines.story.view."+modes[i]);
            int vw=Math.min(132,Math.max(90,fontRenderer.getStringWidth(label)+24));
            Button b=new ViewButton(vx,72,vw,label,target);buttons.add(b);addWidget(b);vx+=vw+4;
        }
        ViewButton check=new ViewButton(vx,72,Math.max(82,fontRenderer.getStringWidth(tr("cnpclines.story.check"))+24),tr("cnpclines.story.check"),4);
        buttons.add(check);addWidget(check);
        if(view>0&&view<4) {
            button(buttons,EX,102,24,20,"−",()->zoomAt(.8,EX+EW/2.,EY+EH/2.));
            button(buttons,EX+28,102,24,20,"+",()->zoomAt(1.25,EX+EW/2.,EY+EH/2.));
            WorkbenchButton percent=(WorkbenchButton)button(buttons,EX+56,102,54,20,"100%",()->{zoom=1;centerSelected();});
            percent.dynamicLabel=()->Math.round(zoom*100)+"%";
            button(buttons,EX+116,102,68,20,tr("cnpclines.story.fit"),this::fit);
            button(buttons,EX+188,102,68,20,tr("cnpclines.story.layout"),this::layout);
            button(buttons,EX+264,102,88,20,tr("cnpclines.story.connect"),this::connect).active=active!=null&&!editLocked();
        }
        button(buttons,724,102,80,20,tr("cnpclines.story.revert"),this::revert).active=active!=null&&!editLocked();
        button(buttons,808,102,84,20,tr("cnpclines.story.delete_resource"),this::deleteResource).active=active!=null&&!editLocked();
        if(active!=null) {
            editor=editors.computeIfAbsent(active,k->{StoryDraft d=tabs.get(k);return d.isQuest()?new NativeStoryEditors.QuestEditor(d,this):new NativeStoryEditors.DialogEditor(d,this);});
            editor.npc=npc;
            // Fit the original panel with one uniform scale, leaving four units on each side.
            nativeViewport=new StoryClip.Viewport(EX,EY,Math.min((EW-8f)/editor.xSize,(EH-8f)/editor.ySize));
            editor.setWorldAndResolution(mc,(int)(EW/nativeViewport.scale()),(int)(EH/nativeViewport.scale()));editor.parent=this;
        } else editor=null;
        changed();refreshProperties();
        if(view>0&&view<4&&positions.isEmpty())layout();
    }

    private List<Integer> tabWidths() {
        return tabs.values().stream().map(d->Math.max(108,Math.min(196,fontRenderer.getStringWidth(d.title())+54))).collect(java.util.stream.Collectors.toList());
    }
    private void buildDocumentTabs() {
        for(DocumentTab tab:documentTabs)removeWidget(tab);documentTabs.clear();
        List<Integer> widths=tabWidths();List<Key> keys=new ArrayList<>(tabs.keySet());
        if(revealActiveTab)tabOffset=StoryTabLayout.reveal(widths,TAB_SPACE,tabOffset,keys.indexOf(active));
        else tabOffset=StoryTabLayout.clamp(widths,TAB_SPACE,tabOffset);
        revealActiveTab=false;
        int x=EX-tabOffset;
        for(int i=0;i<keys.size();i++) {
            int w=widths.get(i);
            if(x+w>EX&&x<TAB_END){DocumentTab tab=new DocumentTab(keys.get(i),x,w);documentTabs.add(tab);addWidget(tab);}
            x+=w;
        }
    }
    private void chooseDocument() {
        List<Key> keys=new ArrayList<>(tabs.keySet());
        choose(tr("cnpclines.story.open_documents"),keys.stream().map(k->title(k)+(dirty(k)?" *":"")).collect(java.util.stream.Collectors.toList()),i->open(keys.get(i)));
    }
    private final class DocumentTab extends Button {
        private final Key key;
        DocumentTab(Key key,int x,int w) {
            super(x,TAB_Y,w,TAB_H,(tabs.get(key).title()),ignored->open(key));this.key=key;
        }
        @Override protected void renderWidget(Graphics g,int mx,int my,float partial) {
            StoryDraft draft=tabs.get(key);boolean chosen=key.equals(active);
            boolean hover=mx>=Math.max(EX,getX())&&mx<Math.min(TAB_END,getX()+getWidth())&&my>=TAB_Y&&my<TAB_Y+TAB_H;
            int x=getX(),end=x+getWidth();
            g.fill(x,TAB_Y+2,end-1,TAB_Y+TAB_H,chosen?0xFFE0E0D8:hover?0xFFC2C2BA:0xFFA2A29B);
            g.fill(x,TAB_Y+2,end-1,TAB_Y+3,chosen?0xFFFFFFFF:0xFFD1D1C8);
            g.fill(end-1,TAB_Y+3,end,TAB_Y+TAB_H,0xFF66665E);
            if(chosen)g.fill(x,TAB_Y+2,end-1,TAB_Y+5,draft.isQuest()?QUEST_COLOR:DIALOG_COLOR);
            g.renderItem(new net.minecraft.item.ItemStack(draft.isQuest()?net.minecraft.init.Items.PAPER:net.minecraft.init.Items.WRITABLE_BOOK),x+6,TAB_Y+8);
            text(g,shorten(draft.title(),getWidth()-54),x+26,TAB_Y+11,0xFF242824);
            if(dirty(key))g.fill(end-29,TAB_Y+13,end-25,TAB_Y+17,0xFF97602A);
            boolean closeHover=hover&&mx>=end-22;
            if(closeHover)g.fill(end-22,TAB_Y+7,end-4,TAB_Y+25,0xFF8F4540);
            text(g,"×",end-17,TAB_Y+11,closeHover?0xFFFFFFFF:0xFF444840);
            if(hover)setTooltip(((title(key)+(dirty(key)?" · "+tr("cnpclines.story.unsaved"):""))));
        }
        public boolean mouseClicked(double mx,double my,int button) {
            if(mx<Math.max(EX,getX())||mx>=Math.min(TAB_END,getX()+getWidth())||my<TAB_Y||my>=TAB_Y+TAB_H)return false;
            if(button==2||button==0&&mx>=getX()+getWidth()-22){closeTab(key);return true;}
            return super.mouseClicked(mx,my,button);
        }
    }
    private final class ViewButton extends Button {
        private final int target;
        ViewButton(int x,int y,int w,String label,int target) {
            super(x,y,w,24,(label),ignored->setView(target));this.target=target;
            setTooltip(((label)));
        }
        @Override protected void renderWidget(Graphics g,int mx,int my,float partial) {
            boolean chosen=view==target;
            int x=getX(),y=getY(),w=getWidth(),h=getHeight();
            int color=target==0?0xFF477A45:target==1?DIALOG_COLOR:target==2?QUEST_COLOR:target==3?0xFF626E9C:0xFFAE663D;
            int light=chosen?0xFFADBCA2:0xFFECEEDC,dark=chosen?0xFF202B23:0xFF555E51;
            g.fill(x,y,x+w,y+h,chosen?0xFF45514B:isHoveredOrFocused()?0xFFCED2C2:0xFFB4BAAA);
            g.fill(x,y,x+w,y+2,chosen?dark:light);g.fill(x,y,x+2,y+h,chosen?dark:light);
            g.fill(x,y+h-2,x+w,y+h,chosen?light:dark);g.fill(x+w-2,y,x+w,y+h,chosen?light:dark);
            g.fill(x+4,y+4,x+8,y+h-4,color);
            if(chosen)g.renderOutline(x+2,y+2,w-4,h-4,color);
            text(g,shorten(getMessage(),w-24),x+12,y+8,chosen?0xFFFFFFFF:0xFF263026);
        }
    }

    private Button button(List<Button> group,int x,int y,int w,int h,String text,Runnable action) {
        Button b=new WorkbenchButton(x,y,w,h,text,action);
        group.add(b); addWidget(b); return b;
    }
    private WorkbenchButton selectedButton(int x,int y,int w,int h,String label,Runnable action,boolean chosen,int color) {
        WorkbenchButton b=(WorkbenchButton)button(buttons,x,y,w,h,label,action);
        b.chosen=chosen;b.accent=color;return b;
    }
    private final class WorkbenchButton extends Button {
        private boolean chosen;
        private int accent=DIALOG_COLOR;
        private java.util.function.Supplier<String> dynamicLabel;
        WorkbenchButton(int x,int y,int w,int h,String label,Runnable action) {
            super(x,y,w,h,(label),ignored->action.run());
            setTooltip(((label)));
        }
        @Override protected void renderWidget(Graphics g,int mx,int my,float partial) {
            if(dynamicLabel!=null)setMessage((dynamicLabel.get()));
            String full=getMessage();setMessage((shorten(full,getWidth()-10)));
            super.renderWidget(g,mx,my,partial);setMessage((full));
            if(chosen){g.renderOutline(getX(),getY(),getWidth(),getHeight(),accent);g.fill(getX()+1,getY()+getHeight()-3,getX()+getWidth()-1,getY()+getHeight()-1,accent);}
        }
    }

    private void setKind(boolean quest){sidebarQuest=quest;folderSelected=false;treeScroll=0;initGui();}
    private boolean hasCategory(){return sidebarQuest?QuestController.instance.categories.containsKey(questCategory):DialogController.instance.categories.containsKey(dialogCategory);}
    private int currentCategory(){return sidebarQuest?questCategory:dialogCategory;}
    private String currentCategoryName(){return !hasCategory()?tr("cnpclines.story.choose_folder"):sidebarQuest?QuestController.instance.categories.get(questCategory).title:DialogController.instance.categories.get(dialogCategory).title;}
    private String shorten(String s,int pixels) {
        return fontRenderer.getStringWidth(s)<=pixels?s:fontRenderer.trimStringToWidth(s,Math.max(0,pixels-fontRenderer.getStringWidth("…")))+"…";
    }
    private void setView(int target) {
        if(!finishPanels())return;
        flush(); view=target; selectedEdge=null;graphFocus=null; changed(); initGui();
        if(status.equals(tr("cnpclines.story.layout_done")))status="";
        if(view>0&&view<4)fit();
    }

    void changed() {
        pendingReferences.removeIf(p->!p.nativeState().equals(p.state()));
        List<Resource> list=new ArrayList<>();
        for(Dialog d:DialogController.instance.dialogs.values())
            list.add(new Resource(new Key(false,d.id),d.category.title,d.title,d.writeToNBT(new NBTTagCompound())));
        for(Quest q:QuestController.instance.quests.values())
            list.add(new Resource(new Key(true,q.id),q.category.title,q.title,q.writeToNBT(new NBTTagCompound())));
        for(Map.Entry<Key,StoryDraft> entry:tabs.entrySet()) {
            StoryDraft d=entry.getValue();
            list.removeIf(r->r.key().equals(entry.getKey()));
            NBTTagCompound snapshot=d.snapshot();
            for(PendingReference pending:pendingReferences)if(pending.owner()==d&&pending.current())pending.reference().write(snapshot,keyOf(pending.target()).id());
            list.add(new Resource(entry.getKey(),d.categoryName(),d.title(),snapshot));
        }
        list.sort(Comparator.comparing((Resource r)->r.key().quest()).thenComparing(Resource::category).thenComparingInt(r->r.key().id()));
        graph=new StoryGraph(list);
        rebuildRows();
    }

    private void rebuildRows() {
        rows.clear();
        String needle=filter.toLowerCase(java.util.Locale.ROOT);
        for(boolean quest:new boolean[]{false,true}) {
            if(quest!=sidebarQuest)continue;
            Map<Integer,String> cats=new LinkedHashMap<>();
            if(quest) QuestController.instance.categories.values().stream().sorted(Comparator.comparing(c->c.title))
                .forEach(c->cats.put(c.id,c.title));
            else DialogController.instance.categories.values().stream().sorted(Comparator.comparing(c->c.title))
                .forEach(c->cats.put(c.id,c.title));
            for(Map.Entry<Integer,String> cat:cats.entrySet()) {
                String folder=(quest?"Q":"D")+cat.getKey();
                List<Resource> found=graph.resources.values().stream().filter(r->r.key().quest()==quest&&r.category().equals(cat.getValue()))
                    .filter(r->needle.isEmpty()||(r.title()+" "+r.key().id()+" "+r.category()).toLowerCase(java.util.Locale.ROOT).contains(needle)).collect(java.util.stream.Collectors.toList());
                if(!needle.isEmpty()&&found.isEmpty()) continue;
                rows.add(new TreeRow((collapsed.contains(folder)&&needle.isEmpty()?"▸ ":"▾ ")+cat.getValue()+" ("+found.size()+")",null,quest,cat.getKey(),folder));
                if(collapsed.contains(folder)&&needle.isEmpty()) continue;
                for(Resource r:found) rows.add(new TreeRow(r.title(),r.key(),quest,cat.getKey(),null));
            }
        }
        treeScroll=Math.max(0,Math.min(treeScroll,Math.max(0,rows.size()-TREE_ROWS)));
    }

    private void open(Key key) {
        flush();
        if(!tabs.containsKey(key)) {
            if(key.quest()) {
                Quest q=QuestController.instance.quests.get(key.id());
                if(q==null) {status=tr("cnpclines.story.missing");return;}
                tabs.put(key,new StoryDraft(q));
            } else {
                Dialog d=DialogController.instance.dialogs.get(key.id());
                if(d==null) {status=tr("cnpclines.story.missing");return;}
                tabs.put(key,new StoryDraft(d));
            }
            properties.resetScroll();
        }
        active=selected=key; selectedEdge=null; selectedSlot=-1; inspectorScroll=0;
        sidebarQuest=key.quest();folderSelected=false;
        if(sidebarQuest)questCategory=tabs.get(key).category();else dialogCategory=tabs.get(key).category();
        revealActiveTab=true;
        initGui();
        revealSelection();
    }
    private void revealSelection() {
        for(int i=0;i<rows.size();i++)if(selected!=null&&selected.equals(rows.get(i).key())) {
            if(i<treeScroll)treeScroll=i;
            else if(i>=treeScroll+TREE_ROWS)treeScroll=i-TREE_ROWS+1;
            return;
        }
    }
    private void flush() {
        GuiNpcTextField.unfocus();
        if(editor!=null)editor.save();
    }
    private boolean dirty(Key key) {
        StoryDraft d=tabs.get(key);
        boolean input=false;
        if(d!=null&&key.equals(active)&&editor!=null) {
            GuiNpcTextField titleField=editor.getTextField(1);GuiNpcTextField second=editor.getTextField(2);
            input=titleField!=null&&!titleField.getText().equals(d.title())
                ||second!=null&&!second.getText().equals(d.isQuest()?d.quest.completerNpc:d.dialog.sound);
        }
        return d!=null&&(input||d.dirty()||pendingReferences.stream().anyMatch(p->p.owner()==d));
    }

    private void closeTab(Key key) {
        flush();
        StoryDraft d=tabs.get(key);
        if(d.saving||saveIntent.contains(d)){status=tr("cnpclines.story.saving");return;}
        if(dirty(key)) {
            confirm("cnpclines.story.discard",()->removeTab(key));
        } else removeTab(key);
    }
    private void removeTab(Key key) {
        int closingIndex=new ArrayList<>(tabs.keySet()).indexOf(key);
        StoryDraft removed=tabs.get(key);pendingReferences.removeIf(p->p.owner()==removed||p.target()==removed);saveIntent.remove(removed);
        tabs.remove(key);editors.remove(key);
        if(key.equals(active)) {
            List<Key> remaining=new ArrayList<>(tabs.keySet());
            active=remaining.isEmpty()?null:remaining.get(Math.min(closingIndex,remaining.size()-1));
        }
        revealActiveTab=true;
        if(key.equals(selected))selected=active;
        if(key.equals(graphFocus))graphFocus=active;
        changed();initGui();
    }
    private void confirm(String key,Runnable yes) {
        mc.displayGuiScreen(new top.cnpclines.story.client.legacy.ConfirmGui(answer->{if(answer)yes.run();if(receiving==this)mc.displayGuiScreen(this);},
            tr(key),tr("cnpclines.story.keep_other_tabs")));
    }
    private void revert() {
        if(active==null)return;
        Key key=active;
        if(tabs.get(key).saving)return;
        confirm("cnpclines.story.revert_confirm",()->{removeTab(key);if(key.id()>=0)open(key);});
    }
    public void onClose() {
        flush();
        if(tabs.values().stream().anyMatch(d->d.saving)||!saveIntent.isEmpty()){status=tr("cnpclines.story.saving");return;}
        if(tabs.keySet().stream().anyMatch(this::dirty))confirm("cnpclines.story.discard_all",this::exit);
        else exit();
    }
    private void exit() {
        receiving=null;restoreContainer();
        mc.displayGuiScreen(returnTo);
    }
    @Override public void save() { flush(); }
    @Override public boolean hasSubGui() { return editor!=null; }
    @Override public SubGuiInterface getSubGui() { return editor==null?null:editor.hasSubGui()?editor.getSubGui():editor; }
    public GuiScreen getParent() { return this; }

    void nativeClosed() { if(active!=null)closeTab(active); }
    Key activeKey(){return active;}
    private void editNativeOption(int slot) {
        selectedSlot=slot;
        if(editor instanceof NativeStoryEditors.DialogEditor)((NativeStoryEditors.DialogEditor)editor).option(slot);
    }
    void selectSlot(int slot){selectedSlot=slot;selected=active;inspectorScroll=0;changed();rebuildInspector();}
    void prepareContainer() {
        if(!nativeContainer){previousQuestManager=GuiNPCManageQuest.Instance;nativeContainer=true;}
        GuiNPCManageQuest.Instance=this;
        NoppesUtilServer.setEditingQuest(player,tabs.get(active).quest);
    }
    private void restoreContainer() {
        if(nativeContainer) {
            if(GuiNPCManageQuest.Instance==this)GuiNPCManageQuest.Instance=previousQuestManager;
            nativeContainer=false;previousQuestManager=null;
        }
    }

    private boolean finishPanels() {
        for(int i=0;editor!=null&&editor.hasSubGui()&&i<16;i++) {
            GuiScreen child=editor.getSubGui();
            if(!(child instanceof SubGuiInterface)){status=tr("cnpclines.story.finish_panel");return false;}
            ((SubGuiInterface)child).close();
        }
        if(editor!=null&&editor.hasSubGui()){status=tr("cnpclines.story.finish_panel");return false;}
        return true;
    }
    private void saveActive() {if(!finishPanels())return;flush();if(active!=null)requestSave(java.util.Arrays.asList(tabs.get(active)));}
    private void saveAll() {if(!finishPanels())return;flush();requestSave(new ArrayList<>(tabs.values()));}
    private void requestSave(List<StoryDraft> roots) {
        if(removing)return;
        changed();
        Set<StoryDraft> batch=java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        batch.addAll(roots);boolean expanded;
        do {
            expanded=false;
            for(PendingReference p:pendingReferences)if(batch.contains(p.owner())&&batch.add(p.target()))expanded=true;
        } while(expanded);
        if(batch.stream().anyMatch(d->d.title().codePoints().allMatch(Character::isWhitespace))){status=tr("cnpclines.story.invalid");return;}
        saveError="";
        saveIntent.addAll(batch);
        // Allocate native IDs first, then save references once both endpoints have received IDs.
        for(StoryDraft d:batch)if(d.id()<0||d.dirty())send(d);
        resolveReferences();
    }
    private void resolveReferences() {
        for(java.util.Iterator<PendingReference> it=pendingReferences.iterator();it.hasNext();) {
            PendingReference p=it.next();
            if(p.owner().id()>=0&&p.target().id()>=0&&!p.owner().saving) {
                if(p.targetConfig()!=null)p.targetConfig().dialogs.put(p.reference().slot(),p.target().id());
                else p.reference().apply(p.owner(),p.target().id());
                it.remove();
            }
        }
        for(StoryDraft d:new ArrayList<>(saveIntent)) {
            boolean pending=pendingReferences.stream().anyMatch(p->p.owner()==d);
            if(!d.saving&&!pending) {
                if(d.dirty())send(d);else saveIntent.remove(d);
            }
        }
        changed();refreshProperties();
    }
    private void send(StoryDraft d) {
        if(removing){status=tr("cnpclines.story.removing");return;}
        if(d.saving)return;
        if(d.title().codePoints().allMatch(Character::isWhitespace)){status=tr("cnpclines.story.invalid");return;}
        d.saving=true;d.token=++nextToken;
        NetworkHandler.INSTANCE.sendToServer(new StoryPackets.Save(d.isQuest(),false,d.category(),d.token,d.snapshot(),d.baseline));
        status=tr("cnpclines.story.saving");
    }
    public static void receive(StoryPackets.Result result) {
        if(receiving!=null)receiving.result(result);
    }
    private void result(StoryPackets.Result result) {
        if(result.data().getBoolean("Removed")){removed(result);return;}
        if(result.categoryOnly()) {
            status=tr(result.error().isEmpty()?"cnpclines.story.folder_saved":result.error());
            if(result.error().isEmpty()) {
                if(result.quest()) {
                    QuestCategory c=QuestController.instance.categories.get(result.category());
                    if(c==null){c=new QuestCategory();c.id=result.category();QuestController.instance.categories.put(c.id,c);}
                    c.title=result.data().getString("Title");
                    for(StoryDraft d:tabs.values())if(d.isQuest()&&d.category()==c.id)d.quest.category.title=c.title;
                    questCategory=c.id;
                } else {
                    DialogCategory c=DialogController.instance.categories.get(result.category());
                    if(c==null){c=new DialogCategory();c.id=result.category();DialogController.instance.categories.put(c.id,c);}
                    c.title=result.data().getString("Title");
                    for(StoryDraft d:tabs.values())if(!d.isQuest()&&d.category()==c.id)d.dialog.category.title=c.title;
                    dialogCategory=c.id;
                }
            }
            changed();initGui();
            if(result.error().isEmpty()&&createAfterCategory!=null&&createAfterCategory==result.quest()) {
                boolean quest=createAfterCategory;createAfterCategory=null;create(quest);
            }
            return;
        }
        Key old=tabs.keySet().stream().filter(k->tabs.get(k).token==result.token()).findFirst().orElse(null);
        if(old==null)return;
        StoryDraft d=tabs.get(old);
        if(!result.error().isEmpty()){d.saving=false;saveIntent.clear();saveError=tr(result.error());
            status=saveError;initGui();return;}
        QuestDialog oldConfig=d.isQuest()&&d.quest.questInterface instanceof QuestDialog?(QuestDialog)d.quest.questInterface:null;
        selectedEdge=null;
        d.accept(result.data());
        if(oldConfig!=null&&d.quest.questInterface instanceof QuestDialog)
            for(int i=0;i<pendingReferences.size();i++) {
                PendingReference p=pendingReferences.get(i);
                if(p.owner()==d&&p.targetConfig()==oldConfig)pendingReferences.set(i,new PendingReference(d,p.reference(),p.target(),(QuestDialog)d.quest.questInterface,p.nativeState()));
            }
        Key saved=new Key(d.isQuest(),d.id());
        if(!old.equals(saved)) {
            Map<Key,StoryDraft> reordered=new LinkedHashMap<>();
            tabs.forEach((k,v)->reordered.put(k.equals(old)?saved:k,v));
            tabs.clear();tabs.putAll(reordered);
            SubGuiInterface nativeGui=editors.remove(old);if(nativeGui!=null)editors.put(saved,nativeGui);
            if(old.equals(active))active=saved;if(old.equals(selected))selected=saved;
            float[] p=positions.remove(old);if(p!=null)positions.put(saved,p);
            if(old.equals(graphFocus))graphFocus=saved;
        }
        status=saveError.isEmpty()?tr("cnpclines.story.saved",d.id()):saveError;resolveReferences();changed();initGui();
    }

    private void category(boolean quest) {
        createAfterCategory=null;
        flush();ask(tr(quest?"cnpclines.story.folder_quest":"cnpclines.story.folder_dialog"),value->{
            NBTTagCompound t=new NBTTagCompound();t.setString("Title",value);
            NetworkHandler.INSTANCE.sendToServer(new StoryPackets.Save(quest,true,-1,++nextToken,t,new NBTTagCompound()));
            status=tr("cnpclines.story.saving");
        });
    }
    private void renameCategory() {
        if(!hasCategory()||removing)return;
        boolean quest=sidebarQuest;int id=currentCategory();
        NBTTagCompound expected=StoryPackets.categorySnapshot(quest,id);
        ask(tr("cnpclines.story.rename_folder"),value->{
            NBTTagCompound data=new NBTTagCompound();data.setString("Title",value);
            NetworkHandler.INSTANCE.sendToServer(new StoryPackets.Save(quest,true,id,++nextToken,data,expected));
            status=tr("cnpclines.story.saving");
        });
        name.setValue(currentCategoryName());
    }
    private void deleteCategory() {if(hasCategory()&&!removing)delete(sidebarQuest,true,currentCategory());}
    private void deleteResource() {
        if(active==null||removing||!finishPanels())return;
        flush();delete(active.quest(),false,active.id());
    }
    private void delete(boolean quest,boolean categoryOnly,int id) {
        if(tabs.values().stream().anyMatch(d->d.saving))return;
        List<Key> affected=tabs.keySet().stream().filter(k->k.quest()==quest&&(categoryOnly?tabs.get(k).category()==id:k.id()==id)).collect(java.util.stream.Collectors.toList());
        NBTTagCompound expected=categoryOnly?StoryPackets.categorySnapshot(quest,id):tabs.get(new Key(quest,id)).baseline.copy();
        int count=categoryOnly?expected.getTagList("Items",10).tagCount():1;
        String label=categoryOnly?currentCategoryName():tabs.get(new Key(quest,id)).title();
        mc.displayGuiScreen(new top.cnpclines.story.client.legacy.ConfirmGui(answer->{
            mc.displayGuiScreen(this);
            if(!answer)return;
            if(id<0){removeTab(new Key(quest,id));return;}
            removing=true;removeKeys=affected;removeToken=++nextToken;
            affected.forEach(k->tabs.get(k).saving=true);
            NetworkHandler.INSTANCE.sendToServer(new StoryPackets.Remove(quest,categoryOnly,id,removeToken,expected));
            status=tr("cnpclines.story.removing");initGui();
        },tr(categoryOnly?"cnpclines.story.delete_folder_confirm":"cnpclines.story.delete_resource_confirm",label,count),
            tr("cnpclines.story.delete_warning")));
    }
    private void removed(StoryPackets.Result result) {
        if(!removing||result.token()!=removeToken)return;
        removing=false;
        if(result.error().isEmpty()) {
            int id=result.data().getInteger("Id");
            if(result.quest()) {
                if(result.categoryOnly()) {
                    QuestController.instance.quests.values().removeIf(q->q.category.id==id);
                    QuestController.instance.categories.remove(id);
                } else {
                    Quest q=QuestController.instance.quests.remove(id);
                    if(q!=null)q.category.quests.remove(id);
                }
            } else {
                if(result.categoryOnly()) {
                    DialogController.instance.dialogs.values().removeIf(d->d.category.id==id);
                    DialogController.instance.categories.remove(id);
                } else {
                    Dialog d=DialogController.instance.dialogs.remove(id);
                    if(d!=null)d.category.dialogs.remove(id);
                }
            }
        }
        for(Key key:removeKeys) {
            StoryDraft d=tabs.get(key);if(d==null)continue;d.saving=false;
            boolean gone=key.quest()?QuestController.instance.quests.get(key.id())==null:DialogController.instance.dialogs.get(key.id())==null;
            if(result.error().isEmpty()||gone) {
                pendingReferences.removeIf(p->p.owner()==d||p.target()==d);saveIntent.remove(d);
                tabs.remove(key);editors.remove(key);positions.remove(key);
                if(key.equals(active))active=null;if(key.equals(selected))selected=null;
                if(key.equals(graphFocus))graphFocus=null;
            }
        }
        if(active==null)active=tabs.keySet().stream().findFirst().orElse(null);
        if(selected==null)selected=active;
        removeKeys=java.util.Arrays.asList();
        status=tr(result.error().isEmpty()?"cnpclines.story.removed":result.error());changed();initGui();
    }
    private void create(boolean quest) {
        flush();
        int category=quest?questCategory:dialogCategory;
        if(quest&&!QuestController.instance.categories.containsKey(category))category=QuestController.instance.categories.keySet().stream().min(Integer::compare).orElse(-1);
        if(!quest&&!DialogController.instance.categories.containsKey(category))category=DialogController.instance.categories.keySet().stream().min(Integer::compare).orElse(-1);
        if(category<0){status=tr("cnpclines.story.create_folder_first");category(quest);createAfterCategory=quest;return;}
        if(quest)questCategory=category;else dialogCategory=category;
        Key key=new Key(quest,localId--);StoryDraft d;
        if(quest){Quest q=new Quest(QuestController.instance.categories.get(category));q.title=tr("cnpclines.story.untitled_quest");d=new StoryDraft(q);}
        else{Dialog dialog=new Dialog(DialogController.instance.categories.get(category));dialog.title=tr("cnpclines.story.untitled_dialog");d=new StoryDraft(dialog);}
        if(linkOrigin!=null&&createReference!=null) {
            pendingReferences.add(pending(linkOrigin,createReference,d));linkOrigin=null;createReference=null;
        }
        tabs.put(key,d);active=selected=graphFocus=key;selectedSlot=-1;selectedEdge=null;view=0;sidebarQuest=quest;folderSelected=false;
        revealActiveTab=true;
        properties.resetScroll();
        changed();initGui();revealSelection();
    }
    private void ask(String label,Consumer<String> accept) {
        promptLabel=label;
        prompt=accept;name=new EditBox(fontRenderer,252,134,396,20,(label));
        name.setMaxLength(128);name.setFocused(true);name.setHint((label));
    }

    FontRenderer uiFont(){return fontRenderer;}
    StoryDraft currentDraft(){return active==null?null:tabs.get(active);}
    Edge currentEdge(){return selectedEdge;}
    int selectedSlot(){return selectedSlot;}
    void setSelectedSlot(int slot){selectedSlot=slot;}
    String resourceTitle(Key key){return title(key);}
    List<Edge> outgoing(){return selected==null?java.util.Arrays.asList():graph.outgoing(selected);}
    List<Edge> incoming(){return selected==null?java.util.Arrays.asList():graph.incoming(selected);}
    <T extends Widget>T addPropertyWidget(T widget){addWidget(widget);return widget;}
    void removePropertyWidget(Widget widget){if(getFocused()==widget)setFocused(null);removeWidget(widget);}
    Button propertyButton(int x,int y,int w,int h,String label,Runnable action) {
        Button b=new WorkbenchButton(x,y,w,h,label,action);addWidget(b);return b;
    }
    Button propertyTab(int x,int y,int w,String label,boolean chosen,Runnable action) {
        WorkbenchButton b=new WorkbenchButton(x,y,w,20,label,action);b.chosen=chosen;
        b.accent=currentDraft()!=null&&currentDraft().isQuest()?QUEST_COLOR:DIALOG_COLOR;
        addWidget(b);return b;
    }
    boolean resourceView(){return view==0;}
    void focusPropertyWidget(Widget widget) {
        GuiNpcTextField.unfocus();nativeFocused=false;
        if(getFocused()!=null)getFocused().setFocused(false);
        setFocused(null);
        if(widget!=null&&children().contains(widget)&&widget.active){setFocused(widget);widget.setFocused(true);}
    }
    void clearSelectedEdge(){selectedEdge=null;}
    void clipUi(Graphics g,int x,int y,int ex,int ey){clip(g,x,y,ex,ey);}
    void propertyChanged(){status=tr("cnpclines.story.unsaved");changed();}
    boolean editLocked(){StoryDraft d=currentDraft();return removing||d!=null&&(d.saving||saveIntent.contains(d));}
    void refreshProperties(){properties.rebuild();}
    void nativeAction(int id) {
        if(editor==null||editLocked())return;
        flush();NativeStoryEditors.action(editor,id);changed();properties.rebuild();
    }
    void jumpTo(Key key){if(!graph.resources.containsKey(key)){status=tr("cnpclines.story.missing");return;}view=0;selectedEdge=null;open(key);}
    void showRelatedGraph(){if(active==null)return;flush();graphFocus=active;view=3;initGui();fit();}
    private Key keyOf(StoryDraft draft){return tabs.entrySet().stream().filter(e->e.getValue()==draft).map(Map.Entry::getKey).findFirst().orElseThrow(IllegalStateException::new);}
    void choose(String label,List<String> entries,java.util.function.IntConsumer action) {
        if(entries.isEmpty()){status=tr("cnpclines.story.no_results");return;}
        promptLabel=label;choices=new ArrayList<>(entries);choiceAction=action;choiceScroll=0;
        name=new EditBox(fontRenderer,252,134,396,20,(label));name.setMaxLength(256);name.setFocused(true);
        name.setResponder(v->choiceScroll=0);
    }
    private List<Integer> filteredChoices() {
        List<Integer> found=new ArrayList<>();String query=name.getValue().toLowerCase(java.util.Locale.ROOT);
        for(int i=0;i<choices.size();i++)if(choices.get(i).toLowerCase(java.util.Locale.ROOT).contains(query))found.add(i);
        return found;
    }
    private void closeChoices(){choices=null;choiceAction=null;name=null;setFocused(null);}
    void connect() {
        StoryDraft d=currentDraft();if(d==null||editLocked())return;List<StoryReference> refs=new ArrayList<>();List<String> labels=new ArrayList<>();
        if(d.isQuest()) {
            refs.add(new StoryReference(Relation.NEXT,-1,true));labels.add(tr("cnpclines.story.next_task"));
            if(d.quest.questInterface instanceof QuestDialog)for(int i=0;i<3;i++){refs.add(new StoryReference(Relation.TARGET,i,false));labels.add(tr("cnpclines.story.dialog_target",i+1));}
        } else {
            refs.add(new StoryReference(Relation.HOOK,-1,true));labels.add(tr("cnpclines.story.hook_task"));
            for(int i=0;i<6;i++){refs.add(new StoryReference(Relation.JUMP,i,false));labels.add(tr("cnpclines.story.option_jump",i+1));}
            for(boolean quest:new boolean[]{false,true})for(int i=0;i<4;i++){refs.add(new StoryReference(Relation.CONDITION,i,quest));labels.add(tr(quest?"cnpclines.story.quest_condition":"cnpclines.story.dialog_condition",i+1));}
        }
        choose(tr("cnpclines.story.connect"),labels,i->chooseReference(refs.get(i)));
    }
    private boolean matches(Edge edge,StoryReference ref) {
        return edge.from().equals(active)&&edge.relation()==ref.relation()&&edge.slot()==ref.slot()
            &&(ref.relation()!=Relation.CONDITION||edge.to().quest()==ref.questTarget());
    }
    String referenceLabel(StoryReference ref) {
        return graph.outgoing(active).stream().filter(e->matches(e,ref)).findFirst().map(e->title(e.to())).orElse(tr("cnpclines.story.choose_target"));
    }
    void chooseReference(StoryReference ref) {
        if(editLocked())return;
        List<Resource> targets=graph.resources.values().stream().filter(r->r.key().quest()==ref.questTarget()).collect(java.util.stream.Collectors.toList());
        List<String> labels=new ArrayList<>();labels.add(tr(ref.questTarget()?"cnpclines.story.create_linked_quest":"cnpclines.story.create_linked_dialog"));
        labels.add(tr(ref.relation()==Relation.JUMP?"cnpclines.story.remove_jump":"cnpclines.story.remove_link"));
        targets.forEach(r->labels.add(r.category()+" / "+title(r.key())));
        choose(tr("cnpclines.story.choose_target"),labels,i->{
            if(i==0){StoryDraft source=currentDraft();forgetReference(ref);linkOrigin=source;createReference=ref;create(ref.questTarget());}
            else if(i==1)clearReference(ref);
            else editReference(ref,targets.get(i-2).key());
        });
    }
    private void editReference(StoryReference ref,Key target) {
        StoryDraft source=currentDraft();if(source==null||editLocked())return;
        flush();
        forgetReference(ref);
        if(target.id()<0)pendingReferences.add(pending(source,ref,tabs.get(target)));
        else ref.apply(source,target.id());
        selectedEdge=null;propertyChanged();refreshProperties();
        refreshNativeRoot();
        if(view>0&&view<4){if(positions.isEmpty())layout();else fit();}
    }
    private PendingReference pending(StoryDraft source,StoryReference ref,StoryDraft target) {
        return new PendingReference(source,ref,target,ref.relation()==Relation.TARGET?(QuestDialog)source.quest.questInterface:null,ref.state(source.snapshot()));
    }
    void forgetReference(StoryReference ref){StoryDraft d=currentDraft();pendingReferences.removeIf(p->p.owner()==d&&p.reference().equals(ref)&&p.current());}
    void clearReference(StoryReference ref){if(editLocked())return;flush();forgetReference(ref);ref.apply(currentDraft(),-1);selectedEdge=null;propertyChanged();refreshProperties();refreshNativeRoot();}
    private void refreshNativeRoot(){if(editor!=null&&!editor.hasSubGui())editor.initGui();}
    void clearOption(int slot){if(editLocked())return;forgetReference(new StoryReference(Relation.JUMP,slot,false));currentDraft().dialog.options.remove(slot);propertyChanged();}

    private void rebuildInspector(){properties.rebuild();}
    private String slot(Edge e){return e.slot()<0?"":" ["+(e.slot()+1)+"]";}

    private Set<Key> visibleKeys() {
        Set<Key> keys=new HashSet<>();
        if(graphFocus==null||!graph.resources.containsKey(graphFocus))keys.addAll(graph.resources.keySet());
        else {
            keys.add(graphFocus);java.util.ArrayDeque<Key> queue=new java.util.ArrayDeque<Key>();queue.add(graphFocus);
            // Scope to the selected connected story, without changing any native reference.
            Map<Key,List<Key>> neighbors=new HashMap<>();
            for(Edge e:graph.edges)if(relationVisible(e)) {
                neighbors.computeIfAbsent(e.from(),k->new ArrayList<>()).add(e.to());
                neighbors.computeIfAbsent(e.to(),k->new ArrayList<>()).add(e.from());
            }
            while(!queue.isEmpty())for(Key k:neighbors.getOrDefault(queue.remove(),java.util.Arrays.asList()))
                if(graph.resources.containsKey(k)&&keys.add(k))queue.add(k);
        }
        keys.removeIf(k->view==1&&k.quest()||view==2&&!k.quest());return keys;
    }
    private List<Resource> visible() {
        Set<Key> keys=visibleKeys();return graph.resources.values().stream().filter(r->keys.contains(r.key())).collect(java.util.stream.Collectors.toList());
    }
    private boolean relationVisible(Edge e) {
        return view==1?e.relation()==Relation.JUMP:view==2?e.relation()==Relation.NEXT:true;
    }
    private boolean visible(Edge e) {
        Set<Key> keys=visibleKeys();return relationVisible(e)&&keys.contains(e.from())
            &&(keys.contains(e.to())||!graph.resources.containsKey(e.to()));
    }
    private void layout() {
        List<Resource> nodes=visible();
        Map<Key,Integer> level=new HashMap<>(),indegree=new HashMap<>();
        Map<Key,List<Key>> adj=new HashMap<>();
        Set<Key> present=new HashSet<>();nodes.forEach(r->{present.add(r.key());indegree.put(r.key(),0);});
        for(Edge e:graph.edges)if(relationVisible(e)&&present.contains(e.to())&&present.contains(e.from())
            &&(e.relation()==Relation.JUMP||e.relation()==Relation.NEXT||e.relation()==Relation.HOOK)) {
            adj.computeIfAbsent(e.from(),k->new ArrayList<>()).add(e.to());indegree.merge(e.to(),1,Integer::sum);
        }
        java.util.ArrayDeque<Key> queue=new java.util.ArrayDeque<Key>();
        nodes.stream().map(Resource::key).filter(k->indegree.get(k)==0).forEach(queue::add);
        while(!queue.isEmpty()) {
            Key k=queue.remove();int depth=level.getOrDefault(k,0);
            for(Key dest:adj.getOrDefault(k,java.util.Arrays.asList())) {
                level.merge(dest,depth+1,Math::max);
                if(indegree.merge(dest,-1,Integer::sum)==0)queue.add(dest);
            }
        }
        Map<Integer,Integer> row=new HashMap<>();
        int cyclicColumn=level.values().stream().max(Integer::compare).orElse(0)+1;
        for(Resource r:nodes) {
            int col=indegree.get(r.key())>0?cyclicColumn:level.getOrDefault(r.key(),0);
            int index=row.merge(col,1,Integer::sum)-1;
            positions.put(r.key(),new float[]{col*286,index*208});
        }
        fit();status=tr("cnpclines.story.layout_done");
    }
    private float[] position(Key key) {
        return positions.computeIfAbsent(key,k->{int i=positions.size();return new float[]{(i%3)*286,(i/3)*208};});
    }
    private void fit() {
        List<Resource> nodes=visible();if(nodes.isEmpty())return;
        float minX=Float.MAX_VALUE,minY=Float.MAX_VALUE,maxX=-Float.MAX_VALUE,maxY=-Float.MAX_VALUE;
        for(Resource r:nodes){float[]p=position(r.key());minX=Math.min(minX,p[0]);minY=Math.min(minY,p[1]);maxX=Math.max(maxX,p[0]+208);maxY=Math.max(maxY,p[1]+nodeHeight(r.key()));}
        zoom=Math.max(.8f,Math.min(1f,Math.min((EW-28)/(maxX-minX),(EH-68)/(maxY-minY))));
        panX=(EW-(maxX-minX)*zoom)/2-minX*zoom;panY=(EH-28-(maxY-minY)*zoom)/2-minY*zoom;
        // Large stories stay legible; center the selection and let authors pan through them.
        if((maxX-minX)*zoom>EW-28||(maxY-minY)*zoom>EH-68)centerSelected();
    }
    private void centerSelected() {
        if(selected==null||!graph.resources.containsKey(selected))return;
        float[] p=position(selected);panX=EW/2f-(p[0]+104)*zoom;panY=(EH-28)/2f-(p[1]+nodeHeight(selected)/2f)*zoom;
    }
    private void zoomAt(double amount,double x,double y) {
        float old=zoom;zoom=Math.max(.3f,Math.min(2.5f,zoom*(float)amount));
        panX=(float)(x-EX-(x-EX-panX)*zoom/old);panY=(float)(y-EY-(y-EY-panY)*zoom/old);
    }
    private int nodeHeight(Key key){return key.quest()?108:166;}
    private float sx(float x){return EX+panX+x*zoom;}
    private float sy(float y){return EY+panY+y*zoom;}
    private float[] curve(Edge e) {
        float[] a=position(e.from());boolean exists=graph.resources.containsKey(e.to());
        float[] b=exists?position(e.to()):new float[]{a[0]+286,a[1]+36+e.slot()*22};
        float sourceY=e.relation()==Relation.JUMP&&e.slot()>=0?61+e.slot()*18:16;
        if(e.from().equals(e.to()))return GraphInk.bezier(sx(a[0]+211),sy(a[1]+sourceY),
            sx(a[0]+290),sy(a[1]-76),sx(a[0]-80),sy(a[1]-76),sx(a[0]-5),sy(a[1]+16));
        float dx=b[0]-a[0],dy=b[1]-a[1];
        if(exists&&Math.abs(dx)<220&&Math.abs(dy)>nodeHeight(e.from())+12&&e.relation()!=Relation.JUMP) {
            float dir=dy>0?1:-1;
            float ay=a[1]+(dir>0?nodeHeight(e.from())+3:-3),by=b[1]+(dir>0?-5:nodeHeight(e.to())+5);
            float bend=Math.max(32,Math.abs(by-ay)*.4f);
            return GraphInk.bezier(sx(a[0]+104),sy(ay),sx(a[0]+104),sy(ay+dir*bend),
                sx(b[0]+104),sy(by-dir*bend),sx(b[0]+104),sy(by));
        }
        float dir=dx>=0?1:-1;
        float ax=a[0]+(dir>0?211:-3),bx=b[0]+(exists?(dir>0?-5:213):0);
        float ay=a[1]+sourceY,by=b[1]+(exists?16:0),bend=Math.max(36,Math.abs(bx-ax)*.45f);
        return GraphInk.bezier(sx(ax),sy(ay),sx(ax+dir*bend),sy(ay),sx(bx-dir*bend),sy(by),sx(bx),sy(by));
    }

    public void render(Graphics g,int mx,int my,float partial) {
        int x=(int)((mx-left)/scale),y=(int)((my-top)/scale);
        g.fill(0,0,width,height,0xCC202020);
        g.pose().pushPose();g.pose().translate(left,top,0);g.pose().scale(scale,scale,1);
        panel(g,0,0,W,H,0xFFC6C6C6);
        g.renderItem(new net.minecraft.item.ItemStack(net.minecraft.init.Items.WRITABLE_BOOK),12,9);
        text(g,tr("cnpclines.story.title"),34,14,0xFF303638);
        text(g,tr("cnpclines.story.save_shortcuts"),EX+EW-244,14,0xFF555555);
        g.fill(8,30,W-8,31,0xFF555555);
        panel(g,8,36,168,434,0xFFC6C6C6);
        text(g,tr("cnpclines.story.resources"),16,45,0xFF303638);
        String destination=hasCategory()?tr("cnpclines.story.create_destination",currentCategoryName()):tr("cnpclines.story.create_select_folder");
        text(g,shorten(destination,152),16,174,0xFF555555);
        g.fill(EX,TAB_Y+TAB_H,TAB_END,TAB_Y+TAB_H+2,0xFF66665E);
        if(tabs.isEmpty())text(g,tr("cnpclines.story.no_tabs"),EX+10,TAB_Y+11,0xFF555555);
        clip(g,EX,TAB_Y,TAB_END,TAB_Y+TAB_H);
        for(DocumentTab tab:documentTabs)tab.render(g,x,y,partial);
        g.disableScissor();
        g.fill(EX,98,W-8,99,0xFF8A8A80);
        if(resourceView())text(g,shorten(active==null?tr("cnpclines.story.view.edit"):title(active),EW-8),EX+4,108,0xFF303638);
        panel(g,EX,EY,EW,EH,resourceView()?0xFFC6C6C6:0xFF292D2E);
        panel(g,INSPECTOR_X,EY,INSPECTOR_W,EH,0xFFC6C6C6);
        if(resourceView())renderResource(g,x,y,partial);else if(view==4)renderDiagnostics(g,x,y);else renderGraph(g,x,y);
        text(g,tr("cnpclines.story.inspector"),INSPECTOR_X+8,136,0xFF303638);
        text(g,selected==null?"":shorten(title(selected),INSPECTOR_W-16),INSPECTOR_X+8,150,0xFF555555);
        g.fill(INSPECTOR_X+8,164,884,165,0xFF8A8A80);properties.render(g,x,y,partial);
        clip(g,9,TREE_Y,175,TREE_Y+TREE_ROWS*ROW_H);
        for(int i=treeScroll;i<Math.min(rows.size(),treeScroll+TREE_ROWS);i++) {
            TreeRow r=rows.get(i);int ry=TREE_Y+(i-treeScroll)*ROW_H;
            boolean chosen=r.key()!=null?r.key().equals(selected)&&!folderSelected:folderSelected&&r.category()==currentCategory();
            if(chosen){g.fill(12,ry,172,ry+ROW_H,sidebarQuest?0xFF315E50:0xFF2E5960);g.fill(12,ry,15,ry+ROW_H,0xFFFFE8B0);}
            else if(r.key()==null)g.fill(12,ry,172,ry+ROW_H,0xFFADADAD);
            if(r.key()==null)text(g,shorten(r.label(),152),18,ry+6,chosen?0xFFFFFFFF:0xFF303638);
            else {
                text(g,shorten(r.label(),136),28,ry+2,chosen?0xFFFFFFFF:0xFF303638);
                text(g,(r.key().id()<0?tr("cnpclines.story.draft"):"#"+r.key().id())+(dirty(r.key())?" *":""),28,ry+11,chosen?0xFFDDDDDD:0xFF555555);
            }
        }
        if(rows.isEmpty())text(g,tr("cnpclines.story.empty_tree"),18,TREE_Y+12,0xFF555555);
        g.disableScissor();
        text(g,shorten(tr("cnpclines.story.folder_current",currentCategoryName()),152),16,434,0xFF555555);
        g.fill(8,H-26,W-8,H-25,0xFF8A8A80);
        for(Button b:buttons)b.render(g,x,y,partial);search.render(g,x,y,partial);
        String feedback=status.isEmpty()?tr(view>0&&view<4?"cnpclines.story.canvas_gestures":"cnpclines.story.help"):status;
        text(g,shorten(feedback,EX+EW-264),12,H-17,0xFF303638);
        if(active!=null)text(g,tr(editLocked()?"cnpclines.story.saving":dirty(active)?"cnpclines.story.unsaved":"cnpclines.story.clean"),W-122,H-17,0xFF555555);
        if(editor!=null&&editor.hasSubGui())renderNativePanel(g,x,y,partial);
        if(prompt!=null||choices!=null)renderPrompt(g,x,y,partial);
        g.pose().popPose();
        if(prompt==null&&choices==null&&(editor==null||!editor.hasSubGui())){
            for(Widget widget:uiWidgets)if(widget.hoveredAt(x,y)&&!widget.tooltip().isEmpty()){
                if(widget instanceof DocumentTab&&(x<EX||x>=TAB_END))continue;
                if(!buttons.contains(widget)&&!(widget instanceof DocumentTab)&&widget!=search&&(y<170||y>=460))continue;
                drawHoveringText(fontRenderer.listFormattedStringToWidth(widget.tooltip(),Math.max(80,Math.min(260,width-24))),mx,my);break;
            }
        }
    }
    private void renderNativeEditor(Graphics g,int x,int y,float partial) {
        clip(g,EX,EY,EX+EW,EY+EH);
        g.pose().pushPose();g.pose().translate(nativeViewport.x(),nativeViewport.y(),0);
        g.pose().scale(nativeViewport.scale(),nativeViewport.scale(),1);
        StoryClip.Viewport previous=StoryClip.CURRENT.get();
        StoryClip.CURRENT.set(new StoryClip.Viewport(left+nativeViewport.x()*scale,top+nativeViewport.y()*scale,scale*nativeViewport.scale()));
        try {editor.drawScreen(editLocked()?-1000:(int)nativeViewport.localX(x),editLocked()?-1000:(int)nativeViewport.localY(y),partial);}
        finally {if(previous==null)StoryClip.CURRENT.remove();else StoryClip.CURRENT.set(previous);g.pose().popPose();g.disableScissor();}
    }
    private void renderNativePanel(Graphics g,int x,int y,float partial) {
        g.flush();g.pose().pushPose();g.pose().translate(0,0,400);
        g.fill(0,0,W,H,0xAA000000);
        // Render the native root once; its own renderer manages the complete child stack.
        renderNativeEditor(g,x,y,partial);
        g.pose().popPose();
    }
    private void renderResource(Graphics g,int x,int y,float partial) {
        if(editor==null){text(g,tr("cnpclines.story.pick_node"),EX+20,EY+28,0xFF555555);return;}
        if(!editor.hasSubGui())renderNativeEditor(g,x,y,partial);
    }
    private void renderPrompt(Graphics g,int x,int y,float partial) {
        g.flush();g.pose().pushPose();g.pose().translate(0,0,1000);g.fill(0,0,W,H,0xAA000000);
        int h=choices==null?126:342;panel(g,240,96,420,h,0xFFC6C6C6);
        text(g,shorten(promptLabel,392),252,108,0xFF303638);name.render(g,x,y,partial);
        if(choices==null) {
            promptButton(g,252,184,188,20,tr("gui.done"),x,y);
            promptButton(g,452,184,196,20,tr("gui.cancel"),x,y);
        } else {
            List<Integer> found=filteredChoices();
            choiceScroll=Math.max(0,Math.min(choiceScroll,Math.max(0,found.size()-11)));
            for(int row=0;row<Math.min(11,found.size()-choiceScroll);row++) {
                int i=found.get(row+choiceScroll),ry=166+row*22;
                promptButton(g,252,ry,396,20,choices.get(i),x,y);
            }
            if(found.isEmpty())text(g,tr("cnpclines.story.no_results"),252,170,0xFF555555);
            promptButton(g,548,412,100,20,tr("gui.cancel"),x,y);
        }
        g.pose().popPose();
    }
    private void promptButton(Graphics g,int x,int y,int w,int h,String label,int mx,int my) {
        WorkbenchButton b=new WorkbenchButton(x,y,w,h,label,()->{});b.render(g,mx,my,0);
    }

    private void panel(Graphics g,int x,int y,int w,int h,int color) {
        g.fill(x,y,x+w,y+h,color);g.fill(x,y,x+w,y+1,0xFFF0F0E4);g.fill(x,y,x+1,y+h,0xFFF0F0E4);
        g.fill(x+w-1,y,x+w,y+h,0xFF555555);g.fill(x,y+h-1,x+w,y+h,0xFF555555);
    }
    private void text(Graphics g,String s,float x,float y,int color){text(g,s,x,y,color,1);}
    private void text(Graphics g,String s,float x,float y,int color,float size) {
        g.pose().pushPose();g.pose().translate(x,y,0);g.pose().scale(size,size,1);
        g.drawString(fontRenderer,s,0,0,color,false);g.pose().popPose();
    }

    private String optionSummary(NBTTagCompound data,int slot) {
        net.minecraft.nbt.NBTTagList options=data.getTagList("Options",10);
        for(int i=0;i<options.tagCount();i++)if(options.getCompoundTagAt(i).getInteger("OptionSlot")==slot) {
            NBTTagCompound o=options.getCompoundTagAt(i).getCompoundTag("Option");
            String[] keys={"close","dialog","disabled","role","command"};int type=o.getInteger("OptionType");
            return tr("cnpclines.story.option."+(type>=0&&type<keys.length?keys[type]:"unknown"))+" · "+o.getString("Title");
        }
        return tr("cnpclines.story.empty_slot");
    }
    private void renderDiagnostics(Graphics g,int x,int y) {
        clip(g,EX,EY,EX+EW,EY+EH);
        List<Diagnostic> list=graph.diagnostics();int row=0;
        for(Diagnostic d:list) {
            int ry=EY+12+row*30-inspectorScroll;
            if(ry>EY-30&&ry<EY+EH){text(g,shorten(title(d.key()),EW-20),EX+10,ry,0xFFB7DDDD);text(g,shorten(tr(d.message()),EW-20),EX+10,ry+13,0xFFF0D39D);}
            row++;
        }
        if(list.isEmpty())text(g,tr("cnpclines.story.no_diagnostics"),EX+12,EY+20,0xFFF0F0E4);
        g.disableScissor();
    }
    private void renderGraph(Graphics g,int x,int y) {
        float pixel=(float)(1/(scale*new net.minecraft.client.gui.ScaledResolution(mc).getScaleFactor()));
        clip(g,EX+1,EY+1,EX+EW-1,EY+EH-1);
        float grid=32*zoom;
        if(grid>12) {
            for(float gx=EX+panX%grid;gx<EX+EW;gx+=grid)GraphInk.stroke(g,new float[]{gx,EY,gx,EY+EH},.5f,0xFF373C3D,pixel);
            for(float gy=EY+panY%grid;gy<EY+EH;gy+=grid)GraphInk.stroke(g,new float[]{EX,gy,EX+EW,gy},.5f,0xFF373C3D,pixel);
        }
        Set<Key> keys=visibleKeys();List<Edge> edges=graph.edges.stream().filter(e->relationVisible(e)&&keys.contains(e.from())
            &&(keys.contains(e.to())||!graph.resources.containsKey(e.to()))).collect(java.util.stream.Collectors.toList());
        List<Resource> nodes=graph.resources.values().stream().filter(r->keys.contains(r.key())).collect(java.util.stream.Collectors.toList());
        Map<Edge,float[]> curves=new LinkedHashMap<>();
        for(Edge e:edges){float[] p=curve(e);if(pathVisible(p))curves.put(e,p);}
        for(Map.Entry<Edge,float[]> entry:curves.entrySet()) {
            Edge e=entry.getKey();float[] p=entry.getValue();int color=e.equals(selectedEdge)?0xFFFFDEA0:edgeColor(e.relation());
            if(e.relation().dashed) {
                for(int i=0;i<p.length-2;i+=12)GraphInk.stroke(g,java.util.Arrays.copyOfRange(p,i,Math.min(p.length,i+8)),1.7f,color,pixel);
            } else GraphInk.stroke(g,p,e.relation()==Relation.NEXT?2.5f:1.7f,color,pixel);
            GraphInk.arrow(g,p,color,e.relation()==Relation.NEXT,pixel);
        }
        for(Resource r:nodes) {
            float[] p=position(r.key());float nx=sx(p[0]),ny=sy(p[1]);int nh=nodeHeight(r.key());
            if(nx+208*zoom<EX||nx>EX+EW||ny+nh*zoom<EY||ny>EY+EH)continue;
            g.pose().pushPose();g.pose().translate(nx,ny,0);g.pose().scale(zoom,zoom,1);
            g.fill(0,0,208,nh,0xFFC6C6C6);g.fill(0,0,208,28,r.key().quest()?QUEST_COLOR:DIALOG_COLOR);
            text(g,shorten(tr(r.key().quest()?"cnpclines.story.kind_quest":"cnpclines.story.kind_dialog")+" · "+r.title(),194),7,5,0xFFFFFFFF);
            text(g,(r.key().id()<0?tr("cnpclines.story.draft"):"#"+r.key().id())+(dirty(r.key())?" *":""),7,17,0xFFE5E5E5);
            String summary=r.data().getString(r.key().quest()?"Text":"DialogText").replace('\n',' ');
            text(g,shorten(summary.codePoints().allMatch(Character::isWhitespace)?tr("cnpclines.story.no_text"):summary,194),7,36,0xFF303638);
            if(r.key().quest()) {
                String npc=r.data().getString("CompleterNpc");
                text(g,shorten(r.data().getInteger("QuestCompletion")==1?tr("cnpclines.story.instant_settlement"):
                    tr("cnpclines.story.deliver_to",npc),194),7,55,0xFF555555);
                text(g,tr("cnpclines.story.reference_count",graph.outgoing(r.key()).size(),graph.incoming(r.key()).size()),7,73,0xFF555555);
                text(g,tr("cnpclines.story.click_properties"),7,91,0xFF555555);
            } else for(int i=0;i<6;i++) {
                int ry=52+i*18;boolean chosen=r.key().equals(selected)&&i==selectedSlot;
                g.fill(1,ry-1,207,ry+16,chosen?0xFFDDD4B7:i%2==0?0xFFBABABA:0xFFC6C6C6);
                text(g,shorten((i+1)+" · "+optionSummary(r.data(),i),188),7,ry+4,0xFF303638);
                final int slot=i;
                if(graph.outgoing(r.key()).stream().anyMatch(e->e.relation()==Relation.JUMP&&e.slot()==slot))
                    GraphInk.box(g,203,ry+6,5,5,0xFF26777D,pixel/zoom);
            }
            GraphInk.box(g,0,0,208,nh,r.key().equals(selected)?0xFFFFDEA0:0xFF8C8C8C,pixel/zoom);
            g.pose().popPose();
        }
        // Keep relation names at the normal UI fontRenderer size, regardless of canvas zoom.
        for(Map.Entry<Edge,float[]> entry:curves.entrySet()) {
            Edge e=entry.getKey();float[] p=entry.getValue();int mid=(p.length/4)*2;
            float lx=p[mid],ly=p[mid+1]-14;
            boolean blocked=false;
            for(Resource r:nodes) {float[] n=position(r.key());if(lx>=sx(n[0])-8&&lx<=sx(n[0]+208)+8&&ly>=sy(n[1])-12&&ly<=sy(n[1]+nodeHeight(r.key()))) {blocked=true;break;}}
            if(!blocked) {
                String label=tr(e.relation().key())+slot(e);int tw=fontRenderer.getStringWidth(label);
                g.fill((int)(lx-tw/2-3),(int)ly-2,(int)(lx+tw/2+3),(int)ly+11,0xF0292D2E);
                text(g,label,lx-tw/2,ly,e.equals(selectedEdge)?0xFFFFDEA0:edgeColor(e.relation()));
            }
            if(!graph.resources.containsKey(e.to())) {
                float tx=p[p.length-2],ty=p[p.length-1];
                GraphInk.box(g,tx-4,ty-4,8,8,0xFFFF9380,pixel);
                text(g,tr("cnpclines.story.missing_short")+" #"+e.to().id(),tx+8,ty-4,0xFFFF9380);
            }
        }
        if(keys.isEmpty())text(g,tr("cnpclines.story.pick_node"),EX+12,EY+28,0xFFDDDDDD);
        g.fill(EX+2,EY+2,EX+EW-2,EY+18,0xE0292D2E);
        text(g,shorten(tr(graphFocus==null?"cnpclines.story.scope_all":"cnpclines.story.scope_related",keys.size()),EW-14),EX+7,EY+5,0xFFCCCCCC);
        g.disableScissor();
    }
    private int edgeColor(Relation relation) {
        switch(relation){case JUMP:return 0xFF69B7B1;case HOOK:return 0xFFE0B760;case CONDITION:return 0xFFB8A0CA;case TARGET:return 0xFF8EB5E0;default:return 0xFFE6A677;}
    }
    private boolean pathVisible(float[] p) {
        float minX=Float.MAX_VALUE,minY=Float.MAX_VALUE,maxX=-Float.MAX_VALUE,maxY=-Float.MAX_VALUE;
        for(int i=0;i<p.length;i+=2){minX=Math.min(minX,p[i]);minY=Math.min(minY,p[i+1]);maxX=Math.max(maxX,p[i]);maxY=Math.max(maxY,p[i+1]);}
        return maxX>=EX&&minX<EX+EW&&maxY>=EY&&minY<EY+EH;
    }

    @Override public void updateScreen() {
        ticks++;if(name!=null&&(prompt!=null||choices!=null)){name.tick();return;}
        search.tick();
        if(editor!=null&&(resourceView()||editor.hasSubGui())){
            StoryClip.Viewport previous=StoryClip.CURRENT.get();StoryClip.CURRENT.set(nativeViewport);
            try{editor.updateScreen();}finally{if(previous==null)StoryClip.CURRENT.remove();else StoryClip.CURRENT.set(previous);}
        }
        if(ticks%20==0){changed();properties.rebuild();}
    }

    private boolean inCanvas(double x,double y){return x>=EX&&x<EX+EW&&y>=EY&&y<EY+EH;}
    private void clip(Graphics g,int x,int y,int ex,int ey) {
        g.enableScissor((int)Math.floor(left+x*scale),(int)Math.floor(top+y*scale),
            (int)Math.ceil(left+ex*scale),(int)Math.ceil(top+ey*scale));
    }
    public boolean mouseClicked(double mx,double my,int button) {
        double x=(mx-left)/scale,y=(my-top)/scale;
        if(prompt!=null||choices!=null) {
            if(name.mouseClicked(x,y,button))return true;
            if(choices==null&&button==0&&y>=184&&y<204){if(x>=252&&x<440)acceptPrompt();else if(x>=452&&x<648)cancelPrompt();}
            else if(choices!=null&&button==0) {
                if(y>=166&&y<408&&x>=252&&x<648) {
                    int row=(int)((y-166)/22);List<Integer> found=filteredChoices();
                    if((y-166)%22<20&&row+choiceScroll<found.size()){int index=found.get(row+choiceScroll);java.util.function.IntConsumer action=choiceAction;closeChoices();action.accept(index);}
                } else if(y>=412&&y<432&&x>=548&&x<648)closeChoices();
            }
            return true;
        }
        if(editor!=null&&editor.hasSubGui()) {
            if(inCanvas(x,y))NativeStoryEditors.click(editor,nativeViewport.localX(x),nativeViewport.localY(y),button);
            return true;
        }
        for(DocumentTab tab:documentTabs)if(tab.mouseClicked(x,y,button))return true;
        for(Button b:buttons)if(b.mouseClicked(x,y,button)){focusPropertyWidget(b);return true;}
        if(search.mouseClicked(x,y,button)){focusPropertyWidget(search);return true;}
        if(x>=INSPECTOR_X&&properties.click(x,y,button))return true;
        if(resourceView()&&editor!=null&&inCanvas(x,y)) {
            focusPropertyWidget(null);nativeFocused=true;
            if(!editLocked())NativeStoryEditors.click(editor,nativeViewport.localX(x),nativeViewport.localY(y),button);
            return true;
        }
        search.setFocused(false);
        if(x>=9&&x<175&&y>=TREE_Y&&y<TREE_Y+TREE_ROWS*ROW_H&&button==0) {
            int i=treeScroll+(int)((y-TREE_Y)/ROW_H);
            if(i<rows.size()) {
                TreeRow r=rows.get(i);
                if(r.key()!=null)jumpTo(r.key());
                else {if(r.quest())questCategory=r.category();else dialogCategory=r.category();folderSelected=true;
                    if(x<28){if(!collapsed.add(r.folder()))collapsed.remove(r.folder());}initGui();}
            }
            return true;
        }
        if(view==4&&inCanvas(x,y)&&button==0) {
            int i=(int)((y-EY-12+inspectorScroll)/30);List<Diagnostic> list=graph.diagnostics();
            if(i>=0&&i<list.size())jumpTo(list.get(i).key());return true;
        }
        if(inCanvas(x,y)&&view>0&&view<4) {
            if(button==0) {
                List<Resource> nodes=visible();
                for(int i=nodes.size()-1;i>=0;i--) {
                    Key key=nodes.get(i).key();float[] p=position(key);int nh=nodeHeight(key);
                    if(x>=sx(p[0])&&x<sx(p[0]+208)&&y>=sy(p[1])&&y<sy(p[1]+nh)) {
                        if(!key.quest()&&y>=sy(p[1]+52)) {
                            int slot=(int)((y-sy(p[1]+52))/(18*zoom));
                            if(slot>=0&&slot<6){jumpTo(key);editNativeOption(slot);}
                        } else if(y<sy(p[1]+28)){open(key);dragging=key;}
                        else jumpTo(key);
                        return true;
                    }
                }
                Set<Key> keys=visibleKeys();
                for(Edge edge:graph.edges)if(relationVisible(edge)&&keys.contains(edge.from())
                    &&(keys.contains(edge.to())||!graph.resources.containsKey(edge.to()))&&GraphInk.distance(curve(edge),x,y)<6) {
                    open(edge.from());selectedEdge=edge;properties.rebuild();return true;
                }
            }
            panning=true;return true;
        }
        focusPropertyWidget(null);return false;
    }
    public boolean mouseDragged(double mx,double my,int button,double dx,double dy) {
        double x=(mx-left)/scale,y=(my-top)/scale;
        if(name!=null&&(prompt!=null||choices!=null))return name.mouseDragged(x,y,button,dx/scale,dy/scale);
        if(editor!=null&&(editor.hasSubGui()||resourceView()&&nativeFocused)&&!editLocked())return NativeStoryEditors.drag(editor,nativeViewport.localX(x),nativeViewport.localY(y),button);
        if(dragging!=null){float[]p=position(dragging);p[0]+=dx/scale/zoom;p[1]+=dy/scale/zoom;return true;}
        if(panning){panX+=dx/scale;panY+=dy/scale;return true;}
        return getFocused()!=null&&getFocused().mouseDragged(x,y,button,dx/scale,dy/scale);
    }
    public boolean mouseReleased(double mx,double my,int button) {
        dragging=null;panning=false;
        double x=(mx-left)/scale,y=(my-top)/scale;
        if(prompt!=null||choices!=null)return true;
        if(editor!=null&&(editor.hasSubGui()||resourceView()&&nativeFocused))return NativeStoryEditors.release(editor,nativeViewport.localX(x),nativeViewport.localY(y),button);
        return getFocused()!=null&&getFocused().mouseReleased(x,y,button);
    }
    public boolean mouseScrolled(double mx,double my,double amount) {
        double x=(mx-left)/scale,y=(my-top)/scale;
        if(choices!=null){choiceScroll=Math.max(0,choiceScroll-(int)(amount*3));return true;}
        if(prompt!=null)return true;
        if(editor!=null&&editor.hasSubGui())return NativeStoryEditors.wheel(editor,amount);
        if(x>=EX&&x<TAB_END&&y>=TAB_Y&&y<TAB_Y+TAB_H) {
            tabOffset=StoryTabLayout.clamp(tabWidths(),TAB_SPACE,tabOffset-(int)(amount*80));buildDocumentTabs();return true;
        }
        if(x<176){treeScroll=Math.max(0,Math.min(Math.max(0,rows.size()-TREE_ROWS),treeScroll-(int)(amount*3)));return true;}
        if(x>=INSPECTOR_X){properties.scroll(amount);return true;}
        if(resourceView()&&editor!=null&&inCanvas(x,y))return !editLocked()&&NativeStoryEditors.wheel(editor,amount);
        if(view==4&&inCanvas(x,y)){inspectorScroll=Math.max(0,Math.min(Math.max(0,graph.diagnostics().size()*30-EH+20),inspectorScroll-(int)(amount*30)));return true;}
        if(inCanvas(x,y)&&view>0&&view<4){zoomAt(Math.pow(1.12,amount),x,y);return true;}return false;
    }
    public boolean charTyped(char c,int modifiers) {
        if(name!=null&&(prompt!=null||choices!=null))return name.charTyped(c,modifiers);
        if(editor!=null&&editor.hasSubGui())return false;
        if(getFocused()!=null)return getFocused().charTyped(c,modifiers);
        return resourceView()&&nativeFocused&&editor!=null&&!editLocked()&&false;
    }
    public boolean keyPressed(int key,int scan,int modifiers) {
        if(name!=null&&(prompt!=null||choices!=null)) {
            if(key==1){if(choices!=null)closeChoices();else cancelPrompt();return true;}
            if(key==28&&prompt!=null){acceptPrompt();return true;}return name.keyPressed(key,scan,modifiers);
        }
        if(editor!=null&&editor.hasSubGui())return false;
        if(key==31&&GuiScreen.isCtrlKeyDown()){if(GuiScreen.isShiftKeyDown())saveAll();else saveActive();return true;}
        if(key==33&&GuiScreen.isCtrlKeyDown()){focusPropertyWidget(search);return true;}
        if(key==17&&GuiScreen.isCtrlKeyDown()){if(active!=null)closeTab(active);return true;}
        if(key==15&&GuiScreen.isCtrlKeyDown()&&!tabs.isEmpty()) {
            List<Key> keys=new ArrayList<>(tabs.keySet());int direction=GuiScreen.isShiftKeyDown()?-1:1;
            open(keys.get(Math.floorMod(keys.indexOf(active)+direction,keys.size())));return true;
        }
        if(key==1){onClose();return true;}
        if(key==15) {
            List<Widget> focusable=new ArrayList<>(documentTabs);
            focusable.addAll(buttons.stream().filter(b->b.visible&&b.active).collect(java.util.stream.Collectors.toList()));
            focusable.add(search);focusable.addAll(properties.focusableWidgets());
            int index=focusable.indexOf(getFocused()),step=GuiScreen.isShiftKeyDown()?-1:1;
            if(!focusable.isEmpty())focusPropertyWidget(focusable.get(Math.floorMod(index+step,focusable.size())));
            return true;
        }
        return getFocused()!=null&&getFocused().keyPressed(key,scan,modifiers);
    }
    private void acceptPrompt() {
        if(name.getValue().codePoints().allMatch(Character::isWhitespace)){status=tr("cnpclines.story.invalid");return;}
        Consumer<String> accept=prompt;String value=name.getValue();prompt=null;name=null;setFocused(null);accept.accept(value);
    }
    private void cancelPrompt(){prompt=null;name=null;setFocused(null);createAfterCategory=null;linkOrigin=null;createReference=null;}

}
