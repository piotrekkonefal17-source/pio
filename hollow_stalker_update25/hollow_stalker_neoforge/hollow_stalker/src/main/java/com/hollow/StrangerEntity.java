package com.hollow;

import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

// Stands and waits. Once you look at him he sprints at you.
public class StrangerEntity extends Monster {
    private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> CHASING =
        net.minecraft.network.syncher.SynchedEntityData.defineId(StrangerEntity.class, net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);
    private UUID target;

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CHASING, false);
    }

    public boolean chasing() { return entityData.get(CHASING); }
    private boolean seen;

    public StrangerEntity(EntityType<? extends Monster> type, Level level) { super(type, level); }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 20)
            .add(Attributes.MOVEMENT_SPEED, 0.62).add(Attributes.STEP_HEIGHT, 1.5).add(Attributes.FOLLOW_RANGE, 128);
    }

    static void appear(ServerPlayer player) {
        StrangerEntity stranger = HollowMod.STRANGER.get().create(player.serverLevel());
        if (stranger == null) return;
        var back = player.getViewVector(1).multiply(1, 0, 1).normalize().scale(-24);
        stranger.moveTo(player.getX() + back.x, player.getY(), player.getZ() + back.z, 0, 0);
        stranger.target = player.getUUID();
        player.serverLevel().addFreshEntity(stranger);
    }

    @Override
    public void aiStep() {
        updateSwingTime();
        super.aiStep();
        if (level().isClientSide) return;
        var found = target == null ? null : level().getPlayerByUUID(target);
        if (!(found instanceof ServerPlayer player) || !player.isAlive()) { discard(); return; }
        getLookControl().setLookAt(player, 90, 90);
        if (!seen) {
            float yaw = (float) (Math.atan2(player.getZ() - getZ(), player.getX() - getX()) * 180 / Math.PI) - 90;
            setYRot(yaw);
            setYBodyRot(yaw);
            var toMe = position().add(0, 1.5, 0).subtract(player.getEyePosition()).normalize();
            if (toMe.dot(player.getViewVector(1)) > 0.9 && player.hasLineOfSight(this)) {
                seen = true;
                entityData.set(CHASING, true);
                player.playNotifySound(SoundEvents.ENDERMAN_STARE, SoundSource.HOSTILE, 1.5F, 0.6F);
            }
            return;
        }
        getNavigation().moveTo(player, 1.0);
        if (distanceTo(player) < 1.8) {
            Meadow.caught(player);
            discard();
        }
    }

    @Override public boolean hurt(DamageSource source, float amount) { return false; }
    @Override public boolean shouldBeSaved() { return false; }
}
