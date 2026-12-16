package dev.clockwork.gui;

import dev.clockwork.ClockworkClient;
import dev.clockwork.module.Category;
import dev.clockwork.module.Module;
import dev.clockwork.module.ModuleManager;
import dev.clockwork.module.impl.ClientAppearanceModule;
import dev.clockwork.setting.Settings.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Compact two-column CLOCK CLIENT control center with independent module and settings scrolling. */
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
    private static final int SET_GAP = 8;
    private float guiScale = 0.90f;
    private int logicalWidth, logicalHeight;
    private boolean compactLayout, showGrid, roundCorners;
    private int cardHeight = 48, cardGap = 6;
    private boolean settingsOpen;
    private boolean moduleCacheDirty = true;
    private List<Module> moduleCache = List.of();
    private Category cachedCategory;
    private String cachedSearch;
    private boolean cachedActiveOnly;
    private final Map<String, Float> hoverAnimation = new HashMap<>();
    private final Map<String, Float> toggleAnimation = new HashMap<>();
    private long lastAnimationNanos = System.nanoTime();
    private float animationStep = 1.0f;

    private record Hit(int x, int y, int w, int h,
                       Consumer<MouseButtonEvent> click, Consumer<Double> drag) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private final List<Hit> hits = new ArrayList<>();
    private Hit dragging;
    private Category selectedCategory = Category.ALL;
    private String selectedModuleName;
    private int frameX, frameY, frameW, frameH;
    private int navX, listX, detailX, listW, detailW;
    private int contentTop, contentBottom, listTop, settingsTop;
    private int moduleScroll, settingsScroll;
    private String listeningModuleName;
    private String moduleSearch = "";
    private boolean searchFocused, activeOnly;
    private final long openedAt = System.currentTimeMillis();

    public ClickGui() {
        super(Component.literal("CLOCK CLIENT"));
        ClientAppearanceModule appearance = ClientAppearanceModule.INSTANCE;
        if (appearance != null) guiScale = appearance.uiScale.f();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        hits.clear();
        refreshTheme();

        logicalWidth = Math.max(1, (int) Math.ceil(width / guiScale));
        logicalHeight = Math.max(1, (int) Math.ceil(height / guiScale));

        ClientAppearanceModule appearance = ClientAppearanceModule.INSTANCE;
        boolean lowEffects = appearance != null
                && (appearance.reduceGuiEffects.on() || appearance.performancePreset.is("Performance"));
        long nowNanos = System.nanoTime();
        float elapsedSeconds = Math.max(0.0f, (nowNanos - lastAnimationNanos) / 1_000_000_000.0f);
        lastAnimationNanos = nowNanos;
        animationStep = lowEffects ? 1.0f : Math.min(1.0f, elapsedSeconds * 18.0f);
        float fade = lowEffects ? 1.0f
                : Math.min(1.0f, (System.currentTimeMillis() - openedAt) / 190.0f);
        g.fill(0, 0, width, height, ((int) (dimAlpha * fade) << 24));

        // Render the complete interface in virtual coordinates, then scale it around screen centre.
        g.pose().pushMatrix();
        g.pose().translate(width / 2.0f, height / 2.0f);
        g.pose().scale(guiScale, guiScale);
        g.pose().translate(-logicalWidth / 2.0f, -logicalHeight / 2.0f);

        calculateLayout();

        if (showGrid && !lowEffects) {
            for (int x = 24; x < logicalWidth; x += 48) g.fill(x, 0, x + 1, logicalHeight, 0x0A9B8055);
            for (int y = 24; y < logicalHeight; y += 48) g.fill(0, y, logicalWidth, y + 1, 0x0A9B8055);
        }

        if (!lowEffects) rounded(g, frameX + 4, frameY + 6, frameW, frameH, 0x99000000);
        rounded(g, frameX, frameY, frameW, frameH, PANEL);
        border(g, frameX, frameY, frameW, frameH, 1, GOLD_DARK);
        g.fill(frameX + 3, frameY + 3, frameX + frameW - 3, frameY + 4, GOLD);

        double localMouseX = toVirtualX(mouseX);
        double localMouseY = toVirtualY(mouseY);
        drawHeader(g);
        drawCategories(g, (int) localMouseX, (int) localMouseY);
        if (settingsOpen) {
            drawSettings(g, (int) localMouseX, (int) localMouseY);
        } else {
            drawModuleList(g, (int) localMouseX, (int) localMouseY, delta, lowEffects);
        }
        drawFooter(g);

        g.pose().popMatrix();
    }

    private void calculateLayout() {
        ClientAppearanceModule appearance = ClientAppearanceModule.INSTANCE;

        frameW = Math.max(280, Math.min(2200, Math.round(logicalWidth * 0.72f)));
        frameH = Math.max(220, Math.min(1400, Math.round(logicalHeight * 0.90f)));
        frameX = (logicalWidth - frameW) / 2;
        frameY = (logicalHeight - frameH) / 2;
        contentTop = frameY + 29;
        contentBottom = frameY + frameH - 25;

        compactLayout = appearance != null
                && (appearance.layout.is("Compact")
                || (appearance.layout.is("Auto") && frameW < 760));

        navX = frameX + 7;
        int available = frameW - 14;
        int navW = compactLayout ? 78
                : (appearance == null ? 108 : appearance.categoryWidth.i());
        navW = Math.max(66, Math.min(navW, Math.max(66, available / 4)));

        listX = navX + navW;
        int mainRight = frameX + frameW - 7;
        listW = Math.max(120, mainRight - listX);
        detailX = settingsOpen ? listX : mainRight;
        detailW = Math.max(100, mainRight - detailX);

        listTop = contentTop + 39;
        settingsTop = contentTop + 112;

        String cardMode = appearance == null ? "Comfortable" : appearance.cardSize.value;
        cardHeight = "Compact".equals(cardMode) ? 32 : ("Large".equals(cardMode) ? 46 : 38);
        cardGap = "Compact".equals(cardMode) ? 5 : ("Large".equals(cardMode) ? 8 : 6);
    }

        private void drawHeader(GuiGraphics g) {
        g.fill(frameX + 1, frameY + 1, frameX + frameW - 1, contentTop, PANEL_ALT);
        g.fill(frameX + 1, frameY + 2, frameX + frameW - 1, frameY + 3, GOLD_DARK);

        g.blit(RenderPipelines.GUI_TEXTURED, ClockworkClient.LOGO,
                frameX + 9, frameY + 4, 0, 0, 20, 20, 256, 256);
        g.drawString(font, "CLOCK CLIENT", frameX + 36, frameY + 5, TEXT, true);
        g.drawString(font, "FABRIC 1.21.11", frameX + 36, frameY + 17, MUTED, false);

        int active = 0;
        for (Module module : ModuleManager.MODULES) if (module.enabled) active++;
        String activeText = active + " ACTIVE";
        String totalText = ModuleManager.MODULES.size() + " MODULES";
        int right = frameX + frameW - 12;
        int totalW = font.width(totalText) + 18;
        int activeW = font.width(activeText) + 18;
        pill(g, right - totalW, frameY + 5, totalW, 17, 0xFF252832, totalText, MUTED);
        pill(g, right - totalW - activeW - 6, frameY + 5, activeW, 17,
                active > 0 ? 0xFF3B2B20 : 0xFF252832, activeText, active > 0 ? GOLD : MUTED);

        g.fill(frameX + 8, contentTop - 1, frameX + frameW - 8, contentTop, 0xFF343843);
    }

        private void drawCategories(GuiGraphics g, int mx, int my) {
        int right = listX;
        g.fill(navX, contentTop, right, contentBottom, PANEL_ALT);
        g.drawString(font, "MENU", navX + 9, contentTop + 6, GOLD, true);
        g.drawString(font, "LIBRARY", navX + 9, contentTop + 18, MUTED, false);

        int y = contentTop + 32;
        for (Category category : Category.values()) {
            int rowY = y;
            boolean selected = category == selectedCategory;
            boolean hover = mx >= navX + 3 && mx < right - 3
                    && my >= rowY && my < rowY + 28;

            if (selected) {
                rounded(g, navX + 3, rowY, right - navX - 6, 27, SELECTED);
                g.fill(navX + 3, rowY + 5, navX + 5, rowY + 22, GOLD);
            } else if (hover) {
                rounded(g, navX + 3, rowY, right - navX - 6, 27, HOVER);
            }

            rounded(g, navX + 8, rowY + 5, 16, 16,
                    selected ? 0xFF49351F : 0xFF292C35);
            String glyph = category.label.substring(0, 1).toUpperCase(Locale.ROOT);
            g.drawCenteredString(font, glyph, navX + 16, rowY + 9, selected ? GOLD : MUTED);

            if (right - navX > 82) {
                String label = fit(category.label.toUpperCase(Locale.ROOT), right - navX - 50);
                g.drawString(font, label, navX + 30, rowY + 9, selected ? TEXT : MUTED, false);
            }
            if (!compactLayout) {
                String count = Integer.toString(ModuleManager.in(category).size());
                int countW = font.width(count) + 8;
                pill(g, right - countW - 5, rowY + 6, countW, 14,
                        selected ? 0xFF49351F : 0xFF22252D, count, selected ? GOLD : MUTED);
            }

            final Category target = category;
            hits.add(new Hit(navX + 3, rowY, right - navX - 6, 27, event -> {
                selectedCategory = target;
                settingsOpen = false;
                searchFocused = false;
                invalidateModuleCache();
                List<Module> next = ModuleManager.in(target);
                selectedModuleName = next.isEmpty() ? null : next.get(0).name;
                moduleScroll = 0;
                settingsScroll = 0;
            }, null));
            y += 31;
        }

        int cardY = contentBottom - 39;
        if (cardY > y + 3) {
            rounded(g, navX + 6, cardY, right - navX - 12, 31, 0xFF171920);
            g.fill(navX + 6, cardY, right - navX - 6, cardY + 1, GOLD_DARK);
            g.drawString(font, "CLOCKWORK", navX + 11, cardY + 7, GOLD, true);
            g.drawString(font, "CLIENT", navX + 11, cardY + 18, MUTED, false);
        }
    }

        private void drawModuleList(GuiGraphics g, int mx, int my, float delta, boolean lowEffects) {
        int mainRight = frameX + frameW - 7;
        g.fill(listX, contentTop, mainRight, contentBottom, 0xD8171921);

        List<Module> modules = visibleModules();
        int enabled = 0;
        for (Module module : modules) if (module.enabled) enabled++;

        int searchX = listX + 9;
        int searchY = contentTop + 3;
        int filterW = 58;
        int filterX = mainRight - filterW - 10;
        int searchW = Math.max(120, filterX - searchX - 8);
        rounded(g, searchX, searchY, searchW, 22, 0xFF12151C);
        border(g, searchX, searchY, searchW, 22, 1, searchFocused ? GOLD_DARK : 0xFF303641);
        g.drawString(font, "⌕", searchX + 7, searchY + 7, searchFocused ? GOLD : MUTED, true);
        String queryText = moduleSearch.isEmpty() ? "Search modules..." : moduleSearch + (searchFocused ? "_" : "");
        g.drawString(font, fit(queryText, searchW - 35), searchX + 23, searchY + 7,
                moduleSearch.isEmpty() ? MUTED : TEXT, false);
        hits.add(new Hit(searchX, searchY, searchW, 22, event -> {
            searchFocused = true;
        }, null));

        pill(g, filterX, searchY + 3, filterW, 16,
                activeOnly ? 0xFF49331F : 0xFF252832,
                activeOnly ? "ACTIVE" : "ALL", activeOnly ? GOLD : MUTED);
        hits.add(new Hit(filterX, searchY, filterW, 22, event -> {
            activeOnly = !activeOnly;
            invalidateModuleCache();
            moduleScroll = 0;
            selectedModuleName = null;
        }, null));

        String title = selectedCategory == Category.ALL ? "ALL MODULES"
                : selectedCategory.label.toUpperCase(Locale.ROOT);
        String subtitle = title + "   /   " + enabled + " ENABLED   /   " + modules.size() + " TOTAL";
        g.drawString(font, fit(subtitle, mainRight - listX - 20),
                listX + 10, contentTop + 26, MUTED, false);
        g.fill(listX + 9, contentTop + 34, mainRight - 9, contentTop + 35, 0xFF30343E);

        int gapX = 8;
        ClientAppearanceModule appearance = ClientAppearanceModule.INSTANCE;
        int preferredCardWidth = appearance == null ? 280 : appearance.moduleWidth.i();
        int columns = listW >= Math.max(420, preferredCardWidth * 2 + gapX + 20) ? 2 : 1;
        int cardW = Math.max(70, (listW - 14 - (columns - 1) * gapX) / columns);
        int rows = (modules.size() + columns - 1) / columns;
        int visibleHeight = contentBottom - listTop - 5;
        int contentHeight = rows * (cardHeight + cardGap);
        int maxModuleScroll = Math.max(0, contentHeight - visibleHeight);
        moduleScroll = clamp(moduleScroll, 0, maxModuleScroll);

        boolean descriptions = appearance == null || appearance.showDescriptions.on();
        g.enableScissor(listX + 2, listTop, mainRight - 2, contentBottom - 3);
        for (int i = 0; i < modules.size(); i++) {
            Module module = modules.get(i);
            int column = i % columns;
            int row = i / columns;
            int x = listX + 7 + column * (cardW + gapX);
            int y = listTop + row * (cardHeight + cardGap) - moduleScroll;
            if (y + cardHeight < listTop || y > contentBottom - 3) continue;

            boolean selected = module.name.equals(selectedModuleName);
            boolean hovered = mx >= x && mx < x + cardW && my >= y && my < y + cardHeight;
            float hover = hoverAnimation.getOrDefault(module.name, 0.0f);
            hover += ((hovered ? 1.0f : 0.0f) - hover) * animationStep;
            if (Math.abs(hover - (hovered ? 1.0f : 0.0f)) < 0.01f) hover = hovered ? 1.0f : 0.0f;
            hoverAnimation.put(module.name, hover);

            float toggle = toggleAnimation.getOrDefault(module.name, module.enabled ? 1.0f : 0.0f);
            toggle += ((module.enabled ? 1.0f : 0.0f) - toggle) * animationStep;
            if (Math.abs(toggle - (module.enabled ? 1.0f : 0.0f)) < 0.01f) toggle = module.enabled ? 1.0f : 0.0f;
            toggleAnimation.put(module.name, toggle);

            int bg = selected ? SELECTED : blend(CARD, HOVER, hover * 0.75f);
            if (module.enabled && !selected) bg = blend(bg, 0xFF3B2028, 0.16f);
            rounded(g, x, y, cardW, cardHeight, bg);
            border(g, x, y, cardW, cardHeight, 1,
                    selected ? GOLD_DARK : (module.enabled ? blend(CRIMSON, bg, 0.48f) : 0xFF303540));
            if (module.enabled || selected)
                g.fill(x + 1, y + 5, x + 3, y + cardHeight - 5, selected ? GOLD : CRIMSON);

            int switchX = x + cardW - 35;
            int switchY = y + (cardHeight - 14) / 2;
            int gearX = x + cardW - 61;
            int gearY = y + (cardHeight - 16) / 2;
            int favoriteX = x + cardW - 83;
            int favoriteY = gearY;
            int textWidth = Math.max(44, cardW - 100);

            int nameY = descriptions && cardHeight >= 39 ? y + 7 : y + (cardHeight - 8) / 2;
            g.drawString(font, fit(module.name, textWidth), x + 11, nameY,
                    module.enabled ? GOLD : TEXT, true);
            if (descriptions && cardHeight >= 39) {
                g.drawString(font, fit(module.description, textWidth), x + 11, y + 22, MUTED, false);
            }

            pill(g, favoriteX, favoriteY, 17, 16,
                    module.favorite ? 0xFF49351F : 0xFF242832,
                    module.favorite ? "★" : "☆", module.favorite ? GOLD : MUTED);
            pill(g, gearX, gearY, 17, 16, 0xFF242832, "...", MUTED);
            drawSwitch(g, switchX, switchY, toggle);

            if (y >= listTop && y + cardHeight <= contentBottom - 3) {
                final Module target = module;
                hits.add(new Hit(x, y, cardW, cardHeight, event -> {
                    selectedModuleName = target.name;
                    searchFocused = false;
                    if (event.button() == 1) {
                        target.toggle();
                        invalidateModuleCache();
                        ModuleManager.save();
                    }
                }, null));
                hits.add(new Hit(favoriteX, favoriteY, 17, 16, event -> {
                    target.favorite = !target.favorite;
                    searchFocused = false;
                    invalidateModuleCache();
                    ModuleManager.save();
                }, null));
                hits.add(new Hit(gearX, gearY, 17, 16, event -> {
                    selectedModuleName = target.name;
                    settingsScroll = 0;
                    settingsOpen = true;
                    searchFocused = false;
                }, null));
                hits.add(new Hit(switchX - 2, switchY - 2, 32, 18, event -> {
                    selectedModuleName = target.name;
                    searchFocused = false;
                    target.toggle();
                    invalidateModuleCache();
                    ModuleManager.save();
                }, null));
            }
        }
        g.disableScissor();

        if (maxModuleScroll > 0) {
            int trackX = mainRight - 5;
            int thumbH = Math.max(20, visibleHeight * visibleHeight / Math.max(1, contentHeight));
            int thumbY = listTop + (visibleHeight - thumbH) * moduleScroll / maxModuleScroll;
            g.fill(trackX, listTop, trackX + 2, listTop + visibleHeight, 0x663B414D);
            rounded(g, trackX - 1, thumbY, 4, thumbH, GOLD_DARK);
        }

        if (modules.isEmpty()) {
            rounded(g, listX + 10, listTop + 8, Math.max(4, listW - 20), 54, CARD);
            g.drawCenteredString(font, "NO MODULES FOUND", listX + listW / 2, listTop + 17, MUTED);
            g.drawCenteredString(font, "Try another search or category.", listX + listW / 2, listTop + 32, 0xFF777D88);
        }
    }

        private List<Module> visibleModules() {
        String query = moduleSearch.trim().toLowerCase(Locale.ROOT);
        if (moduleCacheDirty || cachedCategory != selectedCategory
                || !java.util.Objects.equals(cachedSearch, query)
                || cachedActiveOnly != activeOnly) {
            moduleCache = ModuleManager.in(selectedCategory).stream()
                    .filter(module -> !activeOnly || module.enabled)
                    .filter(module -> query.isEmpty()
                            || module.name.toLowerCase(Locale.ROOT).contains(query)
                            || module.description.toLowerCase(Locale.ROOT).contains(query))
                    .toList();
            cachedCategory = selectedCategory;
            cachedSearch = query;
            cachedActiveOnly = activeOnly;
            moduleCacheDirty = false;
        }
        return moduleCache;
    }

    private void invalidateModuleCache() {
        moduleCacheDirty = true;
    }

    private void appendSearchKey(int key) {
        char value = 0;
        if (key >= GLFW.GLFW_KEY_A && key <= GLFW.GLFW_KEY_Z) {
            value = (char) ('a' + key - GLFW.GLFW_KEY_A);
        } else if (key >= GLFW.GLFW_KEY_0 && key <= GLFW.GLFW_KEY_9) {
            value = (char) ('0' + key - GLFW.GLFW_KEY_0);
        } else if (key == GLFW.GLFW_KEY_SPACE) {
            value = ' ';
        } else if (key == GLFW.GLFW_KEY_MINUS) {
            value = '-';
        } else if (key == GLFW.GLFW_KEY_PERIOD) {
            value = '.';
        } else if (key == GLFW.GLFW_KEY_SLASH) {
            value = '/';
        }
        if (value != 0 && moduleSearch.length() < 32) {
            moduleSearch += value;
            invalidateModuleCache();
            moduleScroll = 0;
            selectedModuleName = null;
        }
    }

    private void drawSettings(GuiGraphics g, int mx, int my) {
        g.fill(detailX, contentTop, frameX + frameW - 7, contentBottom, 0xD5161820);
        Module module = selectedModule();
        if (module == null) {
            g.drawString(font, "NO MODULE SELECTED", detailX + 16, contentTop + 22, TEXT, false);
            return;
        }

        int panelW = Math.max(120, Math.min(900, detailW - 22));
        int panelX = detailX + Math.max(8, (detailW - panelW) / 2);
        int panelY = contentTop + 7;
        rounded(g, panelX, panelY, panelW, 79, 0xFF1E2029);
        g.fill(panelX, panelY + 7, panelX + 2, panelY + 72, GOLD);

        g.drawString(font, "< BACK TO MODULES", panelX + 12, panelY + 8, GOLD, true);
        hits.add(new Hit(panelX + 8, panelY + 3, 134, 20, event -> {
            settingsOpen = false;
            settingsScroll = 0;
        }, null));
        g.drawString(font, fit(module.name, panelW - 160), panelX + 12, panelY + 25, TEXT, true);
        g.drawString(font, fit(module.description, panelW - 24), panelX + 12, panelY + 42, MUTED, false);

        String bindText = module.name.equals(listeningModuleName) ? "PRESS KEY" : keyName(module.keybind);
        int bindW = Math.min(112, Math.max(58, panelW / 3));
        int bindX = panelX + panelW - bindW - 12;
        int bindY = panelY + 48;
        g.drawString(font, "KEYBIND", bindX - 48, bindY + 7, MUTED, false);
        rounded(g, bindX, bindY, bindW, 22,
                module.name.equals(listeningModuleName) ? 0xFF49351F : 0xFF292C35);
        border(g, bindX, bindY, bindW, 22, 1,
                module.name.equals(listeningModuleName) ? GOLD_DARK : 0xFF3A3D47);
        g.drawCenteredString(font, fit(bindText, bindW - 8), bindX + bindW / 2, bindY + 7,
                module.name.equals(listeningModuleName) ? GOLD : TEXT);
        hits.add(new Hit(bindX, bindY, bindW, 22, event -> {
            if (event.button() == 1) {
                module.keybind = -1;
                module.keybindWasDown = false;
                listeningModuleName = null;
                ModuleManager.save();
            } else {
                listeningModuleName = module.name;
            }
        }, null));

        int buttonW = 72;
        int buttonX = bindX - buttonW - 8;
        int buttonY = bindY;
        drawActionButton(g, buttonX, buttonY, buttonW, 22,
                module.enabled ? "ON" : "OFF", module.enabled);
        hits.add(new Hit(buttonX, buttonY, buttonW, 22, event -> {
            module.toggle();
            invalidateModuleCache();
            ModuleManager.save();
        }, null));

        pill(g, panelX + panelW - 29, panelY + 8, 17, 17,
                module.favorite ? 0xFF49351F : 0xFF292C35,
                module.favorite ? "★" : "☆", module.favorite ? GOLD : MUTED);
        hits.add(new Hit(panelX + panelW - 30, panelY + 7, 19, 19, event -> {
            module.favorite = !module.favorite;
            invalidateModuleCache();
            ModuleManager.save();
        }, null));

        int configY = settingsTop - 15;
        g.drawString(font, "MODULE SETTINGS", panelX + 6, configY, GOLD, true);
        String settingCount = module.settings.size() + " OPTIONS";
        g.drawString(font, settingCount, panelX + panelW - 6 - font.width(settingCount), configY, MUTED, false);
        g.fill(panelX + 4, configY + 13, panelX + panelW - 4, configY + 14, 0xFF30343E);

        if (module.settings.isEmpty()) {
            rounded(g, panelX + 10, settingsTop + 8, panelW - 20, 42, CARD);
            g.drawString(font, "No extra settings for this module.", panelX + 21, settingsTop + 23, MUTED, false);
            return;
        }

        int contentHeight = 0;
        for (Object setting : module.settings) contentHeight += settingHeight(setting) + SET_GAP;
        int viewportHeight = contentBottom - settingsTop - 6;
        settingsScroll = clamp(settingsScroll, 0, Math.max(0, contentHeight - viewportHeight));

        g.enableScissor(panelX + 5, settingsTop, panelX + panelW - 5, contentBottom - 4);
        int y = settingsTop - settingsScroll;
        for (Object setting : module.settings) {
            int h = settingHeight(setting);
            if (y + h >= settingsTop && y <= contentBottom - 4) {
                drawSetting(g, module, setting, panelX + 10, y, panelW - 20);
            }
            y += h + SET_GAP;
        }
        g.disableScissor();

        if (contentHeight > viewportHeight && viewportHeight > 0) {
            int trackX = panelX + panelW - 8;
            int thumbH = Math.max(20, viewportHeight * viewportHeight / Math.max(1, contentHeight));
            int maxSettingsScroll = Math.max(1, contentHeight - viewportHeight);
            int thumbY = settingsTop + (viewportHeight - thumbH) * settingsScroll / maxSettingsScroll;
            g.fill(trackX, settingsTop, trackX + 2, settingsTop + viewportHeight, 0x663B414D);
            rounded(g, trackX - 1, thumbY, 4, thumbH, GOLD_DARK);
        }
    }

        private int settingHeight(Object setting) {
        if (setting instanceof Color) return 124;
        if (setting instanceof Num) return 48;
        return 36;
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
                color.value = clamp((float) ((toVirtualX(event.x()) - x) / w));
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
        addSettingHit(x, trackY - 5, w, 14, event -> apply.accept(toVirtualX(event.x())), apply);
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
        drawSwitch(g, x, y, on ? 1.0f : 0.0f);
    }

    private void drawSwitch(GuiGraphics g, int x, int y, float progress) {
        float p = Math.max(0.0f, Math.min(1.0f, progress));
        int track = blend(0xFF171A22, blend(CRIMSON, 0xFF100F15, 0.18f), p);
        rounded(g, x - 1, y - 1, 31, 16, blend(0x55383D49, 0x664A3020, p));
        rounded(g, x, y, 29, 14, track);
        border(g, x, y, 29, 14, 1, blend(0xFF343945, GOLD_DARK, p));
        int knobX = x + 2 + Math.round(14 * p);
        int knob = blend(0xFF858B96, GOLD, p);
        rounded(g, knobX, y + 2, 10, 10, knob);
        if (p > 0.85f) g.fill(knobX + 2, y + 3, knobX + 8, y + 4, 0xFFFFE6B0);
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
        if (!roundCorners || w <= 4 || h <= 4) {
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
        List<Module> modules = visibleModules();
        if (modules.isEmpty()) return null;
        for (Module module : modules) {
            if (module.name.equals(selectedModuleName)) return module;
        }
        selectedModuleName = modules.get(0).name;
        return modules.get(0);
    }

    /** Convert screen coordinates through the same centred scale used by render(). */
    private double toVirtualX(double screenX) {
        return logicalWidth / 2.0 + (screenX - width / 2.0) / guiScale;
    }

    private double toVirtualY(double screenY) {
        return logicalHeight / 2.0 + (screenY - height / 2.0) / guiScale;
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
        int rgb = switch (appearance.themePreset.value) {
            case "Crimson" -> 0xFFD94B63;
            case "Ice" -> 0xFF65C7E8;
            case "Violet" -> 0xFFB18AFF;
            case "Emerald" -> 0xFF68C991;
            case "Custom" -> appearance.accent.rgb();
            default -> 0xFFFFC45B;
        };
        GOLD = 0xFF000000 | rgb;
        GOLD_DARK = blend(GOLD, 0xFF15131A, 0.62f);
        CRIMSON = blend(GOLD, 0xFF21131A, 0.64f);
        int panelA = Math.round(appearance.panelOpacity.f() * 255.0f);
        PANEL = (panelA << 24) | 0x0014151B;
        PANEL_ALT = (Math.max(120, panelA - 9) << 24) | 0x001B1D25;
        dimAlpha = Math.round(appearance.backgroundDim.f() * 255.0f);
        showGrid = appearance.showGrid.on();
        roundCorners = appearance.roundedCorners.on();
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
        int y = frameY + frameH - 18;
        g.fill(frameX + 8, y - 5, frameX + frameW - 8, y - 4, 0xFF30343E);
        String left = "CLOCK CLIENT  /  FABRIC 1.21.11";
        String right = settingsOpen
                ? "ESC OR BACK TO RETURN  ·  SCROLL TO CUSTOMIZE"
                : "CLICK GEAR TO CUSTOMIZE  ·  STAR TO FAVOURITE  ·  / SEARCH";
        String fitted = fit(right, frameW - 24 - font.width(left) - 12);
        g.drawString(font, left, frameX + 11, y, MUTED, false);
        g.drawString(font, fitted, frameX + frameW - 11 - font.width(fitted), y, MUTED, false);
    }

        @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit hit = hits.get(i);
            if (hit.contains(toVirtualX(event.x()), toVirtualY(event.y()))) {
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
            dragging.drag().accept(toVirtualX(event.x()));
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
        mouseX = toVirtualX(mouseX);
        mouseY = toVirtualY(mouseY);
        if (mouseX >= listX && mouseX < detailX) {
            moduleScroll = Math.max(0, moduleScroll - (int) Math.round(scrollY * 32));
        } else if (mouseX >= detailX && mouseX < frameX + frameW - 8) {
            settingsScroll = Math.max(0, settingsScroll - (int) Math.round(scrollY * 34));
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (listeningModuleName != null) {
            Module target = findModule(listeningModuleName);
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
        if (searchFocused) {
            if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_ENTER) {
                searchFocused = false;
            } else if (key == GLFW.GLFW_KEY_BACKSPACE) {
                if (!moduleSearch.isEmpty()) {
                    moduleSearch = moduleSearch.substring(0, moduleSearch.length() - 1);
                    invalidateModuleCache();
                    moduleScroll = 0;
                    selectedModuleName = null;
                }
            } else if (key == GLFW.GLFW_KEY_DELETE) {
                moduleSearch = "";
                invalidateModuleCache();
                moduleScroll = 0;
                selectedModuleName = null;
            } else {
                appendSearchKey(key);
            }
            return true;
        }
        if (key == GLFW.GLFW_KEY_SLASH && !settingsOpen) {
            searchFocused = true;
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE && settingsOpen) {
            settingsOpen = false;
            settingsScroll = 0;
            return true;
        }
        if (key == GLFW.GLFW_KEY_RIGHT_SHIFT || key == GLFW.GLFW_KEY_ESCAPE) {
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
