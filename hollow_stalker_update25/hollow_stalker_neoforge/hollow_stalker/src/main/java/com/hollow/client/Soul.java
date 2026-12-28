package com.hollow.client;

import com.hollow.EscapePayload;
import com.hollow.HollowMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

// The soul flies free while the monster steers the body with normal walking, jumping and falling.
public class Soul {
    private static Vec3 position, previous;
    private static float yaw, pitch;
    private static BlockPos danger;
    private static boolean drowningSpot;

    public static boolean possessed() {
        var player = Minecraft.getInstance().player;
        return player != null && player.isAlive() && player.hasEffect(HollowMod.POSSESSED) && position != null;
    }

    public static Vec3 position(float partialTick) { return previous.lerp(position, partialTick); }
    public static float yaw() { return yaw; }
    public static float pitch() { return pitch; }

    // mouse movement turns the soul, not the body
    public static void look(double dx, double dy) {
        yaw += (float) dx * 0.15F;
        pitch = Mth.clamp(pitch + (float) dy * 0.15F, -90, 90);
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post tick) -> tick());
        NeoForge.EVENT_BUS.addListener((MovementInputUpdateEvent event) -> {
            if (possessed() && event.getEntity() instanceof LocalPlayer body) steer(body, event);
        });
        NeoForge.EVENT_BUS.addListener((InputEvent.InteractionKeyMappingTriggered event) -> {
            if (possessed()) {
                event.setSwingHand(false);
                event.setCanceled(true);
            }
        });
        NeoForge.EVENT_BUS.addListener((RenderHandEvent event) -> {
            if (possessed()) event.setCanceled(true);          // no floating hand
        });
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        var body = mc.player;
        if (body == null || !body.isAlive() || !body.hasEffect(HollowMod.POSSESSED)) {
            position = null;
            danger = null;
            return;
        }
        if (position == null) {
            position = previous = body.getEyePosition().add(body.getViewVector(1).scale(-3)).add(0, 1.5, 0);
            yaw = body.getYRot();
            pitch = 20;
            while (mc.options.keyJump.consumeClick()) {}
        }
        while (mc.options.keyJump.consumeClick()) PacketDistributor.sendToServer(new EscapePayload());

        previous = position;
        if (mc.screen == null) {                    // free flight: WASD where you look, SHIFT goes down
            double forward = (mc.options.keyUp.isDown() ? 1 : 0) - (mc.options.keyDown.isDown() ? 1 : 0);
            double side = (mc.options.keyLeft.isDown() ? 1 : 0) - (mc.options.keyRight.isDown() ? 1 : 0);
            Vec3 ahead = Vec3.directionFromRotation(pitch, yaw);
            Vec3 left = Vec3.directionFromRotation(0, yaw - 90);
            position = position.add(ahead.scale(forward * 0.5)).add(left.scale(side * 0.5))
                .add(0, mc.options.keyShift.isDown() ? -0.4 : 0, 0);
        }
        if (body.tickCount % 40 == 0 || danger == null) findDanger(body.level(), body.blockPosition());
    }

    // lava first, then deep water, then the longest drop
    private static void findDanger(Level level, BlockPos feet) {
        BlockPos lava = null, water = null, drop = null;
        double lavaDist = 1e9, waterDist = 1e9;
        int deepest = 3;
        for (int dx = -24; dx <= 24; dx++) {
            for (int dz = -24; dz <= 24; dz++) {
                BlockPos pos = feet.offset(dx, 0, dz);
                double dist = dx * dx + dz * dz;
                int depth = 0;
                while (depth < 40 && level.getBlockState(pos.below(depth + 1)).getCollisionShape(level, pos.below(depth + 1)).isEmpty()) {
                    var fluid = level.getFluidState(pos.below(depth + 1));
                    if (fluid.is(FluidTags.LAVA) && dist < lavaDist) { lava = pos; lavaDist = dist; }
                    if (fluid.is(FluidTags.WATER) && level.getFluidState(pos.below(depth + 2)).is(FluidTags.WATER)
                            && dist < waterDist) { water = pos; waterDist = dist; }
                    if (!fluid.isEmpty()) break;
                    depth++;
                }
                if (depth > deepest && level.getFluidState(pos.below(depth + 1)).isEmpty()) { deepest = depth; drop = pos; }
            }
        }
        drowningSpot = lava == null && water != null;
        danger = lava != null ? lava : water != null ? water : drop;
    }

    private static void steer(LocalPlayer body, MovementInputUpdateEvent event) {
        var input = event.getInput();
        double dx, dz;
        if (danger != null) {
            dx = danger.getX() + 0.5 - body.getX();
            dz = danger.getZ() + 0.5 - body.getZ();
        } else {                                      // nothing deadly near: it wanders to look for something
            double angle = body.tickCount / 80.0;
            dx = Math.cos(angle);
            dz = Math.sin(angle);
        }
        body.setYRot((float) Math.toDegrees(Math.atan2(dz, dx)) - 90);
        body.setXRot(10);
        boolean drowning = drowningSpot && body.isInWater() && dx * dx + dz * dz < 2;
        input.up = !drowning;
        input.down = input.left = input.right = false;
        input.forwardImpulse = drowning ? 0 : 1;
        input.leftImpulse = 0;
        input.jumping = !drowning && (body.horizontalCollision && body.onGround() || body.isInWater() && !drowningSpot);
        input.shiftKeyDown = drowning;                // sinks and stays under
        body.setSprinting(!drowning);
    }
}
