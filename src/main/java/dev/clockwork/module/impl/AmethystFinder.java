package dev.clockwork.module.impl;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.clockwork.module.Category;
import dev.clockwork.module.Module;
import dev.clockwork.setting.Settings.Bool;
import dev.clockwork.setting.Settings.Color;
import dev.clockwork.setting.Settings.Num;
import dev.clockwork.util.RenderUtil;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Finds exposed amethyst indicators in already-loaded nearby chunks.
 * It does not render through walls or mark fully enclosed/buried blocks.
 */
public final class AmethystFinder extends Module {
    private final Num range = add(new Num("Range", 48, 16, 96, 16));
    private final Num scanDelay = add(new Num("Scan delay (ticks)", 5, 1, 30, 1));
    private final Num markerLimit = add(new Num("Marker limit per chunk", 30, 5, 80, 5));
    private final Num markerSize = add(new Num("Marker size", 0.16, 0.05, 0.35, 0.01));
    private final Bool showBudding = add(new Bool("Budding amethyst", true));
    private final Bool showClusters = add(new Bool("Clusters and buds", true));
    private final Color color = add(new Color("Marker colour", 0.77f, 0.95f));

    private final Map<Long, List<BlockPos>> chunkMarkers = new HashMap<>();
    private final Map<Long, Integer> lastScanTick = new HashMap<>();
    private int ticks;
    private Object lastWorld;

    public AmethystFinder() {
        super("Amethyst Finder", "Marks exposed amethyst indicators in loaded chunks using normal depth testing.", Category.WORLD);
    }

    @Override
    public void onEnable() {
        chunkMarkers.clear();
        lastScanTick.clear();
        ticks = 0;
        lastWorld = mc.level;
    }

    @Override
    public void onDisable() {
        chunkMarkers.clear();
        lastScanTick.clear();
    }

    @Override
    public void onTick() {
        if (mc.level == null || mc.player == null) {
            chunkMarkers.clear();
            lastScanTick.clear();
            lastWorld = null;
            return;
        }
        if (lastWorld != mc.level) {
            chunkMarkers.clear();
            lastScanTick.clear();
            ticks = 0;
            lastWorld = mc.level;
        }

        ticks++;
        ClientAppearanceModule appearance = ClientAppearanceModule.INSTANCE;
        int effectiveDelay = appearance == null ? scanDelay.i()
                : appearance.effectiveScanDelay(scanDelay.i());
        if (ticks % effectiveDelay != 0) return;

        int playerChunkX = mc.player.chunkPosition().x;
        int playerChunkZ = mc.player.chunkPosition().z;
        int radius = (int) Math.ceil(range.get() / 16.0);
        long chosenKey = Long.MIN_VALUE;
        int chosenX = 0, chosenZ = 0, oldest = Integer.MAX_VALUE;
        double nearest = Double.MAX_VALUE;

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                int cx = playerChunkX + dx, cz = playerChunkZ + dz;
                double centerX = cx * 16.0 + 8.0, centerZ = cz * 16.0 + 8.0;
                double d2 = mc.player.position().distanceToSqr(centerX, mc.player.getY(), centerZ);
                if (d2 > range.get() * range.get() + 256.0) continue;
                if (mc.level.getChunkSource().getChunkNow(cx, cz) == null) continue;
                long key = chunkKey(cx, cz);
                int last = lastScanTick.getOrDefault(key, -100000);
                if (ticks - last < 160) continue;
                if (last < oldest || (last == oldest && d2 < nearest)) {
                    oldest = last; nearest = d2; chosenKey = key; chosenX = cx; chosenZ = cz;
                }
            }
        }

        if (chosenKey == Long.MIN_VALUE) return;
        LevelChunk chunk = mc.level.getChunkSource().getChunkNow(chosenX, chosenZ);
        if (chunk == null) return;

        List<BlockPos> found = new ArrayList<>();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int minY = Math.max(mc.level.getMinY(), -58);
        int maxY = Math.min(mc.level.getMaxY(), 32);
        double rangeSq = range.get() * range.get();
        int limit = appearance == null ? markerLimit.i()
                : appearance.effectiveEspCap(markerLimit.i());

        scan:
        for (int y = minY; y < maxY; y++) {
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    cursor.set(chosenX * 16 + x, y, chosenZ * 16 + z);
                    var state = chunk.getBlockState(cursor);
                    boolean budding = showBudding.on() && state.is(Blocks.BUDDING_AMETHYST);
                    boolean cluster = showClusters.on() && (
                            state.is(Blocks.AMETHYST_CLUSTER)
                            || state.is(Blocks.LARGE_AMETHYST_BUD)
                            || state.is(Blocks.MEDIUM_AMETHYST_BUD)
                            || state.is(Blocks.SMALL_AMETHYST_BUD));
                    if (!budding && !cluster) continue;
                    if (cursor.distToCenterSqr(mc.player.position()) > rangeSq) continue;

                    boolean exposed = false;
                    for (Direction direction : Direction.values()) {
                        if (chunk.getBlockState(cursor.relative(direction)).isAir()) {
                            exposed = true;
                            break;
                        }
                    }
                    if (!exposed) continue;
                    found.add(cursor.immutable());
                    if (found.size() >= limit) break scan;
                }
            }
        }

        chunkMarkers.put(chosenKey, found);
        lastScanTick.put(chosenKey, ticks);

        int keepRadius = radius + 2;
        chunkMarkers.keySet().removeIf(key -> {
            long packed = key.longValue();
            int cx = (int) (packed >> 32), cz = (int) packed;
            return Math.abs(cx - playerChunkX) > keepRadius || Math.abs(cz - playerChunkZ) > keepRadius;
        });
        lastScanTick.keySet().retainAll(chunkMarkers.keySet());
    }

    @Override
    public void onWorldRender(PoseStack matrices, MultiBufferSource buffers, Vec3 camera) {
        if (mc.player == null) return;
        double half = markerSize.get(), rangeSq = range.get() * range.get();
        ClientAppearanceModule appearance = ClientAppearanceModule.INSTANCE;
        int renderCap = appearance == null ? markerLimit.i()
                : appearance.effectiveEspCap(markerLimit.i());
        int rendered = 0;
        for (List<BlockPos> positions : chunkMarkers.values()) {
            for (BlockPos pos : positions) {
                if (rendered >= renderCap) return;
                if (pos.distToCenterSqr(mc.player.position()) > rangeSq) continue;
                AABB box = new AABB(pos).inflate(half);
                RenderUtil.box(matrices, buffers, box,
                        color.r(), color.g(), color.b(), color.alpha,
                        0.0f, true, false, false);
                rendered++;
            }
        }
    }

    private static long chunkKey(int x, int z) {
        return ((long) x << 32) ^ (z & 0xFFFFFFFFL);
    }
}
