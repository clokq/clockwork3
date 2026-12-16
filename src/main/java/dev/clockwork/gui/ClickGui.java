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

        // Scale the window with the actual game viewport so it fills the screen without clipping.
        frameW = Math.max(280, Math.min(1800, Math.round(logicalWidth * 0.88f)));
        frameH = Math.max(220, Math.min(850, Math.round(logicalHeight * 0.82f)));
        frameX = (logicalWidth - frameW) / 2;
        frameY = (logicalHeight - frameH) / 2;

        contentTop = frameY + 70;
        contentBottom = frameY + frameH - 34;

        compactLayout = appearance != null
                && (appearance.layout.is("Compact")
                || (appearance.layout.is("Auto") && frameW < 920));

        navX = frameX + 9;
        int available = frameW - 18;
        int navW = compactLayout ? 64
                : (appearance == null ? 124 : appearance.categoryWidth.i());
        navW = Math.max(52, Math.min(navW, Math.max(52, available / 4)));

        // The default view is a full-width module grid. Settings take over this area
        // only after the user opens a module's gear button.
        listX = navX + navW;
        int mainRight = frameX + frameW - 9;
        listW = Math.max(120, mainRight - listX);
        detailX = settingsOpen ? listX : mainRight;
        detailW = Math.max(100, mainRight - detailX);

        listTop = contentTop + (compactLayout ? 43 : 48);
        settingsTop = contentTop + (compactLayout ? 116 : 128);

        String cardMode = appearance == null ? "Comfortable" : appearance.cardSize.value;
        cardHeight = "Compact".equals(cardMode) ? 42 : ("Large".equals(cardMode) ? 54 : 48);
        if (compactLayout && "Comfortable".equals(cardMode)) cardHeight = 46;
        cardGap = "Compact".equals(cardMode) ? 6 : ("Large".equals(cardMode) ? 8 : 7);
    }

        private void drawHeader(GuiGraphics g) {
        g.fill(frameX + 1, frameY + 4, frameX + frameW - 1, contentTop, PANEL_ALT);
        g.fill(frameX + 1, frameY + 4, frameX + frameW - 1, frameY + 6, GOLD_DARK);
        g.fill(frameX + 1, frameY + 58, frameX + frameW - 1, frameY + 59, 0x443D414D);
        g.fill(frameX + 12, frameY + 55, frameX + 74, frameY + 57, GOLD);

        g.blit(RenderPipelines.GUI_TEXTURED, ClockworkClient.LOGO,
                frameX + 12, frameY + 12, 0, 0, 30, 30, 256, 256);

        if (frameW < 620) {
            g.drawString(font, "CLOCK CLIENT", frameX + 49, frameY + 15, GOLD, true);
            g.drawString(font, "CUSTOM CLIENT  /  1.21.11", frameX + 49, frameY + 30, MUTED, false);

            int active = 0;
            for (Module module : ModuleManager.MODULES) if (module.enabled) active++;
            String status = active + " ACTIVE";
            pill(g, frameX + frameW - font.width(status) - 36, frameY + 17,
                    font.width(status) + 24, 21, 0xFF3B2B20, status, GOLD);
        } else {
            g.drawString(font, "CLOCK", frameX + 53, frameY + 12, GOLD, true);
            g.drawString(font, "CLIENT", frameX + 89, frameY + 12, TEXT, true);
            g.drawString(font, "MECHANICAL CONTROL SYSTEM  /  CLIENT DASHBOARD", frameX + 53, frameY + 26, MUTED, false);
            g.drawString(font, "FABRIC 1.21.11  /  JAVA 21  ·  LOCAL VISUAL CONTROL", frameX + 53, frameY + 40, 0xFF827B70, false);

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
        }

        g.fill(frameX + 10, contentTop - 1, frameX + frameW - 10, contentTop, GOLD_DARK);
    }

        private void drawCategories(GuiGraphics g, int mx, int my) {
        int right = listX;
        g.fill(navX, contentTop, right, contentBottom, PANEL_ALT);
        if (!compactLayout) {
            g.drawString(font, "WORKSPACE", navX + 10, contentTop + 12, GOLD, true);
            g.drawString(font, "CATEGORIES", navX + 10, contentTop + 28, MUTED, false);
        } else {
            g.drawCenteredString(font, "NAV", navX + (right - navX) / 2, contentTop + 15, GOLD);
        }

        int y = contentTop + (compactLayout ? 38 : 48);
        for (Category category : Category.values()) {
            int rowY = y;
            boolean selected = category == selectedCategory;
            boolean hover = mx >= navX + 3 && mx < right - 3
                    && my >= rowY && my < rowY + 33;

            if (selected) {
                rounded(g, navX + 3, rowY, right - navX - 6, 32, SELECTED);
                border(g, navX + 3, rowY, right - navX - 6, 32, 1, 0xFF72552E);
                g.fill(navX + 3, rowY + 6, navX + 5, rowY + 26, GOLD);
            } else if (hover) {
                rounded(g, navX + 3, rowY, right - navX - 6, 32, HOVER);
            }

            rounded(g, navX + 8, rowY + 7, 18, 18,
                    selected ? 0xFF49351F : 0xFF292C35);
            String glyph = category.label.substring(0, 1).toUpperCase(Locale.ROOT);
            g.drawCenteredString(font, glyph, navX + 17, rowY + 12, selected ? GOLD : MUTED);

            if (!compactLayout && right - navX > 100) {
                String label = fit(category.label.toUpperCase(Locale.ROOT), right - navX - 52);
                g.drawString(font, label, navX + 31, rowY + 12, selected ? TEXT : MUTED, false);
            }

            String count = Integer.toString(ModuleManager.in(category).size());
            if (!compactLayout) {
                int countW = font.width(count) + 10;
                pill(g, right - countW - 7, rowY + 8, countW, 16,
                        selected ? 0xFF49351F : 0xFF22252D, count, selected ? GOLD : MUTED);
            }

            final Category target = category;
            hits.add(new Hit(navX + 3, rowY, right - navX - 6, 32, event -> {
                selectedCategory = target;
                settingsOpen = false;
                searchFocused = false;
                invalidateModuleCache();
                List<Module> next = ModuleManager.in(target);
                selectedModuleName = next.isEmpty() ? null : next.get(0).name;
                moduleScroll = 0;
                settingsScroll = 0;
            }, null));
            y += 39;
        }

        if (!compactLayout) {
            int cardY = contentBottom - 48;
            rounded(g, navX + 7, cardY, right - navX - 14, 39, 0xFF171920);
            g.fill(navX + 7, cardY, right - navX - 7, cardY + 1, GOLD_DARK);
            g.drawString(font, "CLOCKWORK", navX + 13, cardY + 8, GOLD, true);
            g.drawString(font, "CLIENT BUILD", navX + 13, cardY + 22, MUTED, false);
        }
    }

    private void drawModuleList(GuiGraphics g, int mx, int my, float delta, boolean lowEffects) {
        g.fill(listX, contentTop, frameX + frameW - 9, contentBottom, 0xD8171921);

        List<Module> modules = visibleModules();
        int enabled = 0;
        for (Module module : modules) if (module.enabled) enabled++;

        // Search and filters occupy a fixed header; cards below are arranged in two columns.
        int searchX = listX + 8;
        int searchY = contentTop + 5;
        int searchW = Math.max(12, listW - 16);
        rounded(g, searchX, searchY, searchW, 23, 0xFF151820);
        border(g, searchX, searchY, searchW, 23, 1, searchFocused ? GOLD : 0xFF393D49);
        g.drawString(font, "⌕", searchX + 7, searchY + 7, searchFocused ? GOLD : MUTED, true);
        String queryText = moduleSearch.isEmpty()
                ? (compactLayout ? "Search modules" : "Search this library by name or description")
                : moduleSearch + (searchFocused ? "_" : "");
        int clearSpace = moduleSearch.isEmpty() ? 0 : 17;
        g.drawString(font, fit(queryText, searchW - 36 - clearSpace),
                searchX + 23, searchY + 8, moduleSearch.isEmpty() ? MUTED : TEXT, false);

        hits.add(new Hit(searchX, searchY, searchW, 23, event -> {
            if (event.button() == 1) {
                moduleSearch = "";
                activeOnly = false;
                invalidateModuleCache();
                moduleScroll = 0;
                selectedModuleName = null;
                searchFocused = true;
            } else {
                searchFocused = true;
            }
        }, null));
        if (!moduleSearch.isEmpty() && searchW >= 64) {
            hits.add(new Hit(searchX + searchW - 19, searchY + 2, 17, 19, event -> {
                moduleSearch = "";
                invalidateModuleCache();
                moduleScroll = 0;
                selectedModuleName = null;
                searchFocused = true;
            }, null));
            g.drawCenteredString(font, "X", searchX + searchW - 10, searchY + 9, MUTED);
        }

        String subtitle = (selectedCategory == Category.ALL ? "MODULE LIBRARY"
                : selectedCategory.label.toUpperCase(Locale.ROOT)) + "  ·  "
                + enabled + " ACTIVE  /  " + modules.size() + " MODULES";
        g.drawString(font, fit(subtitle, Math.max(60, listW - 92)),
                listX + 10, contentTop + 32, MUTED, false);
        int filterW = 58;
        int filterX = frameX + frameW - 9 - filterW - 12;
        pill(g, filterX, contentTop + 28, filterW, 16,
                activeOnly ? 0xFF49331F : 0xFF252832,
                activeOnly ? "ACTIVE" : "ALL", activeOnly ? GOLD : MUTED);
        hits.add(new Hit(filterX, contentTop + 27, filterW, 18, event -> {
            activeOnly = !activeOnly;
            invalidateModuleCache();
            moduleScroll = 0;
            selectedModuleName = null;
        }, null));
        g.fill(listX + 9, contentTop + 40, frameX + frameW - 18, contentTop + 41, 0xFF30343E);

        int gapX = 9;
        ClientAppearanceModule appearance = ClientAppearanceModule.INSTANCE;
        int preferredCardWidth = appearance == null ? 280 : appearance.moduleWidth.i();
        int columns = listW >= Math.max(440, preferredCardWidth * 2 + gapX + 20) ? 2 : 1;
        int cardW = Math.max(70, (listW - 12 - (columns - 1) * gapX) / columns);
        int rows = (modules.size() + columns - 1) / columns;
        int visibleHeight = contentBottom - listTop - 6;
        int contentHeight = rows * (cardHeight + cardGap);
        moduleScroll = clamp(moduleScroll, 0, Math.max(0, contentHeight - visibleHeight));

        boolean descriptions = (appearance == null || appearance.showDescriptions.on()) && cardW >= 175;
        g.enableScissor(listX + 2, listTop, detailX - 2, contentBottom - 4);
        for (int i = 0; i < modules.size(); i++) {
            Module module = modules.get(i);
            int column = i % columns;
            int row = i / columns;
            int x = listX + 6 + column * (cardW + gapX);
            int y = listTop + row * (cardHeight + cardGap) - moduleScroll;
            if (y + cardHeight < listTop || y > contentBottom - 4) continue;

            boolean selected = module.name.equals(selectedModuleName);
            boolean hovered = mx >= x && mx < x + cardW && my >= y && my < y + cardHeight;
            float smoothing = lowEffects ? 1.0f : Math.min(1.0f, Math.max(0.0f, delta) * 16.0f);
            float hover = hoverAnimation.getOrDefault(module.name, 0.0f);
            hover += ((hovered ? 1.0f : 0.0f) - hover) * smoothing;
            if (Math.abs(hover - (hovered ? 1.0f : 0.0f)) < 0.01f) hover = hovered ? 1.0f : 0.0f;
            hoverAnimation.put(module.name, hover);

            float toggle = toggleAnimation.getOrDefault(module.name, module.enabled ? 1.0f : 0.0f);
            toggle += ((module.enabled ? 1.0f : 0.0f) - toggle) * smoothing;
            if (Math.abs(toggle - (module.enabled ? 1.0f : 0.0f)) < 0.01f) toggle = module.enabled ? 1.0f : 0.0f;
            toggleAnimation.put(module.name, toggle);

            int base = selected ? SELECTED : CARD;
            int bg = blend(base, HOVER, hover * (selected ? 0.30f : 0.82f));
            if (module.enabled && !selected) bg = blend(bg, 0xFF3B2028, 0.22f);
            rounded(g, x, y, cardW, cardHeight, bg);
            border(g, x, y, cardW, cardHeight, 1,
                    selected ? GOLD_DARK : (module.enabled ? blend(CRIMSON, bg, 0.42f) : 0xFF303540));
            if (module.enabled || selected) {
                g.fill(x + 1, y + 6, x + 3, y + cardHeight - 6,
                        selected ? GOLD : CRIMSON);
            }

            int switchX = x + cardW - 34;
            int switchY = y + (cardHeight - 14) / 2;
            int gearX = x + cardW - 82;
            int gearY = y + (cardHeight - 17) / 2;
            int favoriteX = x + cardW - 106;
            int favoriteY = gearY;
            int titleSpace = Math.max(48, cardW - 124);

            g.drawString(font, fit(module.name, titleSpace),
                    x + 12, y + (descriptions ? 7 : 13), module.enabled ? GOLD : TEXT, true);
            if (descriptions) {
                g.drawString(font, fit(module.description, Math.max(45, cardW - 126)),
                        x + 12, y + 23, MUTED, false);
            }
            pill(g, favoriteX, favoriteY, 18, 17,
                    module.favorite ? 0xFF49351F : 0xFF242832,
                    module.favorite ? "★" : "☆", module.favorite ? GOLD : MUTED);
            pill(g, gearX, gearY, 18, 17, 0xFF242832, "⚙", MUTED);
            drawSwitch(g, switchX, switchY, toggle);

            if (y >= listTop && y + cardHeight <= contentBottom - 4) {
                final Module target = module;
                hits.add(new Hit(x, y, cardW, cardHeight, event -> {
                    selectedModuleName = target.name;
                    settingsScroll = 0;
                    searchFocused = false;
                    if (event.button() == 1) {
                        target.toggle();
                        invalidateModuleCache();
                        ModuleManager.save();
                    }
                }, null));
                hits.add(new Hit(gearX, gearY, 18, 17, event -> {
                    selectedModuleName = target.name;
                    settingsScroll = 0;
                    settingsOpen = true;
                    searchFocused = false;
                }, null));
                hits.add(new Hit(switchX - 2, switchY - 3, 33, 20, event -> {
                    selectedModuleName = target.name;
                    searchFocused = false;
                    target.toggle();
                    invalidateModuleCache();
                    ModuleManager.save();
                }, null));
                hits.add(new Hit(favoriteX - 1, favoriteY - 1, 20, 19, event -> {
                    target.favorite = !target.favorite;
                    searchFocused = false;
                    invalidateModuleCache();
                    ModuleManager.save();
                }, null));
            }
        }
        g.disableScissor();

        if (modules.isEmpty()) {
            rounded(g, listX + 9, listTop + 8, Math.max(4, listW - 18), 64, CARD);
            g.drawCenteredString(font, "NO MODULES FOUND",
                    listX + listW / 2, listTop + 19, MUTED);
            g.drawCenteredString(font, moduleSearch.isBlank()
                            ? "Pin modules with the star to build your Favorites."
                            : "Try another search or clear the current filter.",
                    listX + listW / 2, listTop + 34, 0xFF777D88);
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
        g.fill(detailX, contentTop, frameX + frameW - 9, contentBottom, 0xD5161820);
        Module module = selectedModule();
        if (module == null) {
            g.drawString(font, "NO MODULE SELECTED", detailX + 16, contentTop + 22, TEXT, false);
            g.drawString(font, "Choose a module from the library.", detailX + 16,
                    contentTop + 42, MUTED, false);
            return;
        }

        int panelW = Math.max(84, Math.min(760, detailW - 16));
        int panelX = detailX + Math.max(8, (detailW - panelW) / 2);
        int panelY = contentTop + 8;
        rounded(g, panelX, panelY, panelW, 84, 0xFF1E2029);
        g.fill(panelX, panelY + 7, panelX + 2, panelY + 77, GOLD);
        g.drawString(font, "<  BACK TO MODULES",
                panelX + 12, panelY + 9, GOLD, true);
        hits.add(new Hit(panelX + 8, panelY + 4, 132, 22, event -> {
            settingsOpen = false;
            settingsScroll = 0;
        }, null));
        g.drawString(font, fit(module.name, panelW - 132),
                panelX + 12, panelY + 25, GOLD, true);
        g.drawString(font, fit(module.description, panelW - 48),
                panelX + 12, panelY + 43, TEXT, false);
        pill(g, panelX + panelW - 25, panelY + 32, 17, 17,
                module.favorite ? 0xFF49351F : 0xFF292C35,
                module.favorite ? "★" : "☆", module.favorite ? GOLD : MUTED);
        hits.add(new Hit(panelX + panelW - 26, panelY + 31, 19, 19, event -> {
            module.favorite = !module.favorite;
            invalidateModuleCache();
            ModuleManager.save();
        }, null));

        pill(g, panelX + 12, panelY + 61, module.enabled ? 68 : 76, 15,
                module.enabled ? 0xFF49331F : 0xFF292C35,
                module.enabled ? "● RUNNING" : "○ STOPPED",
                module.enabled ? GOLD : MUTED);

        int buttonW = Math.min(88, Math.max(62, panelW / 3));
        int buttonX = panelX + panelW - buttonW - 10;
        int buttonY = panelY + 10;
        drawActionButton(g, buttonX, buttonY, buttonW, 24,
                module.enabled ? "DISABLE" : "ENABLE", module.enabled);
        hits.add(new Hit(buttonX, buttonY, buttonW, 24, event -> {
            module.toggle();
            invalidateModuleCache();
            ModuleManager.save();
        }, null));

        String bindText = module.name.equals(listeningModuleName) ? "PRESS KEY" : keyName(module.keybind);
        int bindW = Math.min(112, Math.max(58, panelW / 2));
        int bindX = panelX + panelW - bindW - 10;
        int bindY = panelY + 49;
        if (panelW > 240) g.drawString(font, "TOGGLE KEY", bindX - 70, bindY + 7, MUTED, false);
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

        int configY = settingsTop - 16;
        g.drawString(font, "CUSTOMIZE MODULE", panelX + 6, configY, GOLD, true);
        String settingCount = module.settings.size() + " OPTIONS";
        g.drawString(font, settingCount,
                panelX + panelW - 6 - font.width(settingCount), configY, MUTED, false);
        g.fill(panelX + 4, configY + 13, panelX + panelW - 4,
                configY + 14, 0xFF30343E);

        if (module.settings.isEmpty()) {
            rounded(g, panelX + 10, settingsTop + 8, panelW - 20, 42, CARD);
            g.drawString(font, "No extra options for this module. Its toggle and keybind are still customizable.",
                    panelX + 21, settingsTop + 23, MUTED, false);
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
        int y = frameY + frameH - 23;
        g.fill(frameX + 10, y - 5, frameX + frameW - 10, y - 4, 0xFF39323A);
        String left = "CLOCKWORK  /  MECHANICAL INTERFACE";
        String right = settingsOpen
                ? "SCROLL TO CUSTOMIZE  ·  ESC / BACK TO RETURN"
                : "CLICK GEAR TO CUSTOMIZE  ·  STAR TO PIN  ·  / SEARCH";
        String fitted = fit(right, frameW - 24 - font.width(left) - 10);
        g.drawString(font, left, frameX + 12, y, MUTED, false);
        g.drawString(font, fitted, frameX + frameW - 12 - font.width(fitted), y, MUTED, false);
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
