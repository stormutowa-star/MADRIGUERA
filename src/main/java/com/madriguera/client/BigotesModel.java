package com.madriguera.client;

import com.madriguera.Reg;
import com.madriguera.entity.BigotesEntity;
import java.util.ArrayList;
import java.util.List;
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
 * La forma real del abuelo: una nutria con cuerpo de hombre (32 px, el renderer la escala a 3,2 bloques), cabeza de nutria con
 * hocico, mandibula, orejas y bigotes en abanico, la bufanda verde rota, cola larga de tres tramos, y el pelaje dorado
 * erizado por la cabeza, la nuca, las mejillas, los hombros, la espalda, los antebrazos y la cola (NutriaModel.fur).
 * Vuela: las piernas cuelgan y se mecen. Los brazos dependen de lo que este haciendo (BigotesEntity.act).
 * UV en 64x64; la textura es de 256 (tools/gen_assets.py, bigotes_humano()).
 */
public class BigotesModel extends HierarchicalModel<BigotesEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Reg.id("bigotes"), "main");
    private final ModelPart root, head, jaw, body, armR, armL, legR, legL, tail, tail2, tail3;
    private final ModelPart[] fur, tufts;

    public BigotesModel(ModelPart root) {
        super(RenderType::entityCutoutNoCull);
        this.root = root;
        this.head = root.getChild("head");
        this.jaw = head.getChild("snout").getChild("jaw");
        this.body = root.getChild("body");
        this.armR = root.getChild("arm_r");
        this.armL = root.getChild("arm_l");
        this.legR = root.getChild("leg_r");
        this.legL = root.getChild("leg_l");
        this.tail = root.getChild("tail");
        this.tail2 = tail.getChild("tail2");
        this.tail3 = tail2.getChild("tail3");
        List<ModelPart> f = new ArrayList<>();
        for (ModelPart p : new ModelPart[]{head, body, armR, armL, tail}) {
            f.add(p.getChild(NutriaModel.FUR));
        }
        this.fur = f.toArray(new ModelPart[0]);
        this.tufts = NutriaModel.furTufts(this.fur);
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F),
            PartPose.ZERO);
        // la bufanda verde, rota: una vuelta al cuello y un jiron colgando
        body.addOrReplaceChild("scarf", CubeListBuilder.create().texOffs(32, 16).addBox(-3.0F, -1.5F, -2.5F, 6.0F, 2.0F, 5.0F, new CubeDeformation(0.5F))
            .texOffs(54, 16).addBox(0.0F, 0.0F, 0.0F, 2.0F, 5.0F, 1.0F), PartPose.ZERO);
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(24, 0).addBox(-3.0F, -5.0F, -3.5F, 6.0F, 5.0F, 5.0F),
            PartPose.ZERO);
        PartDefinition snout = head.addOrReplaceChild("snout", CubeListBuilder.create().texOffs(46, 0).addBox(-2.0F, -1.5F, -3.0F, 4.0F, 3.0F, 3.0F),
            PartPose.offset(0.0F, -2.0F, -3.5F));
        snout.addOrReplaceChild("nose", CubeListBuilder.create().texOffs(46, 6).addBox(-1.0F, -0.5F, -0.6F, 2.0F, 1.0F, 1.0F),
            PartPose.offset(0.0F, -1.0F, -3.0F));
        snout.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(52, 6).addBox(-1.5F, 0.0F, -2.5F, 3.0F, 1.0F, 2.5F),
            PartPose.offset(0.0F, 1.5F, 0.0F));
        // bigotes: tres por lado en abanico (el de arriba sube, el de abajo baja: nunca se cruzan), mas largos que de nutria
        float[][] wh = {{0.2F, -0.32F, 0.26F}, {0.6F, -0.36F, 0.0F}, {1.0F, -0.32F, -0.24F}};
        for (int i = 0; i < 3; i++) {
            snout.addOrReplaceChild("whisk_r" + i, CubeListBuilder.create().texOffs(0, 44).addBox(-5.0F, -0.07F, -0.07F, 5.0F, 0.14F, 0.14F),
                PartPose.offsetAndRotation(-1.9F, wh[i][0], -2.3F, 0.0F, -wh[i][1], wh[i][2]));
            snout.addOrReplaceChild("whisk_l" + i, CubeListBuilder.create().texOffs(0, 44).addBox(0.0F, -0.07F, -0.07F, 5.0F, 0.14F, 0.14F),
                PartPose.offsetAndRotation(1.9F, wh[i][0], -2.3F, 0.0F, wh[i][1], -wh[i][2]));
        }
        head.addOrReplaceChild("ear_r", CubeListBuilder.create().texOffs(24, 10).addBox(-0.75F, -1.2F, -0.5F, 1.5F, 1.2F, 1.0F),
            PartPose.offset(-2.5F, -5.0F, -1.0F));
        head.addOrReplaceChild("ear_l", CubeListBuilder.create().texOffs(24, 10).mirror().addBox(-0.75F, -1.2F, -0.5F, 1.5F, 1.2F, 1.0F),
            PartPose.offset(2.5F, -5.0F, -1.0F));
        PartDefinition armR = root.addOrReplaceChild("arm_r", CubeListBuilder.create().texOffs(0, 16).addBox(-3.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F),
            PartPose.offset(-5.0F, 2.0F, 0.0F));
        PartDefinition armL = root.addOrReplaceChild("arm_l", CubeListBuilder.create().texOffs(0, 16).mirror().addBox(-1.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F),
            PartPose.offset(5.0F, 2.0F, 0.0F));
        root.addOrReplaceChild("leg_r", CubeListBuilder.create().texOffs(16, 16).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F),
            PartPose.offset(-2.0F, 12.0F, 0.0F));
        root.addOrReplaceChild("leg_l", CubeListBuilder.create().texOffs(16, 16).mirror().addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F),
            PartPose.offset(2.0F, 12.0F, 0.0F));
        PartDefinition tail = root.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(0, 32).addBox(-1.5F, -1.5F, 0.0F, 3.0F, 3.0F, 6.0F),
            PartPose.offsetAndRotation(0.0F, 10.0F, 1.5F, -0.9F, 0.0F, 0.0F));
        PartDefinition tail2 = tail.addOrReplaceChild("tail2", CubeListBuilder.create().texOffs(18, 32).addBox(-1.25F, -1.25F, 0.0F, 2.5F, 2.5F, 6.0F),
            PartPose.offsetAndRotation(0.0F, 0.0F, 5.6F, 0.35F, 0.0F, 0.0F));
        tail2.addOrReplaceChild("tail3", CubeListBuilder.create().texOffs(36, 32).addBox(-1.0F, -1.0F, 0.0F, 2.0F, 2.0F, 5.0F),
            PartPose.offsetAndRotation(0.0F, 0.0F, 5.6F, 0.35F, 0.0F, 0.0F));
        // el pelaje erizado (dorado): coronilla mas larga, nuca hacia atras, mejillas hacia fuera
        List<float[]> h = new ArrayList<>();
        float[] xs = {-2.2F, -1.1F, 0.0F, 1.1F, 2.2F}, zs = {-3.0F, -2.0F, -1.0F, 0.0F, 1.0F};
        for (int j = 0; j < zs.length; j++) {
            for (int i = 0; i < xs.length; i++) {
                float edge = Math.abs(xs[i]) / 2.2F;
                h.add(new float[]{xs[i] + NutriaModel.jit(i, j) * 0.2F, -4.85F, zs[j], -(0.45F + 0.16F * j) - 0.1F * edge, xs[i] * 0.32F,
                    1.8F + 0.55F * j - 0.45F * edge, 1.05F});
            }
        }
        for (float x : new float[]{-2.0F, -0.7F, 0.7F, 2.0F}) {
            h.add(new float[]{x, -3.8F, 1.35F, -1.45F, x * 0.25F, 2.0F, 1.0F});
            h.add(new float[]{x, -1.8F, 1.35F, -1.6F, x * 0.25F, 1.5F, 0.9F});
        }
        for (float z : new float[]{-2.6F, -1.2F, 0.2F}) {
            for (int sd : new int[]{-1, 1}) {
                h.add(new float[]{sd * 2.85F, -2.4F, z, -0.35F, sd * 1.3F, 1.4F, 0.9F});
            }
        }
        NutriaModel.fur(head, h.toArray(new float[0][]));
        // hombros (hacia arriba y fuera) y espalda (hacia atras)
        List<float[]> b = new ArrayList<>();
        for (int sd : new int[]{-1, 1}) {
            for (float x : new float[]{2.4F, 3.5F}) {
                b.add(new float[]{sd * x, 0.15F, -0.6F, -0.3F, sd * 0.5F, 1.6F, 1.0F});
                b.add(new float[]{sd * x, 0.15F, 0.9F, -0.6F, sd * 0.5F, 1.6F, 1.0F});
            }
        }
        for (float y : new float[]{1.5F, 4.0F, 6.5F, 9.0F}) {
            for (float x : new float[]{-2.8F, -0.9F, 0.9F, 2.8F}) {
                b.add(new float[]{x, y, 1.85F, -1.4F - y * 0.02F, x * 0.12F, 1.5F - y * 0.05F, 1.0F});
            }
        }
        NutriaModel.fur(body, b.toArray(new float[0][]));
        // antebrazos: por fuera, hacia atras
        NutriaModel.fur(armR, new float[][]{{-2.85F, 3.0F, 0.0F, -0.6F, -1.3F, 1.3F, 0.9F}, {-2.85F, 6.0F, 0.0F, -0.6F, -1.3F, 1.2F, 0.9F},
            {-2.85F, 8.5F, 0.6F, -0.6F, -1.3F, 1.0F, 0.8F}});
        NutriaModel.fur(armL, new float[][]{{2.85F, 3.0F, 0.0F, -0.6F, 1.3F, 1.3F, 0.9F}, {2.85F, 6.0F, 0.0F, -0.6F, 1.3F, 1.2F, 0.9F},
            {2.85F, 8.5F, 0.6F, -0.6F, 1.3F, 1.0F, 0.8F}});
        NutriaModel.fur(tail, new float[][]{{-0.8F, -1.35F, 1.0F, -0.95F, -0.3F, 1.2F, 1.0F}, {0.8F, -1.35F, 1.0F, -0.95F, 0.3F, 1.2F, 1.0F},
            {-0.8F, -1.35F, 3.0F, -0.95F, -0.3F, 1.1F, 1.0F}, {0.8F, -1.35F, 3.0F, -0.95F, 0.3F, 1.1F, 1.0F},
            {0.0F, -1.35F, 5.0F, -1.0F, 0.0F, 1.0F, 1.0F}});
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(BigotesEntity e, float ls, float la, float age, float yaw, float pitch) {
        this.root.getAllParts().forEach(ModelPart::resetPose);
        head.yRot = yaw * Mth.DEG_TO_RAD;
        head.xRot = pitch * Mth.DEG_TO_RAD;
        // vuela: las piernas cuelgan y se mecen, la cola ondea
        legR.xRot = 0.15F + Mth.sin(age * 0.08F) * 0.08F;
        legL.xRot = -0.05F + Mth.sin(age * 0.08F + 1.0F) * 0.08F;
        legR.zRot = 0.05F;
        legL.zRot = -0.05F;
        tail.yRot = Mth.sin(age * 0.1F) * 0.25F;
        tail2.yRot = Mth.sin(age * 0.1F - 0.8F) * 0.3F;
        tail3.yRot = Mth.sin(age * 0.1F - 1.6F) * 0.35F;
        float since = Mth.clamp((e.tickCount - e.actSince + (age - e.tickCount)) / 6.0F, 0.0F, 1.0F); // entra en la pose en 6 ticks
        float ar = -0.25F + Mth.sin(age * 0.1F) * 0.05F, al = -0.25F, zr = 0.3F, zl = -0.3F;
        switch (e.act()) {
            case BigotesEntity.CHARGE -> { // las manos juntas junto a la cadera, cargando
                ar = 0.55F;
                al = 0.5F;
                zr = 0.15F;
                zl = -0.85F;
            }
            case BigotesEntity.BEAM -> { // los brazos estirados, las palmas juntas
                ar = -1.5F;
                al = -1.5F;
                zr = 0.12F;
                zl = -0.12F;
            }
            case BigotesEntity.PUNCH -> {
                ar = -1.55F;
                al = 0.45F;
            }
            case BigotesEntity.RAISE -> { // las dos manos al cielo
                ar = -2.95F;
                al = -2.95F;
                zr = 0.3F;
                zl = -0.3F;
            }
            case BigotesEntity.BLAST -> ar = -1.45F + Mth.sin(age * 1.3F) * 0.05F;
            default -> {
            }
        }
        armR.xRot = Mth.lerp(since, -0.25F, ar);
        armL.xRot = Mth.lerp(since, -0.25F, al);
        armR.zRot = Mth.lerp(since, 0.3F, zr);
        armL.zRot = Mth.lerp(since, -0.3F, zl);
        if (this.attackTime > 0.0F) {
            armR.xRot -= Mth.sin(this.attackTime * Mth.PI) * 1.2F;
        }
        jaw.xRot = e.isTalking() ? 0.15F + 0.35F * Math.abs(Mth.sin(age * 0.95F)) : 0.0F;
        body.xRot = e.act() == BigotesEntity.CHARGE ? 0.12F : 0.0F;
        NutriaModel.bristle(fur, tufts, 1.0F, age);
    }
}
