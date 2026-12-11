package top.cnpclines.puppet.client.legacy;

import java.util.function.Consumer;

public final class ConfirmScreen extends Screen {
    private final Consumer<Boolean> answer;private final Component detail;
    public ConfirmScreen(Consumer<Boolean> answer,Component title,Component detail){super(title);this.answer=answer;this.detail=detail;}
    @Override protected void init(){addRenderableWidget(Button.builder(Component.translatable("gui.yes"),b->answer.accept(true)).bounds(width/2-104,height/2+36,100,20).build());addRenderableWidget(Button.builder(Component.translatable("gui.no"),b->answer.accept(false)).bounds(width/2+4,height/2+36,100,20).build());}
    @Override public void render(GuiGraphics g,int mx,int my,float partial){g.fill(0,0,width,height,0xFF222C33);g.drawCenteredString(font,title,width/2,height/2-52,0xFFE5EBEF);g.drawWordWrap(font,detail,width/2-180,height/2-24,360,0xFFE5EBEF);super.render(g,mx,my,partial);}
    @Override public void onClose(){answer.accept(false);}
}
