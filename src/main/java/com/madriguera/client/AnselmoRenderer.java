package com.madriguera.client;

import com.madriguera.Reg;
import com.madriguera.entity.AnselmoEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public class AnselmoRenderer extends MobRenderer<AnselmoEntity, AnselmoModel> {
    private static final ResourceLocation TEX = Reg.id("textures/entity/anselmo.png");

    public AnselmoRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new AnselmoModel(ctx.bakeLayer(AnselmoModel.LAYER)), 0.45F);
    }

    @Override
    protected void scale(AnselmoEntity e, PoseStack pose, float partial) {
        pose.scale(0.92F, 0.92F, 0.92F);
    }

    @Override
    public ResourceLocation getTextureLocation(AnselmoEntity e) {
        return TEX;
    }
}
