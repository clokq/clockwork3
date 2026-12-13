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
    private static final int MODULE_H = 42;
    private static final int MODULE_GAP = 5;
    private static final int SET_GAP = 7;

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

        float fade = Math.min(1.0f, (System.currentTimeMillis() - openedAt) / 180.0f);
        g.fill(0, 0, width, height, ((int) (dimAlpha * fade) << 24));

        rounded(g, frameX + 3, frameY + 4, frameW, frameH, 0x88000000);
        rounded(g, frameX, frameY, frameW, frameH, PANEL);
        g.fill(frameX + 2, frameY + 2, frameX + frameW - 2, frameY + 3, GOLD_DARK);

        drawHeader(g);
        drawCategories(g, mouseX, mouseY);
        drawModuleList(g, mouseX, mouseY);
        drawSettings(g, mouseX, mouseY);
        drawFooter(g);
    }

    private void calculateLayout() {
        frameW = Math.min(820, Math.max(320, width - 24));
        frameH = Math.min(470, Math.max(250, height - 24));
        frameX = (width - frameW) / 2;
        frameY = (height - frameH) / 2;

        contentTop = frameY + 44;
        contentBottom = frameY + frameH - 22;
        navX = frameX + 8;
        int navW = Math.min(104, Math.max(80, frameW / 8));
        listX = navX + navW;
        listW = Math.min(214, Math.max(142, (frameW - navW) / 3));
        detailX = listX + listW;
        detailW = frameX + frameW - 8 - detailX;
        listTop = contentTop + 34;
        settingsTop = contentTop + 121;
    }

    private void drawHeader(GuiGraphics g) {
        g.fill(frameX + 1, frameY + 4, frameX + frameW - 1, contentTop, PANEL_ALT);
        g.blit(RenderPipelines.GUI_TEXTURED, ClockworkClient.LOGO,
                frameX + 12, frameY + 9, 0, 0, 26, 26, 256, 256);
        g.drawString(font, "CLOCK CLIENT", frameX + 46, frameY + 10, GOLD, true);
        g.drawString(font, "MECHANICAL CONTROL CENTER", frameX + 46, frameY + 23, MUTED, false);
        g.drawString(font, "FABRIC 1.21.11  /  JAVA 21", frameX + 46, frameY + 34, 0xFF827B70, false);

        int active = 0;
        for (Module module : ModuleManager.MODULES) if (module.enabled) active++;
        String status = active + " ACTIVE  /  " + ModuleManager.MODULES.size() + " MODULES";
        g.drawString(font, status, frameX + frameW - 14 - font.width(status),
                frameY + 19, active > 0 ? GOLD : MUTED, false);
        g.fill(frameX + 10, contentTop - 1, frameX + frameW - 10, contentTop, GOLD_DARK);
    }

    private void drawCategories(GuiGraphics g, int mx, int my) {
        int right = listX;
        g.fill(navX, contentTop, right, contentBottom, PANEL_ALT);
        g.drawString(font, "SECTIONS", navX + 9, contentTop + 11, MUTED, false);

        int y = contentTop + 34;
        for (Category category : Category.values()) {
            int rowY = y;
            boolean selected = category == selectedCategory;
            boolean hover = mx >= navX + 4 && mx < right - 4
                    && my >= rowY && my < rowY + 29;
            int color = selected ? SELECTED : (hover ? HOVER : 0x00000000);
            if (color != 0) rounded(g, navX + 4, rowY, right - navX - 8, 28, color);
            if (selected) g.fill(navX + 4, rowY + 5, navX + 6, rowY + 23, GOLD);

            String label = category.label.toUpperCase(Locale.ROOT);
            g.drawString(font, label, navX + 12, rowY + 10, selected ? GOLD : TEXT, false);
            String count = Integer.toString(ModuleManager.in(category).size());
            g.drawString(font, count, right - 12 - font.width(count), rowY + 10, MUTED, false);

            final Category target = category;
            hits.add(new Hit(navX + 4, rowY, right - navX - 8, 28, event -> {
                selectedCategory = target;
                List<Module> next = ModuleManager.in(target);
                selectedModuleName = next.isEmpty() ? null : next.get(0).name;
                moduleScroll = 0;
                settingsScroll = 0;
            }, null));
            y += 35;
        }

        g.fill(navX + 8, contentBottom - 32, right - 8, contentBottom - 31, GOLD_DARK);
        g.drawString(font, "RIGHT SHIFT", navX + 9, contentBottom - 23, GOLD, false);
        g.drawString(font, "CLOSE MENU", navX + 9, contentBottom - 12, MUTED, false);
    }

    private void drawModuleList(GuiGraphics g, int mx, int my) {
        g.fill(listX, contentTop, detailX, contentBottom, 0xCC15171E);
        g.drawString(font, "MODULES", listX + 10, contentTop + 11, MUTED, false);

        List<Module> modules = ModuleManager.in(selectedCategory);
        int visibleHeight = contentBottom - listTop - 6;
        int contentHeight = modules.size() * (MODULE_H + MODULE_GAP);
        moduleScroll = clamp(moduleScroll, 0, Math.max(0, contentHeight - visibleHeight));

        g.enableScissor(listX + 3, listTop, detailX - 3, contentBottom - 4);
        for (int i = 0; i < modules.size(); i++) {
            Module module = modules.get(i);
            int y = listTop + i * (MODULE_H + MODULE_GAP) - moduleScroll;
            if (y + MODULE_H < listTop || y > contentBottom - 4) continue;

            boolean selected = module.name.equals(selectedModuleName);
            boolean hover = mx >= listX + 5 && mx < detailX - 5
                    && my >= y && my < y + MODULE_H;
            int bg = selected ? SELECTED : (hover ? HOVER : CARD);
            rounded(g, listX + 5, y, listW - 10, MODULE_H, bg);
            if (selected) g.fill(listX + 5, y + 6, listX + 7, y + MODULE_H - 6, GOLD);

            g.drawString(font, fit(module.name, listW - 58), listX + 13, y + 7,
                    module.enabled ? GOLD : TEXT, true);
            g.drawString(font, module.enabled ? "ACTIVE" : "INACTIVE",
                    listX + 13, y + 23, module.enabled ? GOLD_DARK : MUTED, false);
            drawSwitch(g, detailX - 32, y + 15, module.enabled);

            if (y >= listTop && y + MODULE_H <= contentBottom - 4) {
                final Module target = module;
                hits.add(new Hit(listX + 5, y, listW - 10, MODULE_H, event -> {
                    selectedModuleName = target.name;
                    settingsScroll = 0;
                    if (event.button() == 1) {
                        target.toggle();
                        ModuleManager.save();
                    }
                }, null));
                hits.add(new Hit(detailX - 38, y + 8, 30, 26, event -> {
                    selectedModuleName = target.name;
                    target.toggle();
                    ModuleManager.save();
                }, null));
            }
        }
        g.disableScissor();

        if (modules.isEmpty()) {
            g.drawCenteredString(font, "Nothing in this section yet.",
                    listX + listW / 2, listTop + 18, MUTED);
        }
    }

    private void drawSettings(GuiGraphics g, int mx, int my) {
        g.fill(detailX, contentTop, frameX + frameW - 8, contentBottom, 0xD5161820);
        Module module = selectedModule();
        if (module == null) {
            g.drawString(font, "NO MODULE SELECTED", detailX + 16, contentTop + 20, TEXT, false);
            g.drawString(font, "Choose a module from the middle panel.", detailX + 16,
                    contentTop + 39, MUTED, false);
            return;
        }

        g.drawString(font, module.name, detailX + 15, contentTop + 12, GOLD, true);
        g.drawString(font, fit(module.description, detailW - 30),
                detailX + 15, contentTop + 29, MUTED, false);

        int buttonW = 82;
        int buttonX = detailX + detailW - buttonW - 12;
        int buttonY = contentTop + 45;
        drawActionButton(g, buttonX, buttonY, buttonW, 22,
                module.enabled ? "DISABLE" : "ENABLE", module.enabled);
        hits.add(new Hit(buttonX, buttonY, buttonW, 22, event -> {
            module.toggle();
            ModuleManager.save();
        }, null));

        g.drawString(font, module.enabled ? "RUNNING" : "STOPPED",
                detailX + 15, contentTop + 53, module.enabled ? GOLD : MUTED, false);

        int bindY = contentTop + 69;
        int bindW = Math.min(118, Math.max(82, detailW - 118));
        int bindX = detailX + detailW - bindW - 12;
        g.drawString(font, "TOGGLE KEY", detailX + 15, bindY + 7, MUTED, false);
        boolean listening = module.name.equals(listeningModuleName);
        rounded(g, bindX, bindY, bindW, 23, listening ? 0xFF48351F : CARD);
        String bindText = listening ? "PRESS A KEY" : keyName(module.keybind);
        g.drawCenteredString(font, fit(bindText, bindW - 8), bindX + bindW / 2,
                bindY + 7, listening ? GOLD : TEXT);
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

        g.drawString(font, "SETTINGS", detailX + 15, contentTop + 100, TEXT, false);
        g.fill(detailX + 15, contentTop + 114, detailX + detailW - 12,
                contentTop + 115, GOLD_DARK);

        if (module.settings.isEmpty()) {
            g.drawString(font, "No configurable settings.", detailX + 15,
                    settingsTop + 12, MUTED, false);
            return;
        }

        int contentHeight = 0;
        for (Object setting : module.settings) contentHeight += settingHeight(setting) + SET_GAP;
        int viewportHeight = contentBottom - settingsTop - 6;
        settingsScroll = clamp(settingsScroll, 0, Math.max(0, contentHeight - viewportHeight));

        g.enableScissor(detailX + 7, settingsTop, frameX + frameW - 12, contentBottom - 4);
        int y = settingsTop - settingsScroll;
        for (Object setting : module.settings) {
            int h = settingHeight(setting);
            if (y + h >= settingsTop && y <= contentBottom - 4) {
                drawSetting(g, module, setting, detailX + 12, y, detailW - 29);
            }
            y += h + SET_GAP;
        }
        g.disableScissor();
    }

    private int settingHeight(Object setting) {
        if (setting instanceof Color) return 116;
        if (setting instanceof Num) return 42;
        return 30;
    }

    private void drawSetting(GuiGraphics g, Module module, Object setting, int x, int y, int w) {
        if (setting instanceof Bool value) {
            g.drawString(font, value.name, x + 3, y + 9, TEXT, false);
            drawSwitch(g, x + w - 24, y + 8, value.on());
            addSettingHit(x, y, w, 28, event -> {
                value.value = !value.on();
                module.onSettingChanged();
                ModuleManager.save();
            });
        } else if (setting instanceof Mode value) {
            g.drawString(font, value.name, x + 3, y + 9, TEXT, false);
            String choice = "<  " + value.value + "  >";
            g.drawString(font, choice, x + w - 3 - font.width(choice), y + 9, GOLD, false);
            addSettingHit(x, y, w, 28, event -> {
                value.cycle(event.button() == 1 ? -1 : 1);
                module.onSettingChanged();
                ModuleManager.save();
            });
        } else if (setting instanceof Num value) {
            String shown = value.step >= 1 ? String.format(Locale.ROOT, "%.0f", value.get())
                    : (value.step >= 0.1 ? String.format(Locale.ROOT, "%.1f", value.get())
                    : String.format(Locale.ROOT, "%.2f", value.get()));
            drawSlider(g, module, value.name, shown,
                    (value.get() - value.min) / Math.max(0.000001, value.max - value.min),
                    x + 3, y, w - 6,
                    f -> value.set(value.min + f * (value.max - value.min)));
        } else if (setting instanceof Color value) {
            g.drawString(font, value.name, x + 3, y + 1, TEXT, false);
            g.drawString(font, value.rainbow ? "RAINBOW" : "STATIC", x + w - 58, y + 1,
                    value.rainbow ? GOLD : MUTED, false);

            drawHueSlider(g, module, value, x + 3, y + 13, w - 6);
            drawSlider(g, module, "Saturation", Math.round(value.sat * 100) + "%",
                    value.sat, x + 3, y + 39, w - 6, f -> value.sat = f.floatValue());
            drawSlider(g, module, "Brightness", Math.round(value.bri * 100) + "%",
                    value.bri, x + 3, y + 64, w - 6, f -> value.bri = f.floatValue());
            drawSlider(g, module, "Opacity", Math.round(value.alpha * 100) + "%",
                    value.alpha, x + 3, y + 89, w - 6, f -> value.alpha = f.floatValue());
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
        g.drawString(font, name, x, y + 2, MUTED, false);
        g.drawString(font, value, x + w - font.width(value), y + 2, TEXT, false);
        int trackY = y + 16;
        g.fill(x, trackY, x + w, trackY + 3, TRACK);
        g.fill(x, trackY, x + (int) (w * f), trackY + 3, GOLD_DARK);
        int knob = x + (int) (w * f);
        g.fill(knob - 2, trackY - 2, knob + 2, trackY + 5, GOLD);

        Consumer<Double> apply = mouse -> {
            setter.accept(Math.max(0.0, Math.min(1.0, (mouse - x) / Math.max(1, w))));
            module.onSettingChanged();
        };
        addSettingHit(x, trackY - 4, w, 11, event -> apply.accept(event.x()), apply);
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
        rounded(g, x, y, 22, 11, on ? CRIMSON : TRACK);
        rounded(g, on ? x + 12 : x + 2, y + 2, 8, 7, on ? GOLD : MUTED);
    }

    private void drawActionButton(GuiGraphics g, int x, int y, int w, int h,
                                  String text, boolean active) {
        rounded(g, x, y, w, h, active ? 0xFF48351F : 0xFF242832);
        g.drawCenteredString(font, text, x + w / 2, y + 7, active ? GOLD : TEXT);
    }

    private void rounded(GuiGraphics g, int x, int y, int w, int h, int color) {
        if (w <= 0 || h <= 0) return;
        g.fill(x + 2, y, x + w - 2, y + h, color);
        g.fill(x, y + 2, x + w, y + h - 2, color);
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
        int y = frameY + frameH - 16;
        String left = "CLOCKWORK  /  CLIENT-SIDE UTILITIES";
        String right = "LEFT CLICK: SELECT  •  SWITCH: TOGGLE  •  SCROLL: MOVE";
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
