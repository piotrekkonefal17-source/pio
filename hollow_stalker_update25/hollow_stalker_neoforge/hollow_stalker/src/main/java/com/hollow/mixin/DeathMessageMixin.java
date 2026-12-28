package com.hollow.mixin;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.CombatTracker;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Every player death says "... died to ???".
@Mixin(CombatTracker.class)
public abstract class DeathMessageMixin {
    @Shadow @Final private LivingEntity mob;

    @Inject(method = "getDeathMessage", at = @At("HEAD"), cancellable = true)
    private void hollow$unknownKiller(CallbackInfoReturnable<Component> result) {
        if (mob instanceof ServerPlayer player) {
            result.setReturnValue(Component.literal(player.getGameProfile().getName() + " died to ???"));
        }
    }
}
