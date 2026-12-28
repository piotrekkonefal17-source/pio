package com.hollow.client;

import com.hollow.HollowMod;
import com.hollow.VisitorEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;

public class Dreaming {
    public static VisitorEntity visitor() {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || !mc.player.hasEffect(HollowMod.DREAMING)) return null;
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof VisitorEntity visitor) return visitor;
        }
        return null;
    }

    static void register() {
        // no sleep fade, so you have to watch him
        NeoForge.EVENT_BUS.addListener((RenderGuiLayerEvent.Pre event) -> {
            if (event.getName().equals(VanillaGuiLayers.SLEEP_OVERLAY) && visitor() != null) event.setCanceled(true);
        });
    }
}
