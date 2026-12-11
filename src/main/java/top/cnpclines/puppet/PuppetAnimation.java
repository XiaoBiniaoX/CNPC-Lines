package top.cnpclines.puppet;

import java.util.*;
import java.util.function.DoubleUnaryOperator;
import java.util.stream.Collectors;

/** Immutable bone tracks. Angles are unwrapped degrees; time is in game ticks. */
public final class PuppetAnimation {
    public enum Interpolation {
        STEP, LINEAR, EASE_IN, EASE_OUT, EASE_IN_OUT;
        float apply(float t) {
            switch (this) {
                case STEP: return 0;
                case EASE_IN: return t*t;
                case EASE_OUT: return 1-(1-t)*(1-t);
                case EASE_IN_OUT: return t*t*(3-2*t);
                default: return t;
            }
        }
    }
    public enum CurveMode { PRESET, EQUATION, VISUAL }
    public static final class Curve {
        private final CurveMode mode;
        private final Interpolation preset;
        private final String equation;
        private final float x1,y1,x2,y2;
        private final DoubleUnaryOperator compiled;
        private Curve(CurveMode mode,Interpolation preset,String equation,float x1,float y1,float x2,float y2,DoubleUnaryOperator compiled) {
            this.mode=mode;this.preset=preset;this.equation=equation;this.x1=x1;this.y1=y1;this.x2=x2;this.y2=y2;this.compiled=compiled;
        }
        public static Curve preset(Interpolation value) {return new Curve(CurveMode.PRESET,Objects.requireNonNull(value),"t",.42f,0,.58f,1,null);}
        public static Curve equation(String source) {
            if(source==null||source.trim().isEmpty()||source.length()>128)throw new IllegalArgumentException("Equation must contain 1-128 characters");
            DoubleUnaryOperator compiled=new EquationParser(source).parse();
            for(int i=0;i<=256;i++)if(!Float.isFinite((float)compiled.applyAsDouble(i/256.0)))throw new IllegalArgumentException("Equation is not finite on 0..1");
            if(Math.abs(compiled.applyAsDouble(0))>.001||Math.abs(compiled.applyAsDouble(1)-1)>.001)throw new IllegalArgumentException("Equation must map 0 to 0 and 1 to 1");
            return new Curve(CurveMode.EQUATION,Interpolation.LINEAR,source,.42f,0,.58f,1,compiled);
        }
        public static Curve visual(float x1,float y1,float x2,float y2) {
            if(!Float.isFinite(x1)||!Float.isFinite(y1)||!Float.isFinite(x2)||!Float.isFinite(y2)||x1<0||x1>x2||x2>1||y1<0||y1>1||y2<0||y2>1)
                throw new IllegalArgumentException("Invalid visual curve control points");
            return new Curve(CurveMode.VISUAL,Interpolation.LINEAR,"t",x1,y1,x2,y2,null);
        }
        public CurveMode mode(){return mode;} public Interpolation preset(){return preset;}
        public String equation(){return equation;}
        public float x1(){return x1;} public float y1(){return y1;} public float x2(){return x2;} public float y2(){return y2;}
        public float apply(float t) {
            switch(mode) {
                case PRESET: return preset.apply(t);
                case EQUATION: float value=(float)compiled.applyAsDouble(t);return Float.isFinite(value)?value:t;
                default:
                    if(t==0||t==1)return t;
                    double low=0,high=1;
                    for(int n=0;n<20;n++){double middle=(low+high)*.5;if(bezier(middle,x1,x2)<t)low=middle;else high=middle;}
                    return (float)bezier((low+high)*.5,y1,y2);
            }
        }
        private static double bezier(double t,double a,double b) {double inverse=1-t;return 3*inverse*inverse*t*a+3*inverse*t*t*b+t*t*t;}
        @Override public boolean equals(Object other) {
            if(!(other instanceof Curve))return false;Curve c=(Curve)other;
            return mode==c.mode&&preset==c.preset&&equation.equals(c.equation)&&Float.compare(x1,c.x1)==0&&Float.compare(y1,c.y1)==0&&Float.compare(x2,c.x2)==0&&Float.compare(y2,c.y2)==0;
        }
        @Override public int hashCode(){return Objects.hash(mode,preset,equation,x1,y1,x2,y2);}
        private static final class EquationParser {
            private final String source;private int at;
            EquationParser(String source){this.source=source;}
            DoubleUnaryOperator parse(){Node result=add();space();if(at!=source.length())fail();return result::value;}
            private Node add(){Node left=multiply();while(true){space();if(take('+')){Node a=left,b=multiply();left=t->a.value(t)+b.value(t);}else if(take('-')){Node a=left,b=multiply();left=t->a.value(t)-b.value(t);}else return left;}}
            private Node multiply(){Node left=unary();while(true){space();if(take('*')){Node a=left,b=unary();left=t->a.value(t)*b.value(t);}else if(take('/')){Node a=left,b=unary();left=t->a.value(t)/b.value(t);}else return left;}}
            private Node unary(){space();if(take('+'))return unary();if(take('-')){Node value=unary();return t->-value.value(t);}Node value=atom();space();if(take('^')){Node exponent=unary();return t->Math.pow(value.value(t),exponent.value(t));}return value;}
            private Node atom(){
                space();if(take('(')){Node value=add();space();if(!take(')'))fail();return value;}
                if(at<source.length()&&(Character.isDigit(source.charAt(at))||source.charAt(at)=='.'))return number();
                String name=identifier();if(name.equals("t"))return t->t;if(name.equals("pi"))return t->Math.PI;if(name.equals("e"))return t->Math.E;
                space();if(!take('('))fail();Node a=add();space();Node b=null;if(take(',')){b=add();space();}if(!take(')'))fail();Node second=b;
                boolean binary=name.equals("min")||name.equals("max")||name.equals("pow");if(binary!=(second!=null))fail();
                switch(name){
                    case "sin":return t->Math.sin(a.value(t));case "cos":return t->Math.cos(a.value(t));case "tan":return t->Math.tan(a.value(t));
                    case "abs":return t->Math.abs(a.value(t));case "sqrt":return t->Math.sqrt(a.value(t));case "exp":return t->Math.exp(a.value(t));case "log":return t->Math.log(a.value(t));
                    case "min":return t->Math.min(a.value(t),second.value(t));case "max":return t->Math.max(a.value(t),second.value(t));case "pow":return t->Math.pow(a.value(t),second.value(t));
                    default:throw new IllegalArgumentException("Unknown curve function: "+name);
                }
            }
            private Node number(){int start=at;while(at<source.length()&&(Character.isDigit(source.charAt(at))||".eE+-".indexOf(source.charAt(at))>=0)){
                    char c=source.charAt(at);if((c=='+'||c=='-')&&at>start&&source.charAt(at-1)!='e'&&source.charAt(at-1)!='E')break;at++;}
                try{double value=Double.parseDouble(source.substring(start,at));return t->value;}catch(NumberFormatException ex){throw new IllegalArgumentException("Invalid curve number",ex);}}
            private String identifier(){space();int start=at;while(at<source.length()&&Character.isLetter(source.charAt(at)))at++;if(start==at)fail();return source.substring(start,at);}
            private boolean take(char value){if(at<source.length()&&source.charAt(at)==value){at++;return true;}return false;}
            private void space(){while(at<source.length()&&Character.isWhitespace(source.charAt(at)))at++;}
            private void fail(){throw new IllegalArgumentException("Invalid curve equation near position "+at);}
            @FunctionalInterface private interface Node{double value(double t);}
        }
    }
    public static final class Pose {
        private final float x,y,z,sx,sy,sz,ox,oy,oz,bend,twist,bendPosition,distribution,px,py,pz,sideBend;
        public Pose(float x,float y,float z,float sx,float sy,float sz,float ox,float oy,float oz,float bend,float twist,float bendPosition,float distribution,float px,float py,float pz,float sideBend) {
            this.x=x;this.y=y;this.z=z;this.sx=sx;this.sy=sy;this.sz=sz;this.ox=ox;this.oy=oy;this.oz=oz;this.bend=bend;this.twist=twist;this.bendPosition=bendPosition;this.distribution=distribution;this.px=px;this.py=py;this.pz=pz;this.sideBend=sideBend;
        }
        public Pose(float x,float y,float z,float sx,float sy,float sz,float ox,float oy,float oz,float bend,float twist,float bendPosition,float distribution) {this(x,y,z,sx,sy,sz,ox,oy,oz,bend,twist,bendPosition,distribution,0,0,0,0);}
        public static final Pose BIND=new Pose(0,0,0,1,1,1,0,0,0,0,0,.5f,.25f);
        public float x(){return x;} public float y(){return y;} public float z(){return z;}
        public float sx(){return sx;} public float sy(){return sy;} public float sz(){return sz;}
        public float ox(){return ox;} public float oy(){return oy;} public float oz(){return oz;}
        public float bend(){return bend;} public float twist(){return twist;} public float bendPosition(){return bendPosition;}
        public float distribution(){return distribution;} public float px(){return px;} public float py(){return py;} public float pz(){return pz;} public float sideBend(){return sideBend;}
        public float[] values(){return new float[]{x,y,z,sx,sy,sz,ox,oy,oz,bend,twist,bendPosition,distribution,px,py,pz,sideBend};}
        public float value(int channel){switch(channel){case 0:return x;case 1:return y;case 2:return z;case 3:return sx;case 4:return sy;case 5:return sz;case 6:return ox;case 7:return oy;case 8:return oz;case 9:return bend;case 10:return twist;case 11:return bendPosition;case 12:return distribution;case 13:return px;case 14:return py;case 15:return pz;case 16:return sideBend;default:throw new IndexOutOfBoundsException(Integer.toString(channel));}}
        public static Pose from(float[] v){return new Pose(v[0],v[1],v[2],v[3],v[4],v[5],v[6],v[7],v[8],v[9],v[10],v[11],v[12],v[13],v[14],v[15],v[16]);}
        public Pose with(int channel,float value){float[] v=values();v[channel]=value;return from(v);}
        @Override public boolean equals(Object other){return other instanceof Pose&&Arrays.equals(values(),((Pose)other).values());}
        @Override public int hashCode(){return Arrays.hashCode(values());}
    }
    public static final int ALL_CHANNELS=(1<<17)-1;
    public enum ExecutionPolicy { INSTANCE, LOOP }
    public static final class ScriptEvent {
        private final UUID id;private final int tick;private final boolean enabled;private final ExecutionPolicy policy;private final String label,language;private final List<String> scripts;
        public ScriptEvent(UUID id,int tick,boolean enabled,ExecutionPolicy policy,String label,String language,List<String> scripts){this.id=id;this.tick=tick;this.enabled=enabled;this.policy=policy;this.label=label;this.language=language;this.scripts=Collections.unmodifiableList(new ArrayList<>(scripts));}
        public UUID id(){return id;} public int tick(){return tick;} public boolean enabled(){return enabled;} public ExecutionPolicy policy(){return policy;}
        public String label(){return label;} public String language(){return language;} public List<String> scripts(){return scripts;}
        public ScriptEvent at(int time){return new ScriptEvent(id,time,enabled,policy,label,language,scripts);}
        @Override public boolean equals(Object other){if(!(other instanceof ScriptEvent))return false;ScriptEvent e=(ScriptEvent)other;return id.equals(e.id)&&tick==e.tick&&enabled==e.enabled&&policy==e.policy&&label.equals(e.label)&&language.equals(e.language)&&scripts.equals(e.scripts);}
        @Override public int hashCode(){return Objects.hash(id,tick,enabled,policy,label,language,scripts);}
    }
    public static final class Occurrence {
        private final ScriptEvent event;private final long loop;
        public Occurrence(ScriptEvent event,long loop){this.event=event;this.loop=loop;}
        public ScriptEvent event(){return event;} public long loop(){return loop;}
    }
    public static final class Key {
        private final double tick;private final Pose pose;private final Interpolation interpolation;private final int channels;private final boolean shortestRotation;private final Curve curve;
        public Key(double tick,Pose pose,Interpolation interpolation,int channels,boolean shortestRotation,Curve curve){
            curve=curve==null?Curve.preset(interpolation):curve;if(curve.mode()==CurveMode.PRESET)interpolation=curve.preset();
            if(channels!=ALL_CHANNELS){float[] values=Pose.BIND.values();for(int n=0;n<values.length;n++)if((channels&(1<<n))!=0)values[n]=pose.value(n);pose=Pose.from(values);}
            this.tick=tick;this.pose=pose;this.interpolation=interpolation;this.channels=channels;this.shortestRotation=shortestRotation;this.curve=curve;
        }
        public Key(double tick,Pose pose,Interpolation interpolation,int channels,boolean shortestRotation){this(tick,pose,interpolation,channels,shortestRotation,Curve.preset(interpolation));}
        public Key(double tick,Pose pose,Interpolation interpolation){this(tick,pose,interpolation,ALL_CHANNELS,false);}
        public Key(double tick,Pose pose,Interpolation interpolation,int channels){this(tick,pose,interpolation,channels,true);}
        public double tick(){return tick;} public Pose pose(){return pose;} public Interpolation interpolation(){return interpolation;}
        public int channels(){return channels;} public boolean shortestRotation(){return shortestRotation;} public Curve curve(){return curve;}
        public boolean has(int channel){return (channels&(1<<channel))!=0;}
        @Override public boolean equals(Object other){if(!(other instanceof Key))return false;Key k=(Key)other;return Double.compare(tick,k.tick)==0&&pose.equals(k.pose)&&interpolation==k.interpolation&&channels==k.channels&&shortestRotation==k.shortestRotation&&curve.equals(k.curve);}
        @Override public int hashCode(){return Objects.hash(tick,pose,interpolation,channels,shortestRotation,curve);}
    }
    public static final class Clip {
        private final String name;private final int duration;private final Map<String,List<Key>> tracks;
        private final boolean loop,hold;private final float speed;private final List<ScriptEvent> events;private final List<PuppetBehaviors.Marker> markers;
        private final int projectileAnchor,minAttackGap,maxAttackGap;
        private final Map<String,List<List<Key>>> indexed=new LinkedHashMap<>();
        public Clip(String name,int duration,Map<String,List<Key>> tracks,boolean loop,boolean hold){this(name,duration,tracks,loop,hold,1);}
        public Clip(String name,int duration,Map<String,List<Key>> tracks,boolean loop,boolean hold,float speed){this(name,duration,tracks,loop,hold,speed,Collections.emptyList());}
        public Clip(String name,int duration,Map<String,List<Key>> tracks,boolean loop,boolean hold,float speed,List<ScriptEvent> events){this(name,duration,tracks,loop,hold,speed,events,Collections.emptyList(),0,0,20);}
        public Clip(String name,int duration,Map<String,List<Key>> tracks,boolean loop,boolean hold,float speed,List<ScriptEvent> events,List<PuppetBehaviors.Marker> markers,int projectileAnchor,int minAttackGap,int maxAttackGap){
            this.name=name;this.duration=duration;this.loop=loop;this.hold=hold;this.speed=speed;
            this.markers=Collections.unmodifiableList(markers.stream().sorted(Comparator.comparingInt(PuppetBehaviors.Marker::order)).collect(Collectors.toList()));
            this.projectileAnchor=projectileAnchor;this.minAttackGap=minAttackGap;this.maxAttackGap=maxAttackGap;
            this.events=Collections.unmodifiableList(events.stream().sorted(Comparator.comparingInt(ScriptEvent::tick).thenComparing(e->e.id().toString())).collect(Collectors.toList()));
            Map<String,List<Key>> copy=new LinkedHashMap<>();
            tracks.forEach((id,keys)->{
                List<Key> sorted=Collections.unmodifiableList(keys.stream().sorted(Comparator.comparingDouble(Key::tick)).collect(Collectors.toList()));copy.put(id,sorted);
                List<List<Key>> channels=new ArrayList<>();for(int channel=0;channel<17;channel++){int n=channel;channels.add(Collections.unmodifiableList(sorted.stream().filter(key->key.has(n)).collect(Collectors.toList())));}
                indexed.put(id,Collections.unmodifiableList(channels));
            });this.tracks=Collections.unmodifiableMap(copy);
        }
        public Clip(String name,int duration,List<Key> keys,boolean loop,boolean hold){this(name,duration,Collections.singletonMap(MeshDeformer.ARM,keys),loop,hold);}
        public String name(){return name;} public int duration(){return duration;} public Map<String,List<Key>> tracks(){return tracks;}
        public boolean loop(){return loop;} public boolean hold(){return hold;} public float speed(){return speed;}
        public List<ScriptEvent> events(){return events;} public List<PuppetBehaviors.Marker> markers(){return markers;}
        public int projectileAnchor(){return projectileAnchor;} public int minAttackGap(){return minAttackGap;} public int maxAttackGap(){return maxAttackGap;}
        public Clip behavior(List<PuppetBehaviors.Marker> next,int anchor,int min,int max){return new Clip(name,duration,tracks,loop,hold,speed,events,next,anchor,min,max);}
        public Clip events(List<ScriptEvent> next){return new Clip(name,duration,tracks,loop,hold,speed,next,markers,projectileAnchor,minAttackGap,maxAttackGap);}
        public Clip event(ScriptEvent event){List<ScriptEvent> next=new ArrayList<>(events);next.removeIf(e->e.id().equals(event.id()));next.add(event);return events(next);}
        public Clip removeEvent(UUID id){return events(events.stream().filter(e->!e.id().equals(id)).collect(Collectors.toList()));}
        public List<Key> keys(){return keys(MeshDeformer.ARM);} public List<Key> keys(String bone){return tracks.getOrDefault(bone,Collections.emptyList());}
        public List<Key> keys(String bone,int channel){List<List<Key>> found=indexed.get(bone);return found==null?Collections.emptyList():found.get(channel);}
        public Clip key(Key key){return key(MeshDeformer.ARM,key);}
        public Clip key(String bone,Key key){
            List<Key> copy=new ArrayList<>();for(Key old:keys(bone)){int retained=old.tick==key.tick?old.channels&~key.channels:old.channels;if(retained!=0)copy.add(new Key(old.tick,old.pose,old.interpolation,retained,old.shortestRotation,old.curve));}
            copy.add(key);copy.sort(Comparator.comparingDouble(Key::tick));Map<String,List<Key>> next=new LinkedHashMap<>(tracks);next.put(bone,copy);
            return new Clip(name,Math.max(duration,(int)Math.ceil(key.tick)),next,loop,hold,speed,events,markers,projectileAnchor,minAttackGap,maxAttackGap);
        }
        public Clip remove(double tick){return remove(MeshDeformer.ARM,tick);} public Clip remove(String bone,double tick){return remove(bone,tick,ALL_CHANNELS);}
        public Clip remove(String bone,double tick,int channels){
            List<Key> copy=new ArrayList<>();for(Key old:keys(bone)){int retained=old.tick==tick?old.channels&~channels:old.channels;if(retained!=0)copy.add(new Key(old.tick,old.pose,old.interpolation,retained,old.shortestRotation,old.curve));}
            Map<String,List<Key>> next=new LinkedHashMap<>(tracks);if(copy.isEmpty())next.remove(bone);else next.put(bone,copy);
            return new Clip(name,duration,next,loop,hold,speed,events,markers,projectileAnchor,minAttackGap,maxAttackGap);
        }
        public Pose evaluate(double tick){return evaluate(MeshDeformer.ARM,tick);}
        public Pose evaluate(String bone,double tick){
            if(!indexed.containsKey(bone))return Pose.BIND;float[] values=Pose.BIND.values();
            for(int channel=0;channel<values.length;channel++){
                List<Key> keys=keys(bone,channel);if(keys.isEmpty())continue;int low=0,high=keys.size()-1;
                if(tick<=keys.get(0).tick){values[channel]=keys.get(0).pose.value(channel);continue;}
                while(low<=high){int middle=(low+high)>>>1;if(keys.get(middle).tick<=tick)low=middle+1;else high=middle-1;}
                Key previous=keys.get(high);float a=previous.pose.value(channel);if(low==keys.size()||previous.tick==tick){values[channel]=a;continue;}
                Key next=keys.get(low);float t=previous.curve.apply((float)((tick-previous.tick)/(next.tick-previous.tick)));float delta=next.pose.value(channel)-a;
                if(channel<3&&previous.shortestRotation)delta=(delta%360+540)%360-180;values[channel]=a+delta*t;
            }return Pose.from(values);
        }
        @Override public boolean equals(Object other){if(!(other instanceof Clip))return false;Clip c=(Clip)other;return name.equals(c.name)&&duration==c.duration&&tracks.equals(c.tracks)&&loop==c.loop&&hold==c.hold&&speed==c.speed&&events.equals(c.events)&&markers.equals(c.markers)&&projectileAnchor==c.projectileAnchor&&minAttackGap==c.minAttackGap&&maxAttackGap==c.maxAttackGap;}
        @Override public int hashCode(){return Objects.hash(name,duration,tracks,loop,hold,speed,events,markers,projectileAnchor,minAttackGap,maxAttackGap);}
    }
    public static Clip example(){return new Clip("Right arm",30,Arrays.asList(new Key(0,Pose.BIND,Interpolation.EASE_IN_OUT),new Key(8,Pose.BIND.with(0,-100).with(9,105),Interpolation.EASE_IN),new Key(14,Pose.BIND.with(0,45).with(9,25),Interpolation.EASE_OUT),new Key(30,Pose.BIND,Interpolation.LINEAR)),false,true);}
    /** Independent per-NPC clock; only the server dispatches returned event occurrences. */
    public static final class Player {
        public double time;public boolean playing,stopped=true,finished;public long anchor;public UUID instance=UUID.randomUUID();public long loopIndex;private boolean started;public float rate=1;
        public void play(long now){if(!playing&&(stopped||finished)){instance=UUID.randomUUID();loopIndex=0;started=true;}playing=true;stopped=false;finished=false;anchor=now;}
        public void pause(long now,Clip clip){update(now,clip);playing=false;}
        public void stop(){time=0;playing=false;stopped=true;finished=false;started=false;instance=UUID.randomUUID();loopIndex=0;}
        public List<Occurrence> update(long now,Clip clip){
            if(!playing)return Collections.emptyList();double from=loopIndex*(double)clip.duration+time,to=from+Math.max(0,now-anchor)*clip.speed*rate;if(!clip.loop)to=Math.min(to,clip.duration);
            List<Occurrence> crossed=new ArrayList<>();if(!clip.events.isEmpty()){long last=clip.loop?(long)(to/clip.duration):0;
                for(long cycle=loopIndex;cycle<=last;cycle++)for(ScriptEvent event:clip.events){double at=cycle*(double)clip.duration+event.tick;if(event.enabled&&(event.policy==ExecutionPolicy.LOOP||cycle==0)&&at<=to&&(at>from||started&&at==from))crossed.add(new Occurrence(event,cycle));}}
            started=false;time+=Math.max(0,now-anchor)*clip.speed*rate;anchor=now;
            if(time>=clip.duration){if(clip.loop){loopIndex+=(long)(time/clip.duration);time%=clip.duration;}else{time=clip.duration;playing=false;stopped=!clip.hold;finished=true;}}
            return crossed;
        }
        public Pose pose(double partial,Clip clip){return pose(partial,clip,MeshDeformer.ARM);}
        public Pose pose(double partial,Clip clip,String bone){return stopped?Pose.BIND:clip.evaluate(bone,sampleTime(partial,clip));}
        public double sampleTime(double partial,Clip clip){double t=time+(playing?partial*clip.speed*rate:0);return clip.loop?t%clip.duration:Math.min(t,clip.duration);}
    }
    private PuppetAnimation(){}
}
