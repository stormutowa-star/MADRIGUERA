package com.madriguera.client;

import com.madriguera.Reg;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * Tu super saiyajin furia (sobre cualquier skin): el pelo dorado erizado en puntas que suben y se echan atras, y los ojos en
 * blanco, sin pupila, que brillan (RenderType.eyes, a la altura de los ojos de las skins normales). Solo mientras dura la ira
 * (FxDirector.rage, que manda el servidor).
 */
public class RageLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Reg.id("pelo_ssj"), "main");
    private static final ResourceLocation HAIR = Reg.id("textures/entity/pelo_ssj.png"), EYES = Reg.id("textures/entity/ojos_furia.png");
    private final ModelPart hair, eyes;
    private final ModelPart[] fur, tufts;

    public RageLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent, EntityModelSet models) {
        super(parent);
        ModelPart root = models.bakeLayer(LAYER);
        this.hair = root.getChild("hair");
        this.eyes = root.getChild("eyes");
        this.fur = new ModelPart[]{hair.getChild(NutriaModel.FUR)};
        this.tufts = NutriaModel.furTufts(this.fur);
    }

    /** La cabeza del jugador es la caja (-4,-8,-4)..(4,0,4): las puntas salen de la coronilla, la nuca y encima de las orejas. */
    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition hair = root.addOrReplaceChild("hair", CubeListBuilder.create(), PartPose.ZERO);
        List<float[]> t = new ArrayList<>();
        float[] xs = {-3.0F, -1.5F, 0.0F, 1.5F, 3.0F}, zs = {-3.2F, -1.6F, 0.0F, 1.6F, 3.2F};
        for (int j = 0; j < zs.length; j++) {
            for (int i = 0; i < xs.length; i++) {
                float edge = Math.abs(xs[i]) / 3.0F;
                float lean = j == 0 ? -0.15F : -(0.3F + 0.17F * j) - 0.1F * edge; // el flequillo sube; el resto se echa atras
                t.add(new float[]{xs[i] + NutriaModel.jit(i, j + 30) * 0.3F, -7.7F, zs[j], lean, xs[i] * 0.2F,
                    4.0F + 0.9F * j - 0.9F * edge + NutriaModel.jit(j, i + 30) * 0.6F, 1.7F});
            }
        }
        for (float y : new float[]{-6.6F, -4.6F}) {
            for (float x : new float[]{-3.0F, -1.0F, 1.0F, 3.0F}) {
                t.add(new float[]{x, y, 3.7F, y < -5.5F ? -1.6F : -1.95F, x * 0.12F, y < -5.5F ? 4.2F : 3.4F, 1.6F});
            }
        }
        for (float y : new float[]{-7.0F, -5.6F}) {
            for (float z : new float[]{-2.2F, 0.0F, 2.2F}) {
                for (int sd : new int[]{-1, 1}) {
                    t.add(new float[]{sd * 3.7F, y, z, -0.45F, sd * (y < -6.5F ? 1.1F : 1.35F), 3.0F, 1.3F});
                }
            }
        }
        NutriaModel.fur(hair, t.toArray(new float[0][]));
        // los ojos: una lamina delante de la cara (y del sombrero de la skin), solo la cara de delante pintada
        root.addOrReplaceChild("eyes", CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -8.0F, -4.6F, 8.0F, 8.0F, 0.0F), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buf, int light, AbstractClientPlayer p, float limb, float limbAmt, float pt, float age,
                       float headYaw, float headPitch) {
        if (!FxDirector.rage || p.isSpectator() || p.isInvisible()) {
            return;
        }
        ps.pushPose();
        this.getParentModel().head.translateAndRotate(ps);
        NutriaModel.bristle(fur, tufts, 1.0F, age);
        hair.render(ps, buf.getBuffer(RenderType.entityCutoutNoCull(HAIR)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        eyes.render(ps, buf.getBuffer(RenderType.eyes(EYES)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        ps.popPose();
    }
}
