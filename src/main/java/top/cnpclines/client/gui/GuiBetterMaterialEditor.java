package top.cnpclines.client.gui;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import noppes.npcs.client.gui.custom.components.CustomGuiEntityDisplay;
import noppes.npcs.client.gui.mainmenu.GuiNpcDisplay;
import noppes.npcs.entity.EntityNPCInterface;
import noppes.npcs.entity.data.DataDisplay;
import noppes.npcs.shared.client.gui.components.GuiSliderNop;
import noppes.npcs.shared.client.gui.listeners.ISliderListener;
import top.cnpclines.client.CustomSkinsPack;

public class GuiBetterMaterialEditor extends Screen implements ISliderListener {

    private static final int PANEL_W = 420;
    private static final int PANEL_H = 232;
    private static final int TAB_H = 17;

    private static final int COL_BG = 0xFFC6C6C6;
    private static final int COL_LIGHT = 0xFFFFFFFF;
    private static final int COL_DARK = 0xFF555555;
    private static final int COL_TEXT = 0xFF404040;
    private static final int COL_HINT = 0xFFA04000;
    private static final int COL_DIVIDER = 0xFF808080;
    private static final int COL_TAB_OFF = 0xFFA0A0A0;
    private static final int COL_SLOT_A = 0xFF8B8B8B;
    private static final int COL_SLOT_B = 0xFF9E9E9E;
    private static final int COL_SLOT_EDGE = 0xFF373737;

    private static final String[] TAB_KEYS = {
        "cnpclines.tab.material", "cnpclines.tab.cape", "cnpclines.tab.overlay"
    };
    private static final String[] MAIN_PATHS = {
        "textures/entity/humanmale/",
        "textures/cloak/",
        "textures/overlays/",
    };
    private static final String[] ROOT_PATHS = {
        "textures/entity/",
        "textures/cloak/",
        "textures/overlays/",
    };
    private static final ResourceLocation[] TAB_ICONS = {
        new ResourceLocation("cnpclines", "textures/overlay/message/icons/skins.png"),
        new ResourceLocation("cnpclines", "textures/overlay/message/icons/cloak.png"),
        new ResourceLocation("cnpclines", "textures/overlay/message/icons/overlays.png"),
        new ResourceLocation("cnpclines", "textures/overlay/message/icons/management.png"),
    };

    private final Screen parent;
    private final java.util.function.Consumer<ResourceLocation> flagCommit;
    private String flagTexture;
    private final EntityNPCInterface npc;
    private final DataDisplay display;

    private final byte snapshotSkinType;
    private final String snapshotSkin;
    private final String snapshotSkinUrl;
    private final String snapshotCape;
    private final String snapshotOverlay;

    private int guiLeft;
    private int guiTop;

    private int tab;
    private int rotation;
    private boolean derived;
    private boolean closed;
    private boolean suspended;

    private EntryTreeView tree;
    private TextureEntryList list;
    private SearchResultView results;
    private GuiSliderNop slider;
    private EditBox textureBox;
    private EditBox searchBox;
    private String boxMessage = "";
    private GeckoMaterialPreview geckoPreview;

    public GuiBetterMaterialEditor(GuiNpcDisplay parent) {
        super(Component.translatable("cnpclines.editor.title"));
        this.parent = parent;
        this.flagCommit = null;
        this.npc = parent.npc;
        this.display = npc.display;
        this.snapshotSkinType = display.skinType;
        this.snapshotSkin = display.getSkinTexture();
        String skinUrl = display.getSkinUrl();
        this.snapshotSkinUrl = skinUrl == null ? "" : skinUrl;
        this.snapshotCape = display.getCapeTexture();
        this.snapshotOverlay = display.getOverlayTexture();
    }

    /** Uses the same directory tree, search and Skins manager for faction cloaks. */
    public GuiBetterMaterialEditor(Screen parent, EntityNPCInterface npc, String flag,
            java.util.function.Consumer<ResourceLocation> commit) {
        super(Component.translatable("cnpclines.faction.flag"));
        this.parent = parent;
        this.flagCommit = commit;
        this.flagTexture = flag;
        this.npc = npc;
        this.display = npc.display;
        this.snapshotSkinType = display.skinType;
        this.snapshotSkin = display.getSkinTexture();
        this.snapshotSkinUrl = display.getSkinUrl();
        this.snapshotCape = display.getCapeTexture();
        this.snapshotOverlay = display.getOverlayTexture();
        this.tab = 1;
    }

