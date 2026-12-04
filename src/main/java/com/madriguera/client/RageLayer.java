package com.madriguera.client;

import com.madriguera.Reg;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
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
 * Tu super saiyajin furia, como en DMZ, sobre tu propia skin: tu pelo se vuelve dorado (SsjSkin repinta el pelo de tu
 * skin y aqui se vuelve a dibujar tu cabeza con el) y de ese mismo pelo crecen las puntas, grandes, hacia arriba y hacia
 * atras, al transformarte; los ojos, en blanco, sin pupila. Y los brazos en la pose del ki (KiKeys).
 * Solo mientras dura la ira (FxDirector.rage, que manda el servidor).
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

    /**
     * La cabeza del jugador es la caja (-4,-8,-4)..(4,0,4). Puntas gruesas (base de 2 a 3 px, para que se fundan con el
     * pelo) y largas: tres flequillos, la coronilla echada hacia arriba y atras (lo mas alto), la nuca hacia atras y abajo,
     * y encima de las orejas hacia fuera. {x, y, z, inclinacion, hacia fuera, largo, grosor}.
     */
    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition hair = root.addOrReplaceChild("hair", CubeListBuilder.create(), PartPose.ZERO);
        List<float[]> t = new ArrayList<>();
        for (float x : new float[]{-2.4F, 0.0F, 2.4F}) {
            t.add(new float[]{x, -7.3F, -3.4F, 0.35F, x * 0.12F, 4.2F, 2.3F}); // flequillo: sube y cae un poco hacia delante
        }
        float[] xs = {-2.6F, 0.0F, 2.6F}, zs = {-2.0F, 0.4F, 2.8F};
        for (int j = 0; j < zs.length; j++) {
            for (int i = 0; i < xs.length; i++) {
                t.add(new float[]{xs[i], -7.6F, zs[j], -(0.25F + 0.35F * j), xs[i] * 0.2F, 6.0F + 1.4F * j - Math.abs(xs[i]) * 0.35F,
                    2.8F - 0.2F * Math.abs(xs[i]) / 2.6F});
            }
        }
        for (float y : new float[]{-6.6F, -3.8F}) {
            for (float x : new float[]{-2.4F, 0.0F, 2.4F}) {
                t.add(new float[]{x, y, 3.6F, y < -5.0F ? -1.55F : -1.9F, x * 0.12F, y < -5.0F ? 6.0F : 4.6F, 2.5F});
            }
        }
        for (int sd : new int[]{-1, 1}) {
            for (float z : new float[]{-1.4F, 1.6F}) {
                t.add(new float[]{sd * 3.6F, -6.4F, z, -0.45F, sd * 1.05F, 4.6F, 2.1F});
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
        PlayerModel<AbstractClientPlayer> m = this.getParentModel();
        ResourceLocation skin = p.getSkin().texture();
        // tu cabeza otra vez, con el pelo dorado (encima de la de antes: misma forma, el color nuevo gana)
        VertexConsumer gold = buf.getBuffer(RenderType.entityTranslucent(SsjSkin.of(skin)));
        m.head.render(ps, gold, light, OverlayTexture.NO_OVERLAY);
        if (m.hat.visible) {
            m.hat.render(ps, gold, light, OverlayTexture.NO_OVERLAY);
        }
        // los brazos en la pose del ki (vanilla no los ha dibujado: KiKeys.onRenderPre)
        if (KiKeys.posing(p)) {
            KiKeys.pose(m, pt, age);
            KiKeys.arms(m, true);
            VertexConsumer arms = buf.getBuffer(RenderType.entityTranslucent(skin));
            m.rightArm.render(ps, arms, light, OverlayTexture.NO_OVERLAY);
            m.leftArm.render(ps, arms, light, OverlayTexture.NO_OVERLAY);
            m.rightSleeve.render(ps, arms, light, OverlayTexture.NO_OVERLAY);
            m.leftSleeve.render(ps, arms, light, OverlayTexture.NO_OVERLAY);
            KiKeys.arms(m, false);
        }
        ps.pushPose();
        m.head.translateAndRotate(ps);
        // las puntas crecen al transformarte (un poco de mas en el estallido) y luego tiemblan con el ki
        float since = KiFx.rageAge() + pt;
        float k = since < 10.0F ? Mth.lerp(since / 10.0F, 0.0F, 1.15F) : since < 22.0F ? Mth.lerp((since - 10.0F) / 12.0F, 1.15F, 1.0F) : 1.0F;
        NutriaModel.bristle(fur, tufts, k, age);
        hair.render(ps, buf.getBuffer(RenderType.entityCutoutNoCull(HAIR)), light, OverlayTexture.NO_OVERLAY);
        eyes.render(ps, buf.getBuffer(RenderType.eyes(EYES)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        ps.popPose();
    }
}
