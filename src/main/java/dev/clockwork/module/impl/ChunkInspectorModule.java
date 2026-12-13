package dev.clockwork.module.impl;

import dev.clockwork.module.Category;
import dev.clockwork.module.Module;
import dev.clockwork.setting.Settings.Bool;
import dev.clockwork.setting.Settings.Mode;
import dev.clockwork.setting.Settings.Num;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Inspects metadata for the chunk the player is standing in.
 * Reads only the already-loaded current chunk's block-entity count and coordinates.
 */
public final class ChunkInspectorModule extends Module {
    public final Num suspiciousThreshold = add(new Num("High block-entity threshold", 18, 4, 64, 1));
    public final Bool showRegion = add(new Bool("Show region coordinates", true));
    public final Mode anchor = add(new Mode("HUD position", "Top left", "Top right", "Bottom left", "Bottom right"));
    public final Num opacity = add(new Num("HUD opacity", 0.88, 0.35, 1.0, 0.01));

    private int chunkX, chunkZ, blockEntityCount, ticks;
    private boolean loaded, suspicious;

    public ChunkInspectorModule() {
        super("Chunk Inspector", "Displays current loaded-chunk metadata; high counts are only a rough flag.", Category.WORLD);
    }

    @Override
    public void onTick() {
        if (mc.level == null || mc.player == null) {
            loaded = false;
            return;
        }
        if (++ticks % 10 != 0) return;
        chunkX = mc.player.chunkPosition().x;
        chunkZ = mc.player.chunkPosition().z;
        LevelChunk chunk = mc.level.getChunkSource().getChunkNow(chunkX, chunkZ);
        loaded = chunk != null;
        if (!loaded) {
            blockEntityCount = 0;
            suspicious = false;
            return;
        }
        blockEntityCount = chunk.getBlockEntities().size();
        suspicious = blockEntityCount >= suspiciousThreshold.i();
    }

    public String summary() {
        return loaded ? "Chunk " + chunkX + ", " + chunkZ + "  |  Block entities: " + blockEntityCount
                : "Chunk data unavailable";
    }
    public String regionSummary() { return "Region " + (chunkX >> 5) + ", " + (chunkZ >> 5); }
    public boolean isSuspicious() { return loaded && suspicious; }
}
