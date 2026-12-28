package com.hollow.client;

import com.hollow.HollowMod;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.common.NeoForge;

// A fake freeze with a glitch: the held picture, a blocky red one and black. The game keeps running safely.
public class ScreenFreeze {
    private static final ResourceLocation NORMAL = ResourceLocation.fromNamespaceAndPath(HollowMod.ID, "frozen");
    private static final ResourceLocation RED = ResourceLocation.fromNamespaceAndPath(HollowMod.ID, "frozen_red");
    private static int width, height;
    private static boolean frozen;
    private static long start;

    private static boolean active() {
        var player = Minecraft.getInstance().player;
        return player != null && player.hasEffect(HollowMod.FREEZE);
    }

    private static void capture(Minecraft mc, GuiGraphics g) {
        NativeImage picture = Screenshot.takeScreenshot(mc.getMainRenderTarget());
        width = picture.getWidth();
        height = picture.getHeight();
        // blocky bright patches in pure red on black, with ragged edges
        NativeImage red = new NativeImage(width, height, false);
        var random = new java.util.Random();
        int cell = Math.max(4, width / 150);
        for (int cx = 0; cx < width; cx += cell) {
            for (int cy = 0; cy < height; cy += cell) {
                int bright = light(picture.getPixelRGBA(Math.min(width - 1, cx + cell / 2), Math.min(height - 1, cy + cell / 2)));
                int color = bright + random.nextInt(50) - 25 > 105 ? 0xFF0316FF : 0xFF000000;   // ABGR
                for (int x = cx; x < Math.min(width, cx + cell); x++) {
                    for (int y = cy; y < Math.min(height, cy + cell); y++) red.setPixelRGBA(x, y, color);
                }
            }
        }
        mc.getTextureManager().register(NORMAL, new DynamicTexture(picture));
        mc.getTextureManager().register(RED, new DynamicTexture(red));
        start = mc.level.getGameTime();
        frozen = true;
    }

    private static int light(int abgr) {
        return ((abgr & 255) * 3 + (abgr >> 8 & 255) * 6 + (abgr >> 16 & 255)) / 10;
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener((RenderGuiEvent.Pre event) -> {
            Minecraft mc = Minecraft.getInstance();
            if (!active()) {
                frozen = false;
                return;
            }
            var g = event.getGuiGraphics();
            if (!frozen) capture(mc, g);
            g.blit(RED, 0, 0, g.guiWidth(), g.guiHeight(), 0, 0, width, height, width, height);
            event.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((MovementInputUpdateEvent event) -> {
            if (!active()) return;
            var input = event.getInput();
            input.forwardImpulse = 0;
            input.leftImpulse = 0;
            input.jumping = false;
            input.shiftKeyDown = false;
        });
    }
}
