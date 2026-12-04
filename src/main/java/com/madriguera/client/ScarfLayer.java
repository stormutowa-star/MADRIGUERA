package com.madriguera.client;

import com.madriguera.Reg;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;

/**
 * La bufanda de Ruma puesta: una vuelta gruesa de punto alrededor del cuello (justo encima de los hombros, sin tapar la
 * cara) y las dos puntas colgando por delante, una mas larga que otra, que se mecen al andar. Va con el cuerpo.
 */
public class ScarfLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Reg.id("bufanda"), "main");
    private static final ResourceLocation TEX = Reg.id("textures/entity/bufanda.png");
    private final ModelPart scarf, endA, endB;

    public ScarfLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent, EntityModelSet models) {
        super(parent);
        this.scarf = models.bakeLayer(LAYER).getChild("scarf");
        this.endA = scarf.getChild("end_a");
        this.endB = scarf.getChild("end_b");
    }

    /** El cuerpo del jugador es la caja (-4,0,-2)..(4,12,2); el cuello, encima (y = 0). */
    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition scarf = root.addOrReplaceChild("scarf", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-4.0F, -1.5F, -2.5F, 8.0F, 3.0F, 5.0F, new CubeDeformation(0.35F)) // la vuelta al cuello
            .texOffs(0, 8).addBox(-3.0F, -2.6F, -2.0F, 6.0F, 1.5F, 4.0F, new CubeDeformation(0.2F)), // el borde de arriba, mas estrecho
            PartPose.ZERO);
        scarf.addOrReplaceChild("end_a", CubeListBuilder.create().texOffs(26, 0).addBox(-1.1F, 0.0F, -0.45F, 2.2F, 8.0F, 0.9F),
            PartPose.offsetAndRotation(1.6F, 1.0F, -2.9F, -0.08F, 0.0F, 0.06F));
        scarf.addOrReplaceChild("end_b", CubeListBuilder.create().texOffs(34, 0).addBox(-1.0F, 0.0F, -0.45F, 2.0F, 5.5F, 0.9F),
            PartPose.offsetAndRotation(-0.3F, 1.0F, -2.7F, -0.05F, 0.0F, -0.12F));
        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buf, int light, AbstractClientPlayer p, float limb, float limbAmt, float pt, float age,
                       float headYaw, float headPitch) {
        if (!p.getItemBySlot(EquipmentSlot.CHEST).is(Reg.BUFANDA) || p.isInvisible()) {
            return;
        }
        // las puntas se mecen al andar y se echan atras al correr
        float sway = Mth.cos(limb * 0.6662F) * limbAmt * 0.25F;
        endA.xRot = -0.08F - limbAmt * 0.35F + Mth.sin(age * 0.06F) * 0.03F;
        endB.xRot = -0.05F - limbAmt * 0.3F + Mth.sin(age * 0.06F + 1.0F) * 0.03F;
        endA.zRot = 0.06F + sway;
        endB.zRot = -0.12F + sway * 0.8F;
        ps.pushPose();
        this.getParentModel().body.translateAndRotate(ps);
        scarf.render(ps, buf.getBuffer(RenderType.entityCutoutNoCull(TEX)), light, OverlayTexture.NO_OVERLAY);
        ps.popPose();
    }
}
