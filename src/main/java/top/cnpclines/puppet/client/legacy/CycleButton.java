package top.cnpclines.puppet.client.legacy;

import java.util.*;
import java.util.function.Function;
import java.util.function.BiConsumer;

public final class CycleButton<T> {
    private final Function<T,Component> label;private List<T> values;private T value;
    private CycleButton(Function<T,Component> label){this.label=label;}
    public static <T>CycleButton<T> builder(Function<T,Component> label){return new CycleButton<>(label);}
    @SafeVarargs public final CycleButton<T> withValues(T...values){this.values=Arrays.asList(values);return this;}
    public CycleButton<T> withInitialValue(T value){this.value=value;return this;}public CycleButton<T> displayOnlyValue(){return this;}
    public Button create(int x,int y,int w,int h,Component title,BiConsumer<Button,T> changed){return Button.builder(label.apply(value),button->{value=values.get((values.indexOf(value)+1)%values.size());button.setMessage(label.apply(value));changed.accept(button,value);}).bounds(x,y,w,h).build();}
}
