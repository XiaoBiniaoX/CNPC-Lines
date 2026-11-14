package top.cnpclines.story;

import java.util.HashSet;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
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
    public record Remove(boolean quest,boolean categoryOnly,int id,int token,CompoundTag expected) implements CustomPacketPayload {
        public static final Type<Remove> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("cnpclines", "story_remove"));
        public static final StreamCodec<FriendlyByteBuf, Remove> STREAM_CODEC = StreamCodec.of((buf, msg) -> encode(msg, buf), Remove::decode);
        @Override public Type<Remove> type() { return TYPE; }
        public static void encode(Remove p,FriendlyByteBuf b) {
            b.writeBoolean(p.quest);b.writeBoolean(p.categoryOnly);b.writeInt(p.id);b.writeInt(p.token);b.writeNbt(p.expected);
        }
        public static Remove decode(FriendlyByteBuf b) {
            return new Remove(b.readBoolean(),b.readBoolean(),b.readInt(),b.readInt(),b.readNbt());
        }
        public static void handle(Remove p, IPayloadContext context) {
            context.enqueueWork(() -> { if(context.player() instanceof ServerPlayer player)remove(player,p); });
        }
    }

    public record Save(boolean quest, boolean categoryOnly, int category, int token,
                       CompoundTag data, CompoundTag expected) implements CustomPacketPayload {
        public static final Type<Save> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("cnpclines", "story_save"));
        public static final StreamCodec<FriendlyByteBuf, Save> STREAM_CODEC = StreamCodec.of((buf, msg) -> encode(msg, buf), Save::decode);
        @Override public Type<Save> type() { return TYPE; }
        public static void encode(Save p, FriendlyByteBuf b) {
            b.writeBoolean(p.quest); b.writeBoolean(p.categoryOnly);
            b.writeInt(p.category); b.writeInt(p.token); b.writeNbt(p.data); b.writeNbt(p.expected);
        }
        public static Save decode(FriendlyByteBuf b) {
            return new Save(b.readBoolean(), b.readBoolean(), b.readInt(), b.readInt(), b.readNbt(), b.readNbt());
        }
        public static void handle(Save p, IPayloadContext context) {
            context.enqueueWork(() -> { if(context.player() instanceof ServerPlayer player)save(player,p); });
        }
    }

    public record Result(int token, boolean quest, boolean categoryOnly, int category,
                         String error, CompoundTag data) implements CustomPacketPayload {
        public static final Type<Result> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("cnpclines", "story_result"));
        public static final StreamCodec<FriendlyByteBuf, Result> STREAM_CODEC = StreamCodec.of((buf, msg) -> encode(msg, buf), Result::decode);
        @Override public Type<Result> type() { return TYPE; }
        public static void encode(Result p, FriendlyByteBuf b) {
            b.writeInt(p.token); b.writeBoolean(p.quest); b.writeBoolean(p.categoryOnly);
            b.writeInt(p.category); b.writeUtf(p.error, 256); b.writeNbt(p.data);
        }
        public static Result decode(FriendlyByteBuf b) {
            return new Result(b.readInt(), b.readBoolean(), b.readBoolean(), b.readInt(), b.readUtf(256), b.readNbt());
        }
        public static void handle(Result p, IPayloadContext context) {
            context.enqueueWork(() -> NetworkHandler.storyResult.accept(p));
        }
    }

    public static void register(PayloadRegistrar registrar) {
        registrar.playToServer(Save.TYPE, Save.STREAM_CODEC, Save::handle);
        registrar.playToClient(Result.TYPE, Result.STREAM_CODEC, Result::handle);
        registrar.playToServer(Remove.TYPE, Remove.STREAM_CODEC, Remove::handle);
    }

    public static CompoundTag categorySnapshot(Provider lookup,boolean quest,int id) {
        CompoundTag t=new CompoundTag();ListTag items=new ListTag();
        if(quest) {
            QuestCategory c=QuestController.instance.categories.get(id);
            if(c==null)return t;
            t.putString("Title",c.title);
            c.quests.values().stream().sorted(java.util.Comparator.comparingInt(q->q.id))
                .forEach(q->items.add(StoryDraft.stable(q.save(lookup,new CompoundTag()))));
        } else {
            DialogCategory c=DialogController.instance.categories.get(id);
            if(c==null)return t;
            t.putString("Title",c.title);
            c.dialogs.values().stream().sorted(java.util.Comparator.comparingInt(d->d.id))
                .forEach(d->items.add(StoryDraft.stable(d.save(lookup,new CompoundTag()))));
        }
        t.put("Items",items);return t;
    }

    private static void remove(ServerPlayer player,Remove p) {
        Provider lookup=player.registryAccess();
        String error="";CompoundTag result=new CompoundTag();
        result.putBoolean("Removed",true);result.putInt("Id",p.id);
        try {
            if(player.getMainHandItem().getItem()!=CustomItems.wand||!CustomNpcsPermissions.hasPermission(player,
                p.quest?CustomNpcsPermissions.GLOBAL_QUEST:CustomNpcsPermissions.GLOBAL_DIALOG))error="cnpclines.story.denied";
            else if(p.expected==null||p.id<0)error="cnpclines.story.invalid";
            else {
                CompoundTag current=p.categoryOnly?categorySnapshot(lookup,p.quest,p.id):p.quest
                    ?QuestController.instance.get(p.id)==null?new CompoundTag():QuestController.instance.get(p.id).save(lookup,new CompoundTag())
                    :DialogController.instance.get(p.id)==null?new CompoundTag():DialogController.instance.get(p.id).save(lookup,new CompoundTag());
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
        PacketDistributor.sendToPlayer(player,
            new Result(p.token,p.quest,p.categoryOnly,p.id,error,result));
    }

    private static void save(ServerPlayer player, Save p) {
        Provider lookup=player.registryAccess();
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
            } else if(p.categoryOnly&&p.category>=0&&categorySnapshot(lookup,p.quest,p.category).isEmpty()) {
                error="cnpclines.story.missing";
            } else if(p.categoryOnly&&p.category>=0&&!categorySnapshot(lookup,p.quest,p.category).equals(p.expected)) {
                error="cnpclines.story.conflict";
            } else if (p.categoryOnly) {
                if (p.quest) {
                    QuestCategory cat = new QuestCategory();
                    if(p.category>=0){cat.id=p.category;cat.quests.putAll(QuestController.instance.categories.get(p.category).quests);}
                    cat.title = p.data.getString("Title");
                    QuestController.instance.saveCategory(lookup,cat);
                    if(QuestController.instance.categories.get(cat.id)!=cat)throw new IllegalStateException("save category");
                    cat.quests.values().forEach(q->q.category.title=cat.title);
                    categoryId = cat.id;
                    result.putString("Title", cat.title);
                } else {
                    DialogCategory cat = new DialogCategory();
                    if(p.category>=0){cat.id=p.category;cat.dialogs.putAll(DialogController.instance.categories.get(p.category).dialogs);}
                    cat.title = p.data.getString("Title");
                    DialogController.instance.saveCategory(lookup,cat);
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
                } else if (old != null && !StoryDraft.stable(old.save(lookup,new CompoundTag())).equals(StoryDraft.stable(p.expected))) {
                    error = "cnpclines.story.conflict";
                } else {
                    Quest q = new Quest(cat);
                    // Let native / CNPCPlus setType resolve supported types; no copied type range.
                    q.questInterface = null;
                    q.readNBT(lookup,p.data);
                    QuestController.instance.saveQuest(lookup,cat,q);
                    // Native save allocates the ID without updating the live progress interface.
                    q.questInterface.questId = q.id;
                    result = q.save(lookup,new CompoundTag());
                }
            } else {
                DialogCategory cat = DialogController.instance.categories.get(p.category);
                Dialog old = DialogController.instance.get(p.data.getInt("DialogId"));
                if (cat == null || (p.data.getInt("DialogId") >= 0 && (old == null || old.category.id != cat.id))) {
                    error = "cnpclines.story.missing";
                } else if (old != null && !StoryDraft.stable(old.save(lookup,new CompoundTag())).equals(StoryDraft.stable(p.expected))) {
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
                    d.readNBT(lookup,p.data);
                    DialogController.instance.saveDialog(lookup,cat,d);
                    result = d.save(lookup,new CompoundTag());
                }
            }
        } catch (RuntimeException e) {
            error = "cnpclines.story.invalid";
        }
        PacketDistributor.sendToPlayer(player,
            new Result(p.token, p.quest, p.categoryOnly, categoryId, error, result));
    }

    private StoryPackets() {}
}
