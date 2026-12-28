package com.hollow;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

// One half arm. First hit: bleeding. Hit again while bleeding: he goes inside you.
public class HunterEntity extends Monster {
    private static final EntityDataAccessor<Boolean> DYING =
        SynchedEntityData.defineId(HunterEntity.class, EntityDataSerializers.BOOLEAN);
    private int dyingTime, fleeing, mining;
    private net.minecraft.core.BlockPos miningAt;

    // digs through whatever is between him and you, with cracks and sounds
    private void dig(Player player) {
        var world = (ServerLevel) level();
        boolean blocked = horizontalCollision || (distanceTo(player) < 10 && !hasLineOfSight(player));
        if (miningAt == null && blocked && world.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING)) {
            var toward = net.minecraft.core.Direction.getNearest(player.getX() - getX(), 0, player.getZ() - getZ());
            for (var pos : new net.minecraft.core.BlockPos[]{blockPosition().above().relative(toward), blockPosition().relative(toward)}) {
                if (breakable(world, pos)) { miningAt = pos; mining = 0; break; }
            }
        }
        if (miningAt == null) return;
        if (!breakable(world, miningAt) || miningAt.distSqr(blockPosition()) > 9) { stopDigging(); return; }
        var state = world.getBlockState(miningAt);
        getLookControl().setLookAt(miningAt.getX() + 0.5, miningAt.getY() + 0.5, miningAt.getZ() + 0.5);
        if (++mining % 5 == 1) {
            swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            world.playSound(null, miningAt, state.getSoundType(world, miningAt, this).getHitSound(),
                net.minecraft.sounds.SoundSource.HOSTILE, 1.0F, 0.8F);
        }
        world.destroyBlockProgress(getId(), miningAt, Math.min(9, mining / 3));
        if (mining >= 30) {
            world.destroyBlock(miningAt, true, this);
            stopDigging();
        }
    }

    private boolean breakable(ServerLevel world, net.minecraft.core.BlockPos pos) {
        var state = world.getBlockState(pos);
        float hard = state.getDestroySpeed(world, pos);
        return !state.getCollisionShape(world, pos).isEmpty() && hard >= 0 && hard <= 5 && world.getBlockEntity(pos) == null;
    }

    private void stopDigging() {
        if (miningAt != null) level().destroyBlockProgress(getId(), miningAt, -1);
        miningAt = null;
    }
    private java.util.UUID prey;

    void hunt(Player player) { prey = player.getUUID(); }

    void flee(Player player) {
        prey = player.getUUID();
        fleeing = 140;                    // 7 seconds
    }

    @Override
    public boolean removeWhenFarAway(double distance) { return false; }

    public HunterEntity(EntityType<? extends Monster> type, Level level) { super(type, level); }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.ATTACK_DAMAGE, 3)
            .add(Attributes.MOVEMENT_SPEED, 0.29).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.STEP_HEIGHT, 1.1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DYING, false);
    }

    public boolean dying() { return entityData.get(DYING); }
    void startDying() { entityData.set(DYING, true); }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.1, true));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    protected boolean isImmobile() { return dying() || super.isImmobile(); }

    @Override
    public boolean doHurtTarget(Entity target) {
        if (dying() || fleeing > 0) return false;
        if (!(target instanceof ServerPlayer player) || player.hasEffect(HollowMod.POSSESSED)) return false;
        boolean wasBleeding = player.hasEffect(HollowMod.BLEEDING);
        if (!super.doHurtTarget(target) || !player.isAlive()) return true;
        if (wasBleeding) {
            Possession.start(player);
            discard();                       // he is inside the body now
        } else {
            player.addEffect(new MobEffectInstance(HollowMod.BLEEDING, 600));
        }
        return true;
    }

    @Override
    public void aiStep() {
        updateSwingTime();
        super.aiStep();
        if (level().isClientSide) return;
        if (dying()) {
            if (++dyingTime > 50) discard();
            return;
        }
        Player player = prey == null ? null : level().getPlayerByUUID(prey);
        if (player == null || !player.isAlive()) {
            if (level().isDay() && tickCount % 40 == 0) discard();
            return;
        }
        if (fleeing > 0) {
            fleeing--;
            setTarget(null);
            if (tickCount % 10 == 0) {
                var away = net.minecraft.world.entity.ai.util.DefaultRandomPos.getPosAway(this, 16, 7, player.position());
                if (away != null) getNavigation().moveTo(away.x, away.y, away.z, 1.5);
            }
            return;
        }
        if (player.isCreative() || player.isSpectator()) return;
        setTarget(player);                              // he always knows where you are
        dig(player);
        if (tickCount % 20 == 0) {
            if (distanceTo(player) > 40) {
                double angle = random.nextDouble() * Math.PI * 2;
                randomTeleport(player.getX() + Math.cos(angle) * 18, player.getY() + 2, player.getZ() + Math.sin(angle) * 18, false);
            }
            getNavigation().moveTo(player, 1.1);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return !dying() && super.hurt(source, amount);
    }
}
