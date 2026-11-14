package top.cnpclines.story;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.nbt.NBTTagCompound;
import noppes.npcs.controllers.data.Dialog;
import noppes.npcs.controllers.data.Quest;
import noppes.npcs.quests.QuestInterface;

/** A tab owns a copy of a native resource, never the live controller object. */
public final class StoryDraft {
    public final Dialog dialog;
    public final Quest quest;
    public NBTTagCompound baseline;
    public boolean saving;
    public int token;
    private final Map<Integer, QuestInterface> types = new HashMap<>();

    public StoryDraft(Dialog source) {
        quest = null;
        dialog = new Dialog(source.category);
        baseline = source.writeToNBT(new NBTTagCompound());
        dialog.readNBT(baseline.copy());
    }
    public StoryDraft(Quest source) {
        dialog = null;
        quest = new Quest(source.category);
        baseline = source.writeToNBT(new NBTTagCompound());
        quest.readNBT(baseline.copy());
        rememberType();
    }
    public boolean isQuest() { return quest != null; }
    public int id() { return isQuest() ? quest.id : dialog.id; }
    public int category() { return isQuest() ? quest.category.id : dialog.category.id; }
    public String categoryName() { return isQuest() ? quest.category.title : dialog.category.title; }
    public String title() { return isQuest() ? quest.title : dialog.title; }
    public NBTTagCompound snapshot() { return isQuest() ? quest.writeToNBT(new NBTTagCompound()) : dialog.writeToNBT(new NBTTagCompound()); }
    public boolean dirty() { return id() < 0 || !stable(snapshot()).equals(stable(baseline)); }
    public static NBTTagCompound stable(NBTTagCompound data) {
        NBTTagCompound copy=data.copy();
        // PlayerMail.writeNBT recomputes elapsed time and the linked quest title on every read.
        // These derived values must not make unchanged drafts dirty or cause save conflicts.
        for(String key:java.util.Arrays.asList("DialogMail","QuestMail")) {
            if(copy.hasKey(key,10)) {
                NBTTagCompound mail=copy.getCompoundTag(key);
                mail.removeTag("TimePast");mail.removeTag("MailQuestTitle");
            }
        }
        copy.removeTag("NextQuestTitle");
        return copy;
    }
    public void rememberType() { if (isQuest()) types.put(quest.type, quest.questInterface); }
    public void restoreType() {
        QuestInterface cached = types.get(quest.type);
        if (cached != null) quest.questInterface = cached;
        quest.questInterface.questId = quest.id;
        rememberType();
    }
    public void accept(NBTTagCompound saved) {
        if (isQuest()) quest.readNBT(saved.copy()); else dialog.readNBT(saved.copy());
        baseline = saved.copy();
        saving = false;
        rememberType();
    }
}
