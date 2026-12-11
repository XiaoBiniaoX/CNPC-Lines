package top.cnpclines.puppet.client;

import top.cnpclines.puppet.client.legacy.*;

/** Shown once per entry into the editor, before its first initialization. */
public final class PuppetNoticeScreen extends Screen {
    private final PuppetWorkbench editor;
    private final Component detail=Component.translatable("cnpclines.puppet.beta_notice.detail");
    private int textWidth,top;

    public PuppetNoticeScreen(PuppetWorkbench editor) {
        super(Component.translatable("cnpclines.puppet.beta_notice.title"));this.editor=editor;
    }
    @Override protected void init() {
        textWidth=Math.min(360,width-32);
        int textHeight=font.split(detail,textWidth).size()*9;
        top=(height-textHeight-58)/2;
        addRenderableWidget(Button.builder(Component.translatable("cnpclines.puppet.beta_notice.accept"),b->onClose())
            .bounds(width/2-60,top+textHeight+38,120,20).build());
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial) {
        g.fill(0,0,width,height,0xFF222C33);
        g.drawCenteredString(font,title,width/2,top,0xFFE5B766);
        g.drawWordWrap(font,detail,(width-textWidth)/2,top+20,textWidth,0xFFE5EBEF);
        super.render(g,mx,my,partial);
    }
    @Override public void onClose() { mc.displayGuiScreen(editor); }
}
