package com.cosmiclogic.rangesight.client;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;

import java.util.ArrayList;
import java.util.List;

/**
 * The Range Sight settings screen (Minecraft 1.20 and newer): five pages of settings laid out by {@link SettingsRows},
 * with Preview (hide the screen for 3 seconds), Reset to defaults and Done. Opened with its key (numpad . by default)
 * or from the loader's mod list. Every change is saved and shown right away. Minecraft 1.16.5 to 1.19.2 and 1.12.2
 * get their own copy with the older widgets.
 */
public final class SettingsScreen extends Screen implements SettingsRows.Host {

    private final Screen parent;
    private final String page;
    private final List<AbstractWidget> widgets = new ArrayList<>();
    private final List<SettingsRows.Spec> specs = new ArrayList<>();

    public SettingsScreen(Screen parent) {
        this(parent, "ranges");
    }

    public SettingsScreen(Screen parent, String page) {
        super(Component.literal(I18n.get(SettingsRows.titleKey(page))));
        this.parent = parent;
        this.page = page;
    }

    /** The page shown (automatic test). */
    String page() {
        return page;
    }

    @Override
    protected void init() {
        widgets.clear();
        specs.clear();
        RangeConfig config = RangeClient.config();
        int top = Math.max(48, (height - (SettingsRows.rows() + 2) * SettingsRows.ROW) / 2 + SettingsRows.ROW + 6);
        addRenderableWidget(new StringWidget(0, top - SettingsRows.ROW - 16, width, 9, title, font));
        for (final SettingsRows.Spec spec : SettingsRows.build(config, RangeClient.mcVersion(), page, this)) {
            int x = width / 2 + spec.x;
            int y = top + spec.row * SettingsRows.ROW;
            String tip = SettingsRows.tip(spec, this);
            AbstractWidget w;
            if (spec.kind == SettingsRows.Kind.FIELD) {
                EditBox box = new EditBox(font, x, y, spec.width, 20, Component.literal(spec.label()));
                box.setMaxLength(spec.max);
                box.setValue(spec.label());
                box.setResponder(text -> {
                    if (spec.edit.apply(text)) {
                        RangeClient.rescanSoon();
                        refresh(false);
                    }
                });
                w = box;
            } else {
                w = Button.builder(text(spec), b -> {
                    SettingsRows.pressed(spec);
                    spec.press.run();
                    RangeClient.rescanSoon();
                    refresh(true);
                }).bounds(x, y, spec.width, 20).build();
                w.active = spec.active;
            }
            if (tip != null) {
                w.setTooltip(Tooltip.create(Component.literal(tip)));
            }
            widgets.add(addRenderableWidget(w));
            specs.add(spec);
        }
    }

    /** Updates every label (and the color boxes, unless one is being typed in). */
    /** Does what clicking the button with this tooltip key does (automatic test). */
    boolean pressByTip(String tipKey) {
        for (SettingsRows.Spec spec : specs) {
            if (tipKey.equals(spec.tip) && spec.kind == SettingsRows.Kind.BUTTON) {
                SettingsRows.pressed(spec);
                spec.press.run();
                RangeClient.rescanSoon();
                refresh(true);
                return true;
            }
        }
        return false;
    }

    private void refresh(boolean boxesToo) {
        for (int i = 0; i < widgets.size(); i++) {
            AbstractWidget w = widgets.get(i);
            SettingsRows.Spec spec = specs.get(i);
            if (w instanceof EditBox) {
                EditBox box = (EditBox) w;
                if (boxesToo && !box.isFocused() && !box.getValue().equalsIgnoreCase(spec.label())) {
                    box.setValue(spec.label());
                }
            } else {
                w.setMessage(text(spec));
            }
        }
    }

    private static Component text(SettingsRows.Spec spec) {
        MutableComponent c = Component.literal(spec.label());
        int color = spec.color();
        return color < 0 ? c : c.withStyle(s -> s.withColor(TextColor.fromRgb(color)));
    }

    @Override
    public String tr(String key, Object... args) {
        return I18n.get(key, args);
    }

    @Override
    public void showPage(String p) {
        Screens.open(minecraft, new SettingsScreen(parent, p));
    }

    @Override
    public void preview() {
        SettingsRows.startPreview(this, 60);
        Screens.open(minecraft, null);
    }

    @Override
    public void tick() {
        super.tick();
        if (page.equals(SettingsRows.QUICK)) {
            refresh(false); // the numbers found nearby
        }
    }

    @Override
    public RangeStats stats() {
        return RangeClient.stats();
    }

    @Override
    public boolean canPreview() {
        return minecraft != null && minecraft.level != null;
    }

    @Override
    public void close() {
        onClose();
    }

    @Override
    public void onClose() {
        Screens.open(minecraft, parent);
    }
}
