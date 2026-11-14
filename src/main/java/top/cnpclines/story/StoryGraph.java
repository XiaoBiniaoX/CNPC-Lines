package top.cnpclines.story;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;

/** Native references and presentation diagnostics; no quest execution logic. */
public final class StoryGraph {
    public record Key(boolean quest, int id) {}
    public record Resource(Key key, String category, String title, CompoundTag data) {}
    public enum Relation {
        JUMP(0xFF26777D, false), HOOK(0xFF997329, false),
        CONDITION(0xFF856388, true), TARGET(0xFF396998, true), NEXT(0xFF9B592E, false);
        public final int color;
        public final boolean dashed;
        Relation(int color, boolean dashed) { this.color = color; this.dashed = dashed; }
        public String key() { return "cnpclines.story.relation." + name().toLowerCase(java.util.Locale.ROOT); }
    }
    public record Edge(Key from, Key to, Relation relation, int slot) {}
    public record Diagnostic(Key key, String message, Key target) {}
    public final Map<Key, Resource> resources = new java.util.LinkedHashMap<>();
    public final List<Edge> edges = new ArrayList<>();

    public StoryGraph(Collection<Resource> source) {
        source.forEach(r -> resources.put(r.key, r));
        for (Resource r : source) {
            CompoundTag t = r.data;
            if (r.key.quest) {
                add(r.key, true, t.getInt("NextQuestId"), Relation.NEXT, -1);
                // Serialized native target list, never a task-type number or copied type catalog.
                var targets = t.getList("QuestDialogs", 10);
                for (int i = 0; i < targets.size(); i++) {
                    CompoundTag target = targets.getCompound(i);
                    add(r.key, false, target.getInt("Integer"), Relation.TARGET, target.getInt("Slot"));
                }
            } else {
                add(r.key, true, t.getInt("DialogQuest"), Relation.HOOK, -1);
                var options = t.getList("Options", 10);
                for (int i = 0; i < options.size(); i++) {
                    CompoundTag slot = options.getCompound(i);
                    CompoundTag option = slot.getCompound("Option");
                    if (option.getInt("OptionType") == 1)
                        add(r.key, false, option.getInt("Dialog"), Relation.JUMP, slot.getInt("OptionSlot"));
                }
                for (int i = 1; i <= 4; i++) {
                    String n = i == 1 ? "" : Integer.toString(i);
                    if (t.getInt("AvailabilityDialog" + n) != 0)
                        add(r.key, false, t.getInt("AvailabilityDialog" + n + "Id"), Relation.CONDITION, i - 1);
                    if (t.getInt("AvailabilityQuest" + n) != 0)
                        add(r.key, true, t.getInt("AvailabilityQuest" + n + "Id"), Relation.CONDITION, i - 1);
                }
            }
        }
    }

    private void add(Key from, boolean quest, int id, Relation relation, int slot) {
        Key target=new Key(quest,id);
        // Local draft IDs exist only in the editor's presentation snapshot.
        if (id >= 0 || resources.containsKey(target)) edges.add(new Edge(from,target,relation,slot));
    }

    public List<Edge> incoming(Key key) { return edges.stream().filter(e -> e.to.equals(key)).toList(); }
    public List<Edge> outgoing(Key key) { return edges.stream().filter(e -> e.from.equals(key)).toList(); }

    public List<Diagnostic> diagnostics() {
        List<Diagnostic> out = new ArrayList<>();
        for (Edge e : edges) {
            if (!resources.containsKey(e.to)) out.add(new Diagnostic(e.from, "cnpclines.story.broken", e.to));
        }
        Set<Key> referenced = new HashSet<>();
        edges.forEach(e -> referenced.add(e.to));
        for (Resource r : resources.values()) {
            if (!referenced.contains(r.key)) out.add(new Diagnostic(r.key, "cnpclines.story.no_entry", null));
            if (r.key.quest && r.data.getInt("QuestCompletion") == 0 && r.data.getString("CompleterNpc").isBlank())
                out.add(new Diagnostic(r.key, "cnpclines.story.empty_npc", null));
            if(!r.key.quest) {
                var options=r.data.getList("Options",10);
                for(int i=0;i<options.size();i++) {
                    CompoundTag option=options.getCompound(i).getCompound("Option");
                    if(option.getInt("OptionType")==1&&option.getInt("Dialog")<=0&&!resources.containsKey(new Key(false,option.getInt("Dialog"))))
                        out.add(new Diagnostic(r.key,"cnpclines.story.empty_reference",null));
                }
                for(int i=1;i<=4;i++) {
                    String n=i==1?"":Integer.toString(i);
                    for(String type:List.of("Dialog","Quest"))
                        if(r.data.getInt("Availability"+type+n)!=0&&r.data.getInt("Availability"+type+n+"Id")<0
                            &&!resources.containsKey(new Key(type.equals("Quest"),r.data.getInt("Availability"+type+n+"Id"))))
                            out.add(new Diagnostic(r.key,"cnpclines.story.empty_reference",null));
                }
            }
        }
        // Iterative DFS: long quest chains do not exhaust the Java stack.
        Map<Key, List<Key>> adj = new HashMap<>();
        for (Edge e : edges) {
            if (e.relation == Relation.JUMP || e.relation == Relation.NEXT)
                adj.computeIfAbsent(e.from, k -> new ArrayList<>()).add(e.to);
        }
        Map<Key, Integer> state = new HashMap<>();
        record Visit(Key key, boolean exit) {}
        for (Key start : resources.keySet()) {
            if (state.containsKey(start)) continue;
            var stack = new java.util.ArrayDeque<Visit>();
            stack.push(new Visit(start, false));
            while (!stack.isEmpty()) {
                Visit v = stack.pop();
                if (v.exit) { state.put(v.key, 2); continue; }
                if (state.getOrDefault(v.key, 0) == 1) {
                    out.add(new Diagnostic(v.key, "cnpclines.story.cycle", null));
                    continue;
                }
                if (state.containsKey(v.key)) continue;
                state.put(v.key, 1);
                stack.push(new Visit(v.key, true));
                List<Key> children = adj.getOrDefault(v.key, List.of());
                for (int i = children.size() - 1; i >= 0; i--) stack.push(new Visit(children.get(i), false));
            }
        }
        return out;
    }
}
