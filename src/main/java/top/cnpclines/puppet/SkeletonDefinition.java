package top.cnpclines.puppet;

import java.util.Arrays;

/** Stable authoring IDs. Coordinates are native model pixels: +Y points down, +Z back. */
public enum SkeletonDefinition {
    ROOT("root",null,0,0,0,false),
    TORSO("torso",ROOT,0,0,0,true),
    WAIST("waist",TORSO,0,6,0,false),
    WAIST_SIDE("waist_side_bend",WAIST,0,0,0,false),
    HEAD("head",TORSO,0,0,0,false),
    HAT("hat",HEAD,0,0,0,false),
    RIGHT_ARM("right_arm",TORSO,-5,2,0,true),
    RIGHT_ELBOW("right_elbow",RIGHT_ARM,0,4,0,false),
    RIGHT_HAND("right_hand",RIGHT_ELBOW,0,6,0,false),
    LEFT_ARM("left_arm",TORSO,5,2,0,true),
    LEFT_ELBOW("left_elbow",LEFT_ARM,0,4,0,false),
    LEFT_HAND("left_hand",LEFT_ELBOW,0,6,0,false),
    RIGHT_LEG("right_leg",TORSO,-1.9f,12,0,true),
    RIGHT_KNEE("right_knee",RIGHT_LEG,0,6,0,false),
    RIGHT_FOOT("right_foot",RIGHT_KNEE,0,6,0,false),
    LEFT_LEG("left_leg",TORSO,1.9f,12,0,true),
    LEFT_KNEE("left_knee",LEFT_LEG,0,6,0,false),
    LEFT_FOOT("left_foot",LEFT_KNEE,0,6,0,false),
    HELMET("helmet",HEAD,0,0,0,false),
    CHESTPLATE("chestplate",TORSO,0,0,0,false),
    LEGGINGS_WAIST("leggings_waist",TORSO,0,0,0,false),
    RIGHT_LEGGINGS("leggings_right",RIGHT_LEG,0,0,0,false),
    LEFT_LEGGINGS("leggings_left",LEFT_LEG,0,0,0,false),
    RIGHT_BOOTS("boots_right",RIGHT_LEG,0,0,0,false),
    LEFT_BOOTS("boots_left",LEFT_LEG,0,0,0,false),
    MAINHAND("mainhand",RIGHT_HAND,0,0,0,false),
    OFFHAND("offhand",LEFT_HAND,0,0,0,false);

    public final String id;
    public final SkeletonDefinition parent;
    public final float x,y,z;
    public final boolean bendable;

    SkeletonDefinition(String id,SkeletonDefinition parent,float x,float y,float z,boolean bendable) {
        this.id=id;this.parent=parent;this.x=x;this.y=y;this.z=z;this.bendable=bendable;
    }
    public static SkeletonDefinition byId(String id) {
        return Arrays.stream(values()).filter(b->b.id.equals(id)).findFirst()
            .orElseThrow(()->new IllegalArgumentException("Unknown bone: "+id));
    }
    public float y(boolean slim) {return slim&&(this==LEFT_ARM||this==RIGHT_ARM)?2.5f:y;}
    public boolean attachment(){return ordinal()>=HELMET.ordinal();}
    public SkeletonDefinition parent(boolean leftHand) {
        if(this==MAINHAND)return leftHand?LEFT_HAND:RIGHT_HAND;
        if(this==OFFHAND)return leftHand?RIGHT_HAND:LEFT_HAND;
        return parent;
    }
    public float minY() {return this==LEFT_ARM||this==RIGHT_ARM?-2:0;}
    public SkeletonDefinition joint() {
        return switch(this) {
            case RIGHT_ARM -> RIGHT_ELBOW;case LEFT_ARM -> LEFT_ELBOW;
            case RIGHT_LEG -> RIGHT_KNEE;case LEFT_LEG -> LEFT_KNEE;
            case TORSO -> WAIST;default -> null;
        };
    }
    public SkeletonDefinition end() {
        return switch(this) {
            case RIGHT_ARM -> RIGHT_HAND;case LEFT_ARM -> LEFT_HAND;
            case RIGHT_LEG -> RIGHT_FOOT;case LEFT_LEG -> LEFT_FOOT;default -> null;
        };
    }
}
