package com.hollow;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.level.SleepFinishedTimeEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

// Going to bed: a 35% chance somebody comes for you.
public class NightVisit {
    private static final Set<UUID> FORCED = new HashSet<>();

    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var data = player.getPersistentData();
        boolean sleeping = player.isSleeping();
        if (sleeping && !data.getBoolean("hollowSlept") && player.level().dimension() == Level.OVERWORLD
                && (FORCED.remove(player.getUUID()) || player.getRandom().nextInt(100) < 35)) {
            visit(player);
        }
        data.putBoolean("hollowSlept", sleeping);
        if (!sleeping && player.hasEffect(HollowMod.DREAMING)) player.removeEffect(HollowMod.DREAMING);
    }

    private static void visit(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos bed = player.getSleepingPos().orElse(null);
        if (bed == null) return;
        for (int attempt = 0; attempt < 120; attempt++) {
            double angle = player.getRandom().nextDouble() * Math.PI * 2, far = 2.5 + player.getRandom().nextDouble() * 3;
            BlockPos pos = BlockPos.containing(bed.getX() + 0.5 + Math.cos(angle) * far, bed.getY() + player.getRandom().nextInt(3) - 1,
                bed.getZ() + 0.5 + Math.sin(angle) * far);
            if (level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty()
                    || !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                    || !level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()) continue;
            Vec3 head = Vec3.atBottomCenterOf(pos).add(0, 1.6, 0);
            if (level.clip(new ClipContext(player.getEyePosition().add(0, 0.4, 0), head, ClipContext.Block.VISUAL,
                    ClipContext.Fluid.NONE, player)).getType() != HitResult.Type.MISS) continue;
            VisitorEntity visitor = HollowMod.VISITOR.get().create(level);
            if (visitor == null) return;
            visitor.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
            visitor.sleeper = player.getUUID();
            level.addFreshEntity(visitor);
            player.addEffect(new MobEffectInstance(HollowMod.DREAMING, MobEffectInstance.INFINITE_DURATION, 0, false, false, false));
            return;
        }
    }

    // nothing wakes a dreaming player
    public static void damage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.hasEffect(HollowMod.DREAMING)
                && !event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            event.setCanceled(true);
        }
    }

    // and the night cannot be skipped
    public static void skip(SleepFinishedTimeEvent event) {
        if (event.getLevel() instanceof ServerLevel level && level.players().stream().anyMatch(p -> p.hasEffect(HollowMod.DREAMING))) {
            event.setTimeAddition(level.getDayTime());
        }
    }

    public static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("hollowsleep")
            .requires(source -> source.hasPermission(2))
            .executes(context -> {
                FORCED.add(context.getSource().getPlayerOrException().getUUID());
                context.getSource().sendSuccess(() -> Component.literal("He will come the next time you sleep"), false);
                return 1;
            }));
    }
}
