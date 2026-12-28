package com.hollow.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;

// Old style sky: pale blue days with soft near fog, almost black nights.
public class OldSky {
    public static Vec3 sky(Level level, Vec3 normal) {
        if (level.dimension() == Level.NETHER || level.dimension() == Level.END) return normal;
        return new Vec3(0.53, 0.73, 1.0).lerp(new Vec3(0.0, 0.0, 0.02), RedNight.amount(level));
    }

    private static boolean outside() {
        var mc = Minecraft.getInstance();
        return mc.level != null && mc.player != null && mc.level.dimension() != Level.NETHER
            && mc.level.dimension() != Level.END && mc.level.canSeeSky(mc.player.blockPosition().above());
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener((ViewportEvent.ComputeFogColor fog) -> {
            if (!outside()) return;
            float night = RedNight.amount(Minecraft.getInstance().level);
            fog.setRed(net.minecraft.util.Mth.lerp(night, 0.75F, 0.02F));
            fog.setGreen(net.minecraft.util.Mth.lerp(night, 0.85F, 0.02F));
            fog.setBlue(net.minecraft.util.Mth.lerp(night, 1.0F, 0.05F));
        });
        NeoForge.EVENT_BUS.addListener((ViewportEvent.RenderFog fog) -> {
            if (!outside() || fog.getType() != FogType.NONE) return;
            float night = RedNight.amount(Minecraft.getInstance().level);
            fog.setNearPlaneDistance(fog.getFarPlaneDistance() * (0.35F - 0.3F * night));
            fog.setFarPlaneDistance(fog.getFarPlaneDistance() * (1 - 0.4F * night));
            fog.setCanceled(true);
        });
    }
}
