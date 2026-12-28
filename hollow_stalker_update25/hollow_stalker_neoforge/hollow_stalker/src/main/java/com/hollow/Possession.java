package com.hollow;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.joml.Vector3f;

// Bleeding, and the game character being walked toward danger until SPACE is pressed 7 times.
public class Possession {
    private static final class State {
        int presses;
    }
    private static final Map<UUID, State> STATES = new HashMap<>();

    static void start(ServerPlayer player) {
        STATES.put(player.getUUID(), new State());
        player.stopRiding();
        player.removeEffect(HollowMod.BLEEDING);
        player.addEffect(new MobEffectInstance(HollowMod.POSSESSED, MobEffectInstance.INFINITE_DURATION, 0, false, false, false));
        player.playNotifySound(SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 1, 1.4F);
    }

    static void press(ServerPlayer player) {
        State state = STATES.get(player.getUUID());
        if (state == null || !player.isAlive()) return;
        player.playNotifySound(HollowMod.HEARTBEAT.get(), SoundSource.PLAYERS, 2, 1.0F);
        if (++state.presses < 7) return;
        STATES.remove(player.getUUID());
        player.removeEffect(HollowMod.POSSESSED);
        player.clearFire();
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 4, false, false, false));
        ServerLevel level = player.serverLevel();
        HunterEntity thrown = HollowMod.HUNTER.get().create(level);      // thrown out; he runs, then comes back
        if (thrown != null) {
            thrown.moveTo(player.getX() + 1, player.getY(), player.getZ() + 1, player.getYRot() + 180, 0);
            level.addFreshEntity(thrown);
            thrown.flee(player);
        }
        level.sendParticles(ParticleTypes.SOUL, player.getX(), player.getY() + 1, player.getZ(), 60, 0.4, 0.6, 0.4, 0.08);
    }

    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ServerLevel level = player.serverLevel();
        if (player.hasEffect(HollowMod.BLEEDING)) {
            if (player.tickCount % 4 == 0) {
                level.sendParticles(new DustParticleOptions(new Vector3f(0.45F, 0, 0), 1.0F),
                    player.getX(), player.getY() + 0.8, player.getZ(), 3, 0.2, 0.3, 0.2, 0);
            }
            if (player.tickCount % 40 == 0 && player.getHealth() > 2) player.hurt(player.damageSources().magic(), 1);
        }
        State state = STATES.get(player.getUUID());
        if (state == null) {
            if (player.hasEffect(HollowMod.POSSESSED)) player.removeEffect(HollowMod.POSSESSED);   // after a restart
            return;
        }
        if (!player.isAlive() || player.isSpectator()) {
            STATES.remove(player.getUUID());
            player.removeEffect(HollowMod.POSSESSED);
            return;
        }
        control(player, level);
    }

    // the monster uses your body: hits other players, breaks blocks and places yours
    private static void control(ServerPlayer player, ServerLevel level) {
        if (player.tickCount % 10 == 0) {
            for (var other : level.players()) {
                if (other == player || other.distanceTo(player) > 3.5 || other.isCreative() || other.isSpectator()) continue;
                player.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
                player.attack(other);
                break;
            }
        }
        var ahead = player.blockPosition().relative(player.getDirection());
        if (player.tickCount % 40 == 20) {
            var pos = level.getBlockState(ahead.above()).isAir() ? ahead : ahead.above();
            var state = level.getBlockState(pos);
            if (!state.isAir() && state.getFluidState().isEmpty() && level.getBlockEntity(pos) == null
                    && state.getDestroySpeed(level, pos) >= 0 && state.getDestroySpeed(level, pos) < 20) {
                player.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
                player.gameMode.destroyBlock(pos);
            }
        }
        if (player.tickCount % 60 == 0) {
            var side = player.blockPosition().relative(player.getDirection().getClockWise());
            if (!level.getBlockState(side).isAir() || !level.getBlockState(side.below()).isSolid()) return;
            for (var stack : player.getInventory().items) {
                if (!(stack.getItem() instanceof net.minecraft.world.item.BlockItem item)) continue;
                var placed = item.getBlock().defaultBlockState();
                if (!placed.canSurvive(level, side) || level.getBlockEntity(side) != null) continue;
                level.setBlock(side, placed, 3);
                player.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
                if (!player.isCreative()) stack.shrink(1);
                break;
            }
        }
    }

    // while possessed only the body's own deaths count: falling, drowning, lava and fire
    public static void damage(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !STATES.containsKey(player.getUUID())) return;
        var source = event.getSource();
        if (source.is(net.minecraft.tags.DamageTypeTags.IS_FALL) || source.is(net.minecraft.tags.DamageTypeTags.IS_DROWNING)
                || source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE)
                || source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        event.setCanceled(true);
    }
}
