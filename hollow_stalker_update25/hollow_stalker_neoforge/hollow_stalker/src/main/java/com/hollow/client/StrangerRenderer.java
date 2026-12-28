package com.hollow.client;

import com.hollow.HollowMod;
import com.hollow.StrangerEntity;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

public class StrangerRenderer extends HumanoidMobRenderer<StrangerEntity, PlayerModel<StrangerEntity>> {
    private static final ResourceLocation TEXTURE =
        ResourceLocation.fromNamespaceAndPath(HollowMod.ID, "textures/entity/stranger.png");

    public StrangerRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(StrangerEntity entity) { return TEXTURE; }
}
