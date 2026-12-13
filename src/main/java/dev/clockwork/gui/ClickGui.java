package dev.clockwork.gui;

import dev.clockwork.ClockworkClient;
import dev.clockwork.module.Category;
import dev.clockwork.module.Module;
import dev.clockwork.module.ModuleManager;
import dev.clockwork.setting.Settings.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/**
 * CLOCK CLIENT's compact, responsive control center.
 * Left-click toggles a module, right-click expands its settings.
 */
public final class ClickGui extends Screen {
    private static final int PANEL = 0xF00D0D12;
    private static final int PANEL_EDGE = 0xFF39313A;
    private static final int HEADER = 0xFF15131A;
    private static final int CARD = 0xFF1B1921;
    private static final int CARD_HOVER = 0xFF28232D;
    private static final int ROW = 0xFF211E27;
    private static final int ACCENT = 0xFFE0B66A;
    private static final int ACCENT_DARK = 0xFF80603B;
    private static final int CRIMSON = 0xFF9E3044;
    private static final int TEXT = 0xFFF0E8DA;
    private static final int MUTED = 0xFF9D91A0;
    private static final int TRACK = 0xFF0C0B10;

    private static final int MODULE_H = 46;
    private static final int SETTING_H = 18;
    private static final int GAP = 7;

    private record Hit(int x, int y, int w, int h,
                       Consumer<MouseButtonEvent> click, Consumer<Double> drag) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private final List<Hit> hits = new ArrayList<>();
    private Hit dragging;
    private Category selected = Category.RENDER;
    private int scroll;
    private final long openedAt = System.currentTimeMillis();

