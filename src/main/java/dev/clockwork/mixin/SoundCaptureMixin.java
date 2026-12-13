package dev.clockwork.mixin;

import dev.clockwork.sound.SoundHistory;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Captures the exact coordinates passed to Minecraft for positional client sounds. */
@Mixin(ClientLevel.class)
public abstract class SoundCaptureMixin {
    @Inject(
            method = "playSoundClient(DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FFZ)V",
            at = @At("HEAD"),
            require = 0
    )
    private void clockclient$capturePositionalSound(double x, double y, double z, SoundEvent sound,
                                                     SoundSource category, float volume, float pitch,
                                                     boolean useDistance, CallbackInfo ci) {
        if (sound != null && category != null) {
            SoundHistory.record(sound.location().toString(), category.name(), x, y, z);
        }
    }
}
