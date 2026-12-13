package dev.clockwork.mixin;

import dev.clockwork.module.impl.SkyModule;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeProbe;
import net.minecraft.world.attribute.EnvironmentAttributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Applies the optional client-only sky tint at the 1.21.11 environment-attribute probe. */
@Mixin(EnvironmentAttributeProbe.class)
public abstract class EnvironmentAttributeProbeMixin {
    @SuppressWarnings("unchecked")
    @Inject(method = "getValue", at = @At("RETURN"), cancellable = true, require = 0)
    private <T> void clockwork$sky(EnvironmentAttribute<T> attribute, float partialTick,
                                   CallbackInfoReturnable<T> cir) {
        SkyModule sky = SkyModule.INSTANCE;
        if (sky == null || !sky.enabled || attribute != EnvironmentAttributes.SKY_COLOR) return;

        Object original = cir.getReturnValue();
        if (original instanceof Integer rgb) {
            T tinted = (T) Integer.valueOf(0xFF000000 | sky.apply(rgb & 0xFFFFFF));
            cir.setReturnValue(tinted);
        }
    }
}
