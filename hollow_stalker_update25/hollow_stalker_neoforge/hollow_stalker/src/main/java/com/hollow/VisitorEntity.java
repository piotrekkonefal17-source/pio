package com.hollow;

import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

// Stares for 7 seconds, walks to the bed, takes you away and breaks it.
public class VisitorEntity extends PathfinderMob {
    UUID sleeper;

    public VisitorEntity(EntityType<? extends PathfinderMob> type, Level level) { super(type, level); }

    public static AttributeSupplier.Builder attributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 20)
            .add(Attributes.MOVEMENT_SPEED, 0.15).add(Attributes.STEP_HEIGHT, 1.1);
    }

    @Override
    public void aiStep() {
        updateSwingTime();
        super.aiStep();
        if (level().isClientSide) return;
        var found = sleeper == null ? null : level().getPlayerByUUID(sleeper);
        if (!(found instanceof ServerPlayer player) || !player.isAlive() || !player.isSleeping()) { discard(); return; }
        getLookControl().setLookAt(player, 90, 90);
        float yaw = (float) (Math.atan2(player.getZ() - getZ(), player.getX() - getX()) * 180 / Math.PI) - 90;
        if (tickCount < 140) {                       // 7 seconds of staring
            setYRot(yaw);
            setYBodyRot(yaw);
            setYHeadRot(yaw);
            if (tickCount % 20 == 1) player.playNotifySound(HollowMod.HEARTBEAT.get(), SoundSource.HOSTILE, 1.5F, 1);
            return;
        }
        getNavigation().moveTo(player, 1.0);
        if (distanceTo(player) < 1.9 || tickCount > 320) take(player);
    }

    private void take(ServerPlayer player) {
        var bed = player.getSleepingPos().orElse(null);
        player.removeEffect(HollowMod.DREAMING);
        player.stopSleepInBed(true, true);
        if (bed != null) level().destroyBlock(bed, true, this);
        discard();
        Meadow.take(player);
    }

    @Override public boolean hurt(DamageSource source, float amount) { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean shouldBeSaved() { return false; }
}
