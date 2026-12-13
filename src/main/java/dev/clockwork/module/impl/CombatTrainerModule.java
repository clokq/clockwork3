package dev.clockwork.module.impl;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.clockwork.module.Category;
import dev.clockwork.module.Module;
import dev.clockwork.setting.Settings.Bool;
import dev.clockwork.setting.Settings.Mode;
import dev.clockwork.setting.Settings.Num;
import dev.clockwork.util.RenderUtil;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Read-only combat practice overlay. It never attacks, aims, clicks, or changes
 * entity movement; it only reports the entity already under the vanilla crosshair.
 */
public final class CombatTrainerModule extends Module {
    public final Num practiceRange = add(new Num("Practice range", 3.0, 2.0, 6.0, 0.1));
    public final Bool highlightTarget = add(new Bool("Highlight crosshair target", true));
    public final Bool showDistance = add(new Bool("Show target distance", true));
    public final Bool showRangeStatus = add(new Bool("Show range status", true));
    public final Bool showCooldown = add(new Bool("Show attack cooldown", true));
    public final Mode anchor = add(new Mode("HUD position", "Bottom right", "Bottom left", "Top right", "Top left"));
    public final Num opacity = add(new Num("HUD opacity", 0.88, 0.35, 1.0, 0.01));

    public CombatTrainerModule() {
        super("Combat Trainer", "Practice feedback for your vanilla crosshair aim and attack timing. No automated combat.", Category.COMBAT);
    }

    public LivingEntity currentTarget() {
        if (mc.player == null || !(mc.hitResult instanceof EntityHitResult hit)) return null;
        Entity entity = hit.getEntity();
        return entity instanceof LivingEntity living && living.isAlive() ? living : null;
    }

    public double targetDistance() {
        LivingEntity target = currentTarget();
        return target == null || mc.player == null ? -1.0 : mc.player.distanceTo(target);
    }

    public boolean isInPracticeRange() {
        double distance = targetDistance();
        return distance >= 0.0 && distance <= practiceRange.get();
    }

    @Override public void onWorldRender(PoseStack matrices, MultiBufferSource buffers, Vec3 camera) {
        if (!highlightTarget.on() || mc.player == null) return;
        LivingEntity target = currentTarget();
        if (target == null) return;

        boolean inRange = mc.player.distanceTo(target) <= practiceRange.get();
        AABB box = target.getBoundingBox().inflate(0.035);
        // Depth-tested outline only: no through-wall rendering.
        RenderUtil.box(matrices, buffers, box,
                inRange ? 0.20f : 1.0f,
                inRange ? 0.90f : 0.22f,
                inRange ? 0.42f : 0.18f,
                0.95f, 0.0f, true, false, false);
    }
}
