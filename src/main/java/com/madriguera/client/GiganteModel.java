package com.madriguera.client;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * El Ahogado (capitulo 4): un semigigante encorvado, de hombros enormes y brazos que casi tocan el suelo, con la cabeza
 * hundida entre los hombros. Algas colgando de la cabeza, una cadena de ancla en el antebrazo derecho y cristales de la
 * Marea en el hombro izquierdo. Mide 38 px; Cinematic lo dibuja a escala x3,6 (unos 8,5 bloques).
 * UV en 128x128 (textura x4 = 512). Si cambias una caja, cambia gigante() en tools/gen_assets.py (misma tabla).
 * No es una entidad: solo lo dibuja la cinematica, y las poses se ponen a mano en cada fotograma.
 */
final class GiganteModel {
    final ModelPart root, hips, torso, head, jaw, armR, armL, foreR, foreL, handR, handL, legR, legL, shinR, shinL;
    final ModelPart[] kelp;

    GiganteModel() {
        this.root = createLayer().bakeRoot();
        this.hips = root.getChild("hips");
        this.torso = hips.getChild("torso");
        this.head = torso.getChild("head");
        this.jaw = head.getChild("jaw");
        this.armR = torso.getChild("arm_r");
        this.armL = torso.getChild("arm_l");
        this.foreR = armR.getChild("fore");
        this.foreL = armL.getChild("fore");
        this.handR = foreR.getChild("hand");
        this.handL = foreL.getChild("hand");
        this.legR = hips.getChild("leg_r");
        this.legL = hips.getChild("leg_l");
        this.shinR = legR.getChild("shin");
        this.shinL = legL.getChild("shin");
        this.kelp = new ModelPart[KELP.length];
        for (int i = 0; i < KELP.length; i++) {
            this.kelp[i] = head.getChild("kelp" + i);
        }
    }

    /** Tiras de alga de la cabeza: {x, y, z, largo, inclinacion lateral}. */
    private static final float[][] KELP = {{-4.2F, -5.6F, -1.0F, 9.0F, 0.25F}, {-4.4F, -2.8F, -4.5F, 7.0F, 0.15F}, {4.2F, -5.6F, -2.0F, 10.0F, -0.25F},
        {4.4F, -2.5F, -5.0F, 7.5F, -0.12F}, {-2.0F, -6.0F, 1.6F, 11.0F, 0.08F}, {1.6F, -6.0F, 1.8F, 9.5F, -0.1F}, {0.0F, -6.0F, 0.6F, 8.0F, 0.0F}};

