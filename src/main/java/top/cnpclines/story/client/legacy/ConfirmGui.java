package top.cnpclines.story.client.legacy;

import java.util.function.Consumer;
import net.minecraft.client.gui.GuiYesNo;

public final class ConfirmGui extends GuiYesNo {
    public ConfirmGui(Consumer<Boolean> callback,String title,String detail){super((answer,id)->callback.accept(answer),title,detail,0);}
}
