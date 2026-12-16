package dev.clockwork.module.impl;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.clockwork.module.Category;
import dev.clockwork.module.Module;
import dev.clockwork.setting.Settings.Bool;
import dev.clockwork.setting.Settings.Color;
import dev.clockwork.setting.Settings.Mode;
import dev.clockwork.setting.Settings.Num;
import dev.clockwork.util.RenderUtil;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Heuristic loaded-chunk activity scanner.
 *
 * It inspects only the block-entity map of chunks that are already loaded by
 * the client. It never requests chunks, searches unloaded areas, or reads
 * hidden chunk data from the server.
 */
public final class SusChunkFinder extends Module {
    private final Num range = add(new Num("Range (blocks)", 64, 16, 128, 16));
    private final Num threshold = add(new Num("Block entity threshold", 12, 4, 64, 1));
    private final Num scanDelay = add(new Num("Scan delay (ticks)", 20, 5, 60, 5));
    private final Num maxMarkers = add(new Num("Maximum marked chunks", 6, 1, 16, 1));
    private final Bool drawOutlines = add(new Bool("Draw chunk outlines", true));
    public final Bool showHud = add(new Bool("Show HUD", true));
    public final Mode anchor = add(new Mode("HUD position", "Top left", "Top right", "Bottom left", "Bottom right"));
    public final Num opacity = add(new Num("HUD opacity", 0.88, 0.35, 1.0, 0.01));
    private final Color markerColor = add(new Color("Candidate colour", 0.985f, 0.9f));

    private record Candidate(int chunkX, int chunkZ, int blockEntities, double distanceSq) {}

    private List<Candidate> candidates = List.of();
    private int checkedChunks;
    private int ticks;
    private Object lastWorld;

    public SusChunkFinder() {
        super("Sus Chunk", "Ranks already-loaded chunks by block-entity count; a rough activity heuristic only.", Category.WORLD);
    }

    @Override
    public void onEnable() {
        candidates = List.of();
        checkedChunks = 0;
        ticks = 0;
        lastWorld = mc.level;
    }

    @Override
    public void onDisable() {
        candidates = List.of();
        checkedChunks = 0;
    }

    @Override
    public void onTick() {
        if (mc.level == null || mc.player == null) {
            clearScan();
            lastWorld = null;
            return;
        }

        if (lastWorld != mc.level) {
            clearScan();
            ticks = 0;
            lastWorld = mc.level;
        }

        ClientAppearanceModule appearance = ClientAppearanceModule.INSTANCE;
        int effectiveDelay = appearance == null ? scanDelay.i()
                : appearance.effectiveScanDelay(scanDelay.i());
        if (++ticks % effectiveDelay != 0) return;

        int playerChunkX = mc.player.chunkPosition().x;
        int playerChunkZ = mc.player.chunkPosition().z;
        int radius = (range.i() + 15) / 16;
        double rangeSq = range.get() * range.get();

        List<Candidate> found = new ArrayList<>();
        int checked = 0;

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                int chunkX = playerChunkX + dx;
                int chunkZ = playerChunkZ + dz;
                double centerX = chunkX * 16.0 + 8.0;
                double centerZ = chunkZ * 16.0 + 8.0;
                double deltaX = centerX - mc.player.getX();
                double deltaZ = centerZ - mc.player.getZ();
                double distanceSq = deltaX * deltaX + deltaZ * deltaZ;
                if (distanceSq > rangeSq) continue;

                // getChunkNow never requests or generates an unloaded chunk.
                LevelChunk chunk = mc.level.getChunkSource().getChunkNow(chunkX, chunkZ);
                if (chunk == null) continue;

                checked++;
                int blockEntityCount = chunk.getBlockEntities().size();
                if (blockEntityCount >= threshold.i()) {
                    found.add(new Candidate(chunkX, chunkZ, blockEntityCount, distanceSq));
                }
            }
        }

        found.sort(Comparator.comparingInt(Candidate::blockEntities).reversed()
                .thenComparingDouble(Candidate::distanceSq));

        int limit = maxMarkers.i();
        if (found.size() > limit) found = new ArrayList<>(found.subList(0, limit));

        candidates = List.copyOf(found);
        checkedChunks = checked;
    }

    private void clearScan() {
        candidates = List.of();
        checkedChunks = 0;
    }

    /** Short, display-ready lines for the optional HUD panel. */
    public List<String> hudLines() {
        List<String> lines = new ArrayList<>();
        lines.add("Loaded chunks checked: " + checkedChunks);
        if (candidates.isEmpty()) {
            lines.add("No high-count chunks in range");
        } else {
            int shown = Math.min(4, candidates.size());
            for (int i = 0; i < shown; i++) {
                Candidate candidate = candidates.get(i);
                lines.add(candidate.chunkX() + ", " + candidate.chunkZ()
                        + ": " + candidate.blockEntities() + " block entities");
            }
        }
        return lines;
    }

    @Override
    public void onWorldRender(PoseStack matrices, MultiBufferSource buffers, Vec3 camera) {
        if (!drawOutlines.on() || mc.player == null) return;

        // A thin outline at the player's current floor height; normal depth
        // testing keeps terrain and walls in front of the marker.
        double y = mc.player.getBlockY() + 0.025;
        for (Candidate candidate : candidates) {
            double minX = candidate.chunkX() * 16.0 + 0.04;
            double minZ = candidate.chunkZ() * 16.0 + 0.04;
            AABB outline = new AABB(minX, y, minZ, minX + 15.92, y + 0.035, minZ + 15.92);
            RenderUtil.box(matrices, buffers, outline,
                    markerColor.r(), markerColor.g(), markerColor.b(), markerColor.alpha,
                    0.0f, true, false, false);
        }
    }
}
