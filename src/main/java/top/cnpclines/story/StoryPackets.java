package top.cnpclines.story;

import java.util.HashSet;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;
import noppes.npcs.CustomItems;
import noppes.npcs.CustomNpcsPermissions;
import noppes.npcs.controllers.DialogController;
import noppes.npcs.controllers.QuestController;
import noppes.npcs.controllers.data.Dialog;
import noppes.npcs.controllers.data.DialogCategory;
import noppes.npcs.controllers.data.Quest;
import noppes.npcs.controllers.data.QuestCategory;
import top.cnpclines.network.NetworkHandler;

/** Editor transport only. Persistence, IDs and gameplay remain native CNPC. */
public final class StoryPackets {
    public record Remove(boolean quest,boolean categoryOnly,int id,int token,CompoundTag expected) {
        public static void encode(Remove p,FriendlyByteBuf b) {
            b.writeBoolean(p.quest);b.writeBoolean(p.categoryOnly);b.writeInt(p.id);b.writeInt(p.token);b.writeNbt(p.expected);
        }
        public static Remove decode(FriendlyByteBuf b) {
            return new Remove(b.readBoolean(),b.readBoolean(),b.readInt(),b.readInt(),b.readNbt());
        }
        public static void handle(Remove p,Supplier<NetworkEvent.Context> context) {
            ServerPlayer player=context.get().getSender();
            if(player!=null)remove(player,p);
            context.get().setPacketHandled(true);
        }
    }

    public record Save(boolean quest, boolean categoryOnly, int category, int token,
                       CompoundTag data, CompoundTag expected) {
        public static void encode(Save p, FriendlyByteBuf b) {
            b.writeBoolean(p.quest); b.writeBoolean(p.categoryOnly);
            b.writeInt(p.category); b.writeInt(p.token); b.writeNbt(p.data); b.writeNbt(p.expected);
        }
        public static Save decode(FriendlyByteBuf b) {
            return new Save(b.readBoolean(), b.readBoolean(), b.readInt(), b.readInt(), b.readNbt(), b.readNbt());
        }
        public static void handle(Save p, Supplier<NetworkEvent.Context> context) {
            ServerPlayer player = context.get().getSender();
            if (player != null) save(player, p);
            context.get().setPacketHandled(true);
        }
    }

