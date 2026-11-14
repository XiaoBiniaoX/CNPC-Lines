package top.cnpclines.story;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

/** Native references and presentation diagnostics; no quest execution logic. */
public final class StoryGraph {
    public static final class Key {
public final boolean quest; public final int id;
public Key(boolean quest, int id) {this.quest=quest;this.id=id;}
public boolean quest(){return quest;} public int id(){return id;}
@Override public boolean equals(Object obj){if(this==obj)return true;if(!(obj instanceof Key))return false;Key other=(Key)obj;return this.quest==other.quest && this.id==other.id;}
@Override public int hashCode(){return java.util.Objects.hash(quest,id);}}
    public static final class Resource {
public final Key key; public final String category; public final String title; public final NBTTagCompound data;
public Resource(Key key, String category, String title, NBTTagCompound data) {this.key=key;this.category=category;this.title=title;this.data=data;}
public Key key(){return key;} public String category(){return category;} public String title(){return title;} public NBTTagCompound data(){return data;}
@Override public boolean equals(Object obj){if(this==obj)return true;if(!(obj instanceof Resource))return false;Resource other=(Resource)obj;return java.util.Objects.equals(this.key,other.key) && java.util.Objects.equals(this.category,other.category) && java.util.Objects.equals(this.title,other.title) && java.util.Objects.equals(this.data,other.data);}
@Override public int hashCode(){return java.util.Objects.hash(key,category,title,data);}}
    public enum Relation {
        JUMP(0xFF26777D, false), HOOK(0xFF997329, false),
        CONDITION(0xFF856388, true), TARGET(0xFF396998, true), NEXT(0xFF9B592E, false);
        public final int color;
        public final boolean dashed;
        Relation(int color, boolean dashed) { this.color = color; this.dashed = dashed; }
        public String key() { return "cnpclines.story.relation." + name().toLowerCase(java.util.Locale.ROOT); }
    }
    public static final class Edge {
public final Key from; public final Key to; public final Relation relation; public final int slot;
public Edge(Key from, Key to, Relation relation, int slot) {this.from=from;this.to=to;this.relation=relation;this.slot=slot;}
public Key from(){return from;} public Key to(){return to;} public Relation relation(){return relation;} public int slot(){return slot;}
@Override public boolean equals(Object obj){if(this==obj)return true;if(!(obj instanceof Edge))return false;Edge other=(Edge)obj;return java.util.Objects.equals(this.from,other.from) && java.util.Objects.equals(this.to,other.to) && java.util.Objects.equals(this.relation,other.relation) && this.slot==other.slot;}
@Override public int hashCode(){return java.util.Objects.hash(from,to,relation,slot);}}
    public static final class Diagnostic {
public final Key key; public final String message; public final Key target;
public Diagnostic(Key key, String message, Key target) {this.key=key;this.message=message;this.target=target;}
public Key key(){return key;} public String message(){return message;} public Key target(){return target;}
@Override public boolean equals(Object obj){if(this==obj)return true;if(!(obj instanceof Diagnostic))return false;Diagnostic other=(Diagnostic)obj;return java.util.Objects.equals(this.key,other.key) && java.util.Objects.equals(this.message,other.message) && java.util.Objects.equals(this.target,other.target);}
@Override public int hashCode(){return java.util.Objects.hash(key,message,target);}}
    public final Map<Key, Resource> resources = new java.util.LinkedHashMap<>();
    public final List<Edge> edges = new ArrayList<>();

