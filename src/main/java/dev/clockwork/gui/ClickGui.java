package dev.clockwork.gui;

import dev.clockwork.ClockworkClient;
import dev.clockwork.module.Category;
import dev.clockwork.module.Module;
import dev.clockwork.module.ModuleManager;
import dev.clockwork.module.impl.ClientAppearanceModule;
import dev.clockwork.setting.Settings.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Three-panel CLOCK CLIENT control center with independent module and settings scrolling. */
public final class ClickGui extends Screen {
    private int PANEL = 0xF014151B;
    private int PANEL_ALT = 0xF01B1D25;
    private static final int CARD = 0xE9232630;
    private static final int HOVER = 0xF0323540;
    private static final int SELECTED = 0xF03B3020;
    private int GOLD = 0xFFFFC45B;
    private int GOLD_DARK = 0xFF9B7134;
    private int CRIMSON = 0xFF8F3042;
    private static final int TEXT = 0xFFF2F0E9;
    private static final int MUTED = 0xFFAAA69B;
    private static final int TRACK = 0xFF0B0D12;
    private int dimAlpha = 116;
    private static final int MODULE_H = 58;
    private static final int MODULE_GAP = 8;
    private static final int SET_GAP = 8;

    private record Hit(int x, int y, int w, int h,
                       Consumer<MouseButtonEvent> click, Consumer<Double> drag) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private final List<Hit> hits = new ArrayList<>();
    private Hit dragging;
    private Category selectedCategory = Category.RENDER;
    private String selectedModuleName;
    private int frameX, frameY, frameW, frameH;
    private int navX, listX, detailX, listW, detailW;
    private int contentTop, contentBottom, listTop, settingsTop;
    private int moduleScroll, settingsScroll;
    private String listeningModuleName;
    private final long openedAt = System.currentTimeMillis();

