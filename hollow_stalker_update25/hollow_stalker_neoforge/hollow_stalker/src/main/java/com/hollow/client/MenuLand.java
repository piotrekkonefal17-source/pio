package com.hollow.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.world.inventory.InventoryMenu;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;

// Fast drawing of a huge landscape using the game's own block textures.
public class MenuLand {
    private static TextureAtlasSprite grass, side, dirt, stone, sand, water, leaves, log, logTop;

    private static TextureAtlasSprite sprite(String name) {
        return Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
            .apply(ResourceLocation.withDefaultNamespace("block/" + name));
    }

    private static int hash(int x, int z) {
        int h = x * 374761393 + z * 668265263;
        return ((h ^ h >>> 13) * 1274126177 >>> 16) & 1023;
    }

    private static boolean treeAt(int x, int z) {     // one spot in some 7 by 7 squares
        int cx = Math.floorDiv(x, 7), cz = Math.floorDiv(z, 7), h = hash(cx, cz);
        return h % 3 == 0 && Math.floorMod(x, 7) == 1 + h / 3 % 4 && Math.floorMod(z, 7) == 1 + h / 17 % 4;
    }

    private static int height(int x, int z) {
        return (int) Math.floor(Math.sin(x * 0.07) * 3 + Math.cos(z * 0.09) * 2.5 + Math.sin((x + z) * 0.21) * 1.3);
    }

    static void render(GuiGraphics g, float time, float dark) {
        grass = sprite("grass_block_top"); side = sprite("grass_block_side"); dirt = sprite("dirt");
        stone = sprite("stone"); sand = sprite("sand"); water = sprite("water_still");
        leaves = sprite("oak_leaves"); log = sprite("oak_log"); logTop = sprite("oak_log_top");

        g.flush();
        RenderSystem.clear(256, Minecraft.ON_OSX);
        RenderSystem.backupProjectionMatrix();
        RenderSystem.setProjectionMatrix(new Matrix4f().setPerspective((float) Math.toRadians(70),
            (float) g.guiWidth() / g.guiHeight(), 0.5F, 500F), VertexSorting.DISTANCE_TO_ORIGIN);
        Matrix4fStack view = RenderSystem.getModelViewStack();
        view.pushMatrix();
        view.identity();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.enableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, InventoryMenu.BLOCK_ATLAS);

        PoseStack pose = new PoseStack();
        pose.mulPose(Axis.XP.rotationDegrees(28));        // high above, looking down
        float scroll = time * 3;
        int first = (int) Math.floor(scroll);
        pose.translate(0, -30, scroll - first);
        Matrix4f m = pose.last().pose();
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

        for (int d = 180; d >= -14; d--) {                // far rows first
            float fade = Math.min(1, Math.max(0, (180 - d) / 50F));
            int half = 26 + (int) (Math.max(d, 0) * (g.guiWidth() / (float) g.guiHeight()) * 0.85F);
            for (int x = -half; x <= half; x++) {
                int wz = d + first;
                int h = height(x, wz);
                float z = -d;
                if (h < -3) {
                    top(b, m, water, x, -3, z, color(0x3F76E4, 1, dark, fade));
                    continue;
                }
                TextureAtlasSprite surface = h == -3 ? sand : grass;
                top(b, m, surface, x, h, z, color(h == -3 ? 0xFFFFFF : 0x79C05A, 1, dark, fade));
                int near = Math.max(height(x, wz - 1), -3);
                for (int y = h; y > near; y--) front(b, m, y == h ? side : dirt, x, y - 1, z, color(0xFFFFFF, 0.8F, dark, fade));
                int left = Math.max(height(x - 1, wz), -3), right = Math.max(height(x + 1, wz), -3);
                if (x > 0) for (int y = h; y > left; y--) wall(b, m, y == h ? side : stone, x, y - 1, z, color(0xFFFFFF, 0.6F, dark, fade));
                if (x < 0) for (int y = h; y > right; y--) wall(b, m, y == h ? side : stone, x + 1, y - 1, z, color(0xFFFFFF, 0.6F, dark, fade));

                if (h > -3 && d < 150 && treeAt(x, wz)) {
                    int trunk = 4 + hash(x, wz) % 2;
                    for (int y = 0; y < trunk; y++) cube(b, m, log, logTop, x, h + y, z, 0xFFFFFF, dark, fade);
                    for (int dx = -2; dx <= 2; dx++) {          // the classic oak crown
                        for (int dz = -2; dz <= 2; dz++) {
                            boolean corner = Math.abs(dx) == 2 && Math.abs(dz) == 2;
                            boolean small = Math.abs(dx) <= 1 && Math.abs(dz) <= 1;
                            boolean plus = Math.abs(dx) + Math.abs(dz) <= 1;
                            if (!corner) {
                                cube(b, m, leaves, leaves, x + dx, h + trunk - 2, z + dz, 0x59AE30, dark, fade);
                                cube(b, m, leaves, leaves, x + dx, h + trunk - 1, z + dz, 0x59AE30, dark, fade);
                            }
                            if (small) cube(b, m, leaves, leaves, x + dx, h + trunk, z + dz, 0x59AE30, dark, fade);
                            if (plus) cube(b, m, leaves, leaves, x + dx, h + trunk + 1, z + dz, 0x59AE30, dark, fade);
                        }
                    }
                }
            }
        }
        BufferUploader.drawWithShader(b.buildOrThrow());

