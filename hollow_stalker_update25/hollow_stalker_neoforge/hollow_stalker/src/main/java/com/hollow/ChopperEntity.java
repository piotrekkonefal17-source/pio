package com.hollow;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundBlockDestructionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

// Part of the hallucination: chops a tree (or mines in a cave). Come close and he takes over your eyes.
public class ChopperEntity extends PathfinderMob {
    private UUID watched;
    private BlockPos work;
    private boolean cave;
    private int staring;

    public ChopperEntity(EntityType<? extends PathfinderMob> type, Level level) { super(type, level); }

    public static AttributeSupplier.Builder attributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 20)
            .add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.STEP_HEIGHT, 1.1);
    }

    static Vec3 standable(ServerPlayer player, double x, double z) {
        var level = player.serverLevel();
        BlockPos pos = BlockPos.containing(x, player.getY() + 4, z);
        for (int i = 0; i < 12; i++, pos = pos.below()) {
            if (!level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty()
                    && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                    && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()) {
                return Vec3.atBottomCenterOf(pos);
            }
        }
        return player.position();
    }

    static void appear(ServerPlayer player) {
        var level = player.serverLevel();
        ChopperEntity chopper = HollowMod.CHOPPER.get().create(level);
        if (chopper == null) return;
        BlockPos feet = player.blockPosition();
        chopper.cave = feet.getY() < level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, feet.getX(), feet.getZ()) - 4;
        double best = 1e9;
        for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-14, -2, -14), feet.offset(14, 3, 14))) {
            var state = level.getBlockState(pos);
            boolean wanted = chopper.cave ? state.is(net.minecraft.world.level.block.Blocks.COBBLESTONE)
                || state.is(net.minecraft.world.level.block.Blocks.STONE) : state.is(BlockTags.LOGS);
            double dist = pos.distSqr(feet);
            if (wanted && dist > 64 && dist < best && level.getBlockState(pos.above()).getBlock() != null) {
                best = dist;
                chopper.work = pos.immutable();
            }
        }
        double x = chopper.work != null ? chopper.work.getX() + 1.5 : player.getX() + 9;
        double z = chopper.work != null ? chopper.work.getZ() + 0.5 : player.getZ() + 3;
        var at = standable(player, x, z);
        chopper.moveTo(at.x, at.y, at.z, 0, 0);
        chopper.watched = player.getUUID();
        chopper.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(chopper.cave ? Items.IRON_PICKAXE : Items.IRON_AXE));
        level.addFreshEntity(chopper);
    }

    @Override
    public boolean broadcastToPlayer(ServerPlayer player) { return player.getUUID().equals(watched); }

    private void end(ServerPlayer player) {
        if (player != null) {
            player.removeEffect(HollowMod.STALKED);
            if (work != null) player.connection.send(new ClientboundBlockDestructionPacket(getId(), work, -1));
        }
        discard();
    }

    @Override
    public void aiStep() {
        updateSwingTime();
        super.aiStep();
        if (level().isClientSide) return;
        var found = watched == null ? null : level().getPlayerByUUID(watched);
        if (!(found instanceof ServerPlayer player) || !player.isAlive()) { discard(); return; }
        if (tickCount > 700) { end(player); return; }

        if (staring == 0) {
            if (tickCount > 110 && distanceTo(player) < 5) {            // you came too close
                staring = 1;
                player.addEffect(new MobEffectInstance(HollowMod.STALKED, 300, 0, false, false, false));
                player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 300, 4, false, false, false));
                player.playNotifySound(HollowMod.HEARTBEAT.get(), SoundSource.HOSTILE, 2, 1);
                return;
            }
            chop(player);
            return;
        }
        getLookControl().setLookAt(player, 90, 90);
        staring++;
        if (staring < 60) {                                            // he just watches you
            getNavigation().stop();
            if (staring % 20 == 0) player.playNotifySound(HollowMod.HEARTBEAT.get(), SoundSource.HOSTILE, 2, 1);
            return;
        }
        getNavigation().moveTo(player, 1.5);                           // then runs and jumps at you
        if (distanceTo(player) < 4 && onGround()) {
            Vec3 d = player.position().subtract(position()).normalize();
            setDeltaMovement(d.x * 0.7, 0.55, d.z * 0.7);
            hurtMarked = true;
            swing(InteractionHand.MAIN_HAND);
        }
        if (distanceTo(player) < 1.5 || staring > 160) {
            player.playNotifySound(HollowMod.HEARTBEAT.get(), SoundSource.HOSTILE, 2, 1);
            end(player);
        }
    }

    private void chop(ServerPlayer player) {
        if (work == null) return;
        var target = Vec3.atCenterOf(work);
        getLookControl().setLookAt(target.x, target.y, target.z);
        if (position().distanceTo(Vec3.atBottomCenterOf(work)) > 2.5) {
            getNavigation().moveTo(target.x, work.getY(), target.z, 1.0);
            return;
        }
        getNavigation().stop();
        if (tickCount % 8 == 0) {                                       // only you hear it and see the cracks
            swing(InteractionHand.MAIN_HAND);
            var sound = level().getBlockState(work).getSoundType(level(), work, this).getHitSound();
            player.playNotifySound(sound, SoundSource.HOSTILE, 1.0F, 0.8F);
            player.connection.send(new ClientboundBlockDestructionPacket(getId(), work, (tickCount / 8) % 10));
        }
    }

    @Override public boolean hurt(DamageSource source, float amount) { return false; }
    @Override public boolean isPushable() { return false; }
    @Override protected void doPush(Entity entity) {}
    @Override public boolean shouldBeSaved() { return false; }
}
