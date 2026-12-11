package top.cnpclines.puppet.client.legacy;

import net.minecraft.client.resources.I18n;

/** Localized authoring labels, resolved at display time in the legacy client. */
public final class Component {
    private String text;
    private Component(String text){this.text=text;}
    public static Component literal(String text){return new Component(text);}
    public static Component translatable(String key,Object...args){return literal(I18n.format(key,args));}
    public String getString(){return text;}
    public Component append(Component other){return append(other.text);}
    public Component append(String other){text+=other;return this;}
    public Component copy(){return literal(text);}
    public Component withStyle(net.minecraft.util.text.TextFormatting style){text=style+text;return this;}
    @Override public String toString(){return text;}
    @Override public boolean equals(Object obj){return obj instanceof Component&&text.equals(((Component)obj).text);}
    @Override public int hashCode(){return text.hashCode();}
}
