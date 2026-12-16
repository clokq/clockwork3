package dev.clockwork.module.impl;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.clockwork.module.Category;
import dev.clockwork.module.Module;
import dev.clockwork.setting.Settings.*;
import dev.clockwork.util.RenderUtil;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Shared, incremental scanning + drawing for block-entity ESP modules. */
public abstract class BlockEsp extends Module {
    protected final Mode mode = add(new Mode("Mode", "Outline", "Filled", "Both"));
    protected final Num range = add(new Num("Range", 96, 16, 256, 8));
    protected final Num fillOpacity = add(new Num("Fill opacity", 0.25, 0.02, 1.0, 0.01));
    protected final Num expand = add(new Num("Box expand", 0.0, 0.0, 0.2, 0.01));
    protected final Bool throughWalls = add(new Bool("Through walls", true));
    protected final Bool fadeWithDistance = add(new Bool("Fade with distance", false));
    private final Num refreshInterval = add(new Num("Refresh interval (ticks)", 20, 10, 100, 5));
    private final Num chunksPerTick = add(new Num("Chunks scanned per tick", 12, 1, 64, 1));
    private final Num maxMarkers = add(new Num("Maximum markers", 512, 32, 2048, 32));

    private record Hit(BlockPos pos, Color color) {}
    private record ChunkCoord(int x, int z) {}

    private volatile List<Hit> hits = List.of();
    private List<ChunkCoord> scanQueue = List.of();
    private final Map<Long, Hit> pendingHits = new LinkedHashMap<>();
    private int scanIndex;
    private int scanCenterX = Integer.MIN_VALUE;
    private int scanCenterZ = Integer.MIN_VALUE;
    private int ticksSinceComplete;
    private boolean scanComplete = true;

    protected BlockEsp(String name, String desc) { super(name, desc, Category.RENDER); }

    /** Return the colour setting for this block entity, or null to ignore it. */
    protected abstract Color colorFor(BlockEntity be);

    @Override public void onEnable() {
        hits = List.of();
        scanQueue = List.of();
        scanCenterX = Integer.MIN_VALUE;
        scanCenterZ = Integer.MIN_VALUE;
        scanComplete = true;
        ticksSinceComplete = refreshInterval.i();
    }

    @Override public void onTick() {
        if (mc.level == null || mc.player == null) {
            hits = List.of();
            scanQueue = List.of();
            scanComplete = true;
            return;
        }

        int centerX = mc.player.chunkPosition().x;
        int centerZ = mc.player.chunkPosition().z;
        boolean moved = centerX != scanCenterX || centerZ != scanCenterZ;
        ClientAppearanceModule appearance = ClientAppearanceModule.INSTANCE;
        int refreshTicks = appearance == null ? refreshInterval.i()
                : appearance.effectiveScanDelay(refreshInterval.i());
        if (moved || (scanComplete && ++ticksSinceComplete >= refreshTicks)) {
            beginScan(centerX, centerZ);
        }
        if (scanComplete) return;

        int budget = chunksPerTick.i();
        if (appearance != null) budget = appearance.effectiveChunkBudget(budget);
        while (budget-- > 0 && scanIndex < scanQueue.size()) {
            ChunkCoord coordinate = scanQueue.get(scanIndex++);
            LevelChunk chunk = mc.level.getChunkSource().getChunkNow(coordinate.x(), coordinate.z());
            if (chunk == null) continue;

            double rangeSq = range.get() * range.get();
            int markerLimit = maxMarkers.i();
            for (Map.Entry<BlockPos, BlockEntity> entry : chunk.getBlockEntities().entrySet()) {
                BlockPos pos = entry.getKey();
                if (pos.distToCenterSqr(mc.player.position()) > rangeSq) continue;
                Color color = colorFor(entry.getValue());
                if (color != null && pendingHits.size() < markerLimit) {
                    BlockPos immutable = pos.immutable();
                    pendingHits.putIfAbsent(immutable.asLong(), new Hit(immutable, color));
                }
            }
        }

        if (scanIndex >= scanQueue.size()) {
            hits = List.copyOf(pendingHits.values());
            scanQueue = List.of();
            scanComplete = true;
            ticksSinceComplete = 0;
        }
    }

    private void beginScan(int centerX, int centerZ) {
        scanCenterX = centerX;
        scanCenterZ = centerZ;
        scanIndex = 0;
        pendingHits.clear();

        int chunkRadius = (range.i() >> 4) + 1;
        List<ChunkCoord> queue = new ArrayList<>();
        for (int dx = -chunkRadius; dx <= chunkRadius; dx++) {
            for (int dz = -chunkRadius; dz <= chunkRadius; dz++) {
                queue.add(new ChunkCoord(centerX + dx, centerZ + dz));
            }
        }
        queue.sort(Comparator.comparingDouble(c -> {
            double x = c.x() * 16.0 + 8.0 - mc.player.getX();
            double z = c.z() * 16.0 + 8.0 - mc.player.getZ();
            return x * x + z * z;
        }));
        scanQueue = queue;
        scanComplete = false;
        ticksSinceComplete = 0;
    }

    @Override public void onDisable() {
        hits = List.of();
        scanQueue = List.of();
        pendingHits.clear();
        scanComplete = true;
    }

    @Override public void onWorldRender(PoseStack ps, MultiBufferSource buffers, Vec3 cam) {
        boolean outline = !mode.is("Filled"), fill = !mode.is("Outline");
        ClientAppearanceModule appearance = ClientAppearanceModule.INSTANCE;
        int renderCap = appearance == null ? maxMarkers.i() : appearance.effectiveEspCap(maxMarkers.i());
        int rendered = 0;
        for (Hit hit : hits) {
            if (rendered++ >= renderCap) break;
            double distance = Math.sqrt(hit.pos().distToCenterSqr(cam));
            float fade = fadeWithDistance.on()
                    ? (float) Math.max(0.15, 1.0 - distance / range.get()) : 1.0f;
            AABB box = new AABB(hit.pos()).inflate(expand.get());
            RenderUtil.box(ps, buffers, box, hit.color().r(), hit.color().g(), hit.color().b(),
                    hit.color().alpha * fade, fillOpacity.f() * fade, outline, fill, throughWalls.on());
        }
    }
}
