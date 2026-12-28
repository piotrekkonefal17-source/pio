package com.hollow.mixin;

import com.hollow.client.OldSky;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin {
    @Inject(method = "getSkyColor", at = @At("RETURN"), cancellable = true)
    private void hollow$oldSky(Vec3 position, float partialTick, CallbackInfoReturnable<Vec3> info) {
        info.setReturnValue(OldSky.sky((ClientLevel) (Object) this, info.getReturnValue()));
    }
}