    public record Result(int token, boolean quest, boolean categoryOnly, int category,
                         String error, CompoundTag data) {
        public static void encode(Result p, FriendlyByteBuf b) {
            b.writeInt(p.token); b.writeBoolean(p.quest); b.writeBoolean(p.categoryOnly);
            b.writeInt(p.category); b.writeUtf(p.error, 256); b.writeNbt(p.data);
        }
        public static Result decode(FriendlyByteBuf b) {
            return new Result(b.readInt(), b.readBoolean(), b.readBoolean(), b.readInt(), b.readUtf(256), b.readNbt());
        }
        public static void handle(Result p, Supplier<NetworkEvent.Context> context) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> top.cnpclines.story.client.StoryWorkbench.receive(p));
            context.get().setPacketHandled(true);
        }
    }

    public static void register() {
        NetworkHandler.INSTANCE.messageBuilder(Save.class, 4, NetworkDirection.PLAY_TO_SERVER)
            .encoder(Save::encode).decoder(Save::decode).consumerMainThread(Save::handle).add();
        NetworkHandler.INSTANCE.messageBuilder(Result.class, 5, NetworkDirection.PLAY_TO_CLIENT)
            .encoder(Result::encode).decoder(Result::decode).consumerMainThread(Result::handle).add();
        NetworkHandler.INSTANCE.messageBuilder(Remove.class, 6, NetworkDirection.PLAY_TO_SERVER)
            .encoder(Remove::encode).decoder(Remove::decode).consumerMainThread(Remove::handle).add();
    }

    public static CompoundTag categorySnapshot(boolean quest,int id) {
        CompoundTag t=new CompoundTag();ListTag items=new ListTag();
        if(quest) {
            QuestCategory c=QuestController.instance.categories.get(id);
            if(c==null)return t;
            t.putString("Title",c.title);
            c.quests.values().stream().sorted(java.util.Comparator.comparingInt(q->q.id))
                .forEach(q->items.add(StoryDraft.stable(q.save(new CompoundTag()))));
        } else {
            DialogCategory c=DialogController.instance.categories.get(id);
            if(c==null)return t;
            t.putString("Title",c.title);
            c.dialogs.values().stream().sorted(java.util.Comparator.comparingInt(d->d.id))
                .forEach(d->items.add(StoryDraft.stable(d.save(new CompoundTag()))));
        }
        t.put("Items",items);return t;
    }

    private static void remove(ServerPlayer player,Remove p) {
        String error="";CompoundTag result=new CompoundTag();
        result.putBoolean("Removed",true);result.putInt("Id",p.id);
        try {
            if(player.getMainHandItem().getItem()!=CustomItems.wand||!CustomNpcsPermissions.hasPermission(player,
                p.quest?CustomNpcsPermissions.GLOBAL_QUEST:CustomNpcsPermissions.GLOBAL_DIALOG))error="cnpclines.story.denied";
            else if(p.expected==null||p.id<0)error="cnpclines.story.invalid";
            else {
                CompoundTag current=p.categoryOnly?categorySnapshot(p.quest,p.id):p.quest
                    ?QuestController.instance.get(p.id)==null?new CompoundTag():QuestController.instance.get(p.id).save(new CompoundTag())
                    :DialogController.instance.get(p.id)==null?new CompoundTag():DialogController.instance.get(p.id).save(new CompoundTag());
                if(current.isEmpty())error="cnpclines.story.missing";
                else if(!StoryDraft.stable(current).equals(StoryDraft.stable(p.expected)))error="cnpclines.story.conflict";
                else if(p.quest) {
                    if(p.categoryOnly) {
                        QuestCategory c=QuestController.instance.categories.get(p.id);
                        for(Quest q:java.util.List.copyOf(c.quests.values())) {
                            QuestController.instance.removeQuest(q);
                            if(QuestController.instance.get(q.id)!=null)throw new IllegalStateException("remove quest");
                        }
                        QuestController.instance.removeCategory(p.id);
                        if(QuestController.instance.categories.containsKey(p.id))throw new IllegalStateException("remove category");
                    } else {
                        QuestController.instance.removeQuest(QuestController.instance.get(p.id));
                        if(QuestController.instance.get(p.id)!=null)throw new IllegalStateException("remove quest");
                    }
                } else {
                    if(p.categoryOnly) {
                        DialogCategory c=DialogController.instance.categories.get(p.id);
                        for(Dialog d:java.util.List.copyOf(c.dialogs.values())) {
                            DialogController.instance.removeDialog(d);
                            if(DialogController.instance.get(d.id)!=null)throw new IllegalStateException("remove dialog");
                        }
                        DialogController.instance.removeCategory(p.id);
                        if(DialogController.instance.categories.containsKey(p.id))throw new IllegalStateException("remove category");
                    } else {
                        DialogController.instance.removeDialog(DialogController.instance.get(p.id));
                        if(DialogController.instance.get(p.id)!=null)throw new IllegalStateException("remove dialog");
                    }
                }
            }
        } catch(RuntimeException e){error="cnpclines.story.remove_failed";}
        NetworkHandler.INSTANCE.send(PacketDistributor.PLAYER.with(()->player),
            new Result(p.token,p.quest,p.categoryOnly,p.id,error,result));
    }

    private static void save(ServerPlayer player, Save p) {
        String error = "";
        CompoundTag result = new CompoundTag();
        int categoryId = p.category;
        try {
            if (player.getMainHandItem().getItem() != CustomItems.wand
                || !CustomNpcsPermissions.hasPermission(player, p.quest
                    ? CustomNpcsPermissions.GLOBAL_QUEST : CustomNpcsPermissions.GLOBAL_DIALOG)) {
                error = "cnpclines.story.denied";
            } else if (p.data == null || p.expected == null || p.data.size() > 256
                || p.data.getString(p.categoryOnly || p.quest ? "Title" : "DialogTitle").isBlank()) {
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
                    result.putString("Title", cat.title);
                } else {
                    DialogCategory cat = new DialogCategory();
                    if(p.category>=0){cat.id=p.category;cat.dialogs.putAll(DialogController.instance.categories.get(p.category).dialogs);}
                    cat.title = p.data.getString("Title");
                    DialogController.instance.saveCategory(cat);
                    if(DialogController.instance.categories.get(cat.id)!=cat)throw new IllegalStateException("save category");
                    cat.dialogs.values().forEach(d->d.category.title=cat.title);
                    categoryId = cat.id;
                    result.putString("Title", cat.title);
                }
            } else if (p.quest) {
                QuestCategory cat = QuestController.instance.categories.get(p.category);
                Quest old = QuestController.instance.get(p.data.getInt("Id"));
                if (cat == null || (p.data.getInt("Id") >= 0 && (old == null || old.category.id != cat.id))) {
                    error = "cnpclines.story.missing";
                } else if (old != null && !StoryDraft.stable(old.save(new CompoundTag())).equals(StoryDraft.stable(p.expected))) {
                    error = "cnpclines.story.conflict";
                } else {
                    Quest q = new Quest(cat);
                    // Let native / CNPCPlus setType resolve supported types; no copied type range.
                    q.questInterface = null;
                    q.readNBT(p.data);
                    QuestController.instance.saveQuest(cat, q);
                    // Native save allocates the ID without updating the live progress interface.
                    q.questInterface.questId = q.id;
                    result = q.save(new CompoundTag());
                }
            } else {
                DialogCategory cat = DialogController.instance.categories.get(p.category);
                Dialog old = DialogController.instance.get(p.data.getInt("DialogId"));
                if (cat == null || (p.data.getInt("DialogId") >= 0 && (old == null || old.category.id != cat.id))) {
                    error = "cnpclines.story.missing";
                } else if (old != null && !StoryDraft.stable(old.save(new CompoundTag())).equals(StoryDraft.stable(p.expected))) {
                    error = "cnpclines.story.conflict";
                } else {
                    ListTag options = p.data.getList("Options", 10);
                    var slots = new HashSet<Integer>();
                    for (int i = 0; i < options.size(); i++) {
                        int slot = options.getCompound(i).getInt("OptionSlot");
                        if (slot < 0 || slot >= 6 || !slots.add(slot)) throw new IllegalArgumentException("slot");
                        int type = options.getCompound(i).getCompound("Option").getInt("OptionType");
                        if (type < 0 || type > 4) throw new IllegalArgumentException("option type");
                    }
                    Dialog d = new Dialog(cat);
                    d.readNBT(p.data);
                    DialogController.instance.saveDialog(cat, d);
                    result = d.save(new CompoundTag());
                }
            }
        } catch (RuntimeException e) {
            error = "cnpclines.story.invalid";
        }
        NetworkHandler.INSTANCE.send(PacketDistributor.PLAYER.with(() -> player),
            new Result(p.token, p.quest, p.categoryOnly, categoryId, error, result));
    }

    private StoryPackets() {}
}
