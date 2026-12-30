package com.cosmiclogic.rangesight.client;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * The Range Sight settings screen for Minecraft 1.12.2: the same five pages as on newer versions (laid out by
 * {@link SettingsRows}), with Preview, Reset to defaults and Done. Opened with its key or the mod list's "Config" button.
 */
public final class SettingsScreen12 extends GuiScreen implements SettingsRows.Host {

    private final GuiScreen parent;
    private final String page;
    private final List<SettingsRows.Spec> buttonSpecs = new ArrayList<>();
    private final List<GuiTextField> fields = new ArrayList<>();
    private final List<SettingsRows.Spec> fieldSpecs = new ArrayList<>();
    private int top;

    public SettingsScreen12(GuiScreen parent) {
        this(parent, "ranges");
    }

    public SettingsScreen12(GuiScreen parent, String page) {
        this.parent = parent;
        this.page = page;
    }

    String page() {
        return page;
    }

    @Override
    public void initGui() {
        buttonList.clear();
        buttonSpecs.clear();
        fields.clear();
        fieldSpecs.clear();
        top = Math.max(48, (height - (SettingsRows.rows() + 2) * SettingsRows.ROW) / 2 + SettingsRows.ROW + 6);
        for (SettingsRows.Spec spec : SettingsRows.build(RangeClient12.config(), RangeClient12.VERSION, page, this)) {
            int x = width / 2 + spec.x;
            int y = top + spec.row * SettingsRows.ROW;
            if (spec.kind == SettingsRows.Kind.FIELD) {
                GuiTextField f = new GuiTextField(fields.size(), fontRenderer, x + 1, y + 1, spec.width - 2, 18);
                f.setMaxStringLength(spec.max);
                f.setText(spec.label());
                fields.add(f);
                fieldSpecs.add(spec);
            } else {
                GuiButton b = new GuiButton(buttonList.size(), x, y, spec.width, 20, "");
                b.enabled = spec.active;
                buttonList.add(b);
                buttonSpecs.add(spec);
            }
        }
        refresh(true);
    }

    private void refresh(boolean fieldsToo) {
        for (int i = 0; i < buttonList.size(); i++) {
            GuiButton b = buttonList.get(i);
            SettingsRows.Spec spec = buttonSpecs.get(i);
            b.displayString = spec.label();
            int c = spec.color();
            b.packedFGColour = c < 0 ? 0 : (c == 0 ? 0x010101 : c);
        }
        if (fieldsToo) {
            for (int i = 0; i < fields.size(); i++) {
                GuiTextField f = fields.get(i);
                if (!f.isFocused() && !f.getText().equalsIgnoreCase(fieldSpecs.get(i).label())) {
                    f.setText(fieldSpecs.get(i).label());
                }
            }
        }
    }

    /** Does what clicking the button with this tooltip key does (automatic test). */
    boolean pressByTip(String tipKey) {
        for (GuiButton b : buttonList) {
            if (tipKey.equals(buttonSpecs.get(b.id).tip)) {
                actionPerformed(b);
                return true;
            }
        }
        return false;
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button.id >= 0 && button.id < buttonSpecs.size()) {
            SettingsRows.Spec spec = buttonSpecs.get(button.id);
            SettingsRows.pressed(spec);
            spec.press.run();
            RangeClient12.rescanSoon();
            if (mc.currentScreen == this) {
                refresh(true);
            }
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        for (int i = 0; i < fields.size(); i++) {
            GuiTextField f = fields.get(i);
            if (f.textboxKeyTyped(typedChar, keyCode)) {
                if (fieldSpecs.get(i).edit.apply(f.getText())) {
                    RangeClient12.rescanSoon();
                    refresh(false);
                }
                return;
            }
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        for (GuiTextField f : fields) {
            f.mouseClicked(mouseX, mouseY, mouseButton);
        }
    }

    @Override
    public void updateScreen() {
        for (GuiTextField f : fields) {
            f.updateCursorCounter();
        }
        if (page.equals(SettingsRows.QUICK)) {
            refresh(false); // the numbers found nearby
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        drawCenteredString(fontRenderer, I18n.format(SettingsRows.titleKey(page)), width / 2, top - SettingsRows.ROW - 16, 0xFFFFFF);
        super.drawScreen(mouseX, mouseY, partialTicks);
        for (GuiTextField f : fields) {
            f.drawTextBox();
        }
        for (GuiButton b : buttonList) {
            String tip = SettingsRows.tip(buttonSpecs.get(b.id), this);
            if (tip != null && b.isMouseOver()) {
                drawHoveringText(fontRenderer.listFormattedStringToWidth(tip, 220), mouseX, mouseY);
            }
        }
    }

    @Override
    public String tr(String key, Object... args) {
        return I18n.format(key, args);
    }

    @Override
    public void showPage(String p) {
        mc.displayGuiScreen(new SettingsScreen12(parent, p));
    }

    @Override
    public void preview() {
        SettingsRows.startPreview(this, 60);
        mc.displayGuiScreen(null);
    }

    @Override
    public boolean canPreview() {
        return mc != null && mc.world != null;
    }

    @Override
    public void close() {
        mc.displayGuiScreen(parent);
    }

    @Override
    public RangeStats stats() {
        return RangeClient12.stats();
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
