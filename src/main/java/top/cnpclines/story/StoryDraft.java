package top.cnpclines.story;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.HolderLookup.Provider;
import noppes.npcs.controllers.data.Dialog;
import noppes.npcs.controllers.data.Quest;
import noppes.npcs.quests.QuestInterface;

/** A tab owns a copy of a native resource, never the live controller object. */
public final class StoryDraft {
    public final Provider lookup;
    public final Dialog dialog;
    public final Quest quest;
    public CompoundTag baseline;
    public boolean saving;
    public int token;
    private final Map<Integer, QuestInterface> types = new HashMap<>();

    public StoryDraft(Provider lookup, Dialog source) {
        this.lookup = lookup;
        quest = null;
        dialog = new Dialog(source.category);
        baseline = source.save(lookup, new CompoundTag());
        dialog.readNBT(lookup, baseline.copy());
    }
    public StoryDraft(Provider lookup, Quest source) {
        this.lookup = lookup;
        dialog = null;
        quest = new Quest(source.category);
        baseline = source.save(lookup, new CompoundTag());
        quest.readNBT(lookup, baseline.copy());
        rememberType();
    }
    public boolean isQuest() { return quest != null; }
    public int id() { return isQuest() ? quest.id : dialog.id; }
    public int category() { return isQuest() ? quest.category.id : dialog.category.id; }
    public String categoryName() { return isQuest() ? quest.category.title : dialog.category.title; }
    public String title() { return isQuest() ? quest.title : dialog.title; }
    public CompoundTag snapshot() { return isQuest() ? quest.save(lookup, new CompoundTag()) : dialog.save(lookup, new CompoundTag()); }
    public boolean dirty() { return id() < 0 || !stable(snapshot()).equals(stable(baseline)); }
    public static CompoundTag stable(CompoundTag data) {
        CompoundTag copy=data.copy();
        // PlayerMail.writeNBT recomputes elapsed time and the linked quest title on every read.
        // These derived values must not make unchanged drafts dirty or cause save conflicts.
        for(String key:java.util.List.of("DialogMail","QuestMail")) {
            if(copy.contains(key,10)) {
                CompoundTag mail=copy.getCompound(key);
                mail.remove("TimePast");mail.remove("MailQuestTitle");
            }
        }
        return copy;
    }
    public void rememberType() { if (isQuest()) types.put(quest.type, quest.questInterface); }
    public void restoreType() {
        QuestInterface cached = types.get(quest.type);
        if (cached != null) quest.questInterface = cached;
        quest.questInterface.questId = quest.id;
        rememberType();
    }
    public void accept(CompoundTag saved) {
        if (isQuest()) quest.readNBT(lookup, saved.copy()); else dialog.readNBT(lookup, saved.copy());
        baseline = saved.copy();
        saving = false;
        rememberType();
    }
}
