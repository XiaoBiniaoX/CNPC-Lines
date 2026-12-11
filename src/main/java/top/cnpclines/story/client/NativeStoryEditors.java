package top.cnpclines.story.client;
import net.minecraft.client.gui.GuiButton;
import noppes.npcs.client.gui.global.*;
import noppes.npcs.client.gui.select.GuiQuestSelection;
import noppes.npcs.client.gui.util.*;
import noppes.npcs.controllers.data.DialogOption;
import top.cnpclines.story.*;

final class NativeStoryEditors {
    static final class DialogEditor extends GuiDialogEdit {
        final StoryDraft draft;final StoryWorkbench owner;private SubGuiInterface child;
        DialogEditor(StoryDraft d,StoryWorkbench o){super(d.dialog);draft=d;owner=o;npc=o.npc;drawDefaultBackground=false;}
        @Override public void save(){GuiNpcTextField.unfocus();}
        @Override public void close(){save();owner.nativeClosed();}
        @Override public void setSubGui(SubGuiInterface gui){StoryClip.WHEEL.remove();child=gui;gui.npc=owner.npc;super.setSubGui(gui);}
        @Override public void closeSubGui(SubGuiInterface gui){if(child==gui){StoryClip.WHEEL.remove();child=null;super.closeSubGui(gui);}}
        @Override public void buttonEvent(GuiButton button){
            GuiNpcTextField.unfocus();
            if(button.id==8)owner.forgetReference(new StoryReference(StoryGraph.Relation.HOOK,-1,true));
            super.buttonEvent(button);owner.changed();owner.refreshProperties();
        }
        void option(int slot){DialogOption o=draft.dialog.options.computeIfAbsent(slot,k->new DialogOption());o.slot=slot;owner.selectSlot(slot);setSubGui(new SubGuiNpcDialogOption(o));}
        @Override public void subGuiClosed(SubGuiInterface gui){
            if(gui instanceof GuiQuestSelection&&((GuiQuestSelection)gui).selectedQuest!=null)owner.forgetReference(new StoryReference(StoryGraph.Relation.HOOK,-1,true));
            super.subGuiClosed(gui);owner.changed();owner.refreshProperties();
        }
    }
    static final class QuestEditor extends GuiQuestEdit {
        final StoryDraft draft;final StoryWorkbench owner;private SubGuiInterface child;
        QuestEditor(StoryDraft d,StoryWorkbench o){super(d.quest);draft=d;owner=o;npc=o.npc;drawDefaultBackground=false;}
        @Override public void save(){GuiNpcTextField.unfocus();}
        @Override public void close(){save();owner.nativeClosed();}
        @Override public void setSubGui(SubGuiInterface gui){StoryClip.WHEEL.remove();child=gui;gui.npc=owner.npc;super.setSubGui(gui);}
        @Override public void closeSubGui(SubGuiInterface gui){if(child==gui){StoryClip.WHEEL.remove();child=null;super.closeSubGui(gui);}}
        @Override public void buttonEvent(GuiButton button){
            GuiNpcTextField.unfocus();
            if(button.id==6)draft.rememberType();
            if(button.id==12){owner.forgetReference(new StoryReference(StoryGraph.Relation.NEXT,-1,true));draft.quest.nextQuestTitle="";}
            if(button.id==5||button.id==7)owner.prepareContainer();
            super.buttonEvent(button);
            if(button.id==6)draft.restoreType();
            owner.changed();owner.refreshProperties();
        }
        @Override public void selected(int id,String name){owner.forgetReference(new StoryReference(StoryGraph.Relation.NEXT,-1,true));super.selected(id,name);owner.changed();owner.refreshProperties();}
        @Override public void subGuiClosed(SubGuiInterface gui){super.subGuiClosed(gui);owner.changed();owner.refreshProperties();}
    }
    static void action(SubGuiInterface gui,int id){gui.buttonEvent(gui.getButton(id));}
    static boolean click(SubGuiInterface gui,double x,double y,int button){
        GuiNPCInterface panel=gui;
        panel.mouseX=(int)x;panel.mouseY=(int)y;
        if(gui.hasSubGui()){panel=gui.getSubGui();panel.mouseX=(int)x;panel.mouseY=(int)y;}
        gui.mouseClicked((int)x,(int)y,button);return true;
    }
    static boolean drag(SubGuiInterface gui,double x,double y,int button){
        // CNPC text selection and scroll-thumb dragging run in drawScreen using these local coordinates.
        // Its native GUI parent has no mouseClickMove override to forward.
        gui.mouseX=(int)x;gui.mouseY=(int)y;return true;
    }
    static boolean release(SubGuiInterface gui,double x,double y,int button){
        SubGuiInterface panel=gui.hasSubGui()?gui.getSubGui():gui;
        panel.mouseReleased((int)x,(int)y,button);return true;
    }
    static boolean wheel(SubGuiInterface gui,double amount){
        if(!gui.hasSubGui())return true;
        Integer before=StoryClip.WHEEL.get();StoryClip.WHEEL.set((before==null?0:before)+(int)(amount*120));return true;
    }
    private NativeStoryEditors(){}
}
