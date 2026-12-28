package com.hollow.mixin;

import com.hollow.HollowMod;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
public abstract class DreamWakeMixin {
    @Inject(method = "stopSleepInBed", at = @At("HEAD"), cancellable = true)
    private void hollow$noWaking(boolean wakeImmediately, boolean updateSleepingPlayers, CallbackInfo info) {
        if (!wakeImmediately && ((ServerPlayer) (Object) this).hasEffect(HollowMod.DREAMING)) info.cancel();
    }
}
