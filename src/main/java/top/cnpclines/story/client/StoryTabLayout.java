package top.cnpclines.story.client;

import java.util.List;

/** Pixel scrolling keeps document widths independent of the number of open resources. */
final class StoryTabLayout {
    static int total(List<Integer> widths) { return widths.stream().mapToInt(Integer::intValue).sum(); }
    static int clamp(List<Integer> widths,int available,int offset) {
        return Math.max(0,Math.min(offset,Math.max(0,total(widths)-available)));
    }
    static int reveal(List<Integer> widths,int available,int offset,int index) {
        offset=clamp(widths,available,offset);
        if(index<0||index>=widths.size())return offset;
        int start=0;for(int i=0;i<index;i++)start+=widths.get(i);
        int end=start+widths.get(index);
        if(start<offset)offset=start;
        else if(end>offset+available)offset=end-available;
        return clamp(widths,available,offset);
    }
    private StoryTabLayout() {}
}
