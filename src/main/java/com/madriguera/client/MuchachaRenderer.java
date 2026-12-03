package com.madriguera.client;

import com.madriguera.Reg;
import com.madriguera.entity.MuchachaEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public class MuchachaRenderer extends MobRenderer<MuchachaEntity, MuchachaModel> {
    private static final ResourceLocation TEX = Reg.id("textures/entity/nerea.png");
    /** Misma piel con los ojos cerrados y mas rubor: durante el beso. */
    private static final ResourceLocation TEX_KISS = Reg.id("textures/entity/nerea_beso.png");

    public MuchachaRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new MuchachaModel(ctx.bakeLayer(MuchachaModel.LAYER)), 0.4F);
    }

    @Override
    protected void scale(MuchachaEntity e, PoseStack pose, float partial) {
        pose.scale(0.9F, 0.9F, 0.9F);
    }

    @Override
    public ResourceLocation getTextureLocation(MuchachaEntity e) {
        return e.isKissing() ? TEX_KISS : TEX;
    }
}
