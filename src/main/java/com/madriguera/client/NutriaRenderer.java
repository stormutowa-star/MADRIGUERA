package com.madriguera.client;

import com.madriguera.Reg;
import com.madriguera.entity.NutriaEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public class NutriaRenderer extends MobRenderer<NutriaEntity, NutriaModel> {
    private static final ResourceLocation[] TEX = {
        Reg.id("textures/entity/nutria_abuelo.png"),
        Reg.id("textures/entity/nutria_madre.png"),
        Reg.id("textures/entity/nutria_cria.png"),
        Reg.id("textures/entity/nutria_pardo.png")
    };

    public NutriaRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new NutriaModel(ctx.bakeLayer(NutriaModel.LAYER)), 0.45F);
    }

    @Override
    protected void scale(NutriaEntity e, PoseStack pose, float partial) {
        float s = e.role() == 2 ? 0.55F : e.role() == NutriaEntity.PARDO ? 0.58F : e.role() == 0 ? 0.78F : 0.74F;
        pose.scale(s, s, s);
        this.shadowRadius = 0.45F * s;
    }

    @Override
    public ResourceLocation getTextureLocation(NutriaEntity e) {
        return TEX[e.role() == NutriaEntity.PARDO ? 3 : e.role()];
    }
}
