package top.cnpclines.story.client;

import net.minecraft.client.gui.screens.Screen;
import noppes.npcs.client.gui.global.GuiDialogEdit;
import noppes.npcs.client.gui.global.GuiQuestEdit;
import noppes.npcs.client.gui.global.SubGuiNpcDialogOption;
import noppes.npcs.client.gui.select.GuiQuestSelection;
import noppes.npcs.controllers.data.DialogOption;
import noppes.npcs.shared.client.gui.components.GuiButtonNop;
import noppes.npcs.shared.client.gui.components.GuiBasic;
import noppes.npcs.shared.client.gui.components.GuiTextFieldNop;
import top.cnpclines.story.StoryDraft;

/** Delegate native and CNPCPlus controls, including future native task types. */
final class NativeStoryEditors {
    static final class DialogEditor extends GuiDialogEdit {
        final StoryDraft draft;
        final StoryWorkbench owner;
        DialogEditor(StoryDraft draft, StoryWorkbench owner) {
            super(draft.dialog); this.draft = draft; this.owner = owner;
            drawDefaultBackground = false;
        }
        @Override public void save() { GuiTextFieldNop.unfocus(); }
        @Override public void close() { save(); owner.nativeClosed(); }
        @Override public void onClose() { close(); }
        @Override public void buttonEvent(GuiButtonNop button) {
            GuiTextFieldNop.unfocus();
            if(button.id==8)owner.forgetReference(new top.cnpclines.story.StoryReference(top.cnpclines.story.StoryGraph.Relation.HOOK,-1,true));
            super.buttonEvent(button);owner.changed();owner.refreshProperties();
        }
        @Override public void setSubGui(Screen screen) {
            if(screen instanceof noppes.npcs.client.gui.util.GuiNPCInterface gui)gui.npc=owner.npc;
            super.setSubGui(screen);
        }
        void option(int slot) {
            DialogOption option = draft.dialog.options.computeIfAbsent(slot, k -> new DialogOption());
            option.slot = slot;
            owner.selectSlot(slot);
            setSubGui(new SubGuiNpcDialogOption(option));
        }
        @Override public void subGuiClosed(Screen subgui) {
            if(subgui instanceof GuiQuestSelection selected&&selected.selectedQuest!=null)
                owner.forgetReference(new top.cnpclines.story.StoryReference(top.cnpclines.story.StoryGraph.Relation.HOOK,-1,true));
            super.subGuiClosed(subgui);
            owner.changed();owner.refreshProperties();
        }
    }

    static final class QuestEditor extends GuiQuestEdit {
        final StoryDraft draft;
        final StoryWorkbench owner;
        QuestEditor(StoryDraft draft, StoryWorkbench owner) {
            super(draft.quest); this.draft = draft; this.owner = owner;
            npc = owner.npc;
            drawDefaultBackground = false;
        }
        @Override public void save() { GuiTextFieldNop.unfocus(); }
        @Override public void close() { save(); owner.nativeClosed(); }
        @Override public void onClose() { close(); }
        @Override public void buttonEvent(GuiButtonNop button) {
            GuiTextFieldNop.unfocus();
            if (button.id == 6 || button.id == 106) draft.rememberType();
            if(button.id==12)owner.forgetReference(new top.cnpclines.story.StoryReference(top.cnpclines.story.StoryGraph.Relation.NEXT,-1,true));
            // Native item and reward editors use the active server inventory container.
            if (button.id == 5 || button.id == 7) owner.prepareContainer();
            super.buttonEvent(button);
            if (button.id == 6) draft.restoreType();
            owner.changed();owner.refreshProperties();
        }
        @Override public void setSubGui(Screen screen) {
            if(screen instanceof noppes.npcs.client.gui.util.GuiNPCInterface gui)gui.npc=owner.npc;
            super.setSubGui(screen);owner.nativePanelChanged();
        }
        @Override public void selected(int id,String name) {
            owner.forgetReference(new top.cnpclines.story.StoryReference(top.cnpclines.story.StoryGraph.Relation.NEXT,-1,true));
            super.selected(id,name);owner.changed();owner.refreshProperties();
        }
        @Override public void subGuiClosed(Screen subgui) {
            super.subGuiClosed(subgui);draft.restoreType();owner.nativePanelChanged();owner.changed();owner.refreshProperties();
        }
    }
    static void action(GuiBasic gui,int id){gui.buttonEvent(gui.getButton(id));}
    private NativeStoryEditors() {}
}
