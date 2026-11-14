package top.cnpclines.story;
import java.util.HashSet;
import net.minecraft.nbt.*;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.*;
import net.minecraftforge.fml.relauncher.Side;
import io.netty.buffer.ByteBuf;
import noppes.npcs.CustomItems;
import noppes.npcs.CustomNpcsPermissions;
import noppes.npcs.controllers.*;
import noppes.npcs.controllers.data.*;
import top.cnpclines.network.NetworkHandler;

/** Editor transport. Gameplay, IDs and persistence remain native CNPC. */
public final class StoryPackets {
public static final class Remove implements IMessage {
private boolean quest; private boolean categoryOnly; private int id; private int token; private NBTTagCompound expected;
public Remove(){}
public Remove(boolean quest,boolean categoryOnly,int id,int token,NBTTagCompound expected){this.quest=quest;this.categoryOnly=categoryOnly;this.id=id;this.token=token;this.expected=expected;}
public boolean quest(){return quest;} public boolean categoryOnly(){return categoryOnly;} public int id(){return id;} public int token(){return token;} public NBTTagCompound expected(){return expected;}
@Override public void fromBytes(ByteBuf b){quest=b.readBoolean();categoryOnly=b.readBoolean();id=b.readInt();token=b.readInt();expected=ByteBufUtils.readTag(b);}
@Override public void toBytes(ByteBuf b){b.writeBoolean(quest);b.writeBoolean(categoryOnly);b.writeInt(id);b.writeInt(token);ByteBufUtils.writeTag(b,expected);}
public static final class Handler implements IMessageHandler<Remove,IMessage>{public IMessage onMessage(Remove p,MessageContext c){EntityPlayerMP player=c.getServerHandler().player;player.getServerWorld().addScheduledTask(()->remove(player,p));return null;}}
}
public static final class Save implements IMessage {
private boolean quest; private boolean categoryOnly; private int category; private int token; private NBTTagCompound data; private NBTTagCompound expected;
public Save(){}
public Save(boolean quest,boolean categoryOnly,int category,int token,NBTTagCompound data,NBTTagCompound expected){this.quest=quest;this.categoryOnly=categoryOnly;this.category=category;this.token=token;this.data=data;this.expected=expected;}
public boolean quest(){return quest;} public boolean categoryOnly(){return categoryOnly;} public int category(){return category;} public int token(){return token;} public NBTTagCompound data(){return data;} public NBTTagCompound expected(){return expected;}
@Override public void fromBytes(ByteBuf b){quest=b.readBoolean();categoryOnly=b.readBoolean();category=b.readInt();token=b.readInt();data=ByteBufUtils.readTag(b);expected=ByteBufUtils.readTag(b);}
@Override public void toBytes(ByteBuf b){b.writeBoolean(quest);b.writeBoolean(categoryOnly);b.writeInt(category);b.writeInt(token);ByteBufUtils.writeTag(b,data);ByteBufUtils.writeTag(b,expected);}
public static final class Handler implements IMessageHandler<Save,IMessage>{public IMessage onMessage(Save p,MessageContext c){EntityPlayerMP player=c.getServerHandler().player;player.getServerWorld().addScheduledTask(()->save(player,p));return null;}}
}
public static final class Result implements IMessage {
private int token; private boolean quest; private boolean categoryOnly; private int category; private String error; private NBTTagCompound data;
public Result(){}
public Result(int token,boolean quest,boolean categoryOnly,int category,String error,NBTTagCompound data){this.token=token;this.quest=quest;this.categoryOnly=categoryOnly;this.category=category;this.error=error;this.data=data;}
public int token(){return token;} public boolean quest(){return quest;} public boolean categoryOnly(){return categoryOnly;} public int category(){return category;} public String error(){return error;} public NBTTagCompound data(){return data;}
@Override public void fromBytes(ByteBuf b){token=b.readInt();quest=b.readBoolean();categoryOnly=b.readBoolean();category=b.readInt();error=ByteBufUtils.readUTF8String(b);data=ByteBufUtils.readTag(b);}
@Override public void toBytes(ByteBuf b){b.writeInt(token);b.writeBoolean(quest);b.writeBoolean(categoryOnly);b.writeInt(category);ByteBufUtils.writeUTF8String(b,error);ByteBufUtils.writeTag(b,data);}
public static final class Handler implements IMessageHandler<Result,IMessage>{public IMessage onMessage(Result p,MessageContext c){NetworkHandler.storyResult.accept(p);return null;}}
}
public static void register(){NetworkHandler.INSTANCE.registerMessage(Save.Handler.class,Save.class,4,Side.SERVER);NetworkHandler.INSTANCE.registerMessage(Result.Handler.class,Result.class,5,Side.CLIENT);NetworkHandler.INSTANCE.registerMessage(Remove.Handler.class,Remove.class,6,Side.SERVER);}
    public static NBTTagCompound categorySnapshot(boolean quest,int id) {
        NBTTagCompound t=new NBTTagCompound();NBTTagList items=new NBTTagList();
        if(quest) {
            QuestCategory c=QuestController.instance.categories.get(id);
            if(c==null)return t;
            t.setString("Title",c.title);
            c.quests.values().stream().sorted(java.util.Comparator.comparingInt(q->q.id))
                .forEach(q->items.appendTag(StoryDraft.stable(q.writeToNBT(new NBTTagCompound()))));
        } else {
            DialogCategory c=DialogController.instance.categories.get(id);
            if(c==null)return t;
            t.setString("Title",c.title);
            c.dialogs.values().stream().sorted(java.util.Comparator.comparingInt(d->d.id))
                .forEach(d->items.appendTag(StoryDraft.stable(d.writeToNBT(new NBTTagCompound()))));
        }
        t.setTag("Items",items);return t;
    }

