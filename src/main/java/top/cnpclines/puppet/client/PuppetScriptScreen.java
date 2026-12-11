package top.cnpclines.puppet.client;

import java.util.List;
import java.util.function.Consumer;
import noppes.npcs.client.gui.script.GuiScriptInterface;
import noppes.npcs.controllers.ScriptContainer;
import noppes.npcs.controllers.ScriptController;
import noppes.npcs.entity.EntityCustomNpc;
import noppes.npcs.entity.data.DataScript;
import top.cnpclines.puppet.PuppetAnimation.ScriptEvent;

/** Native NPC script editor with a separate handler; never sends ordinary NPC script save packets. */
public final class PuppetScriptScreen extends GuiScriptInterface {
    private final PuppetWorkbench parent;
    private final ScriptEvent event;
    private final Consumer<ScriptEvent> commit;
    public PuppetScriptScreen(PuppetWorkbench parent,EntityCustomNpc npc,ScriptEvent event,Consumer<ScriptEvent> commit) {
        this.parent=parent;this.npc=npc;this.event=event;this.commit=commit;
        DataScript data=new DataScript(npc);data.setEnabled(event.enabled());data.setLanguage(event.language());handler=data;
        for(String source:event.scripts()) {ScriptContainer tab=new ScriptContainer(data);tab.script=source;data.getScripts().add(tab);}
        if(ScriptController.Instance!=null)ScriptController.Instance.languages.keySet().forEach(language->languages.put(language,java.util.Collections.emptyList()));
        languages.putIfAbsent(event.language(),java.util.Collections.emptyList());
    }
    @Override public void close() {
        super.save();
        List<String> sources=handler.getScripts().stream().map(tab->{
            StringBuilder source=new StringBuilder(tab.script);
            // Inline selected libraries so a portable clip does not depend on local script files.
            for(String name:tab.scripts)source.append('\n').append(ScriptController.Instance.scripts.getOrDefault(name,""));
            return source.toString();
        }).collect(java.util.stream.Collectors.toList());
        commit.accept(new ScriptEvent(event.id(),event.tick(),handler.getEnabled(),event.policy(),event.label(),handler.getLanguage(),sources));
        mc.displayGuiScreen(parent);
    }
}
