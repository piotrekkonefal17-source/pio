package com.hollow.mixin;

import com.hollow.HollowMod;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class DreamPlayerMixin {
    @Inject(method = "isSleepingLongEnough", at = @At("HEAD"), cancellable = true)
    private void hollow$noSkip(CallbackInfoReturnable<Boolean> result) {
        if (((Player) (Object) this).hasEffect(HollowMod.DREAMING)) result.setReturnValue(false);
    }
}