    boolean flagMode() { return this.flagCommit != null; }

    @Override
    protected void init() {
        this.suspended = false;
        this.guiLeft = (this.width - PANEL_W) / 2;
        this.guiTop = (this.height - PANEL_H) / 2;

        ResourceIndex.ensureFresh();
        if (!flagMode() && this.geckoPreview == null && net.minecraftforge.fml.ModList.get().isLoaded("cnpcgeckoaddon")) {
            this.geckoPreview = GeckoMaterialPreview.create(this.npc);
        }

        if (this.tree == null) {
            this.tree = new EntryTreeView(this.font);
            this.tree.setListener(new EntryTreeView.Listener() {
                @Override
                public void onDirChosen() {
                    refreshList();
                }
            });
            this.list = new TextureEntryList(this.font);
            this.list.setSkinThumbRenderer(this::drawSkinThumb);
            this.list.setListener(new TextureEntryList.Listener() {
                @Override
                public void onActivate(ResourceLocation location) {
                    applyTexture(location);
                }

                @Override
                public void onDelete(ResourceLocation location) {
                }
            });
            this.results = new SearchResultView(this.font);
            this.results.setListener((location, dirId) -> {
                applyTexture(location);
                locate(location, dirId);
            });
            this.results.setSkinThumbRenderer(this::drawSkinThumb);
        }
        this.tree.setBounds(this.guiLeft + 6, this.guiTop + 38, 108, 138);
        this.list.setBounds(this.guiLeft + 120, this.guiTop + 38, 190, 138);
        this.results.setBounds(this.guiLeft + 6, this.guiTop + 38, 304, 138);

        this.textureBox = new EditBox(this.font, this.guiLeft + 40, this.guiTop + 183, 270, 16,
            Component.literal(""));
        this.textureBox.setMaxLength(320);
        this.textureBox.setHint(Component.translatable("cnpclines.editor.texture_hint"));
        this.textureBox.setResponder(value -> this.boxMessage = "");
        this.addRenderableWidget(this.textureBox);

        this.searchBox = new EditBox(this.font, this.guiLeft + 6, this.guiTop + 20, 304, 16,
            Component.literal(""));
        this.searchBox.setMaxLength(64);
        this.searchBox.setHint(Component.translatable("cnpclines.search.hint"));
        this.searchBox.setResponder(value -> refreshSearch());
        this.addRenderableWidget(this.searchBox);
        refreshSearch();

        if (!this.derived) {
            resetView();
            this.derived = true;
        } else {
            refreshTree();
        }

        this.addRenderableWidget(new GreyButton(this.guiLeft + 8, this.guiTop + 206, 94, 20,
            Component.translatable("cnpclines.editor.manager"), button -> openManager()));
        this.addRenderableWidget(Button.builder(Component.translatable("cnpclines.common.save"), button -> saveAndReturn())
            .bounds(this.guiLeft + 284, this.guiTop + 206, 64, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("cnpclines.common.cancel"), button -> cancelAndReturn())
            .bounds(this.guiLeft + 350, this.guiTop + 206, 64, 20).build());

        if (!flagMode()) {
            this.slider = new GuiSliderNop(this, 0, this.guiLeft + 318, this.guiTop + 124, 94, 20,
                this.rotation / 360f);
            this.slider.setString(I18n.get("cnpclines.editor.rotate", this.rotation));
            this.addRenderableWidget(this.slider);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        TexturePreviewLoader.drain();
        renderBackground(graphics);
        drawTabsBack(graphics);
        drawPanel(graphics);
        drawTabsFront(graphics);
        if (searchActive()) {
            this.results.render(graphics, mouseX, mouseY);
        } else {
            this.tree.render(graphics, mouseX, mouseY);
            this.list.render(graphics, mouseX, mouseY);
        }
        drawPreview(graphics, mouseX, mouseY);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int index = tabAt(mouseX, mouseY);
            if (index >= 0) {
                switchTab(index);
                return true;
            }
        }
        if (searchActive()) {
            if (this.results.mouseClicked(mouseX, mouseY, button)) return true;
        } else {
            if (this.tree.mouseClicked(mouseX, mouseY, button)) return true;
            if (this.list.mouseClicked(mouseX, mouseY, button)) return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (!searchActive() && this.list.mouseDragged(mouseX, mouseY, button, dragX, dragY)) return true;
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (!searchActive() && this.list.mouseReleased(mouseX, mouseY, button)) return true;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (searchActive()) {
            if (this.results.mouseScrolled(mouseX, mouseY, delta)) return true;
        } else {
            if (this.tree.mouseScrolled(mouseX, mouseY, delta)) return true;
            if (this.list.mouseScrolled(mouseX, mouseY, delta)) return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public void mouseDragged(GuiSliderNop slider) {
        this.rotation = Math.round(slider.sliderValue * 360.0f);
        slider.setString(I18n.get("cnpclines.editor.rotate", this.rotation));
    }

    @Override
    public void mousePressed(GuiSliderNop slider) {
    }

    @Override
    public void mouseReleased(GuiSliderNop slider) {
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.searchBox != null && this.searchBox.isFocused()) {
            if (keyCode == 256 && !searchQuery().isEmpty()) {
                this.searchBox.setValue("");
                return true;
            }
            if ((keyCode == 257 || keyCode == 335) && searchActive()) {
                SearchResultView.Row row = this.results.first();
                if (row != null) {
                    applyTexture(row.location());
                    locate(row.location(), row.dirId());
                    return true;
                }
            }
        }
        if (this.textureBox != null && this.textureBox.isFocused()
            && (keyCode == 257 || keyCode == 335)) {
            applyBoxValue();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void applyBoxValue() {
        if (this.textureBox == null) {
            return;
        }
        String value = this.textureBox.getValue().trim();
        if (value.isEmpty()) {
            EntryTreeView.openDefault(this.tree, MAIN_PATHS[this.tab], ROOT_PATHS[this.tab]);
            refreshList();
            return;
        }
        if (value.startsWith("http")) {
            if (this.tab == 0) {
                try {
                    this.display.setSkinUrl(value);
                    this.npc.textureLocation = null;
                    if (this.list != null) {
                        this.list.setHighlight(null);
                    }
                    this.boxMessage = "";
                } catch (Exception e) {
                    this.boxMessage = I18n.get("cnpclines.editor.err_url");
                }
            } else {
                this.boxMessage = I18n.get("cnpclines.editor.err_url_skins_only");
            }
            return;
        }
        String ns = CustomSkinsPack.NAMESPACE;
        String path = value;
        int colon = value.indexOf(':');
        if (colon >= 0) {
            ns = value.substring(0, colon);
            path = value.substring(colon + 1);
        }
        if (path.isEmpty() || path.endsWith("/")) {
            String id = ns + ":" + path;
            if (EntryTreeView.exists(id)) {
                this.tree.configure(MAIN_PATHS[this.tab], id);
                refreshList();
            } else {
                this.boxMessage = I18n.get("cnpclines.editor.err_path_missing");
            }
            return;
        }
        ResourceLocation location = ResourceIndex.rlFor(ns, path);
        if (location != null) {
            applyTexture(this.tab, location);
            String parentId = ns + ":" + TextureEntryList.parentDir(path);
            if (EntryTreeView.exists(parentId)) {
                this.tree.configure(MAIN_PATHS[this.tab], parentId);
                refreshList();
            }
            return;
        }
        if (CustomSkinsPack.NAMESPACE.equals(ns)) {
            this.boxMessage = I18n.get("cnpclines.editor.err_path_missing");
            return;
        }
        try {
            location = new ResourceLocation(ns, path);
        } catch (Exception e) {
            this.boxMessage = I18n.get("cnpclines.editor.err_path_invalid");
            return;
        }
        applyTexture(this.tab, location);
    }

    private void syncBox() {
        if (this.textureBox == null) {
            return;
        }
        String value = currentString();
        if (value != null && !value.isEmpty() && !value.startsWith("http")) {
            value = ResourceIndex.toDisplay(value);
        }
        this.textureBox.setValue(value == null ? "" : value);
        this.boxMessage = "";
    }

    @Override
    public void onClose() {
        cancelAndReturn();
    }

    @Override
    public void removed() {
        if (this.closed || this.suspended) {
            return;
        }
        restoreSnapshot();
    }

    void applyTexture(int tab, ResourceLocation location) {
        if (location == null) {
            return;
        }
        String value = location.toString();
        if (flagMode()) {
            if (tab != 1) return;
            if (!ResourceIndex.toOriginal(location.getNamespace(), location.getPath()).startsWith("textures/cloak/")) return;
            this.flagTexture = value;
            if (this.list != null) this.list.setHighlight(location);
            syncBox();
            return;
        }
        if (tab == 0) {
            this.display.setSkinTexture(value);
        } else if (tab == 1) {
            this.display.setCapeTexture(value);
        } else {
            this.display.setOverlayTexture(value);
        }
        this.npc.textureLocation = null;
        this.npc.textureCloakLocation = null;
        this.npc.textureGlowLocation = null;
        if (this.list != null) {
            this.list.setHighlight(location);
        }
        syncBox();
    }

    private void applyTexture(ResourceLocation location) {
        applyTexture(this.tab, location);
    }

    private void switchTab(int nextTab) {
        if (flagMode() && nextTab != 1) return;
        if (nextTab == this.tab) return;
        this.tab = nextTab;
        if (this.searchBox != null) {
            this.searchBox.setValue("");
        }
        resetView();
    }

    private void resetView() {
        String main = MAIN_PATHS[this.tab];
        String dir = main;
        String select = null;
        ResourceLocation current = currentTexture();
        String folder = null;
        if (current != null) {
            String original = ResourceIndex.toOriginal(current.getNamespace(), current.getPath());
            if (original.startsWith(ROOT_PATHS[this.tab])) {
                folder = current.getNamespace() + ":" + TextureEntryList.parentDir(original);
            }
        } else if (EntryTreeView.exists(main)) {
            folder = main;
        }
        if (folder != null && EntryTreeView.exists(folder)) {
            String parent = EntryTreeView.parentOf(folder);
            String parentPath = EntryTreeView.pathOf(parent);
            if (parentPath != null && parentPath.startsWith(ROOT_PATHS[this.tab])
                && EntryTreeView.exists(parent)) {
                dir = parent;
                select = folder;
            } else {
                dir = folder;
            }
        }
        this.tree.configure(main, dir);
        if (select != null) {
            this.tree.restoreSelection(select);
        }
        refreshList();
    }

    private void refreshTree() {
        this.tree.configure(MAIN_PATHS[this.tab], this.tree.currentDir());
        refreshList();
    }

    private void refreshList() {
        this.list.setPreviewMode(flagMode() ? TextureEntryList.FLAG_PREVIEW : this.tab);
        this.list.setSwipeEnabled(false);
        String dir = this.tree.displayDir();
        this.list.setItems(ResourceIndex.filesIn(EntryTreeView.nsOf(dir), EntryTreeView.pathOf(dir)));
        this.list.setHighlight(currentTexture());
        syncBox();
    }

    private String searchQuery() {
        return this.searchBox == null ? "" : this.searchBox.getValue().trim();
    }

    private boolean searchActive() {
        return !searchQuery().isEmpty();
    }

    private void refreshSearch() {
        if (this.results == null) {
            return;
        }
        String query = searchQuery();
        this.results.setPreviewMode(flagMode() ? TextureEntryList.FLAG_PREVIEW : this.tab);
        this.results.setHighlight(currentTexture());
        this.results.setScope(EntryTreeView.displayPath(
            CustomSkinsPack.NAMESPACE + ":" + ROOT_PATHS[this.tab]));
        List<SearchResultView.Row> rows = new ArrayList<>();
        if (!query.isEmpty()) {
            for (ResourceLocation location : ResourceIndex.search(ROOT_PATHS[this.tab], query)) {
                String original = ResourceIndex.toOriginal(location.getNamespace(), location.getPath());
                String dirId = location.getNamespace() + ":" + TextureEntryList.parentDir(original);
                rows.add(new SearchResultView.Row(location, dirId,
                    TextureEntryList.fileName(location), EntryTreeView.displayPath(dirId)));
            }
        }
        this.results.setResults(rows);
    }

    private void locate(ResourceLocation location, String dirId) {
        if (this.searchBox != null) {
            this.searchBox.setValue("");
            this.searchBox.setFocused(false);
        }
        if (EntryTreeView.exists(dirId)) {
            this.tree.configure(MAIN_PATHS[this.tab], dirId);
            this.tree.restoreSelection(dirId);
        }
        refreshList();
        this.list.selectLocation(location);
    }

    private void openManager() {
        this.suspended = true;
        this.minecraft.setScreen(new GuiSkinsManager(this));
    }

    private String currentString() {
        if (flagMode()) return this.flagTexture;
        if (this.tab == 0) {
            String url = this.display.getSkinUrl();
            if (this.display.skinType == 2 && url != null && !url.isEmpty()) {
                return url;
            }
            return this.display.getSkinTexture();
        }
        if (this.tab == 1) return this.display.getCapeTexture();
        return this.display.getOverlayTexture();
    }

    private ResourceLocation currentTexture() {
        return currentTextureFor(this.tab);
    }

    ResourceLocation currentTextureFor(int tab) {
        String value;
        if (flagMode()) {
            if (tab != 1) return null;
            value = this.flagTexture;
        } else if (tab == 0) {
            value = this.display.getSkinTexture();
        } else if (tab == 1) {
            value = this.display.getCapeTexture();
        } else {
            value = this.display.getOverlayTexture();
        }
        if (value == null || value.isEmpty() || value.startsWith("http")) return null;
        String ns = CustomSkinsPack.NAMESPACE;
        String path = value;
        int colon = value.indexOf(':');
        if (colon >= 0) {
            ns = value.substring(0, colon);
            path = value.substring(colon + 1);
        }
        ResourceLocation resolved = ResourceIndex.rlFor(ns, path);
        if (resolved != null) {
            return resolved;
        }
        try {
            return new ResourceLocation(value);
        } catch (Exception ignored) {
        }
        return null;
    }

    private void saveAndReturn() {
        if (flagMode()) {
            ResourceLocation flag = currentTexture();
            if (flag == null) return;
            this.closed = true;
            this.flagCommit.accept(flag);
            this.minecraft.setScreen(this.parent);
            return;
        }
        this.closed = true;
        this.npc.textureLocation = null;
        this.npc.textureCloakLocation = null;
        this.npc.textureGlowLocation = null;
        ((GuiNpcDisplay)this.parent).save();
        this.minecraft.setScreen(this.parent);
        ((GuiNpcDisplay)this.parent).initGui();
    }

    private void cancelAndReturn() {
        this.closed = true;
        restoreSnapshot();
        this.minecraft.setScreen(this.parent);
        if (this.parent instanceof GuiNpcDisplay displayParent) displayParent.initGui();
    }

    private void restoreSnapshot() {
        if (flagMode()) return;
        this.display.setSkinTexture(this.snapshotSkin);
        try {
            this.display.setSkinUrl(this.snapshotSkinUrl);
        } catch (Exception ignored) {
        }
        this.display.setCapeTexture(this.snapshotCape);
        this.display.setOverlayTexture(this.snapshotOverlay);
        this.display.skinType = this.snapshotSkinType;
        this.npc.textureLocation = null;
        this.npc.textureCloakLocation = null;
        this.npc.textureGlowLocation = null;
    }

    private void drawPanel(GuiGraphics graphics) {
        int x = this.guiLeft;
        int y = this.guiTop;
        graphics.fill(x, y, x + PANEL_W, y + PANEL_H, COL_BG);
        graphics.fill(x, y, x + PANEL_W, y + 1, COL_LIGHT);
        graphics.fill(x, y, x + 1, y + PANEL_H, COL_LIGHT);
        graphics.fill(x, y + PANEL_H - 1, x + PANEL_W, y + PANEL_H, COL_DARK);
        graphics.fill(x + PANEL_W - 1, y, x + PANEL_W, y + PANEL_H, COL_DARK);

        String title = I18n.get(flagMode() ? "cnpclines.faction.flag_picker" : "cnpclines.editor.title");
        graphics.drawString(this.font, title, x + 8, y + 7, COL_TEXT, false);
        String hint = null;
        if (this.tab == 0 && this.display.skinType != 0) {
            hint = this.display.skinType == 1
                ? I18n.get("cnpclines.editor.current_player_skin")
                : I18n.get("cnpclines.editor.current_url_skin");
            graphics.drawString(this.font, hint, x + 78, y + 7, COL_HINT, false);
        }
        int pathX = 8 + this.font.width(title) + 6;
        if (hint != null) {
            pathX = Math.max(pathX, 78 + this.font.width(hint) + 6);
        }
        String path = EntryTreeView.displayPath(this.tree.displayDir());
        if (this.tree.hoveringFolder()) {
            path = path + I18n.get("cnpclines.common.double_click");
        }
        graphics.drawString(this.font,
            ellipsize(path, this.guiLeft + PANEL_W - 8 - (x + pathX)),
            x + pathX, y + 7, COL_TEXT, false);

        graphics.fill(x + 8, y + 180, x + 412, y + 181, COL_DIVIDER);
        graphics.drawString(this.font, I18n.get("cnpclines.editor.current_label"), x + 8, y + 186, COL_TEXT, false);
        if (this.boxMessage != null && !this.boxMessage.isEmpty()) {
            graphics.drawString(this.font, ellipsize(this.boxMessage, 92),
                x + 316, y + 186, 0xFFC04040, false);
        }
    }

    private void drawTabsBack(GuiGraphics graphics) {
        if (flagMode()) return;
        int[][] rects = tabRects();
        for (int i = 0; i < rects.length; i++) {
            if (i == this.tab) {
                continue;
            }
            int tx = rects[i][0];
            int ty = rects[i][1];
            int tw = rects[i][2];
            graphics.fill(tx, ty, tx + tw, this.guiTop, COL_TAB_OFF);
            graphics.fill(tx, ty, tx + tw, ty + 1, COL_LIGHT);
            graphics.drawString(this.font, I18n.get(TAB_KEYS[i]), tx + 26, this.guiTop - 4,
                0xFFFFFFFF, false);
            graphics.blit(TAB_ICONS[i], tx + 8, this.guiTop - 8, 16, 16,
                0.0F, 0.0F, 16, 16, 16, 16);
        }
    }

    private void drawTabsFront(GuiGraphics graphics) {
        if (flagMode()) return;
        int[][] rects = tabRects();
        int i = this.tab;
        int tx = rects[i][0];
        int ty = rects[i][1];
        int tw = rects[i][2];
        graphics.fill(tx, ty, tx + tw, this.guiTop + 1, COL_BG);
        graphics.fill(tx, ty, tx + 1, this.guiTop + 1, COL_LIGHT);
        graphics.fill(tx, ty, tx + tw, ty + 1, COL_LIGHT);
        graphics.fill(tx + tw - 1, ty, tx + tw, this.guiTop + 1, COL_DARK);
        graphics.drawString(this.font, I18n.get(TAB_KEYS[i]), tx + 26, ty + 4, 0xFF000000, false);
        graphics.blit(TabIcons.black(TAB_ICONS[i]), tx + 8, ty + 1, 16, 16,
            0.0F, 0.0F, 16, 16, 16, 16);
    }

    private int[][] tabRects() {
        int top = Math.max(0, this.guiTop - TAB_H);
        int height = this.guiTop + 1 - top;
        int[][] rects = new int[TAB_KEYS.length][4];
        int tx = this.guiLeft + 6;
        for (int i = 0; i < TAB_KEYS.length; i++) {
            int tw = tabWidth(I18n.get(TAB_KEYS[i]));
            rects[i] = new int[]{tx, top, tw, height};
            tx += tw + 2;
        }
        return rects;
    }

    private int tabWidth(String label) {
        return Math.max(36, this.font.width(label) + 34);
    }

    private int tabAt(double mouseX, double mouseY) {
        if (flagMode()) return -1;
        int[][] rects = tabRects();
        for (int i = 0; i < rects.length; i++) {
            if (mouseX >= rects[i][0] && mouseX < rects[i][0] + rects[i][2]
                && mouseY >= rects[i][1] && mouseY < rects[i][1] + rects[i][3]) {
                return i;
            }
        }
        return -1;
    }

    private void drawPreview(GuiGraphics graphics, int mouseX, int mouseY) {
        if (flagMode()) {
            graphics.pose().pushPose();
            graphics.pose().translate(this.guiLeft + 365, this.guiTop + 20, 0);
            graphics.pose().scale(1.5f, 1.5f, 1);
            graphics.drawCenteredString(this.font, I18n.get("cnpclines.faction.flag"), 0, 0, COL_TEXT);
            graphics.pose().popPose();
            graphics.enableScissor(this.guiLeft + 318, this.guiTop + 38, this.guiLeft + 412, this.guiTop + 176);
            top.cnpclines.faction.client.FactionScreen.drawFlag(graphics, this.flagTexture,
                this.guiLeft + 331, this.guiTop + 42, 68, 130);
            graphics.disableScissor();
            return;
        }
        graphics.drawCenteredString(this.font, I18n.get("cnpclines.editor.npc_preview"), this.guiLeft + 365,
            this.guiTop + 22, COL_TEXT);
        drawNpc(graphics, this.guiLeft + 365, this.guiTop + 116, 1.3f, this.rotation,
            94, 78);
    }

    private void drawNpc(GuiGraphics graphics, int x, int y, float zoom, int angle, int width, int height) {
        if (this.geckoPreview != null) {
            this.geckoPreview.render(graphics, x - width / 2, y - height, width, height, angle);
            return;
        }
        // CNPC copies this cache to its model NPC before the renderer resolves the skin.
        if (this.npc.textureLocation == null) {
            this.minecraft.getEntityRenderDispatcher().getRenderer(this.npc).getTextureLocation(this.npc);
        }
        graphics.enableScissor(x - width / 2, y - height, x + width / 2, y);
        try {
            CustomGuiEntityDisplay.drawEntity(graphics, this.npc, x, y, zoom, angle, 0, 0,
                0f, 0f, false, false);
        } finally {
            graphics.disableScissor();
        }
    }

    public void drawSkinThumb(GuiGraphics graphics, ResourceLocation location,
        int x, int y, int size, boolean back) {
        if (location == null) {
            return;
        }
        String previousSkin = this.display.getSkinTexture();
        byte previousType = this.display.skinType;
        try {
            this.display.setSkinTexture(location.toString());
            this.npc.textureLocation = null;
            drawNpc(graphics, x + size / 2, y + size, 0.40f, back ? 180 : 0, size, size);
        } catch (Exception ignored) {
        } finally {
            this.display.setSkinTexture(previousSkin);
            this.display.skinType = previousType;
            this.npc.textureLocation = null;
        }
    }

    /** Loaded only after the optional CE mod is present; no Gecko classes leak into the base screen. */
    private static final class GeckoMaterialPreview {
        private final EntityNPCInterface npc;
        private final com.goodbird.cnpcgeckoaddon.client.gui.GeckoPreview preview;

        private GeckoMaterialPreview(EntityNPCInterface npc) {
            this.npc = npc;
            this.preview = new com.goodbird.cnpcgeckoaddon.client.gui.GeckoPreview(npc);
        }

        static GeckoMaterialPreview create(EntityNPCInterface npc) {
            return ((com.goodbird.cnpcgeckoaddon.mixin.IDataDisplay)npc.display).hasCustomModel()
                ? new GeckoMaterialPreview(npc) : null;
        }

        void render(GuiGraphics graphics, int x, int y, int width, int height, int angle) {
            var data = ((com.goodbird.cnpcgeckoaddon.mixin.IDataDisplay)this.npc.display).getCustomModelData();
            // CE reserves 8 px per edge; the 24 px thumbnails need only 2 px per edge.
            float zoom = width == height ? (width - 4f) / (width - 16f) : 1;
            this.preview.render(graphics, x, y, width, height, data.getModel(), data.getAnimFile(),
                com.goodbird.cnpcgeckoaddon.utils.NpcTextureUtils.getNpcTexture(this.npc),
                ResourceLocation.tryParse(this.npc.display.getOverlayTexture()), data.getIdleAnim(), angle, zoom);
        }
    }

    private String ellipsize(String text, int maxWidth) {
        return TextureEntryList.ellipsize(this.font, text, maxWidth);
    }
}
