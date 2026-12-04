package com.madriguera.client;

import com.madriguera.Reg;
import com.madriguera.entity.BigotesEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * El abuelo en el capitulo final. En su forma real, BigotesModel (3,2 bloques) con ojos que brillan (capa eyes); de nutria
 * (dorada en lo alto de la torre, o vieja y vencida en el suelo), el modelo de NutriaModel posado a mano, como en el faro.
 */
public class BigotesRenderer extends MobRenderer<BigotesEntity, BigotesModel> {
    private static final ResourceLocation TEX = Reg.id("textures/entity/bigotes_humano.png");
    private static final ResourceLocation GLOW = Reg.id("textures/entity/bigotes_humano_brillo.png");
    private static final ResourceLocation OTTER = Reg.id("textures/entity/nutria_abuelo.png");
    private static final ResourceLocation OTTER_SSJ = Reg.id("textures/entity/nutria_abuelo_ssj.png");
    private final ModelPart otter, oBody, oNeck, oHead, oJaw, oArmR, oArmL, oLegR, oLegL, oTail, oTail2, oTail3;
    private final ModelPart[] oFur, oTufts;

    public BigotesRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new BigotesModel(ctx.bakeLayer(BigotesModel.LAYER)), 0.9F);
        this.addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return RenderType.eyes(GLOW);
            }
        });
        otter = ctx.bakeLayer(NutriaModel.LAYER);
        oBody = otter.getChild("body");
        oNeck = oBody.getChild("neck");
        oHead = oNeck.getChild("head");
        oJaw = oHead.getChild("snout").getChild("jaw");
        oArmR = oBody.getChild("arm_r");
        oArmL = oBody.getChild("arm_l");
        oLegR = otter.getChild("leg_r");
        oLegL = otter.getChild("leg_l");
        oTail = otter.getChild("tail");
        oTail2 = oTail.getChild("tail2");
        oTail3 = oTail2.getChild("tail3");
        oFur = NutriaModel.furParts(otter);
        oTufts = NutriaModel.furTufts(oFur);
    }

    @Override
    public void render(BigotesEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        if (e.form() == BigotesEntity.TRUE) {
            super.render(e, yaw, pt, ps, buf, light);
        } else {
            renderOtter(e, pt, ps, buf, light);
        }
    }

    @Override
    protected void scale(BigotesEntity e, PoseStack ps, float pt) {
        ps.scale(1.6F, 1.6F, 1.6F);
    }

    @Override
    public ResourceLocation getTextureLocation(BigotesEntity e) {
        return TEX;
    }

    /** De nutria: de pie y dorado (con el pelaje erizado) o tumbado y viejo. La misma postura que NutriaModel. */
    private void renderOtter(BigotesEntity e, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        boolean down = e.form() == BigotesEntity.DOWN;
        float age = e.tickCount + pt;
        otter.getAllParts().forEach(ModelPart::resetPose);
        oHead.getChild("glasses").visible = false; // se las quito en el faro
        oHead.getChild("kerchief").visible = false;
        oHead.getChild("flower").visible = false;
        oHead.getChild("lids").visible = false;
        oNeck.getChild("scarf").visible = true;
        float headYaw = Mth.wrapDegrees(Mth.rotLerp(pt, e.yHeadRotO, e.yHeadRot) - Mth.rotLerp(pt, e.yBodyRotO, e.yBodyRot));
        if (down) {
            oBody.y += 3.6F + Mth.sin(age * 0.07F) * 0.1F;
            oNeck.xRot = 0.55F;
            oNeck.yRot = 0.25F;
            oHead.xRot = -0.1F;
            oHead.yRot = 0.3F;
            oHead.zRot = 0.3F;
            oArmR.xRot = -1.35F;
            oArmL.xRot = -1.35F;
            oLegR.y += 3.0F;
            oLegL.y += 3.0F;
            oLegR.xRot = 1.35F;
            oLegL.xRot = 1.35F;
            oTail.y += 5.0F;
            oTail.yRot = 0.7F;
            oTail2.yRot = 0.9F;
            oTail3.yRot = 1.0F;
        } else {
            oBody.y += 2.0F;
            oBody.xRot = -1.0F + Mth.sin(age * 0.08F) * 0.025F;
            oNeck.xRot = 0.55F;
            oHead.xRot = 0.45F;
            oHead.yRot = headYaw * Mth.DEG_TO_RAD * 0.8F;
            oArmR.xRot = e.act() == BigotesEntity.CRACK ? -1.55F : 0.75F; // la zarpa a la cara
            oArmL.xRot = 0.75F;
            oArmR.zRot = -0.18F;
            oArmL.zRot = 0.18F;
            oLegR.y += 2.5F;
            oLegL.y += 2.5F;
            oLegR.xRot = -1.35F;
            oLegL.xRot = -1.35F;
            oTail.y += 3.5F;
            oTail.xRot = -0.55F;
            oTail2.xRot = 0.35F;
            oTail3.xRot = 0.2F;
            oTail.yRot = Mth.sin(age * 0.12F) * 0.25F;
            oTail2.yRot = Mth.sin(age * 0.12F - 0.8F) * 0.3F;
            oTail3.yRot = Mth.sin(age * 0.12F - 1.6F) * 0.35F;
            if (e.act() == BigotesEntity.CRACK) {
                oHead.zRot = Mth.sin(age * 3.1F) * 0.08F;
            }
        }
        oJaw.xRot = e.isTalking() ? 0.12F + 0.32F * Math.abs(Mth.sin(age * 0.95F)) : 0.0F;
        NutriaModel.bristle(oFur, oTufts, down ? 0.0F : 1.0F, age);
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(180.0F - Mth.rotLerp(pt, e.yBodyRotO, e.yBodyRot)));
        ps.scale(0.78F, 0.78F, 0.78F);
        ps.scale(-1.0F, -1.0F, 1.0F);
        ps.translate(0.0F, -1.501F, 0.0F);
        RenderType rt = RenderType.entityCutoutNoCull(down ? OTTER : OTTER_SSJ);
        otter.render(ps, buf.getBuffer(rt), down ? light : LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        ps.popPose();
    }
}
