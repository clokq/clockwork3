package dev.clockwork.hud;

import dev.clockwork.module.ModuleManager;
import dev.clockwork.module.impl.ArmorHudModule;
import dev.clockwork.module.impl.ChunkInspectorModule;
import dev.clockwork.module.impl.ClientAppearanceModule;
import dev.clockwork.module.impl.CombatHudModule;
import dev.clockwork.module.impl.KeystrokesModule;
import dev.clockwork.module.impl.TargetHudModule;
import dev.clockwork.module.impl.TotemCounterModule;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import java.util.ArrayList;
import java.util.List;

/** Shared renderer for optional informational overlays. */
public final class ClientHud {
    private ClientHud() {}

    public static void render(GuiGraphics graphics) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null || client.screen != null) return;
        ClientAppearanceModule appearance = find(ClientAppearanceModule.class);
        int accent = appearance == null ? 0xFFE0B66A : 0xFF000000 | appearance.accent.rgb();

        dev.clockwork.module.impl.SessionHudModule session = find(dev.clockwork.module.impl.SessionHudModule.class);
        if (session != null && session.enabled) {
            List<String> lines = new ArrayList<>();
            net.minecraft.core.BlockPos pos = client.player.blockPosition();
            if (session.showCoordinates.on()) {
                lines.add("XYZ: " + pos.getX() + " / " + pos.getY() + " / " + pos.getZ());
            }
            if (session.showDirection.on()) {
                lines.add("Facing: " + compassDirection(client.player.getYRot()));
            }
            if (session.showSpeed.on()) {
                net.minecraft.world.phys.Vec3 velocity = client.player.getDeltaMovement();
                double speed = Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z) * 20.0;
                lines.add(String.format(java.util.Locale.ROOT, "Speed: %.2f blocks/s", speed));
            }
            if (!lines.isEmpty()) {
                int width = 190;
                int height = 22 + lines.size() * 12;
                int[] p = position(session.anchor.value, width, height, graphics);
                panel(graphics, p[0], p[1], width, height, "SESSION", lines, accent, session.opacity.f());
            }
        }

        dev.clockwork.module.impl.PerformanceHudModule systemHud =
                find(dev.clockwork.module.impl.PerformanceHudModule.class);
        if (systemHud != null && systemHud.enabled) {
            List<String> lines = new ArrayList<>();
            if (systemHud.showFps.on()) lines.add("FPS: " + client.getFps());
            if (systemHud.showPing.on()) {
                var connection = client.getConnection();
                var playerInfo = connection == null ? null
                        : connection.getPlayerInfo(client.player.getUUID());
                lines.add("Ping: " + (playerInfo == null ? "N/A" : playerInfo.getLatency() + " ms"));
            }
            if (systemHud.showMemory.on()) {
                Runtime runtime = Runtime.getRuntime();
                long usedMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L);
                long maxMb = runtime.maxMemory() / (1024L * 1024L);
                lines.add("Memory: " + usedMb + " / " + maxMb + " MB");
            }
            if (!lines.isEmpty()) {
                int panelWidth = 164;
                int panelHeight = 22 + lines.size() * 12;
                int[] p = position(systemHud.anchor.value, panelWidth, panelHeight, graphics);
                panel(graphics, p[0], p[1], panelWidth, panelHeight,
                        "SYSTEM STATUS", lines, accent, systemHud.opacity.f());
            }
        }

        CombatHudModule combat = find(CombatHudModule.class);
        if (combat != null && combat.enabled) {
            List<String> lines = new ArrayList<>();
            if (combat.showCooldown.on()) {
                int ready = Math.round(client.player.getAttackStrengthScale(0.0f) * 100.0f);
                lines.add("Attack ready: " + ready + "%");
            }
            if (combat.showHitRate.on()) lines.add("Hits / second: " + CombatHudModule.hitsPerSecond());
            if (!lines.isEmpty()) {
                int h = 22 + lines.size() * 13;
                int[] p = position(combat.anchor.value, 142, h, graphics);
                panel(graphics, p[0], p[1], 142, h, "COMBAT", lines, accent, combat.opacity.f());
            }
        }

        dev.clockwork.module.impl.CombatTrainerModule trainer =
                find(dev.clockwork.module.impl.CombatTrainerModule.class);
        if (trainer != null && trainer.enabled) {
            LivingEntity practiceTarget = trainer.selectedTarget();
            List<String> lines = new ArrayList<>();
            String title = practiceTarget == null ? "COMBAT TRAINER" : practiceTarget.getName().getString();
            if (practiceTarget == null) {
                lines.add("No target in view cone");
                lines.add("Scan: 12 blocks");
            } else {
                double distance = trainer.targetDistance();
                if (trainer.showDistance.on()) {
                    lines.add(String.format(java.util.Locale.ROOT, "Distance: %.2f blocks", distance));
                }
                if (trainer.showRangeStatus.on()) {
                    lines.add(trainer.isInPracticeRange()
                            ? "Practice range: IN RANGE"
                            : "Practice range: TOO FAR");
                }
                if (trainer.showAimAngles.on()) {
                    lines.add(String.format(java.util.Locale.ROOT, "Aim offset: Y %.1f / P %.1f",
                            trainer.aimYawOffset(), trainer.aimPitchOffset()));
                    lines.add(String.format(java.util.Locale.ROOT, "Total angle: %.1f degrees", trainer.aimAngle()));
                }
                if (trainer.showCrosshairStatus.on()) {
                    lines.add(trainer.isCrosshairOnSelectedTarget()
                            ? "Crosshair: ON TARGET"
                            : "Crosshair: NOT ALIGNED");
                }
            }
            if (trainer.showCooldown.on()) {
                int ready = Math.round(client.player.getAttackStrengthScale(0.0f) * 100.0f);
                lines.add("Attack cooldown: " + ready + "%");
            }
            int panelWidth = 210;
            int panelHeight = 22 + lines.size() * 12;
            int[] p = position(trainer.anchor.value, panelWidth, panelHeight, graphics);
            panel(graphics, p[0], p[1], panelWidth, panelHeight, title, lines,
                    accent, trainer.opacity.f());
        }

        TargetHudModule targetHud = find(TargetHudModule.class);
        if (targetHud != null && targetHud.enabled && client.hitResult instanceof EntityHitResult entityHit) {
            Entity target = entityHit.getEntity();
            List<String> lines = new ArrayList<>();
            if (targetHud.showHealth.on() && target instanceof LivingEntity living) {
                lines.add(String.format(java.util.Locale.ROOT, "Health: %.1f / %.1f",
                        Math.max(0.0f, living.getHealth()), living.getMaxHealth()));
            }
            if (targetHud.showDistance.on()) {
                lines.add(String.format(java.util.Locale.ROOT, "Distance: %.1f blocks",
                        client.player.distanceTo(target)));
            }
            if (lines.isEmpty()) lines.add("Entity in crosshair");
            int panelWidth = 172;
            int panelHeight = 22 + lines.size() * 12;
            int[] p = position(targetHud.anchor.value, panelWidth, panelHeight, graphics);
            panel(graphics, p[0], p[1], panelWidth, panelHeight,
                    target.getName().getString(), lines, accent, targetHud.opacity.f());
        }

        TotemCounterModule totemCounter = find(TotemCounterModule.class);
        if (totemCounter != null && totemCounter.enabled) {
            List<String> lines = new ArrayList<>();
            lines.add("Available: " + totemCounter.countTotems(client.player));
            int panelWidth = 142;
            int panelHeight = 34;
            int[] p = position(totemCounter.anchor.value, panelWidth, panelHeight, graphics);
            panel(graphics, p[0], p[1], panelWidth, panelHeight,
                    "TOTEM COUNTER", lines, accent, totemCounter.opacity.f());
        }

        ArmorHudModule armor = find(ArmorHudModule.class);
        if (armor != null && armor.enabled) {
            EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
            String[] labels = {"HELM", "CHEST", "LEGS", "BOOTS"};
            List<String> lines = new ArrayList<>();
            for (int i = 0; i < slots.length; i++) {
                ItemStack stack = client.player.getItemBySlot(slots[i]);
                if (stack.isEmpty()) {
                    if (armor.showEmpty.on()) lines.add(labels[i] + ": EMPTY");
                } else if (stack.isDamageableItem() && stack.getMaxDamage() > 0) {
                    int remaining = Math.max(0, 100 - Math.round(stack.getDamageValue() * 100.0f / stack.getMaxDamage()));
                    lines.add(labels[i] + ": " + remaining + "%");
                } else {
                    lines.add(labels[i] + ": OK");
                }
            }
            if (!lines.isEmpty()) {
                int h = 22 + lines.size() * 12;
                int[] p = position(armor.anchor.value, 142, h, graphics);
                panel(graphics, p[0], p[1], 142, h, "ARMOUR", lines, accent, armor.opacity.f());
            }
        }

        dev.clockwork.module.impl.SusChunkFinder susChunks = find(dev.clockwork.module.impl.SusChunkFinder.class);
        if (susChunks != null && susChunks.enabled && susChunks.showHud.on()) {
            List<String> lines = susChunks.hudLines();
            int h = 22 + lines.size() * 12;
            int[] p = position(susChunks.anchor.value, 218, h, graphics);
            panel(graphics, p[0], p[1], 218, h, "SUS CHUNKS", lines,
                    0xFFFF725E, susChunks.opacity.f());
        }

        ChunkInspectorModule inspector = find(ChunkInspectorModule.class);
        if (inspector != null && inspector.enabled) {
            List<String> lines = new ArrayList<>();
            lines.add(inspector.summary());
            if (inspector.showRegion.on()) lines.add(inspector.regionSummary());
            int h = 22 + lines.size() * 12;
            int[] p = position(inspector.anchor.value, 218, h, graphics);
            panel(graphics, p[0], p[1], 218, h,
                    inspector.isSuspicious() ? "CHUNK CHECK" : "CHUNK INFO",
                    lines, inspector.isSuspicious() ? 0xFFFF725E : accent, inspector.opacity.f());
        }

        KeystrokesModule strokes = find(KeystrokesModule.class);
        if (strokes != null && strokes.enabled) drawKeystrokes(graphics, client, strokes, accent);

        dev.clockwork.module.impl.BuildAssistModule buildAssist = find(dev.clockwork.module.impl.BuildAssistModule.class);
        if (buildAssist != null && buildAssist.enabled) {
            net.minecraft.world.item.ItemStack selected = buildAssist.selectedBlock(client.player);
            List<String> lines = new ArrayList<>();
            String title;
            if (selected.isEmpty()) {
                title = "BUILD ASSIST";
                lines.add("Hold a block to track its count");
            } else {
                title = selected.getHoverName().getString();
                lines.add("In hand: " + selected.getCount());
                lines.add("Total carried: " + buildAssist.countSelectedBlock(client.player));
            }
            int panelWidth = 188;
            int panelHeight = 22 + lines.size() * 12;
            int[] p = position(buildAssist.anchor.value, panelWidth, panelHeight, graphics);
            panel(graphics, p[0], p[1], panelWidth, panelHeight, title, lines, accent, buildAssist.opacity.f());
        }
    }


    private static String compassDirection(float yaw) {
        String[] directions = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
        int index = Math.floorMod(Math.round(yaw / 45.0f), 8);
        return directions[index];
    }

    private static void drawKeystrokes(GuiGraphics g, Minecraft client, KeystrokesModule module, int accent) {
        int width = 104, height = module.showMouse.on() ? 72 : 48;
        int[] p = position(module.anchor.value, width, height, g);
        int x = p[0], y = p[1];
        roundRect(g, x + 2, y + 3, width, height, 0x65000000);
        roundRect(g, x, y, width, height, 0xD910131B);
        g.fill(x + 5, y + 1, x + width - 5, y + 2, (accent & 0x00FFFFFF) | 0x66000000);
        g.fill(x + 1, y + 5, x + 3, y + height - 5, accent);
        key(g, x + 41, y + 6, "W", client.options.keyUp.isDown(), accent);
        key(g, x + 17, y + 29, "A", client.options.keyLeft.isDown(), accent);
        key(g, x + 41, y + 29, "S", client.options.keyDown.isDown(), accent);
        key(g, x + 65, y + 29, "D", client.options.keyRight.isDown(), accent);
        if (module.showMouse.on()) {
            keyWide(g, x + 17, y + 52, "LMB", client.options.keyAttack.isDown(), accent);
            keyWide(g, x + 57, y + 52, "RMB", client.options.keyUse.isDown(), accent);
        }
    }

    private static void key(GuiGraphics g, int x, int y, String label, boolean pressed, int accent) {
        int fill = pressed ? accent : 0xFF252A34;
        roundRect(g, x + 1, y + 2, 22, 19, 0x66000000);
        roundRect(g, x, y, 22, 19, fill);
        if (!pressed) g.fill(x + 2, y + 1, x + 20, y + 2, 0xFF424956);
        g.drawCenteredString(Minecraft.getInstance().font, label, x + 11, y + 6,
                pressed ? 0xFF11141A : 0xFFF2F0E9);
    }

    private static void keyWide(GuiGraphics g, int x, int y, String label, boolean pressed, int accent) {
        roundRect(g, x, y, 36, 14, pressed ? accent : 0xFF252A34);
        g.drawCenteredString(Minecraft.getInstance().font, label, x + 18, y + 3,
                pressed ? 0xFF11141A : 0xFFF2F0E9);
    }

    private static void panel(GuiGraphics g, int x, int y, int width, int height,
                              String title, List<String> lines, int accent, float opacity) {
        int alpha = Math.max(80, Math.min(245, Math.round(opacity * 255.0f)));
        int panel = (alpha << 24) | 0x0010141C;
        int inset = (Math.max(45, alpha - 28) << 24) | 0x00191D27;
        int softAccent = ((Math.max(24, alpha / 3)) << 24) | (accent & 0x00FFFFFF);

        // Layered glass-like card, with a restrained accent glow and crisp outline.
        roundRect(g, x + 2, y + 3, width, height, 0x65000000);
        roundRect(g, x, y, width, height, panel);
        roundRect(g, x + 1, y + 1, width - 2, height - 2, inset);
        g.fill(x + 5, y + 1, x + width - 5, y + 2, softAccent);
        g.fill(x + 1, y + 5, x + 3, y + height - 5, accent);
        g.fill(x + 7, y + 20, x + width - 7, y + 21, 0x443F4654);

        Minecraft client = Minecraft.getInstance();
        String heading = title == null ? "CLOCK" : title.toUpperCase(java.util.Locale.ROOT);
        String clippedTitle = heading;
        while (!clippedTitle.isEmpty() && client.font.width(clippedTitle) > width - 30) {
            clippedTitle = clippedTitle.substring(0, clippedTitle.length() - 1);
        }
        g.fill(x + 9, y + 7, x + 13, y + 11, accent);
        g.drawString(client.font, clippedTitle, x + 18, y + 6, 0xFFF3EDE2, true);
        g.fill(x + width - 13, y + 8, x + width - 9, y + 12, 0xFF67C58B);

        int lineY = y + 26;
        for (String line : lines) {
            String clipped = line == null ? "" : line;
            while (!clipped.isEmpty() && client.font.width(clipped) > width - 24) {
                clipped = clipped.substring(0, clipped.length() - 1);
            }
            g.fill(x + 10, lineY + 3, x + 12, lineY + 5, accent);
            g.drawString(client.font, clipped, x + 17, lineY, 0xFFE5E2DC, false);
            lineY += 12;
        }
    }

    private static void roundRect(GuiGraphics g, int x, int y, int width, int height, int color) {
        if (width <= 0 || height <= 0) return;
        if (width < 5 || height < 5) {
            g.fill(x, y, x + width, y + height, color);
            return;
        }
        g.fill(x + 2, y, x + width - 2, y + height, color);
        g.fill(x, y + 2, x + width, y + height - 2, color);
    }

    private static int[] position(String anchor, int width, int height, GuiGraphics g) {
        int screenW = g.guiWidth(), screenH = g.guiHeight();
        boolean right = anchor.endsWith("right"), bottom = anchor.startsWith("Bottom");
        int x = right ? screenW - width - 10 : 10;
        int y = bottom ? screenH - height - 10 : 10;
        return new int[]{Math.max(4, x), Math.max(4, y)};
    }

    private static <T extends dev.clockwork.module.Module> T find(Class<T> type) {
        for (dev.clockwork.module.Module module : ModuleManager.MODULES) {
            if (type.isInstance(module)) return type.cast(module);
        }
        return null;
    }
}
