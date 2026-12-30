package com.cosmiclogic.rangesight.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.chat.TextComponent;
import java.util.ArrayList;
import java.util.List;

/** The Range Sight settings screen for Minecraft 1.18.2 (older widgets; same pages as on newer versions). */
public final class SettingsScreen extends Screen implements SettingsRows.Host {

    private final Screen parent;
    private final String page;
    private final List<AbstractWidget> widgets = new ArrayList<>();
    private final List<SettingsRows.Spec> specs = new ArrayList<>();
    private int top;

    public SettingsScreen(Screen parent) {
        this(parent, "ranges");
    }

    public SettingsScreen(Screen parent, String page) {
        super(new TextComponent(I18n.get(SettingsRows.titleKey(page))));
        this.parent = parent;
        this.page = page;
    }

    String page() {
        return page;
    }

    @Override
    protected void init() {
        widgets.clear();
        specs.clear();
        RangeConfig config = RangeClient.config();
        top = Math.max(48, (height - (SettingsRows.rows() + 2) * SettingsRows.ROW) / 2 + SettingsRows.ROW + 6);
        for (final SettingsRows.Spec spec : SettingsRows.build(config, RangeClient.mcVersion(), page, this)) {
            int x = width / 2 + spec.x;
            int y = top + spec.row * SettingsRows.ROW;
            final String tip = SettingsRows.tip(spec, this);
            AbstractWidget w;
            if (spec.kind == SettingsRows.Kind.FIELD) {
                EditBox box = new EditBox(font, x, y, spec.width, 20, new TextComponent(spec.label()));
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
                Button.OnPress press = b -> {
                    SettingsRows.pressed(spec);
                    spec.press.run();
                    RangeClient.rescanSoon();
                    refresh(true);
                };
                w = tip == null
                        ? new Button(x, y, spec.width, 20, text(spec), press)
                        : new Button(x, y, spec.width, 20, text(spec), press,
                        (btn, pose, mouseX, mouseY) -> renderTooltip(pose, font.split(new TextComponent(tip), 220), mouseX, mouseY));
                w.active = spec.active;
            }
            addRenderableWidget(w);
            widgets.add(w);
            specs.add(spec);
        }
    }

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
        MutableComponent c = new TextComponent(spec.label());
        int color = spec.color();
        return color < 0 ? c : c.withStyle(s -> s.withColor(TextColor.fromRgb(color)));
    }

    @Override
    public void render(PoseStack pose, int mouseX, int mouseY, float partialTick) {
        renderBackground(pose);
        drawCenteredString(pose, font, title, width / 2, top - SettingsRows.ROW - 16, 0xFFFFFF);
        super.render(pose, mouseX, mouseY, partialTick);
    }

    @Override
    public String tr(String key, Object... args) {
        return I18n.get(key, args);
    }

    @Override
    public void showPage(String p) {
        minecraft.setScreen(new SettingsScreen(parent, p));
    }

    @Override
    public void preview() {
        SettingsRows.startPreview(this, 60);
        minecraft.setScreen(null);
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
        minecraft.setScreen(parent);
    }
}
