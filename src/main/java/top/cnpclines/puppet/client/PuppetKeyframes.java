package top.cnpclines.puppet.client;

import java.util.*;
import java.util.function.Predicate;
import top.cnpclines.puppet.PuppetAnimation.Clip;
import top.cnpclines.puppet.PuppetAnimation.Key;

/** Timeline selection and clipboard operations retain sparse channels, relative time and outgoing curves. */
public final class PuppetKeyframes {
    public static final class KeyRef {
        final String bone;final double tick;final int channel;
        KeyRef(String bone,double tick,int channel){this.bone=bone;this.tick=tick;this.channel=channel;}
        double tick(){return tick;}
        @Override public boolean equals(Object other){if(!(other instanceof KeyRef))return false;KeyRef r=(KeyRef)other;return bone.equals(r.bone)&&Double.compare(tick,r.tick)==0&&channel==r.channel;}
        @Override public int hashCode(){return Objects.hash(bone,tick,channel);}
    }
    private static final class Copy {
        final String bone;final Key key;
        Copy(String bone,Key key){this.bone=bone;this.key=key;}
    }
    final Set<KeyRef> selected=new LinkedHashSet<>();
    private final List<Copy> clipboard=new ArrayList<>();
    void copy(Clip clip){
        if(selected.isEmpty())return;
        clipboard.clear();double start=selected.stream().mapToDouble(KeyRef::tick).min().orElse(0);
        for(KeyRef ref:selected)for(Key key:clip.keys(ref.bone,ref.channel))if(key.tick()==ref.tick)
            clipboard.add(new Copy(ref.bone,new Key(ref.tick-start,key.pose(),key.interpolation(),1<<ref.channel,key.shortestRotation(),key.curve())));
    }
    boolean hasClipboard(){return !clipboard.isEmpty();}
    Clip paste(Clip clip,String bone,double at,Predicate<String> locked){
        if(!hasClipboard())return clip;
        double end=clipboard.stream().mapToDouble(copy->copy.key.tick()).max().orElse(0);
        if(at<0||at+end>72000)throw new IllegalArgumentException("Paste exceeds timeline");
        selected.clear();boolean oneBone=clipboard.stream().map(copy->copy.bone).distinct().count()==1;
        for(Copy copy:clipboard){
            Key key=copy.key;String target=oneBone?bone:copy.bone;if(locked.test(target))continue;
            clip=clip.key(target,new Key(at+key.tick(),key.pose(),key.interpolation(),key.channels(),key.shortestRotation(),key.curve()));
            for(int c=0;c<17;c++)if(key.has(c))selected.add(new KeyRef(target,at+key.tick(),c));
        }
        return clip;
    }
    Clip move(Clip clip,double delta,Predicate<String> locked){
        if(delta==0)return clip;
        List<Copy> moved=new ArrayList<>();Set<KeyRef> kept=new LinkedHashSet<>();Clip source=clip;
        for(KeyRef ref:selected){
            if(locked.test(ref.bone)){kept.add(ref);continue;}
            for(Key key:source.keys(ref.bone,ref.channel))if(key.tick()==ref.tick){
                moved.add(new Copy(ref.bone,new Key(ref.tick+delta,key.pose(),key.interpolation(),1<<ref.channel,key.shortestRotation(),key.curve())));
                clip=clip.remove(ref.bone,ref.tick,1<<ref.channel);
            }
        }
        selected.clear();selected.addAll(kept);
        for(Copy copy:moved){clip=clip.key(copy.bone,copy.key);for(int c=0;c<17;c++)if(copy.key.has(c))selected.add(new KeyRef(copy.bone,copy.key.tick(),c));}
        return clip;
    }
}
