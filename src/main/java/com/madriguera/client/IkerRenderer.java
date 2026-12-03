package com.madriguera.client;

import com.madriguera.Reg;
import com.madriguera.entity.IkerEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/** Iker con el modelo humanoide de vanilla (capa de zombi: piel 64x64) y su textura de tools/gen_assets.py. */
public class IkerRenderer extends HumanoidMobRenderer<IkerEntity, HumanoidModel<IkerEntity>> {
    private static final ResourceLocation TEX = Reg.id("textures/entity/iker.png");

    public IkerRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new HumanoidModel<>(ctx.bakeLayer(ModelLayers.ZOMBIE)), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(IkerEntity e) {
        return TEX;
    }
}
