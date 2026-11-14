package top.cnpclines.story;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import noppes.npcs.controllers.data.DialogOption;
import noppes.npcs.quests.QuestDialog;
import top.cnpclines.story.StoryGraph.Relation;

/** An editable reference to one existing native field, not a gameplay relation engine. */
public record StoryReference(Relation relation,int slot,boolean questTarget) {
    /** Only the referenced ID and its native mode; editing a title must keep a pending link. */
    public CompoundTag state(CompoundTag data) {
        CompoundTag result=new CompoundTag();int id=-1,mode=0;
        switch(relation) {
            case HOOK -> id=data.getInt("DialogQuest");
            case NEXT -> id=data.getInt("NextQuestId");
            case CONDITION -> {
                checkSlot(4);String key="Availability"+(questTarget?"Quest":"Dialog")+(slot==0?"":slot+1);
                id=data.getInt(key+"Id");mode=data.getInt(key);
            }
            case JUMP -> {
                checkSlot(6);var options=data.getList("Options",10);
                for(int i=0;i<options.size();i++)if(options.getCompound(i).getInt("OptionSlot")==slot) {
                    var option=options.getCompound(i).getCompound("Option");id=option.getInt("Dialog");mode=option.getInt("OptionType");
                }
                if(mode!=1)id=-1;
            }
            case TARGET -> {
                checkSlot(3);var targets=data.getList("QuestDialogs",10);
                for(int i=0;i<targets.size();i++)if(targets.getCompound(i).getInt("Slot")==slot)id=targets.getCompound(i).getInt("Integer");
            }
        }
        result.putInt("Id",id);result.putInt("Mode",mode);return result;
    }
    public void write(CompoundTag data,int id) {
        switch(relation) {
            case HOOK -> data.putInt("DialogQuest",id);
            case NEXT -> data.putInt("NextQuestId",id);
            case CONDITION -> {
                checkSlot(4);
                String key="Availability"+(questTarget?"Quest":"Dialog")+(slot==0?"":slot+1);
                data.putInt(key+"Id",id);
                if(id<0&&id>-1000)data.putInt(key,0);
                else if(data.getInt(key)==0)data.putInt(key,1);
            }
            case JUMP -> {
                checkSlot(6);ListTag options=data.getList("Options",10);CompoundTag entry=null;
                for(int i=0;i<options.size();i++)if(options.getCompound(i).getInt("OptionSlot")==slot)entry=options.getCompound(i);
                if(entry==null){entry=new CompoundTag();entry.putInt("OptionSlot",slot);options.add(entry);}
                CompoundTag option=entry.getCompound("Option");option.putInt("Dialog",id);option.putInt("OptionType",id<0&&id>-1000?0:1);
                entry.put("Option",option);data.put("Options",options);
            }
            case TARGET -> {
                checkSlot(3);ListTag targets=data.getList("QuestDialogs",10);
                for(int i=targets.size()-1;i>=0;i--)if(targets.getCompound(i).getInt("Slot")==slot)targets.remove(i);
                if(id>=0||id<=-1000){CompoundTag target=new CompoundTag();target.putInt("Slot",slot);target.putInt("Integer",id);targets.add(target);}
                data.put("QuestDialogs",targets);
            }
        }
    }
    public void apply(StoryDraft draft,int id) {
        if(id < -1)throw new IllegalArgumentException("Local draft IDs cannot be written to native resources");
        switch(relation) {
            case HOOK -> draft.dialog.quest=id;
            case NEXT -> draft.quest.nextQuestid=id;
            case JUMP -> {
                checkSlot(6);DialogOption o=draft.dialog.options.computeIfAbsent(slot,k->new DialogOption());
                o.slot=slot;o.optionType=id<0?0:1;o.dialogId=id;
            }
            case TARGET -> {
                checkSlot(3);
                if(!(draft.quest.questInterface instanceof QuestDialog q))throw new IllegalArgumentException("Not a native dialog task");
                if(id<0)q.dialogs.remove(slot);else q.dialogs.put(slot,id);
            }
            case CONDITION -> {
                CompoundTag t=draft.dialog.availability.save(draft.lookup,new CompoundTag());write(t,id);draft.dialog.availability.load(draft.lookup,t);
            }
        }
    }
    private void checkSlot(int limit){if(slot<0||slot>=limit)throw new IllegalArgumentException("Native slot limit");}
}