    private static void remove(EntityPlayerMP player,Remove p) {
        String error="";NBTTagCompound result=new NBTTagCompound();
        result.setBoolean("Removed",true);result.setInteger("Id",p.id);
        try {
            if(player.getHeldItemMainhand().getItem()!=CustomItems.wand||!CustomNpcsPermissions.hasPermission(player,
                p.quest?CustomNpcsPermissions.GLOBAL_QUEST:CustomNpcsPermissions.GLOBAL_DIALOG))error="cnpclines.story.denied";
            else if(p.expected==null||p.id<0)error="cnpclines.story.invalid";
            else {
                NBTTagCompound current=p.categoryOnly?categorySnapshot(p.quest,p.id):p.quest
                    ?QuestController.instance.quests.get(p.id)==null?new NBTTagCompound():QuestController.instance.quests.get(p.id).writeToNBT(new NBTTagCompound())
                    :DialogController.instance.dialogs.get(p.id)==null?new NBTTagCompound():DialogController.instance.dialogs.get(p.id).writeToNBT(new NBTTagCompound());
                if(current.isEmpty())error="cnpclines.story.missing";
                else if(!StoryDraft.stable(current).equals(StoryDraft.stable(p.expected)))error="cnpclines.story.conflict";
                else if(p.quest) {
                    if(p.categoryOnly) {
                        QuestCategory c=QuestController.instance.categories.get(p.id);
                        for(Quest q:new java.util.ArrayList<>(c.quests.values())) {
                            QuestController.instance.removeQuest(q);
                            if(QuestController.instance.quests.get(q.id)!=null)throw new IllegalStateException("remove quest");
                        }
                        QuestController.instance.removeCategory(p.id);
                        if(QuestController.instance.categories.containsKey(p.id))throw new IllegalStateException("remove category");
                    } else {
                        QuestController.instance.removeQuest(QuestController.instance.quests.get(p.id));
                        if(QuestController.instance.quests.get(p.id)!=null)throw new IllegalStateException("remove quest");
                    }
                } else {
                    if(p.categoryOnly) {
                        DialogCategory c=DialogController.instance.categories.get(p.id);
                        for(Dialog d:new java.util.ArrayList<>(c.dialogs.values())) {
                            DialogController.instance.removeDialog(d);
                            if(DialogController.instance.dialogs.get(d.id)!=null)throw new IllegalStateException("remove dialog");
                        }
                        DialogController.instance.removeCategory(p.id);
                        if(DialogController.instance.categories.containsKey(p.id))throw new IllegalStateException("remove category");
                    } else {
                        DialogController.instance.removeDialog(DialogController.instance.dialogs.get(p.id));
                        if(DialogController.instance.dialogs.get(p.id)!=null)throw new IllegalStateException("remove dialog");
                    }
                }
            }
        } catch(RuntimeException e){error="cnpclines.story.remove_failed";}
        NetworkHandler.INSTANCE.sendTo(new Result(p.token,p.quest,p.categoryOnly,p.id,error,result),player);
    }

