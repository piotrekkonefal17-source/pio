package com.hollow.client;

import com.hollow.ChopperEntity;
import com.hollow.HollowMod;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

public class ChopperRenderer extends HumanoidMobRenderer<ChopperEntity, PlayerModel<ChopperEntity>> {
    private static final ResourceLocation TEXTURE =
        ResourceLocation.fromNamespaceAndPath(HollowMod.ID, "textures/entity/chopper.png");

    public ChopperRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(ChopperEntity entity) { return TEXTURE; }
}