        RenderSystem.disableBlend();
        RenderSystem.enableCull();
        RenderSystem.restoreProjectionMatrix();
        view.popMatrix();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.clear(256, Minecraft.ON_OSX);
    }

    // shade the side faces, redden with the sky, and fade into the horizon
    private static int color(int tint, float shade, float dark, float fade) {
        int r = (int) ((tint >> 16 & 255) * shade * (1 - 0.45F * dark));
        int gr = (int) ((tint >> 8 & 255) * shade * (1 - 0.85F * dark));
        int bl = (int) ((tint & 255) * shade * (1 - 0.85F * dark));
        return FastColor.ARGB32.color((int) (fade * 255), r, gr, bl);
    }

    private static void quad(BufferBuilder b, Matrix4f m, TextureAtlasSprite s, int color,
                             float x0, float y0, float z0, float x1, float y1, float z1,
                             float x2, float y2, float z2, float x3, float y3, float z3) {
        b.addVertex(m, x0, y0, z0).setUv(s.getU0(), s.getV0()).setColor(color);
        b.addVertex(m, x1, y1, z1).setUv(s.getU0(), s.getV1()).setColor(color);
        b.addVertex(m, x2, y2, z2).setUv(s.getU1(), s.getV1()).setColor(color);
        b.addVertex(m, x3, y3, z3).setUv(s.getU1(), s.getV0()).setColor(color);
    }

    private static void top(BufferBuilder b, Matrix4f m, TextureAtlasSprite s, float x, float y, float z, int c) {
        quad(b, m, s, c, x, y, z - 1, x, y, z, x + 1, y, z, x + 1, y, z - 1);
    }

    private static void front(BufferBuilder b, Matrix4f m, TextureAtlasSprite s, float x, float y, float z, int c) {
        quad(b, m, s, c, x, y + 1, z, x, y, z, x + 1, y, z, x + 1, y + 1, z);
    }

    private static void wall(BufferBuilder b, Matrix4f m, TextureAtlasSprite s, float x, float y, float z, int c) {
        quad(b, m, s, c, x, y + 1, z - 1, x, y, z - 1, x, y, z, x, y + 1, z);
    }

    private static void cube(BufferBuilder b, Matrix4f m, TextureAtlasSprite s, TextureAtlasSprite t,
                             float x, float y, float z, int tint, float dark, float fade) {
        top(b, m, t, x, y + 1, z, color(tint, 1, dark, fade));
        front(b, m, s, x, y, z, color(tint, 0.75F, dark, fade));
        wall(b, m, s, x > 0 ? x : x + 1, y, z, color(tint, 0.6F, dark, fade));
    }
}