    private static void save(EntityPlayerMP player, Save p) {
        String error = "";
        NBTTagCompound result = new NBTTagCompound();
        int categoryId = p.category;
        try {
            if (player.getHeldItemMainhand().getItem() != CustomItems.wand
                || !CustomNpcsPermissions.hasPermission(player, p.quest
                    ? CustomNpcsPermissions.GLOBAL_QUEST : CustomNpcsPermissions.GLOBAL_DIALOG)) {
                error = "cnpclines.story.denied";
            } else if (p.data == null || p.expected == null || p.data.getSize() > 256
                || p.data.getString(p.categoryOnly || p.quest ? "Title" : "DialogTitle").codePoints().allMatch(Character::isWhitespace)) {
                error = "cnpclines.story.invalid";
            } else if(p.categoryOnly&&p.category>=0&&categorySnapshot(p.quest,p.category).isEmpty()) {
                error="cnpclines.story.missing";
            } else if(p.categoryOnly&&p.category>=0&&!categorySnapshot(p.quest,p.category).equals(p.expected)) {
                error="cnpclines.story.conflict";
            } else if (p.categoryOnly) {
                if (p.quest) {
                    QuestCategory cat = new QuestCategory();
                    if(p.category>=0){cat.id=p.category;cat.quests.putAll(QuestController.instance.categories.get(p.category).quests);}
                    cat.title = p.data.getString("Title");
                    QuestController.instance.saveCategory(cat);
                    if(QuestController.instance.categories.get(cat.id)!=cat)throw new IllegalStateException("save category");
                    cat.quests.values().forEach(q->q.category.title=cat.title);
                    categoryId = cat.id;
                    result.setString("Title", cat.title);
                } else {
                    DialogCategory cat = new DialogCategory();
                    if(p.category>=0){cat.id=p.category;cat.dialogs.putAll(DialogController.instance.categories.get(p.category).dialogs);}
                    cat.title = p.data.getString("Title");
                    DialogController.instance.saveCategory(cat);
                    if(DialogController.instance.categories.get(cat.id)!=cat)throw new IllegalStateException("save category");
                    cat.dialogs.values().forEach(d->d.category.title=cat.title);
                    categoryId = cat.id;
                    result.setString("Title", cat.title);
                }
            } else if (p.quest) {
                QuestCategory cat = QuestController.instance.categories.get(p.category);
                Quest old = QuestController.instance.quests.get(p.data.getInteger("Id"));
                if (cat == null || (p.data.getInteger("Id") >= 0 && (old == null || old.category.id != cat.id))) {
                    error = "cnpclines.story.missing";
                } else if (old != null && !StoryDraft.stable(old.writeToNBT(new NBTTagCompound())).equals(StoryDraft.stable(p.expected))) {
                    error = "cnpclines.story.conflict";
                } else {
                    Quest q = new Quest(cat);
                    // Let native / CNPCPlus setType resolve supported types; no copied type range.
                    q.questInterface = null;
                    q.readNBT(p.data);
                    QuestController.instance.saveQuest(cat, q);
                    // Native save allocates the ID without updating the live progress interface.
                    q.questInterface.questId = q.id;
                    result = q.writeToNBT(new NBTTagCompound());
                }
            } else {
                DialogCategory cat = DialogController.instance.categories.get(p.category);
                Dialog old = DialogController.instance.dialogs.get(p.data.getInteger("DialogId"));
                if (cat == null || (p.data.getInteger("DialogId") >= 0 && (old == null || old.category.id != cat.id))) {
                    error = "cnpclines.story.missing";
                } else if (old != null && !StoryDraft.stable(old.writeToNBT(new NBTTagCompound())).equals(StoryDraft.stable(p.expected))) {
                    error = "cnpclines.story.conflict";
                } else {
                    NBTTagList options = p.data.getTagList("Options", 10);
                    HashSet<Integer> slots = new HashSet<Integer>();
                    for (int i = 0; i < options.tagCount(); i++) {
                        int slot = options.getCompoundTagAt(i).getInteger("OptionSlot");
                        if (slot < 0 || slot >= 6 || !slots.add(slot)) throw new IllegalArgumentException("slot");
                        int type = options.getCompoundTagAt(i).getCompoundTag("Option").getInteger("OptionType");
                        if (type < 0 || type > 4) throw new IllegalArgumentException("option type");
                    }
                    Dialog d = new Dialog(cat);
                    d.readNBT(p.data);
                    DialogController.instance.saveDialog(cat, d);
                    result = d.writeToNBT(new NBTTagCompound());
                }
            }
        } catch (RuntimeException e) {
            error = "cnpclines.story.invalid";
        }
        NetworkHandler.INSTANCE.sendTo(new Result(p.token, p.quest, p.categoryOnly, categoryId, error, result),player);
    }

    private StoryPackets() {}
}
