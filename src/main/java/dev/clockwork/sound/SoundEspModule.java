package dev.clockwork.sound;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.clockwork.module.Category;
import dev.clockwork.module.Module;
import dev.clockwork.setting.Settings.Bool;
import dev.clockwork.setting.Settings.Color;
import dev.clockwork.setting.Settings.Num;
import dev.clockwork.util.RenderUtil;
import java.util.List;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Positional sound markers based on actual coordinates supplied by Minecraft's client sound events. */
public final class SoundEspModule extends Module {
    private final Num range = add(new Num("Range", 64, 8, 128, 1));
    private final Num lifetime = add(new Num("Lifetime (s)", 3.5, 0.5, 10, 0.25));
    private final Num markerSize = add(new Num("Marker size", 0.18, 0.06, 0.5, 0.02));
    private final Bool throughWalls = add(new Bool("Through walls", true));
    private final Bool filled = add(new Bool("Filled marker", true));
    private final Color markerColor = add(new Color("Sound colour", 0.10f, 0.95f));

    public SoundEspModule() {
        super("Sound ESP", "Shows short-lived markers at positional sound event coordinates.", Category.RENDER);
    }

    @Override public void onTick() {
        SoundHistory.expire((long) (lifetime.get() * 1000.0));
    }

    @Override public void onWorldRender(PoseStack matrices, MultiBufferSource buffers, Vec3 camera) {
        if (mc.player == null) return;
        long now = System.currentTimeMillis();
        long life = (long) (lifetime.get() * 1000.0);
        double maxRangeSq = range.get() * range.get();
        double half = markerSize.get();
        List<SoundMarker> markers = SoundHistory.recent();
        for (SoundMarker event : markers) {
            long age = now - event.createdAt();
            if (age < 0 || age > life) continue;
            Vec3 pos = new Vec3(event.x(), event.y(), event.z());
            if (camera.distanceToSqr(pos) > maxRangeSq) continue;
            float fade = Math.max(0.12f, 1.0f - age / (float) life);
            float alpha = markerColor.alpha * fade;
            AABB marker = new AABB(event.x() - half, event.y() - half, event.z() - half,
                    event.x() + half, event.y() + half, event.z() + half);
            RenderUtil.box(matrices, buffers, marker,
                    markerColor.r(), markerColor.g(), markerColor.b(), alpha,
                    filled.on() ? alpha * 0.22f : 0f, true, filled.on(), throughWalls.on());
        }
    }

    @Override public void onDisable() { SoundHistory.clear(); }
}
