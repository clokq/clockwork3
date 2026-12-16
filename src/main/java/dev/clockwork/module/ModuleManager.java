package dev.clockwork.module;

import com.google.gson.*;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.clockwork.module.impl.*;
import dev.clockwork.module.impl.ClientAppearanceModule;
import dev.clockwork.sound.SoundEspModule;
import dev.clockwork.setting.Settings.Setting;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;

public final class ModuleManager {
    public static final List<Module> MODULES = new ArrayList<>();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("clockwork.json");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static boolean initialized;

    private ModuleManager() {}

    public static void init() {
        if (initialized) return;
        initialized = true;
        MODULES.clear();
        MODULES.add(new StorageFinder());
        MODULES.add(new SpawnerFinder());
        MODULES.add(new Xray());
        MODULES.add(new Freecam());
        MODULES.add(new AntiVanish());
        MODULES.add(new SkyModule());
        MODULES.add(new SoundEspModule());
        MODULES.add(new ClientAppearanceModule());
        MODULES.add(new AmethystFinder());
        MODULES.add(new ChunkInspectorModule());
        MODULES.add(new SusChunkFinder());
        MODULES.add(new CombatHudModule());
        MODULES.add(new CombatTrainerModule());
        MODULES.add(new TargetHudModule());
        MODULES.add(new TotemCounterModule());
        MODULES.add(new AutoTotemModule());
        MODULES.add(new ArmorHudModule());
        MODULES.add(new KeystrokesModule());
        MODULES.add(new BuildAssistModule());
        MODULES.add(new SessionHudModule());
        MODULES.add(new PerformanceHudModule());
        load();
    }

    @SuppressWarnings("unchecked")
    public static <T extends Module> T get(Class<T> type) {
        for (Module module : MODULES) {
            if (type.isInstance(module)) return (T) module;
        }
        throw new IllegalStateException("Module not registered: " + type.getName());
    }

    public static List<Module> in(Category category) {
        if (category == Category.ALL) return List.copyOf(MODULES);
        if (category == Category.FAVORITES)
            return MODULES.stream().filter(module -> module.favorite).toList();
        return MODULES.stream().filter(module -> module.category == category).toList();
    }

    public static void tick() {
        Minecraft client = Minecraft.getInstance();
        for (Module module : MODULES) {
            boolean down = module.keybind >= 0
                    && InputConstants.isKeyDown(client.getWindow(), module.keybind);
            if (down && !module.keybindWasDown
                    && client.player != null && client.level != null && client.screen == null) {
                module.toggle();
                save();
            }
            module.keybindWasDown = down;
            if (module.enabled) module.onTick();
        }
    }

    public static void render(PoseStack matrices, MultiBufferSource buffers, Vec3 camera) {
        for (Module module : MODULES) if (module.enabled) module.onWorldRender(matrices, buffers, camera);
    }

    public static void save() {
        JsonObject root = new JsonObject();
        for (Module module : MODULES) {
            JsonObject state = new JsonObject();
            state.addProperty("enabled", module.enabled);
            state.addProperty("favorite", module.favorite);
            state.addProperty("keybind", module.keybind);
            for (Setting<?> setting : module.settings) setting.save(state);
            root.add(module.name, state);
        }

        try {
            Path parent = FILE.getParent();
            if (parent != null) Files.createDirectories(parent);
            Path temporary = FILE.resolveSibling(FILE.getFileName() + ".tmp");
            try (Writer writer = Files.newBufferedWriter(temporary)) {
                GSON.toJson(root, writer);
            }
            try {
                Files.move(temporary, FILE, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, FILE, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (Exception exception) {
            System.err.println("[CLOCK CLIENT] Could not save settings: " + exception.getMessage());
        }
    }

    private static void load() {
        if (!Files.isRegularFile(FILE)) return;
        try (Reader reader = Files.newBufferedReader(FILE)) {
            JsonElement parsed = JsonParser.parseReader(reader);
            if (!parsed.isJsonObject()) return;
            JsonObject root = parsed.getAsJsonObject();

            for (Module module : MODULES) {
                if (!root.has(module.name) || !root.get(module.name).isJsonObject()) continue;
                JsonObject state = root.getAsJsonObject(module.name);
                if (state.has("favorite") && state.get("favorite").isJsonPrimitive()) {
                    try { module.favorite = state.get("favorite").getAsBoolean(); }
                    catch (RuntimeException ignored) { module.favorite = false; }
                }
                if (state.has("keybind") && state.get("keybind").isJsonPrimitive()) {
                    try {
                        int key = state.get("keybind").getAsInt();
                        module.keybind = key >= 0 ? key : -1;
                    } catch (RuntimeException ignored) {
                        module.keybind = -1;
                    }
                }
                for (Setting<?> setting : module.settings) {
                    try { setting.load(state); }
                    catch (RuntimeException exception) {
                        System.err.println("[CLOCK CLIENT] Ignored invalid setting "
                                + module.name + "." + setting.name);
                    }
                }
                if (state.has("enabled") && state.get("enabled").isJsonPrimitive()) {
                    try {
                        if (state.get("enabled").getAsBoolean()) module.setEnabled(true);
                    } catch (RuntimeException exception) {
                        System.err.println("[CLOCK CLIENT] Could not restore module " + module.name);
                    }
                }
            }
        } catch (Exception exception) {
            System.err.println("[CLOCK CLIENT] Could not load settings: " + exception.getMessage());
        }
    }
}