    public ClickGui() {
        super(Component.literal("CLOCK CLIENT"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int panelWidth() {
        return Math.min(780, Math.max(320, width - 28));
    }

    private int panelHeight() {
        return Math.min(height - 24, Math.max(240, height - 32));
    }

    private int panelX() {
        return (width - panelWidth()) / 2;
    }

    private int panelY() {
        return (height - panelHeight()) / 2;
    }

    private int bodyTop() {
        return panelY() + 104;
    }

    private int bodyBottom() {
        return panelY() + panelHeight() - 34;
    }

    private int contentHeight() {
        int total = 0;
        for (Module module : ModuleManager.in(selected)) {
            total += moduleCardHeight(module) + GAP;
        }
        return total;
    }

    private int moduleCardHeight(Module module) {
        return MODULE_H + (module.expanded ? 7 + settingsHeight(module) : 0);
    }

    private int settingsHeight(Module module) {
        int total = 0;
        for (Object setting : module.settings) {
            total += setting instanceof Color ? SETTING_H * 3 : SETTING_H;
        }
        return total;
    }

    private void clampScroll() {
        int visible = Math.max(0, bodyBottom() - bodyTop());
        scroll = Math.max(0, Math.min(scroll, Math.max(0, contentHeight() - visible)));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        hits.clear();
        clampScroll();

        float fade = Math.min(1.0f, (System.currentTimeMillis() - openedAt) / 170.0f);
        int shade = ((int) (150 * fade) << 24);
        g.fill(0, 0, width, height, shade);

        int px = panelX(), py = panelY(), pw = panelWidth(), ph = panelHeight();
        rounded(g, px, py, pw, ph, PANEL);
        rounded(g, px, py, pw, 74, HEADER);
        g.fill(px + 1, py + 73, px + pw - 1, py + 75, PANEL_EDGE);

        // Logo and client identity.
        g.blit(RenderPipelines.GUI_TEXTURED, ClockworkClient.LOGO,
                px + 18, py + 15, 0, 0, 42, 42, 256, 256);
        g.drawString(font, "CLOCK CLIENT", px + 70, py + 19, ACCENT, true);
        g.drawString(font, "MECHANICAL CONTROL CENTER", px + 70, py + 34, MUTED, false);
        g.drawString(font, "FABRIC 1.21.11  /  v0.1.0", px + 70, py + 48, 0xFF716777, false);

        int enabled = 0;
        for (Module module : ModuleManager.MODULES) if (module.enabled) enabled++;
        String status = enabled + " ACTIVE  /  " + ModuleManager.MODULES.size() + " MODULES";
        g.drawString(font, status, px + pw - font.width(status) - 18, py + 28, enabled > 0 ? ACCENT : MUTED, false);

        drawTabs(g, mouseX, mouseY, px, py, pw);

        // Body viewport background. Off-screen rows are culled so they cannot paint over the footer.
        int top = bodyTop(), bottom = bodyBottom();
        g.fill(px + 12, top - 4, px + pw - 12, bottom + 2, 0x7708060B);
        drawModules(g, mouseX, mouseY, px + 16, top, pw - 32, bottom);

        // Footer is always visible.
        int fy = py + ph - 25;
        g.fill(px + 1, fy - 5, px + pw - 1, fy - 4, PANEL_EDGE);
        g.drawString(font, "LMB  Toggle     RMB  Settings     Scroll  Browse",
                px + 17, fy + 2, MUTED, false);
        String close = "ESC CLOSE  /  REBIND IN OPTIONS > CONTROLS";
        g.drawString(font, close, px + pw - font.width(close) - 17, fy + 2, ACCENT_DARK, false);
    }

    private void drawTabs(GuiGraphics g, int mx, int my, int px, int py, int pw) {
        int x = px + 17;
        int y = py + 82;
        int tabW = 116;
        for (Category category : Category.values()) {
            int count = ModuleManager.in(category).size();
            int w = tabW;
            boolean active = selected == category;
            boolean hover = mx >= x && mx < x + w && my >= y && my < y + 22;
            g.fill(x, y, x + w, y + 22, active ? 0xFF342A27 : hover ? CARD_HOVER : 0xFF17151B);
            if (active) {
                g.fill(x, y + 20, x + w, y + 22, ACCENT);
            }
            String label = category.label.toUpperCase();
            g.drawString(font, label, x + 10, y + 7, active ? ACCENT : TEXT, false);
            String n = Integer.toString(count);
            g.drawString(font, n, x + w - font.width(n) - 10, y + 7, MUTED, false);
            final Category target = category;
            hits.add(new Hit(x, y, w, 22, e -> {
                selected = target;
                scroll = 0;
            }, null));
            x += tabW + 7;
        }

        String section = selected.label.toUpperCase() + " MODULES";
        g.drawString(font, section, px + pw - font.width(section) - 18, y + 7, MUTED, false);
    }

    private void drawModules(GuiGraphics g, int mx, int my, int x, int y, int w, int bottom) {
        int cy = y - scroll;
        for (Module module : ModuleManager.in(selected)) {
            int totalH = moduleCardHeight(module);
            boolean fullyVisible = cy >= y && cy + totalH <= bottom;
            if (fullyVisible) {
                drawModule(g, module, x, cy, w, mx, my);
            }
            cy += totalH + GAP;
        }

        if (ModuleManager.in(selected).isEmpty()) {
            g.drawCenteredString(font, "No modules in this category yet.",
                    x + w / 2, y + 24, MUTED);
        } else if (contentHeight() > bottom - y) {
            String hint = "SCROLL  " + (scroll + 1) + " / " + Math.max(1, contentHeight() - (bottom - y) + 1);
            g.drawString(font, hint, x + w - font.width(hint), bottom - 10, 0xFF766B78, false);
        }
    }

    private void drawModule(GuiGraphics g, Module module, int x, int y, int w, int mx, int my) {
        boolean hover = mx >= x && mx < x + w && my >= y && my < y + MODULE_H;
        g.fill(x, y, x + w, y + MODULE_H, hover ? CARD_HOVER : CARD);
        g.fill(x, y, x + 3, y + MODULE_H, module.enabled ? ACCENT : PANEL_EDGE);

        g.drawString(font, module.name, x + 13, y + 9,
                module.enabled ? ACCENT : TEXT, true);
        g.drawString(font, module.description, x + 13, y + 25, MUTED, false);

        String settingsHint = module.settings.isEmpty()
                ? "" : (module.expanded ? "SETTINGS  -" : "SETTINGS  +");
        if (!settingsHint.isEmpty()) {
            g.drawString(font, settingsHint,
                    x + w - font.width(settingsHint) - 66, y + 17, MUTED, false);
        }
        drawToggle(g, x + w - 51, y + 17, module.enabled);

        hits.add(new Hit(x, y, w, MODULE_H, event -> {
            if (event.button() == 0) {
                module.toggle();
                ModuleManager.save();
            } else if (event.button() == 1 && !module.settings.isEmpty()) {
                module.expanded = !module.expanded;
                clampScroll();
            }
        }, null));

        if (module.expanded) {
            int sy = y + MODULE_H + 7;
            int sh = settingsHeight(module);
            g.fill(x + 5, sy - 3, x + w - 5, sy + sh + 2, 0xAA100E14);
            int settingX = x + 14;
            int settingW = w - 28;
            for (Object setting : module.settings) {
                sy = drawSetting(g, module, setting, settingX, sy, settingW);
            }
        }
    }

    private int drawSetting(GuiGraphics g, Module module, Object setting, int x, int y, int w) {
        if (setting instanceof Bool bool) {
            g.drawString(font, bool.name, x, y + 5, TEXT, false);
            drawToggle(g, x + w - 22, y + 4, bool.on());
            hits.add(new Hit(x, y, w, SETTING_H, event -> {
                bool.value = !bool.value;
                module.onSettingChanged();
                ModuleManager.save();
            }, null));
            return y + SETTING_H;
        }

        if (setting instanceof Mode mode) {
            g.drawString(font, mode.name, x, y + 5, MUTED, false);
            String value = "<  " + mode.value + "  >";
            g.drawString(font, value, x + w - font.width(value), y + 5, ACCENT, false);
            hits.add(new Hit(x, y, w, SETTING_H, event -> {
                mode.cycle(event.button() == 1 ? -1 : 1);
                module.onSettingChanged();
                ModuleManager.save();
            }, null));
            return y + SETTING_H;
        }

        if (setting instanceof Num num) {
            drawSlider(g, num.name, formatNumber(num), num.get(),
                    (num.get() - num.min) / Math.max(0.000001, num.max - num.min),
                    x, y, w, fraction -> num.set(num.min + fraction * (num.max - num.min)));
            return y + SETTING_H;
        }

        if (setting instanceof Color color) {
            g.drawString(font, color.name + (color.rainbow ? "  /  RAINBOW" : ""),
                    x, y + 3, TEXT, false);
            int barY = y + 12;
            for (int i = 0; i < w; i++) {
                int rgb = java.awt.Color.HSBtoRGB(i / (float) Math.max(1, w), color.sat, color.bri);
                g.fill(x + i, barY, x + i + 1, barY + 4, rgb);
            }
            int marker = x + (int) (color.value * Math.max(0, w - 1));
            g.fill(marker - 1, barY - 2, marker + 2, barY + 6, 0xFFFFFFFF);
            hits.add(new Hit(x, barY - 3, w, 10, event -> {
                if (event.button() == 1) {
                    color.rainbow = !color.rainbow;
                    module.onSettingChanged();
                    ModuleManager.save();
                } else {
                    color.value = clamp((float) ((event.x() - x) / w));
                }
            }, mouse -> color.value = clamp((float) ((mouse - x) / w))));

            drawSlider(g, "Opacity", (int) (color.alpha * 100) + "%", color.alpha,
                    color.alpha, x, y + SETTING_H, w, fraction -> color.alpha = fraction.floatValue());
            drawSlider(g, "Brightness", (int) (color.bri * 100) + "%", color.bri,
                    color.bri, x, y + SETTING_H * 2, w, fraction -> color.bri = fraction.floatValue());
            return y + SETTING_H * 3;
        }

        return y + SETTING_H;
    }

    private void drawSlider(GuiGraphics g, String name, String value, double displayValue,
                            double fraction, int x, int y, int w, Consumer<Double> set) {
        double f = Math.max(0.0, Math.min(1.0, fraction));
        g.drawString(font, name, x, y + 3, MUTED, false);
        g.drawString(font, value, x + w - font.width(value), y + 3, TEXT, false);
        int trackY = y + 13;
        g.fill(x, trackY, x + w, trackY + 2, TRACK);
        g.fill(x, trackY, x + (int) (w * f), trackY + 2, ACCENT_DARK);
        int knob = x + (int) (w * f);
        g.fill(knob - 1, trackY - 2, knob + 2, trackY + 4, ACCENT);

        Consumer<Double> apply = mouse -> set.accept(Math.max(0.0, Math.min(1.0, (mouse - x) / w)));
        hits.add(new Hit(x, y + 8, w, 10, event -> apply.accept(event.x()), apply));
    }

    private String formatNumber(Num number) {
        if (number.step >= 1.0) return Integer.toString(number.i());
        if (number.step >= 0.1) return String.format(java.util.Locale.ROOT, "%.1f", number.get());
        return String.format(java.util.Locale.ROOT, "%.2f", number.get());
    }

    private void drawToggle(GuiGraphics g, int x, int y, boolean enabled) {
        int color = enabled ? CRIMSON : TRACK;
        g.fill(x, y, x + 36, y + 13, color);
        g.fill(x + 1, y + 1, x + 35, y + 12, color);
        int knobX = enabled ? x + 21 : x + 3;
        g.fill(knobX, y + 2, knobX + 11, y + 11, enabled ? ACCENT : MUTED);
    }

    private void rounded(GuiGraphics g, int x, int y, int w, int h, int color) {
        if (w <= 0 || h <= 0) return;
        g.fill(x + 2, y, x + w - 2, y + h, color);
        g.fill(x, y + 2, x + w, y + h - 2, color);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, PANEL_EDGE);
        g.fill(x + 2, y + 2, x + w - 2, y + h - 2, color);
    }

    private static float clamp(float value) {
        return Math.max(0.0f, Math.min(1.0f, value));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit hit = hits.get(i);
            if (hit.contains(event.x(), event.y())) {
                hit.click().accept(event);
                if (hit.drag() != null && event.button() == 0) dragging = hit;
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        if (dragging != null && dragging.drag() != null) {
            dragging.drag().accept(event.x());
            return true;
        }
        return super.mouseDragged(event, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (dragging != null) {
            dragging = null;
            for (Module module : ModuleManager.MODULES) module.onSettingChanged();
            ModuleManager.save();
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll -= (int) Math.round(scrollY * 26.0);
        clampScroll();
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_RIGHT_SHIFT || event.key() == GLFW.GLFW_KEY_ESCAPE) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void removed() {
        ModuleManager.save();
    }
}
