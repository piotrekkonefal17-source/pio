package com.hollow.client;

import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;

// Real players have no name tag. The copycat keeps his, so he looks like the only one.
public class Nameless {
    static void register() {
        NeoForge.EVENT_BUS.addListener((RenderNameTagEvent event) -> {
            if (event.getEntity() instanceof Player) event.setCanRender(TriState.FALSE);
        });
    }
}
