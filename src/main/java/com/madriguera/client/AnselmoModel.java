package com.madriguera.client;

import com.madriguera.Reg;
import com.madriguera.entity.AnselmoEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;

/**
 * Anselmo, el farero: viejo y algo encorvado, gorra de patron con visera, barba blanca larga y bigote, nariz grande,
 * pipa, chaqueton marinero azul con botones de laton, farol en la mano izquierda, pantalon de pana y botas de agua.
 * UV en 64x64 (textura real 256x256): si cambias una caja, cambia tools/gen_assets.py (misma tabla).
 */
public class AnselmoModel extends HierarchicalModel<AnselmoEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Reg.id("anselmo"), "main");
    private final ModelPart root, head, body, armR, armL, legR, legL;

    public AnselmoModel(ModelPart root) {
        super(RenderType::entityCutoutNoCull);
        this.root = root;
        this.head = root.getChild("head");
        this.body = root.getChild("body");
        this.armR = root.getChild("arm_r");
        this.armL = root.getChild("arm_l");
        this.legR = root.getChild("leg_r");
        this.legL = root.getChild("leg_l");
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F)
            .texOffs(32, 0).addBox(-4.0F, -9.0F, -4.0F, 8.0F, 2.0F, 8.0F, new CubeDeformation(0.5F))  // gorra
            .texOffs(32, 10).addBox(-3.0F, -7.2F, -6.5F, 6.0F, 0.5F, 3.0F)                         // visera
            .texOffs(50, 10).addBox(-3.0F, -3.2F, -4.6F, 6.0F, 1.2F, 1.0F)                         // bigote
            .texOffs(0, 16).addBox(-3.5F, -3.0F, -4.9F, 7.0F, 6.0F, 3.0F)                          // barba
            .texOffs(52, 43).addBox(-0.7F, -5.2F, -5.0F, 1.4F, 2.0F, 1.0F)                         // nariz
            .texOffs(34, 43).addBox(1.2F, -2.4F, -7.5F, 1.0F, 1.0F, 3.0F)                          // pipa
            .texOffs(44, 43).addBox(1.0F, -3.8F, -8.2F, 1.4F, 1.6F, 1.4F), PartPose.ZERO);
        root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(16, 25).addBox(-4.2F, 0.0F, -2.2F, 8.4F, 12.0F, 4.4F), PartPose.ZERO);
        root.addOrReplaceChild("arm_r", CubeListBuilder.create().texOffs(42, 25).addBox(-3.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F),
            PartPose.offset(-5.0F, 2.0F, 0.0F));
        root.addOrReplaceChild("arm_l", CubeListBuilder.create().texOffs(42, 25).addBox(-1.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F)
            .texOffs(20, 43).addBox(-0.5F, 10.5F, -1.5F, 3.0F, 4.0F, 3.0F),                        // el farol
            PartPose.offset(5.0F, 2.0F, 0.0F));
        root.addOrReplaceChild("leg_r", CubeListBuilder.create().texOffs(0, 41).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F),
            PartPose.offset(-1.9F, 12.0F, 0.0F));
        root.addOrReplaceChild("leg_l", CubeListBuilder.create().texOffs(0, 41).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F),
            PartPose.offset(1.9F, 12.0F, 0.0F));
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(AnselmoEntity e, float ls, float la, float age, float yaw, float pitch) {
        this.root.getAllParts().forEach(ModelPart::resetPose);
        float w = Math.min(la, 1.0F);
        float swing = Mth.cos(ls * 0.5F);

        // encorvado: la espalda hacia delante y la cabeza adelantada
        body.xRot = 0.14F;
        head.z -= 1.4F;
        head.y += 0.6F;
        armR.z -= 0.8F;
        armL.z -= 0.8F;
        head.yRot = yaw * Mth.DEG_TO_RAD;
        head.xRot = pitch * Mth.DEG_TO_RAD - 0.05F;

        // andar de viejo: pasos cortos; el farol apenas se balancea
        legR.xRot = swing * 0.8F * w;
        legL.xRot = -swing * 0.8F * w;
        armR.xRot = -swing * 0.6F * w + 0.1F;
        armL.xRot = -0.25F + swing * 0.12F * w + Mth.sin(age * 0.05F) * 0.03F;
        float br = Mth.sin(age * 0.06F);
        armR.zRot = 0.08F + br * 0.02F;
        armL.zRot = -0.1F;
        body.y += br * 0.06F;

        if (e.isTalking()) {
            head.xRot += Mth.sin(age * 0.4F) * 0.05F;
            armR.xRot += -0.5F - Mth.sin(age * 0.3F) * 0.25F;
            armR.zRot += 0.15F;
        }
        if (this.attackTime > 0.0F) {
            float k = Mth.sin(this.attackTime * Mth.PI);
            armR.xRot -= 1.2F * k;
        }
    }
}