    public ClickGui() {
        super(Component.literal("CLOCK CLIENT"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        hits.clear();
        calculateLayout();
        refreshTheme();

        float fade = Math.min(1.0f, (System.currentTimeMillis() - openedAt) / 190.0f);
        g.fill(0, 0, width, height, ((int) (dimAlpha * fade) << 24));

        // Subtle drafting grid behind the control console.
        for (int x = 24; x < width; x += 48) g.fill(x, 0, x + 1, height, 0x0A9B8055);
        for (int y = 24; y < height; y += 48) g.fill(0, y, width, y + 1, 0x0A9B8055);

        rounded(g, frameX + 4, frameY + 6, frameW, frameH, 0x99000000);
        rounded(g, frameX, frameY, frameW, frameH, PANEL);
        border(g, frameX, frameY, frameW, frameH, 1, GOLD_DARK);
        g.fill(frameX + 3, frameY + 3, frameX + frameW - 3, frameY + 4, GOLD);

        drawHeader(g);
        drawCategories(g, mouseX, mouseY);
        drawModuleList(g, mouseX, mouseY);
        drawSettings(g, mouseX, mouseY);
        drawFooter(g);
    }

        private void calculateLayout() {
        frameW = Math.max(280, Math.min(1060, width - 24));
        frameH = Math.max(240, Math.min(650, height - 24));
        frameX = (width - frameW) / 2;
        frameY = (height - frameH) / 2;

        contentTop = frameY + 66;
        contentBottom = frameY + frameH - 34;
        navX = frameX + 9;
        int navW = Math.min(142, Math.max(64, frameW * 14 / 100));
        listX = navX + navW;
        listW = Math.min(300, Math.max(105, frameW * 30 / 100));
        detailX = listX + listW;
        detailW = frameX + frameW - 9 - detailX;
        listTop = contentTop + 48;
        settingsTop = contentTop + 134;
    }

        private void drawHeader(GuiGraphics g) {
        g.fill(frameX + 1, frameY + 4, frameX + frameW - 1, contentTop, PANEL_ALT);
        g.fill(frameX + 1, frameY + 4, frameX + frameW - 1, frameY + 6, GOLD_DARK);

        g.blit(RenderPipelines.GUI_TEXTURED, ClockworkClient.LOGO,
                frameX + 15, frameY + 14, 0, 0, 32, 32, 256, 256);

        g.drawString(font, "CLOCK", frameX + 55, frameY + 12, GOLD, true);
        g.drawString(font, "CLIENT", frameX + 91, frameY + 12, TEXT, true);
        g.drawString(font, "MECHANICAL CONTROL SYSTEM", frameX + 55, frameY + 26, MUTED, false);
        g.drawString(font, "FABRIC 1.21.11  /  JAVA 21", frameX + 55, frameY + 40, 0xFF827B70, false);

        int active = 0;
        for (Module module : ModuleManager.MODULES) if (module.enabled) active++;
        String activeText = active + " ACTIVE";
        String totalText = ModuleManager.MODULES.size() + " MODULES";
        int right = frameX + frameW - 16;

        int totalW = font.width(totalText) + 18;
        int activeW = font.width(activeText) + 20;
        pill(g, right - totalW, frameY + 18, totalW, 20, 0xFF252832, totalText, MUTED);
        pill(g, right - totalW - activeW - 8, frameY + 18, activeW, 20,
                active > 0 ? 0xFF3B2B20 : 0xFF252832, activeText, active > 0 ? GOLD : MUTED);

        g.drawString(font, "RIGHT SHIFT  ·  OPEN / CLOSE",
                right - font.width("RIGHT SHIFT  ·  OPEN / CLOSE"), frameY + 45, 0xFF80796F, false);

        g.fill(frameX + 10, contentTop - 1, frameX + frameW - 10, contentTop, GOLD_DARK);
    }

        private void drawCategories(GuiGraphics g, int mx, int my) {
        int right = listX;
        g.fill(navX, contentTop, right, contentBottom, PANEL_ALT);
        g.drawString(font, "WORKSPACE", navX + 10, contentTop + 12, GOLD, true);
        g.drawString(font, "CATEGORIES", navX + 10, contentTop + 28, MUTED, false);

        int y = contentTop + 48;
        for (Category category : Category.values()) {
            int rowY = y;
            boolean selected = category == selectedCategory;
            boolean hover = mx >= navX + 4 && mx < right - 4
                    && my >= rowY && my < rowY + 33;

            if (selected) {
                rounded(g, navX + 4, rowY, right - navX - 8, 32, SELECTED);
                border(g, navX + 4, rowY, right - navX - 8, 32, 1, 0xFF72552E);
                g.fill(navX + 4, rowY + 6, navX + 6, rowY + 26, GOLD);
            } else if (hover) {
                rounded(g, navX + 4, rowY, right - navX - 8, 32, HOVER);
            }

            rounded(g, navX + 10, rowY + 7, 18, 18,
                    selected ? 0xFF49351F : 0xFF292C35);
            String glyph = category.label.substring(0, 1).toUpperCase(Locale.ROOT);
            g.drawCenteredString(font, glyph, navX + 19, rowY + 12, selected ? GOLD : MUTED);

            String label = fit(category.label.toUpperCase(Locale.ROOT), right - navX - 48);
            g.drawString(font, label, navX + 34, rowY + 12, selected ? TEXT : MUTED, false);

            String count = Integer.toString(ModuleManager.in(category).size());
            int countW = font.width(count) + 10;
            pill(g, right - countW - 8, rowY + 8, countW, 16,
                    selected ? 0xFF49351F : 0xFF22252D, count, selected ? GOLD : MUTED);

            final Category target = category;
            hits.add(new Hit(navX + 4, rowY, right - navX - 8, 32, event -> {
                selectedCategory = target;
                List<Module> next = ModuleManager.in(target);
                selectedModuleName = next.isEmpty() ? null : next.get(0).name;
                moduleScroll = 0;
                settingsScroll = 0;
            }, null));
            y += 39;
        }

        int cardY = contentBottom - 48;
        rounded(g, navX + 7, cardY, right - navX - 14, 39, 0xFF171920);
        g.fill(navX + 7, cardY, right - navX - 7, cardY + 1, GOLD_DARK);
        g.drawString(font, "CLOCKWORK", navX + 13, cardY + 8, GOLD, true);
        g.drawString(font, "CLIENT BUILD", navX + 13, cardY + 22, MUTED, false);
    }

        private void drawModuleList(GuiGraphics g, int mx, int my) {
        g.fill(listX, contentTop, detailX, contentBottom, 0xD8171921);

        List<Module> modules = ModuleManager.in(selectedCategory);
        int enabled = 0;
        for (Module module : modules) if (module.enabled) enabled++;

        g.drawString(font, "MODULE LIBRARY", listX + 11, contentTop + 11, TEXT, true);
        String subtitle = enabled + " RUNNING  /  " + modules.size() + " AVAILABLE";
        g.drawString(font, fit(subtitle, listW - 22), listX + 11, contentTop + 27, MUTED, false);
        g.fill(listX + 10, contentTop + 39, detailX - 10, contentTop + 40, 0xFF37323A);

        int visibleHeight = contentBottom - listTop - 6;
        int contentHeight = modules.size() * (MODULE_H + MODULE_GAP);
        moduleScroll = clamp(moduleScroll, 0, Math.max(0, contentHeight - visibleHeight));

        g.enableScissor(listX + 2, listTop, detailX - 2, contentBottom - 4);
        for (int i = 0; i < modules.size(); i++) {
            Module module = modules.get(i);
            int y = listTop + i * (MODULE_H + MODULE_GAP) - moduleScroll;
            if (y + MODULE_H < listTop || y > contentBottom - 4) continue;

            int cardX = listX + 7;
            int cardW = listW - 14;
            boolean selected = module.name.equals(selectedModuleName);
            boolean hover = mx >= cardX && mx < cardX + cardW
                    && my >= y && my < y + MODULE_H;
            int bg = selected ? SELECTED : (hover ? HOVER : CARD);
            rounded(g, cardX, y, cardW, MODULE_H, bg);
            if (selected) {
                border(g, cardX, y, cardW, MODULE_H, 1, 0xFF76552D);
                g.fill(cardX, y + 8, cardX + 2, y + MODULE_H - 8, GOLD);
            } else if (module.enabled) {
                g.fill(cardX, y + 8, cardX + 2, y + MODULE_H - 8, CRIMSON);
            }

            int rightPad = 43;
            g.drawString(font, fit(module.name, cardW - rightPad - 18),
                    cardX + 11, y + 9, module.enabled ? GOLD : TEXT, true);
            g.drawString(font, fit(module.description, cardW - 22),
                    cardX + 11, y + 27, MUTED, false);

            String state = module.enabled ? "ON" : "OFF";
            pill(g, cardX + 11, y + 40, 32, 13,
                    module.enabled ? 0xFF49331F : 0xFF252832,
                    state, module.enabled ? GOLD : MUTED);
            drawSwitch(g, cardX + cardW - 34, y + 40, module.enabled);

            if (y >= listTop && y + MODULE_H <= contentBottom - 4) {
                final Module target = module;
                hits.add(new Hit(cardX, y, cardW, MODULE_H, event -> {
                    selectedModuleName = target.name;
                    settingsScroll = 0;
                    if (event.button() == 1) {
                        target.toggle();
                        ModuleManager.save();
                    }
                }, null));
                hits.add(new Hit(cardX + cardW - 39, y + 35, 35, 20, event -> {
                    selectedModuleName = target.name;
                    target.toggle();
                    ModuleManager.save();
                }, null));
            }
        }
        g.disableScissor();

        if (modules.isEmpty()) {
            rounded(g, listX + 9, listTop + 8, listW - 18, 54, CARD);
            g.drawCenteredString(font, "NO MODULES IN THIS SECTION",
                    listX + listW / 2, listTop + 20, MUTED);
            g.drawCenteredString(font, "Choose another category.",
                    listX + listW / 2, listTop + 34, 0xFF77736D);
        }
    }

        private void drawSettings(GuiGraphics g, int mx, int my) {
        g.fill(detailX, contentTop, frameX + frameW - 9, contentBottom, 0xD5161820);
        Module module = selectedModule();
        if (module == null) {
            g.drawString(font, "NO MODULE SELECTED", detailX + 16, contentTop + 22, TEXT, false);
            g.drawString(font, "Choose a module from the library.", detailX + 16,
                    contentTop + 42, MUTED, false);
            return;
        }

        int panelX = detailX + 8;
        int panelY = contentTop + 8;
        int panelW = detailW - 16;
        rounded(g, panelX, panelY, panelW, 84, 0xFF1E2029);
        g.fill(panelX, panelY + 7, panelX + 2, panelY + 77, GOLD);
        g.drawString(font, selectedCategory.label.toUpperCase(Locale.ROOT) + "  /  MODULE",
                panelX + 12, panelY + 9, MUTED, false);
        g.drawString(font, fit(module.name, panelW - 132),
                panelX + 12, panelY + 25, GOLD, true);
        g.drawString(font, fit(module.description, panelW - 24),
                panelX + 12, panelY + 43, TEXT, false);

        pill(g, panelX + 12, panelY + 61, module.enabled ? 68 : 76, 15,
                module.enabled ? 0xFF49331F : 0xFF292C35,
                module.enabled ? "● RUNNING" : "○ STOPPED",
                module.enabled ? GOLD : MUTED);

        int buttonW = 88;
        int buttonX = panelX + panelW - buttonW - 10;
        int buttonY = panelY + 10;
        drawActionButton(g, buttonX, buttonY, buttonW, 24,
                module.enabled ? "DISABLE" : "ENABLE", module.enabled);
        hits.add(new Hit(buttonX, buttonY, buttonW, 24, event -> {
            module.toggle();
            ModuleManager.save();
        }, null));

        String bindText = module.name.equals(listeningModuleName) ? "PRESS KEY" : keyName(module.keybind);
        int bindW = Math.min(112, Math.max(68, panelW - 28));
        int bindX = panelX + panelW - bindW - 10;
        int bindY = panelY + 49;
        g.drawString(font, "TOGGLE KEY", bindX - Math.min(70, panelW / 3), bindY + 7, MUTED, false);
        rounded(g, bindX, bindY, bindW, 23,
                module.name.equals(listeningModuleName) ? 0xFF49351F : 0xFF292C35);
        border(g, bindX, bindY, bindW, 23, 1,
                module.name.equals(listeningModuleName) ? GOLD_DARK : 0xFF3A3D47);
        g.drawCenteredString(font, fit(bindText, bindW - 8),
                bindX + bindW / 2, bindY + 7,
                module.name.equals(listeningModuleName) ? GOLD : TEXT);
        hits.add(new Hit(bindX, bindY, bindW, 23, event -> {
            if (event.button() == 1) {
                module.keybind = -1;
                module.keybindWasDown = false;
                listeningModuleName = null;
                ModuleManager.save();
            } else {
                listeningModuleName = module.name;
            }
        }, null));

        g.drawString(font, "CONFIGURATION", detailX + 14, contentTop + 108, GOLD, true);
        g.drawString(font, module.settings.size() + " SETTINGS",
                detailX + detailW - 14 - font.width(module.settings.size() + " SETTINGS"),
                contentTop + 108, MUTED, false);
        g.fill(detailX + 12, contentTop + 122, frameX + frameW - 20,
                contentTop + 123, 0xFF413641);

        if (module.settings.isEmpty()) {
            rounded(g, detailX + 10, settingsTop + 8, detailW - 20, 42, CARD);
            g.drawString(font, "No configurable settings.", detailX + 21,
                    settingsTop + 23, MUTED, false);
            return;
        }

        int contentHeight = 0;
        for (Object setting : module.settings) contentHeight += settingHeight(setting) + SET_GAP;
        int viewportHeight = contentBottom - settingsTop - 6;
        settingsScroll = clamp(settingsScroll, 0, Math.max(0, contentHeight - viewportHeight));

        g.enableScissor(detailX + 5, settingsTop, frameX + frameW - 13, contentBottom - 4);
        int y = settingsTop - settingsScroll;
        for (Object setting : module.settings) {
            int h = settingHeight(setting);
            if (y + h >= settingsTop && y <= contentBottom - 4) {
                drawSetting(g, module, setting, detailX + 10, y, detailW - 20);
            }
            y += h + SET_GAP;
        }
        g.disableScissor();
    }

        private int settingHeight(Object setting) {
        if (setting instanceof Color) return 132;
        if (setting instanceof Num) return 50;
        return 38;
    }

        private void drawSetting(GuiGraphics g, Module module, Object setting, int x, int y, int w) {
        if (setting instanceof Bool value) {
            rounded(g, x, y, w, 38, CARD);
            g.drawString(font, value.name, x + 12, y + 9, TEXT, false);
            g.drawString(font, value.on() ? "ENABLED" : "DISABLED",
                    x + w - 65, y + 10, value.on() ? GOLD : MUTED, false);
            drawSwitch(g, x + w - 31, y + 25, value.on());
            addSettingHit(x, y, w, 38, event -> {
                value.value = !value.on();
                module.onSettingChanged();
                ModuleManager.save();
            });
        } else if (setting instanceof Mode value) {
            rounded(g, x, y, w, 38, CARD);
            g.drawString(font, value.name, x + 12, y + 13, TEXT, false);
            int choiceW = Math.min(w - 118, Math.max(82, font.width(value.value) + 28));
            int choiceX = x + w - choiceW - 10;
            pill(g, choiceX, y + 10, choiceW, 19, 0xFF34303A,
                    "<  " + value.value + "  >", GOLD);
            addSettingHit(x, y, w, 38, event -> {
                value.cycle(event.button() == 1 ? -1 : 1);
                module.onSettingChanged();
                ModuleManager.save();
            });
        } else if (setting instanceof Num value) {
            rounded(g, x, y, w, 50, CARD);
            String shown = value.step >= 1 ? String.format(Locale.ROOT, "%.0f", value.get())
                    : (value.step >= 0.1 ? String.format(Locale.ROOT, "%.1f", value.get())
                    : String.format(Locale.ROOT, "%.2f", value.get()));
            drawSlider(g, module, value.name, shown,
                    (value.get() - value.min) / Math.max(0.000001, value.max - value.min),
                    x + 12, y + 6, w - 24,
                    f -> value.set(value.min + f * (value.max - value.min)));
        } else if (setting instanceof Color value) {
            rounded(g, x, y, w, 132, CARD);
            rounded(g, x + 10, y + 9, 18, 18, 0xFF252832);
            g.fill(x + 13, y + 12, x + 25, y + 24, 0xFF000000 | value.rgb());
            g.drawString(font, value.name, x + 35, y + 13, TEXT, false);
            pill(g, x + w - 72, y + 10, 61, 17,
                    value.rainbow ? 0xFF49351F : 0xFF292C35,
                    value.rainbow ? "RAINBOW" : "STATIC",
                    value.rainbow ? GOLD : MUTED);

            drawHueSlider(g, module, value, x + 12, y + 33, w - 24);
            drawSlider(g, module, "Saturation", Math.round(value.sat * 100) + "%",
                    value.sat, x + 12, y + 61, w - 24, f -> value.sat = f.floatValue());
            drawSlider(g, module, "Brightness", Math.round(value.bri * 100) + "%",
                    value.bri, x + 12, y + 83, w - 24, f -> value.bri = f.floatValue());
            drawSlider(g, module, "Opacity", Math.round(value.alpha * 100) + "%",
                    value.alpha, x + 12, y + 105, w - 24, f -> value.alpha = f.floatValue());
        }
    }

        private void drawHueSlider(GuiGraphics g, Module module, Color color, int x, int y, int w) {
        g.drawString(font, "Hue  (right-click for rainbow)", x, y, MUTED, false);
        int barY = y + 14;
        for (int i = 0; i < w; i++) {
            int rgb = java.awt.Color.HSBtoRGB(i / (float) Math.max(1, w), color.sat, color.bri);
            g.fill(x + i, barY, x + i + 1, barY + 5, rgb);
        }
        int marker = x + (int) (color.value * Math.max(0, w - 1));
        g.fill(marker - 1, barY - 2, marker + 2, barY + 7, 0xFFFFFFFF);

        addSettingHit(x, barY - 3, w, 11, event -> {
            if (event.button() == 1) {
                color.rainbow = !color.rainbow;
                module.onSettingChanged();
                ModuleManager.save();
            } else {
                color.value = clamp((float) ((event.x() - x) / w));
                color.rainbow = false;
            }
        }, mouse -> {
            color.value = clamp((float) ((mouse - x) / w));
            color.rainbow = false;
            module.onSettingChanged();
        });
    }

    private void drawSlider(GuiGraphics g, Module module, String name, String value,
                            double fraction, int x, int y, int w, Consumer<Double> setter) {
        double f = Math.max(0.0, Math.min(1.0, fraction));
        g.drawString(font, name, x, y + 1, MUTED, false);
        g.drawString(font, value, x + w - font.width(value), y + 1, TEXT, false);

        int trackY = y + 16;
        g.fill(x, trackY, x + w, trackY + 4, TRACK);
        int fillX = x + (int) (w * f);
        if (fillX > x) g.fill(x, trackY, fillX, trackY + 4, GOLD_DARK);
        rounded(g, fillX - 4, trackY - 3, 8, 10, GOLD);

        Consumer<Double> apply = mouse -> {
            setter.accept(Math.max(0.0, Math.min(1.0, (mouse - x) / Math.max(1, w))));
            module.onSettingChanged();
        };
        addSettingHit(x, trackY - 5, w, 14, event -> apply.accept(event.x()), apply);
    }

        private void addSettingHit(int x, int y, int w, int h,
                               Consumer<MouseButtonEvent> click) {
        addSettingHit(x, y, w, h, click, null);
    }

    private void addSettingHit(int x, int y, int w, int h,
                               Consumer<MouseButtonEvent> click, Consumer<Double> drag) {
        if (y >= settingsTop && y + h <= contentBottom - 3) {
            hits.add(new Hit(x, y, w, h, click, drag));
        }
    }

    private void drawSwitch(GuiGraphics g, int x, int y, boolean on) {
        rounded(g, x, y, 29, 14, on ? CRIMSON : TRACK);
        rounded(g, on ? x + 16 : x + 2, y + 2, 10, 10, on ? GOLD : 0xFF777A82);
    }

    private void drawActionButton(GuiGraphics g, int x, int y, int w, int h,
                                  String text, boolean active) {
        rounded(g, x, y, w, h, active ? 0xFF49351F : 0xFF292C35);
        border(g, x, y, w, h, 1, active ? GOLD_DARK : 0xFF3A3D47);
        g.drawCenteredString(font, text, x + w / 2, y + (h - 8) / 2,
                active ? GOLD : TEXT);
    }

    private void rounded(GuiGraphics g, int x, int y, int w, int h, int color) {
        if (w <= 0 || h <= 0) return;
        if (w <= 4 || h <= 4) {
            g.fill(x, y, x + w, y + h, color);
            return;
        }
        g.fill(x + 2, y, x + w - 2, y + h, color);
        g.fill(x, y + 2, x + w, y + h - 2, color);
    }

    private void border(GuiGraphics g, int x, int y, int w, int h, int thickness, int color) {
        if (w <= 0 || h <= 0 || thickness <= 0) return;
        g.fill(x, y, x + w, y + thickness, color);
        g.fill(x, y + h - thickness, x + w, y + h, color);
        g.fill(x, y, x + thickness, y + h, color);
        g.fill(x + w - thickness, y, x + w, y + h, color);
    }

    private void pill(GuiGraphics g, int x, int y, int w, int h,
                      int background, String label, int foreground) {
        rounded(g, x, y, w, h, background);
        g.drawCenteredString(font, fit(label, w - 6), x + w / 2,
                y + Math.max(1, (h - 8) / 2), foreground);
    }

        private String fit(String text, int maxWidth) {
        if (text == null) return "";
        if (font.width(text) <= maxWidth) return text;
        String result = text;
        while (!result.isEmpty() && font.width(result + "...") > maxWidth) {
            result = result.substring(0, result.length() - 1);
        }
        return result.isEmpty() ? "" : result + "...";
    }

    private Module selectedModule() {
        List<Module> modules = ModuleManager.in(selectedCategory);
        if (modules.isEmpty()) return null;
        for (Module module : modules) {
            if (module.name.equals(selectedModuleName)) return module;
        }
        selectedModuleName = modules.get(0).name;
        return modules.get(0);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static float clamp(float value) {
        if (!Float.isFinite(value)) return 0.0f;
        return Math.max(0.0f, Math.min(1.0f, value));
    }

    private void refreshTheme() {
        ClientAppearanceModule appearance = ClientAppearanceModule.INSTANCE;
        if (appearance == null) return;
        int rgb = appearance.accent.rgb();
        GOLD = 0xFF000000 | rgb;
        GOLD_DARK = blend(GOLD, 0xFF15131A, 0.62f);
        CRIMSON = blend(GOLD, 0xFF21131A, 0.64f);
        int panelA = Math.round(appearance.panelOpacity.f() * 255.0f);
        PANEL = (panelA << 24) | 0x0014151B;
        PANEL_ALT = (Math.max(120, panelA - 9) << 24) | 0x001B1D25;
        dimAlpha = Math.round(appearance.backgroundDim.f() * 255.0f);
    }

    private static int blend(int foreground, int background, float amount) {
        float t = Math.max(0.0f, Math.min(1.0f, amount));
        int r = Math.round(((foreground >> 16) & 255) * (1 - t) + ((background >> 16) & 255) * t);
        int g = Math.round(((foreground >> 8) & 255) * (1 - t) + ((background >> 8) & 255) * t);
        int b = Math.round((foreground & 255) * (1 - t) + (background & 255) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private String keyName(int keyCode) {
        if (keyCode < 0) return "UNBOUND";
        try {
            String name = GLFW.glfwGetKeyName(keyCode, 0);
            if (name != null && !name.isBlank()) return name.toUpperCase(Locale.ROOT);
        } catch (RuntimeException ignored) {
            // Some non-printing keys do not have a layout name.
        }
        return switch (keyCode) {
            case GLFW.GLFW_KEY_SPACE -> "SPACE";
            case GLFW.GLFW_KEY_ENTER -> "ENTER";
            case GLFW.GLFW_KEY_TAB -> "TAB";
            case GLFW.GLFW_KEY_BACKSPACE -> "BACKSPACE";
            case GLFW.GLFW_KEY_DELETE -> "DELETE";
            case GLFW.GLFW_KEY_RIGHT_SHIFT -> "RIGHT SHIFT";
            case GLFW.GLFW_KEY_LEFT_SHIFT -> "LEFT SHIFT";
            case GLFW.GLFW_KEY_RIGHT_CONTROL -> "RIGHT CTRL";
            case GLFW.GLFW_KEY_LEFT_CONTROL -> "LEFT CTRL";
            case GLFW.GLFW_KEY_RIGHT_ALT -> "RIGHT ALT";
            case GLFW.GLFW_KEY_LEFT_ALT -> "LEFT ALT";
            case GLFW.GLFW_KEY_UP -> "UP";
            case GLFW.GLFW_KEY_DOWN -> "DOWN";
            case GLFW.GLFW_KEY_LEFT -> "LEFT";
            case GLFW.GLFW_KEY_RIGHT -> "RIGHT";
            default -> "KEY " + keyCode;
        };
    }

    private Module findModule(String name) {
        for (Module module : ModuleManager.MODULES) if (module.name.equals(name)) return module;
        return null;
    }

    private void drawFooter(GuiGraphics g) {
        int y = frameY + frameH - 23;
        g.fill(frameX + 10, y - 5, frameX + frameW - 10, y - 4, 0xFF39323A);
        String left = "CLOCKWORK  /  MECHANICAL INTERFACE";
        String right = "SELECT  ·  TOGGLE  ·  SCROLL TO NAVIGATE";
        String fitted = fit(right, frameW - 24 - font.width(left) - 10);
        g.drawString(font, left, frameX + 12, y, MUTED, false);
        g.drawString(font, fitted, frameX + frameW - 12 - font.width(fitted), y, MUTED, false);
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
            ModuleManager.save();
            for (Module module : ModuleManager.MODULES) module.onSettingChanged();
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (mouseX >= listX && mouseX < detailX) {
            moduleScroll = Math.max(0, moduleScroll - (int) Math.round(scrollY * 32));
        } else if (mouseX >= detailX && mouseX < frameX + frameW - 8) {
            settingsScroll = Math.max(0, settingsScroll - (int) Math.round(scrollY * 34));
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (listeningModuleName != null) {
            Module target = findModule(listeningModuleName);
            int key = event.key();
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                listeningModuleName = null;
                return true;
            }
            if (target != null) {
                if (key == GLFW.GLFW_KEY_BACKSPACE || key == GLFW.GLFW_KEY_DELETE) {
                    target.keybind = -1;
                } else if (key >= 0) {
                    target.keybind = key;
                }
                target.keybindWasDown = false;
                ModuleManager.save();
            }
            listeningModuleName = null;
            return true;
        }
        if (event.key() == GLFW.GLFW_KEY_RIGHT_SHIFT || event.key() == GLFW.GLFW_KEY_ESCAPE) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void removed() {
        ModuleManager.save();
        super.removed();
    }
}
