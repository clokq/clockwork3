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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.Comparator;

/**
 * Read-only combat practice overlay. Candidate selection and angle math are
 * informational only: this module never changes view rotation, attacks, clicks,
 * or entity movement.
 */
public final class CombatTrainerModule extends Module {
    public final Num practiceRange = add(new Num("Practice range", 3.0, 2.0, 6.0, 0.1));
    public final Num fieldOfView = add(new Num("Target FOV", 45.0, 5.0, 180.0, 1.0));
    public final Mode targetType = add(new Mode("Target type", "Players", "All living"));
    public final Mode priority = add(new Mode("Target priority", "Smallest angle", "Closest", "Lowest health"));
    public final Bool highlightTarget = add(new Bool("Highlight selected target", true));
    public final Bool showDistance = add(new Bool("Show target distance", true));
    public final Bool showRangeStatus = add(new Bool("Show range status", true));
    public final Bool showAimAngles = add(new Bool("Show aim angle offset", true));
    public final Bool showCooldown = add(new Bool("Show attack cooldown", true));
    public final Bool showCrosshairStatus = add(new Bool("Show crosshair alignment", true));
    public final Mode anchor = add(new Mode("HUD position", "Bottom right", "Bottom left", "Top right", "Top left"));
    public final Num opacity = add(new Num("HUD opacity", 0.88, 0.35, 1.0, 0.01));

    public CombatTrainerModule() {
        super("Combat Trainer", "Read-only target selection, aim-angle feedback and attack timing practice.", Category.COMBAT);
    }

    /** Best visible-in-range practice candidate inside the configured view cone. */
    public LivingEntity selectedTarget() {
        if (mc.player == null || mc.level == null) return null;
        final Vec3 eyes = mc.player.getEyePosition();
        final Vec3 look = mc.player.getLookAngle().normalize();
        final double range = 12.0; // scan window; practiceRange remains the coaching threshold
        final double minDot = Math.cos(Math.toRadians(fieldOfView.get() * 0.5));
        return mc.level.getEntitiesOfClass(LivingEntity.class,
                        mc.player.getBoundingBox().inflate(range),
                        entity -> validCandidate(entity, eyes, look, range, minDot))
                .stream().min(targetComparator(eyes, look)).orElse(null);
    }

    private boolean validCandidate(LivingEntity entity, Vec3 eyes, Vec3 look, double range, double minDot) {
        if (entity == mc.player || !entity.isAlive() || entity.isSpectator()) return false;
        if (targetType.is("Players") && !(entity instanceof Player)) return false;
        Vec3 delta = entity.getBoundingBox().getCenter().subtract(eyes);
        double distance = delta.length();
        return distance > 0.001 && distance <= range
                && mc.player.hasLineOfSight(entity)
                && look.dot(delta.scale(1.0 / distance)) >= minDot;
    }

    private Comparator<LivingEntity> targetComparator(Vec3 eyes, Vec3 look) {
        Comparator<LivingEntity> byDistance = Comparator.comparingDouble(e -> mc.player.distanceTo(e));
        Comparator<LivingEntity> byAngle = Comparator.comparingDouble(e -> angleTo(e, eyes, look));
        Comparator<LivingEntity> byHealth = Comparator.comparingDouble(LivingEntity::getHealth);
        return switch (priority.value) {
            case "Closest" -> byDistance.thenComparing(byAngle);
            case "Lowest health" -> byHealth.thenComparing(byAngle);
            default -> byAngle.thenComparing(byDistance);
        };
    }

    private static double angleTo(Entity target, Vec3 eyes, Vec3 look) {
        Vec3 delta = target.getBoundingBox().getCenter().subtract(eyes).normalize();
        return Math.toDegrees(Math.acos(Math.max(-1.0, Math.min(1.0, look.dot(delta)))));
    }

    public LivingEntity currentTarget() {
        if (mc.player == null || !(mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit)) return null;
        Entity entity = hit.getEntity();
        return entity instanceof LivingEntity living && living.isAlive() ? living : null;
    }

    public double targetDistance() {
        LivingEntity target = selectedTarget();
        return target == null || mc.player == null ? -1.0 : mc.player.distanceTo(target);
    }

    public double aimYawOffset() {
        LivingEntity target = selectedTarget();
        if (target == null || mc.player == null) return 0.0;
        Vec3 d = target.getBoundingBox().getCenter().subtract(mc.player.getEyePosition());
        double desired = Math.toDegrees(Math.atan2(d.z, d.x)) - 90.0;
        return wrapDegrees(desired - mc.player.getYRot());
    }

    public double aimPitchOffset() {
        LivingEntity target = selectedTarget();
        if (target == null || mc.player == null) return 0.0;
        Vec3 d = target.getBoundingBox().getCenter().subtract(mc.player.getEyePosition());
        double horizontal = Math.sqrt(d.x * d.x + d.z * d.z);
        double desired = -Math.toDegrees(Math.atan2(d.y, horizontal));
        return wrapDegrees(desired - mc.player.getXRot());
    }

    public double aimAngle() {
        double yaw = aimYawOffset(), pitch = aimPitchOffset();
        return Math.sqrt(yaw * yaw + pitch * pitch);
    }

    private static double wrapDegrees(double angle) {
        angle %= 360.0;
        if (angle >= 180.0) angle -= 360.0;
        if (angle < -180.0) angle += 360.0;
        return angle;
    }

    public boolean isInPracticeRange() {
        double distance = targetDistance();
        return distance >= 0.0 && distance <= practiceRange.get();
    }

    public boolean isCrosshairOnSelectedTarget() {
        LivingEntity selected = selectedTarget();
        return selected != null && currentTarget() == selected;
    }

    @Override public void onWorldRender(PoseStack matrices, MultiBufferSource buffers, Vec3 camera) {
        if (!highlightTarget.on() || mc.player == null) return;
        LivingEntity target = selectedTarget();
        if (target == null) return;
        AABB box = target.getBoundingBox().inflate(0.035);
        // Depth-tested outline only; no through-wall rendering.
        RenderUtil.box(matrices, buffers, box,
                0.20f, 0.90f, 0.42f, 0.95f, 0.0f, true, false, false);
    }
}
