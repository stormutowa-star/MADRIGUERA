package com.madriguera.client;

import com.madriguera.Reg;
import com.madriguera.entity.MuchachaEntity;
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
 * Nerea: mujer adulta, silueta femenina (pecho, cintura estrecha, cadera ancha), pelo negro largo con flequillo,
 * chubasquero rojo, vaqueros y botas. Anda, se agacha bajo la puerta redonda y se sienta en el suelo junto al fuego.
 * UV en 64x64 (textura real 256x256): si cambias una caja, cambia tools/gen_assets.py (misma tabla).
 */
public class MuchachaModel extends HierarchicalModel<MuchachaEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Reg.id("muchacha"), "main");
    private final ModelPart root, head, hairBack, body, armR, armL, legR, legL;

    public MuchachaModel(ModelPart root) {
        super(RenderType::entityCutoutNoCull);
        this.root = root;
        this.head = root.getChild("head");
        this.hairBack = head.getChild("hair_back");
        this.body = root.getChild("body");
        this.armR = root.getChild("arm_r");
        this.armL = root.getChild("arm_l");
        this.legR = root.getChild("leg_r");
        this.legL = root.getChild("leg_l");
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F)
            .texOffs(32, 0).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F, new CubeDeformation(0.3F)), PartPose.ZERO);
        head.addOrReplaceChild("hair_back", CubeListBuilder.create()
            .texOffs(0, 16).addBox(-4.2F, -6.0F, 0.0F, 8.4F, 17.0F, 1.6F), PartPose.offset(0.0F, 0.0F, 3.0F));
        CubeListBuilder torso = CubeListBuilder.create()
            .texOffs(20, 16).addBox(-4.0F, 0.0F, -2.0F, 8.0F, 6.0F, 4.0F)
            // cintura fina entre el pecho (8) y las caderas (9): la curva de la silueta
            .texOffs(20, 26).addBox(-3.0F, 6.0F, -1.5F, 6.0F, 3.0F, 3.0F)
            .texOffs(20, 33).addBox(-4.5F, 9.0F, -2.3F, 9.0F, 3.3F, 4.6F);
        // pecho y trasero: cada lado en 3 capas que se van estrechando (se lee redondo) y que se meten dentro del cuerpo
        // (la de dentro llega a z +1 / desde z 1): asi nunca queda una rendija aunque el pecho vaya inclinado
        CubeListBuilder bust = CubeListBuilder.create();
        for (float sx : new float[] {-1.7F, 1.7F}) {
            float bx = Math.signum(sx) * 2.1F; // centro de cada nalga
            torso.texOffs(44, 16).addBox(bx - 2.1F, 8.9F, 1.0F, 4.2F, 3.6F, 2.3F)
                .texOffs(44, 22).addBox(bx - 1.7F, 9.4F, 2.5F, 3.4F, 2.8F, 1.4F)
                .texOffs(54, 22).addBox(bx - 1.1F, 9.9F, 3.6F, 2.2F, 1.8F, 0.7F);
            bust.texOffs(44, 27).addBox(sx - 1.7F, 0.0F, -1.2F, 3.4F, 3.2F, 2.2F)
                .texOffs(56, 27).addBox(sx - 1.3F, 0.6F, -1.8F, 2.6F, 2.4F, 1.3F)
                .texOffs(58, 16).addBox(sx - 0.8F, 1.2F, -2.1F, 1.6F, 1.4F, 0.8F);
        }
        PartDefinition body = root.addOrReplaceChild("body", torso, PartPose.ZERO);
        body.addOrReplaceChild("bust", bust, PartPose.offsetAndRotation(0.0F, 1.6F, -2.0F, -0.12F, 0.0F, 0.0F));
        root.addOrReplaceChild("arm_r", CubeListBuilder.create().texOffs(0, 41).addBox(-2.0F, -1.5F, -1.5F, 3.0F, 12.0F, 3.0F),
            PartPose.offset(-5.0F, 1.5F, 0.0F));
        root.addOrReplaceChild("arm_l", CubeListBuilder.create().texOffs(12, 41).addBox(-1.0F, -1.5F, -1.5F, 3.0F, 12.0F, 3.0F),
            PartPose.offset(5.0F, 1.5F, 0.0F));
        root.addOrReplaceChild("leg_r", CubeListBuilder.create().texOffs(24, 41).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F),
            PartPose.offset(-2.1F, 12.0F, 0.0F));
        root.addOrReplaceChild("leg_l", CubeListBuilder.create().texOffs(40, 41).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F),
            PartPose.offset(2.1F, 12.0F, 0.0F));
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(MuchachaEntity e, float ls, float la, float age, float yaw, float pitch) {
        this.root.getAllParts().forEach(ModelPart::resetPose);
        float partial = age - e.tickCount;
        float s = smooth(Mth.lerp(partial, e.sitO, e.sit));
        float c = smooth(Mth.lerp(partial, e.crouchO, e.crouch));
        float w = Math.min(la, 1.0F) * (1.0F - s);
        float swing = Mth.cos(ls * 0.6662F);

        head.yRot = yaw * Mth.DEG_TO_RAD;
        head.xRot = pitch * Mth.DEG_TO_RAD;
        // el pelo largo cae recto aunque ella mire arriba o abajo
        hairBack.xRot = -head.xRot * 0.8F + 0.06F + Mth.abs(swing) * 0.05F * w;

        // andar
        legR.xRot = swing * 1.1F * w;
        legL.xRot = -swing * 1.1F * w;
        armR.xRot = -swing * 0.8F * w;
        armL.xRot = swing * 0.8F * w;
        // respirar
        float br = Mth.sin(age * 0.07F);
        armR.zRot = 0.11F + br * 0.03F; // un poco separados: no atraviesan las caderas
        armL.zRot = -0.11F - br * 0.03F;
        body.y += br * 0.08F;

        // hablar: gestos suaves
        if (e.isTalking()) {
            head.xRot += Mth.sin(age * 0.45F) * 0.06F;
            head.zRot = Mth.sin(age * 0.3F) * 0.05F;
            armR.xRot += -0.35F - Mth.sin(age * 0.35F) * 0.2F;
            armR.zRot += 0.1F;
        }

        // coger o dar algo: el brazo derecho se adelanta
        if (this.attackTime > 0.0F) {
            float k = Mth.sin(this.attackTime * Mth.PI);
            armR.xRot -= 1.3F * k;
            armR.zRot += 0.15F * k;
        }

        // el beso: se pone de puntillas, ladea la cabeza y te echa los brazos al cuello (la mirada la pone el LookControl)
        if (e.isKissing()) {
            head.zRot = 0.2F;
            body.xRot = 0.08F;
            armR.xRot = -1.8F;
            armL.xRot = -1.8F;
            armR.zRot = -0.5F;
            armL.zRot = 0.5F;
            armR.z -= 0.5F;
            armL.z -= 0.5F;
        }

        // agachada bajo la puerta redonda
        if (c > 0.01F) {
            body.xRot = 0.5F * c;
            body.z -= 1.5F * c;
            head.y += 4.0F * c;
            head.z -= 3.0F * c;
            armR.y += 3.0F * c;
            armL.y += 3.0F * c;
            armR.xRot += 0.5F * c;
            armL.xRot += 0.5F * c;
            legR.z += 2.5F * c;
            legL.z += 2.5F * c;
            body.y += 2.5F * c;
            hairBack.xRot += 0.4F * c;
        }

        // sentada en el suelo, piernas hacia delante y manos sobre las rodillas
        if (s > 0.01F) {
            float drop = 11.5F * s;
            head.y += drop;
            body.y += drop;
            armR.y += drop;
            armL.y += drop;
            legR.y += drop;
            legL.y += drop;
            legR.xRot = Mth.lerp(s, legR.xRot, -1.45F);
            legL.xRot = Mth.lerp(s, legL.xRot, -1.45F);
            legR.yRot = 0.12F * s;
            legL.yRot = -0.12F * s;
            armR.xRot = Mth.lerp(s, armR.xRot, -0.75F);
            armL.xRot = Mth.lerp(s, armL.xRot, -0.75F);
            armR.zRot = Mth.lerp(s, armR.zRot, 0.12F);
            armL.zRot = Mth.lerp(s, armL.zRot, -0.12F);
            hairBack.xRot += 0.05F * s;
        }
    }

    private static float smooth(float v) {
        return v * v * (3.0F - 2.0F * v);
    }
}
