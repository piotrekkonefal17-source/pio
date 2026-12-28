package com.hollow.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.Mth;
import net.minecraft.Util;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.common.NeoForge;

// Death: instant black and silence, "You never woke up...", then the normal death menu.
public class DeathWords {
    private static final float END = 5F;          // seconds until the menu is fully visible
    private static long start;
    private static Screen last;

    private static float seconds() { return (Util.getMillis() - start) / 1000F; }

    static void register() {
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Opening event) -> {
            if (event.getNewScreen() instanceof DeathScreen screen && screen != last) {
                last = screen;
                start = Util.getMillis();
                Minecraft.getInstance().getSoundManager().stop();
            }
        });
        NeoForge.EVENT_BUS.addListener((PlaySoundEvent event) -> {
            if (Minecraft.getInstance().screen instanceof DeathScreen) event.setSound(null);
        });
        NeoForge.EVENT_BUS.addListener((ScreenEvent.MouseButtonPressed.Pre event) -> {
            if (event.getScreen() instanceof DeathScreen && seconds() < END) event.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((ScreenEvent.KeyPressed.Pre event) -> {
            if (event.getScreen() instanceof DeathScreen && seconds() < END) event.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Render.Post event) -> {
            if (!(event.getScreen() instanceof DeathScreen screen)) return;
            float t = seconds();
            if (t >= END) return;
            var g = event.getGuiGraphics();
            var font = Minecraft.getInstance().font;
            g.flush();
            g.pose().pushPose();
            g.pose().translate(0, 0, 600);
            float black = Mth.clamp(END - t, 0, 1);              // fades away in the last second
            g.fill(0, 0, screen.width, screen.height, (int) (black * 255) << 24);
            // text: appears after half a second, gone by 4 seconds
            float alpha = Mth.clamp(Math.min(t - 0.5F, 4 - t), 0, 1);
            int a = (int) (alpha * 255);
            if (a > 8) g.drawCenteredString(font, "You never woke up...", screen.width / 2, screen.height / 2 - 4, a << 24 | 0xFFFFFF);
            g.pose().popPose();
        });
    }
}
