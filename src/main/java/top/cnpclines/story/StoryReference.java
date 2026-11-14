package top.cnpclines.story;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import noppes.npcs.controllers.data.DialogOption;
import noppes.npcs.quests.QuestDialog;
import top.cnpclines.story.StoryGraph.Relation;

/** An editable reference to one existing native field, not a gameplay relation engine. */
public final class StoryReference {
public final Relation relation; public final int slot; public final boolean questTarget;
public StoryReference(Relation relation,int slot,boolean questTarget) {this.relation=relation;this.slot=slot;this.questTarget=questTarget;}
public Relation relation(){return relation;} public int slot(){return slot;} public boolean questTarget(){return questTarget;}
@Override public boolean equals(Object obj){if(this==obj)return true;if(!(obj instanceof StoryReference))return false;StoryReference other=(StoryReference)obj;return java.util.Objects.equals(this.relation,other.relation) && this.slot==other.slot && this.questTarget==other.questTarget;}
@Override public int hashCode(){return java.util.Objects.hash(relation,slot,questTarget);}
    /** Only the referenced ID and its native mode; editing a title must keep a pending link. */
    public NBTTagCompound state(NBTTagCompound data) {
        NBTTagCompound result=new NBTTagCompound();int id=-1,mode=0;
        switch(relation) {case HOOK: {id=data.getInteger("DialogQuest"); break;}
case NEXT: {id=data.getInteger("NextQuestId"); break;}
case CONDITION: {
                checkSlot(4);String key="Availability"+(questTarget?"Quest":"Dialog")+(slot==0?"":slot+1);
                id=data.getInteger(key+"Id");mode=data.getInteger(key);
             break;}
case JUMP: {
                checkSlot(6);NBTTagList options=data.getTagList("Options",10);
                for(int i=0;i<options.tagCount();i++)if(options.getCompoundTagAt(i).getInteger("OptionSlot")==slot) {
                    NBTTagCompound option=options.getCompoundTagAt(i).getCompoundTag("Option");id=option.getInteger("Dialog");mode=option.getInteger("OptionType");
                }
                if(mode!=1)id=-1;
             break;}
case TARGET: {
                checkSlot(3);NBTTagList targets=data.getTagList("QuestDialogs",10);
                for(int i=0;i<targets.tagCount();i++)if(targets.getCompoundTagAt(i).getInteger("Slot")==slot)id=targets.getCompoundTagAt(i).getInteger("Integer");
             break;}
}
        result.setInteger("Id",id);result.setInteger("Mode",mode);return result;
    }
    public void write(NBTTagCompound data,int id) {
        switch(relation) {case HOOK: {data.setInteger("DialogQuest",id); break;}
case NEXT: {data.setInteger("NextQuestId",id); break;}
case CONDITION: {
                checkSlot(4);
                String key="Availability"+(questTarget?"Quest":"Dialog")+(slot==0?"":slot+1);
                data.setInteger(key+"Id",id);
                if(id<0&&id>-1000)data.setInteger(key,0);
                else if(data.getInteger(key)==0)data.setInteger(key,1);
             break;}
case JUMP: {
                checkSlot(6);NBTTagList options=data.getTagList("Options",10);NBTTagCompound entry=null;
                for(int i=0;i<options.tagCount();i++)if(options.getCompoundTagAt(i).getInteger("OptionSlot")==slot)entry=options.getCompoundTagAt(i);
                if(entry==null){entry=new NBTTagCompound();entry.setInteger("OptionSlot",slot);options.appendTag(entry);}
                NBTTagCompound option=entry.getCompoundTag("Option");option.setInteger("Dialog",id);option.setInteger("OptionType",id<0&&id>-1000?0:1);
                entry.setTag("Option",option);data.setTag("Options",options);
             break;}
case TARGET: {
                checkSlot(3);NBTTagList targets=data.getTagList("QuestDialogs",10);
                for(int i=targets.tagCount()-1;i>=0;i--)if(targets.getCompoundTagAt(i).getInteger("Slot")==slot)targets.removeTag(i);
                if(id>=0||id<=-1000){NBTTagCompound target=new NBTTagCompound();target.setInteger("Slot",slot);target.setInteger("Integer",id);targets.appendTag(target);}
                data.setTag("QuestDialogs",targets);
             break;}
}
    }
    public void apply(StoryDraft draft,int id) {
        if(id < -1)throw new IllegalArgumentException("Local draft IDs cannot be written to native resources");
        switch(relation) {case HOOK: {draft.dialog.quest=id; break;}
case NEXT: {draft.quest.nextQuestid=id;draft.quest.nextQuestTitle=id<0?"":noppes.npcs.controllers.QuestController.instance.quests.get(id)==null?"":noppes.npcs.controllers.QuestController.instance.quests.get(id).title; break;}
case JUMP: {
                checkSlot(6);DialogOption o=draft.dialog.options.computeIfAbsent(slot,k->new DialogOption());
                o.slot=slot;o.optionType=id<0?0:1;o.dialogId=id;
             break;}
case TARGET: {
                checkSlot(3);
                if(!(draft.quest.questInterface instanceof QuestDialog))throw new IllegalArgumentException("Not a native dialog task");
                QuestDialog q=(QuestDialog)draft.quest.questInterface;
                if(id<0)q.dialogs.remove(slot);else q.dialogs.put(slot,id);
             break;}
case CONDITION: {
                NBTTagCompound t=draft.dialog.availability.writeToNBT(new NBTTagCompound());write(t,id);draft.dialog.availability.readFromNBT(t);
             break;}
}
    }
    private void checkSlot(int limit){if(slot<0||slot>=limit)throw new IllegalArgumentException("Native slot limit");}
}