    static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition hips = root.addOrReplaceChild("hips",
            CubeListBuilder.create().texOffs(0, 28).addBox(-6.5F, -3.0F, -4.0F, 13.0F, 6.0F, 8.0F), PartPose.offset(0.0F, 8.0F, 0.0F));
        PartDefinition torso = hips.addOrReplaceChild("torso", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-10.0F, -16.0F, -6.0F, 20.0F, 16.0F, 11.0F)
                .texOffs(64, 0).addBox(-7.5F, -6.0F, -7.0F, 15.0F, 6.0F, 9.0F)
                .texOffs(64, 16).addBox(-8.0F, -17.0F, 1.0F, 16.0F, 8.0F, 6.0F),
            PartPose.offset(0.0F, -2.0F, 0.0F));
        PartDefinition head = torso.addOrReplaceChild("head",
            CubeListBuilder.create().texOffs(44, 31).addBox(-4.5F, -6.0F, -7.0F, 9.0F, 8.0F, 9.0F), PartPose.offset(0.0F, -14.0F, -5.0F));
        head.addOrReplaceChild("jaw",
            CubeListBuilder.create().texOffs(82, 31).addBox(-4.0F, 0.0F, -6.0F, 8.0F, 3.0F, 7.0F), PartPose.offset(0.0F, 1.0F, -1.5F));
        for (int i = 0; i < KELP.length; i++) {
            float[] k = KELP[i];
            head.addOrReplaceChild("kelp" + i, CubeListBuilder.create().texOffs(112, 16).addBox(-0.5F, 0.0F, -0.5F, 1.0F, k[3], 1.0F),
                PartPose.offsetAndRotation(k[0], k[1], k[2], 0.15F, 0.0F, k[4]));
        }
        // cristales violetas de la Marea en el hombro izquierdo y la espalda
        float[][] cr = {{6.0F, -16.0F, 2.0F, -0.3F, 0.4F, 1.0F}, {8.0F, -14.5F, 3.5F, 0.2F, 0.75F, 0.7F}, {3.5F, -17.0F, 4.0F, -0.5F, 0.15F, 1.15F},
            {-5.5F, -12.0F, 6.0F, 0.6F, -0.3F, 0.6F}, {7.5F, -16.5F, -1.0F, -0.1F, 0.95F, 0.55F}};
        for (int i = 0; i < cr.length; i++) {
            float s = cr[i][5];
            torso.addOrReplaceChild("crystal" + i, CubeListBuilder.create().texOffs(116, 16).addBox(-1.0F * s, -7.0F * s, -1.0F * s, 2.0F * s, 7.0F * s, 2.0F * s),
                PartPose.offsetAndRotation(cr[i][0], cr[i][1], cr[i][2], cr[i][3], 0.0F, cr[i][4]));
        }
        // brazos: hombro, brazo, antebrazo enorme y mano con dedos
        for (int side = 0; side < 2; side++) {
            boolean right = side == 0;
            float sx = right ? -1.0F : 1.0F;
            CubeListBuilder shoulder = CubeListBuilder.create().texOffs(0, 43);
            if (!right) {
                shoulder.mirror(); // el izquierdo, en espejo (tambien el brazo que va en el mismo builder)
            }
            PartDefinition arm = torso.addOrReplaceChild(right ? "arm_r" : "arm_l", shoulder.addBox(-4.0F, -3.5F, -5.0F, 8.0F, 8.0F, 10.0F)
                    .texOffs(38, 49).addBox(-3.5F, 2.5F, -4.0F, 7.0F, 11.0F, 8.0F),
                PartPose.offset(11.5F * sx, -13.0F, -0.5F));
            CubeListBuilder foreCubes = CubeListBuilder.create().texOffs(70, 49);
            if (!right) {
                foreCubes.mirror();
            }
            foreCubes.addBox(-4.5F, 0.0F, -4.5F, 9.0F, 12.0F, 9.0F);
            if (right) {
                foreCubes.texOffs(86, 72).addBox(-4.5F, 1.5F, -4.5F, 9.0F, 7.0F, 9.0F, new CubeDeformation(0.6F)); // la cadena enrollada
            }
            PartDefinition fore = arm.addOrReplaceChild("fore", foreCubes, PartPose.offset(0.0F, 13.0F, 0.0F));
            if (right) {
                fore.addOrReplaceChild("chain", CubeListBuilder.create().texOffs(120, 28).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 9.0F, 1.0F),
                    PartPose.offsetAndRotation(3.5F, 8.0F, -3.0F, 0.0F, 0.0F, -0.15F));
            }
            fore.addOrReplaceChild("hand", CubeListBuilder.create()
                    .texOffs(0, 62).addBox(-4.5F, 0.0F, -4.0F, 9.0F, 5.0F, 8.0F)
                    .texOffs(36, 70).addBox(-4.5F, 5.0F, -4.0F, 9.0F, 2.0F, 3.0F),
                PartPose.offset(0.0F, 12.0F, 0.0F));
        }
        // piernas cortas y gruesas
        for (int side = 0; side < 2; side++) {
            boolean right = side == 0;
            CubeListBuilder thigh = CubeListBuilder.create().texOffs(0, 76);
            CubeListBuilder shin = CubeListBuilder.create().texOffs(30, 76);
            if (!right) {
                thigh.mirror();
                shin.mirror();
            }
            PartDefinition leg = hips.addOrReplaceChild(right ? "leg_r" : "leg_l", thigh.addBox(-3.5F, 0.0F, -3.5F, 7.0F, 8.0F, 7.0F),
                PartPose.offset(right ? -4.5F : 4.5F, 2.0F, 0.0F));
            leg.addOrReplaceChild("shin", shin.addBox(-3.0F, 0.0F, -3.0F, 6.0F, 6.0F, 6.0F)
                .texOffs(56, 76).addBox(-3.5F, 4.0F, -5.5F, 7.0F, 2.0F, 7.0F), PartPose.offset(0.0F, 8.0F, 0.0F));
        }
        return LayerDefinition.create(mesh, 128, 128);
    }

    void reset() {
        root.getAllParts().forEach(ModelPart::resetPose);
    }
}