    public StoryGraph(Collection<Resource> source) {
        source.forEach(r -> resources.put(r.key, r));
        for (Resource r : source) {
            NBTTagCompound t = r.data;
            if (r.key.quest) {
                add(r.key, true, t.getInteger("NextQuestId"), Relation.NEXT, -1);
                // Serialized native target list, never a task-type number or copied type catalog.
                NBTTagList targets = t.getTagList("QuestDialogs", 10);
                for (int i = 0; i < targets.tagCount(); i++) {
                    NBTTagCompound target = targets.getCompoundTagAt(i);
                    add(r.key, false, target.getInteger("Integer"), Relation.TARGET, target.getInteger("Slot"));
                }
            } else {
                add(r.key, true, t.getInteger("DialogQuest"), Relation.HOOK, -1);
                NBTTagList options = t.getTagList("Options", 10);
                for (int i = 0; i < options.tagCount(); i++) {
                    NBTTagCompound slot = options.getCompoundTagAt(i);
                    NBTTagCompound option = slot.getCompoundTag("Option");
                    if (option.getInteger("OptionType") == 1)
                        add(r.key, false, option.getInteger("Dialog"), Relation.JUMP, slot.getInteger("OptionSlot"));
                }
                for (int i = 1; i <= 4; i++) {
                    String n = i == 1 ? "" : Integer.toString(i);
                    if (t.getInteger("AvailabilityDialog" + n) != 0)
                        add(r.key, false, t.getInteger("AvailabilityDialog" + n + "Id"), Relation.CONDITION, i - 1);
                    if (t.getInteger("AvailabilityQuest" + n) != 0)
                        add(r.key, true, t.getInteger("AvailabilityQuest" + n + "Id"), Relation.CONDITION, i - 1);
                }
            }
        }
    }

    private void add(Key from, boolean quest, int id, Relation relation, int slot) {
        Key target=new Key(quest,id);
        // Local draft IDs exist only in the editor's presentation snapshot.
        if (id >= 0 || resources.containsKey(target)) edges.add(new Edge(from,target,relation,slot));
    }

    public List<Edge> incoming(Key key) { return edges.stream().filter(e -> e.to.equals(key)).collect(java.util.stream.Collectors.toList()); }
    public List<Edge> outgoing(Key key) { return edges.stream().filter(e -> e.from.equals(key)).collect(java.util.stream.Collectors.toList()); }

    public List<Diagnostic> diagnostics() {
        List<Diagnostic> out = new ArrayList<>();
        for (Edge e : edges) {
            if (!resources.containsKey(e.to)) out.add(new Diagnostic(e.from, "cnpclines.story.broken", e.to));
        }
        Set<Key> referenced = new HashSet<>();
        edges.forEach(e -> referenced.add(e.to));
        for (Resource r : resources.values()) {
            if (!referenced.contains(r.key)) out.add(new Diagnostic(r.key, "cnpclines.story.no_entry", null));
            if (r.key.quest && r.data.getInteger("QuestCompletion") == 0 && r.data.getString("CompleterNpc").codePoints().allMatch(Character::isWhitespace))
                out.add(new Diagnostic(r.key, "cnpclines.story.empty_npc", null));
            if(!r.key.quest) {
                NBTTagList options=r.data.getTagList("Options",10);
                for(int i=0;i<options.tagCount();i++) {
                    NBTTagCompound option=options.getCompoundTagAt(i).getCompoundTag("Option");
                    if(option.getInteger("OptionType")==1&&option.getInteger("Dialog")<=0&&!resources.containsKey(new Key(false,option.getInteger("Dialog"))))
                        out.add(new Diagnostic(r.key,"cnpclines.story.empty_reference",null));
                }
                for(int i=1;i<=4;i++) {
                    String n=i==1?"":Integer.toString(i);
                    for(String type:java.util.Arrays.asList("Dialog","Quest"))
                        if(r.data.getInteger("Availability"+type+n)!=0&&r.data.getInteger("Availability"+type+n+"Id")<0
                            &&!resources.containsKey(new Key(type.equals("Quest"),r.data.getInteger("Availability"+type+n+"Id"))))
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
        final class Visit {
public final Key key; public final boolean exit;
public Visit(Key key, boolean exit) {this.key=key;this.exit=exit;}
public Key key(){return key;} public boolean exit(){return exit;}
@Override public boolean equals(Object obj){if(this==obj)return true;if(!(obj instanceof Visit))return false;Visit other=(Visit)obj;return java.util.Objects.equals(this.key,other.key) && this.exit==other.exit;}
@Override public int hashCode(){return java.util.Objects.hash(key,exit);}}
        for (Key start : resources.keySet()) {
            if (state.containsKey(start)) continue;
            java.util.ArrayDeque<Visit> stack = new java.util.ArrayDeque<Visit>();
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
                List<Key> children = adj.getOrDefault(v.key, java.util.Arrays.asList());
                for (int i = children.size() - 1; i >= 0; i--) stack.push(new Visit(children.get(i), false));
            }
        }
        return out;
    }
}
