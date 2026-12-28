package com.hollow.mixin;

import com.hollow.client.Soul;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow private boolean detached;
    @Shadow protected abstract void setPosition(double x, double y, double z);
    @Shadow protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "setup", at = @At("TAIL"))
    private void hollow$freecam(BlockGetter level, Entity entity, boolean third, boolean reverse, float partialTick, CallbackInfo info) {
        var visitor = com.hollow.client.Dreaming.visitor();
        if (visitor != null && entity != null) {          // lying in bed, eyes fixed on him
            var eye = entity.getEyePosition(partialTick).add(0, 0.45, 0);
            var to = visitor.getEyePosition(partialTick).subtract(eye);
            setRotation((float) Math.toDegrees(Math.atan2(to.z, to.x)) - 90,
                (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance())));
            setPosition(eye.x, eye.y, eye.z);
            return;
        }
        var watcher = com.hollow.client.Stalked.watcher();
        if (watcher != null && entity != null) {          // seeing through his head, looking at yourself
            var eye = watcher.getEyePosition(partialTick).add(watcher.getViewVector(partialTick).scale(0.45));
            var to = entity.getEyePosition(partialTick).subtract(eye);
            setRotation((float) Math.toDegrees(Math.atan2(to.z, to.x)) - 90,
                (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance())));
            setPosition(eye.x, eye.y, eye.z);
            detached = true;
            return;
        }
        if (!Soul.possessed()) return;
        var at = Soul.position(partialTick);
        setRotation(Soul.yaw(), Soul.pitch());
        setPosition(at.x, at.y, at.z);
        detached = true;            // so your own body is drawn, walking and jumping
    }
}
