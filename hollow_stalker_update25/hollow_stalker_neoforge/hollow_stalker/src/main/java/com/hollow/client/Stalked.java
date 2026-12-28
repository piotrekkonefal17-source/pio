package com.hollow.client;

import com.hollow.ChopperEntity;
import com.hollow.HollowMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

// Your eyes are stuck in the woodcutter's head: no inventory, no hand, no moving.
public class Stalked {
    public static ChopperEntity watcher() {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || !mc.player.hasEffect(HollowMod.STALKED)) return null;
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof ChopperEntity chopper) return chopper;
        }
        return null;
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener((RenderHandEvent event) -> {
            if (watcher() != null) event.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((InputEvent.InteractionKeyMappingTriggered event) -> {
            if (watcher() != null) {
                event.setSwingHand(false);
                event.setCanceled(true);
            }
        });
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Opening event) -> {
            if (watcher() != null && event.getNewScreen() instanceof AbstractContainerScreen<?>) event.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((MovementInputUpdateEvent event) -> {
            if (!(event.getEntity() instanceof LocalPlayer) || watcher() == null) return;
            var input = event.getInput();
            input.forwardImpulse = 0;
            input.leftImpulse = 0;
            input.jumping = false;
            input.shiftKeyDown = false;
        });
    }
}
