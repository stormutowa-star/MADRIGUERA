package com.madriguera.client;

import com.madriguera.Reg;
import com.madriguera.entity.NutriaEntity;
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
 * Nutria: cuerpo largo, cuello, cabeza con hocico, mandibula articulada, bigotes, orejitas, cuatro patas y cola de tres tramos.
 * Se sienta sobre las patas traseras cuando esta quieta (con las manitas delante) y anda a cuatro patas.
 * Accesorios por rol: gafas y bufanda (abuelo), panuelo y flor (mama), bufanda (Pipo).
 * UV en 64x64; la textura real es 256x256. Si cambias una caja, cambia tools/gen_assets.py (misma tabla de UV).
 */
public class NutriaModel extends HierarchicalModel<NutriaEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Reg.id("nutria"), "main");
    private final ModelPart root, body, neck, head, jaw, armR, armL, legR, legL, tail, tail2, tail3;
    private final ModelPart scarf, glasses, kerchief, flower, earR, earL, lids, ssj;

    public NutriaModel(ModelPart root) {
        super(RenderType::entityCutoutNoCull);
        this.root = root;
        this.body = root.getChild("body");
        this.neck = body.getChild("neck");
        this.scarf = neck.getChild("scarf");
        this.head = neck.getChild("head");
        this.jaw = head.getChild("snout").getChild("jaw");
        this.glasses = head.getChild("glasses");
        this.kerchief = head.getChild("kerchief");
        this.flower = head.getChild("flower");
        this.earR = head.getChild("ear_r");
        this.earL = head.getChild("ear_l");
        this.lids = head.getChild("lids");
        this.ssj = head.getChild("ssj");
        this.armR = body.getChild("arm_r");
        this.armL = body.getChild("arm_l");
        this.legR = root.getChild("leg_r");
        this.legL = root.getChild("leg_l");
        this.tail = root.getChild("tail");
        this.tail2 = tail.getChild("tail2");
        this.tail3 = tail2.getChild("tail3");
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body",
            CubeListBuilder.create().texOffs(0, 0).addBox(-3.5F, -3.0F, -12.0F, 7.0F, 6.0F, 12.0F), PartPose.offset(0.0F, 17.0F, 5.0F));
        PartDefinition neck = body.addOrReplaceChild("neck",
            CubeListBuilder.create().texOffs(38, 0).addBox(-2.5F, -2.5F, -3.5F, 5.0F, 5.0F, 4.0F), PartPose.offset(0.0F, -0.5F, -11.5F));
        neck.addOrReplaceChild("scarf", CubeListBuilder.create()
            .texOffs(38, 9).addBox(-2.5F, -2.5F, -3.5F, 5.0F, 5.0F, 4.0F, new CubeDeformation(0.45F))
            .texOffs(28, 43).addBox(0.6F, 1.8F, -4.3F, 2.0F, 3.0F, 1.0F, new CubeDeformation(0.12F)), PartPose.ZERO);
        PartDefinition head = neck.addOrReplaceChild("head",
            CubeListBuilder.create().texOffs(0, 18).addBox(-3.0F, -3.0F, -5.0F, 6.0F, 5.0F, 5.0F), PartPose.offset(0.0F, -1.5F, -3.0F));
        PartDefinition snout = head.addOrReplaceChild("snout",
            CubeListBuilder.create().texOffs(22, 18).addBox(-2.0F, -1.5F, -3.0F, 4.0F, 3.0F, 3.0F), PartPose.offset(0.0F, 0.5F, -5.0F));
        snout.addOrReplaceChild("nose",
            CubeListBuilder.create().texOffs(50, 18).addBox(-1.0F, -0.5F, -0.6F, 2.0F, 1.0F, 1.0F), PartPose.offset(0.0F, -1.0F, -3.0F));
        snout.addOrReplaceChild("jaw",
            CubeListBuilder.create().texOffs(36, 18).addBox(-1.8F, 0.0F, -2.8F, 3.6F, 1.0F, 2.8F), PartPose.offset(0.0F, 1.5F, 0.0F));
        // bigotes: tres pelos finos por lado, cajas de verdad (0,14 de grosor) en abanico; nada de planos de grosor 0.
        // {altura de la raiz, barrido hacia atras, inclinacion}: el de arriba sube, el del medio va recto y el de abajo baja,
        // asi se separan hacia la punta y nunca se cruzan
        float[][] wh = {{0.2F, -0.32F, 0.26F}, {0.6F, -0.36F, 0.0F}, {1.0F, -0.32F, -0.24F}};
        for (int i = 0; i < 3; i++) {
            snout.addOrReplaceChild("whisk_r" + i, CubeListBuilder.create().texOffs(0, 52).addBox(-3.8F, -0.07F, -0.07F, 3.8F, 0.14F, 0.14F),
                PartPose.offsetAndRotation(-1.9F, wh[i][0], -2.3F, 0.0F, -wh[i][1], wh[i][2]));
            snout.addOrReplaceChild("whisk_l" + i, CubeListBuilder.create().texOffs(0, 52).addBox(0.0F, -0.07F, -0.07F, 3.8F, 0.14F, 0.14F),
                PartPose.offsetAndRotation(1.9F, wh[i][0], -2.3F, 0.0F, wh[i][1], -wh[i][2]));
        }
        head.addOrReplaceChild("ear_r", CubeListBuilder.create().texOffs(56, 18).addBox(-0.75F, -1.2F, -0.5F, 1.5F, 1.2F, 1.0F),
            PartPose.offset(-2.5F, -3.0F, -1.5F));
        head.addOrReplaceChild("ear_l", CubeListBuilder.create().texOffs(56, 18).mirror().addBox(-0.75F, -1.2F, -0.5F, 1.5F, 1.2F, 1.0F),
            PartPose.offset(2.5F, -3.0F, -1.5F));
        // parpados (solo dormida): dos tapitas de pelo justo delante de los ojos pintados (UV en la parte de arriba de la cabeza)
        head.addOrReplaceChild("lids", CubeListBuilder.create()
            .texOffs(5, 19).addBox(-2.45F, -2.35F, -5.3F, 1.8F, 1.8F, 0.28F)
            .texOffs(5, 19).addBox(0.65F, -2.35F, -5.3F, 1.8F, 1.8F, 0.28F), PartPose.ZERO);
        head.addOrReplaceChild("glasses", CubeListBuilder.create().texOffs(20, 37).addBox(-3.0F, -1.0F, 0.0F, 6.0F, 2.0F, 0.0F),
            PartPose.offset(0.0F, -1.3F, -5.4F));
        head.addOrReplaceChild("kerchief", CubeListBuilder.create()
            .texOffs(0, 43).addBox(-3.0F, -3.0F, -5.0F, 6.0F, 2.0F, 5.0F, new CubeDeformation(0.35F))
            .texOffs(22, 43).addBox(-1.0F, -2.5F, 0.0F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.1F)), PartPose.ZERO);
        head.addOrReplaceChild("flower", CubeListBuilder.create().texOffs(32, 37).addBox(-1.0F, -1.0F, 0.0F, 2.0F, 2.0F, 0.0F),
            PartPose.offsetAndRotation(3.2F, -3.0F, -2.5F, 0.0F, 1.5708F, 0.0F));
        // cresta de super saiyajin del abuelo (solo en la cinematica del capitulo 4; en el juego siempre oculta).
        // {x, y, z, inclinacion hacia atras, hacia fuera, tamano}: un tupe delante y puntas que se echan atras y a los lados
        float[][] sp = {{0.0F, -2.6F, -4.0F, -0.30F, 0.0F, 1.0F}, {-1.7F, -2.6F, -3.4F, -0.50F, -0.38F, 0.95F}, {1.7F, -2.6F, -3.4F, -0.50F, 0.38F, 0.95F},
            {-0.9F, -2.7F, -2.1F, -0.85F, -0.15F, 1.1F}, {0.9F, -2.7F, -2.1F, -0.85F, 0.15F, 1.1F}, {-2.5F, -2.1F, -1.4F, -1.05F, -0.65F, 0.85F},
            {2.5F, -2.1F, -1.4F, -1.05F, 0.65F, 0.85F}, {0.0F, -2.5F, -0.7F, -1.30F, 0.0F, 1.2F}};
        PartDefinition ssj = head.addOrReplaceChild("ssj", CubeListBuilder.create(), PartPose.ZERO);
        for (int i = 0; i < sp.length; i++) {
            float k = sp[i][5];
            ssj.addOrReplaceChild("spike" + i, CubeListBuilder.create()
                    .texOffs(40, 40).addBox(-0.7F * k, -2.4F * k, -0.7F * k, 1.4F * k, 2.4F * k, 1.4F * k)
                    .texOffs(48, 40).addBox(-0.4F * k, -4.9F * k, -0.4F * k, 0.8F * k, 2.6F * k, 0.8F * k),
                PartPose.offsetAndRotation(sp[i][0], sp[i][1], sp[i][2], sp[i][3], 0.0F, sp[i][4]));
        }
        body.addOrReplaceChild("arm_r", CubeListBuilder.create().texOffs(0, 28).addBox(-1.25F, 0.0F, -1.25F, 2.5F, 5.0F, 2.5F),
            PartPose.offset(-2.3F, 2.0F, -9.5F));
        body.addOrReplaceChild("arm_l", CubeListBuilder.create().texOffs(0, 28).mirror().addBox(-1.25F, 0.0F, -1.25F, 2.5F, 5.0F, 2.5F),
            PartPose.offset(2.3F, 2.0F, -9.5F));
        root.addOrReplaceChild("leg_r", CubeListBuilder.create().texOffs(10, 28).addBox(-1.5F, 0.0F, -1.75F, 3.0F, 5.0F, 3.5F),
            PartPose.offset(-2.5F, 19.0F, 2.5F));
        root.addOrReplaceChild("leg_l", CubeListBuilder.create().texOffs(10, 28).mirror().addBox(-1.5F, 0.0F, -1.75F, 3.0F, 5.0F, 3.5F),
            PartPose.offset(2.5F, 19.0F, 2.5F));
        PartDefinition tail = root.addOrReplaceChild("tail",
            CubeListBuilder.create().texOffs(23, 28).addBox(-2.0F, -1.5F, 0.0F, 4.0F, 3.0F, 5.0F), PartPose.offset(0.0F, 16.5F, 4.5F));
        PartDefinition tail2 = tail.addOrReplaceChild("tail2",
            CubeListBuilder.create().texOffs(41, 28).addBox(-1.5F, -1.0F, 0.0F, 3.0F, 2.0F, 5.0F), PartPose.offset(0.0F, 0.0F, 4.6F));
        tail2.addOrReplaceChild("tail3",
            CubeListBuilder.create().texOffs(0, 37).addBox(-1.0F, -0.75F, 0.0F, 2.0F, 1.5F, 4.0F), PartPose.offset(0.0F, 0.0F, 4.6F));
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(NutriaEntity e, float ls, float la, float age, float yaw, float pitch) {
        this.root.getAllParts().forEach(ModelPart::resetPose);
        int role = e.role();
        ssj.visible = false;
        glasses.visible = role == 0;
        scarf.visible = role != 1;
        kerchief.visible = role == 1;
        flower.visible = role == 1;

        float partial = age - e.tickCount;
        float s = Mth.lerp(partial, e.uprightO, e.upright);
        s = s * s * (3.0F - 2.0F * s);
        float l = Mth.lerp(partial, e.lieO, e.lie);
        l = l * l * (3.0F - 2.0F * l);
        s *= 1.0F - l;
        float w = Math.min(la, 1.0F) * (1.0F - s);
        float c = Mth.cos(ls * 0.9F);

        // cuerpo: se incorpora desde las caderas
        body.y += 2.0F * s + Math.abs(Mth.sin(ls * 0.9F)) * -0.5F * w;
        body.xRot = -1.0F * s + Mth.sin(age * 0.08F) * 0.025F * s;
        neck.xRot = 0.55F * s + c * 0.06F * w;
        // cabeza siempre nivelada, mirando al jugador
        head.xRot = 0.45F * s + pitch * Mth.DEG_TO_RAD * 0.7F;
        head.yRot = yaw * Mth.DEG_TO_RAD * 0.8F;
        neck.yRot = yaw * Mth.DEG_TO_RAD * 0.15F;

        // patas delanteras: andan o se juntan delante del pecho
        armR.xRot = c * 1.0F * w + 0.75F * s;
        armL.xRot = -c * 1.0F * w + 0.75F * s;
        armR.zRot = -0.18F * s;
        armL.zRot = 0.18F * s;
        // trabajar (echar lena, remover la olla, amasar, dar algo): la pata derecha sube y baja, y el cuerpo acompana
        if (this.attackTime > 0.0F) {
            float k = Mth.sin(this.attackTime * Mth.PI);
            armR.xRot -= 1.5F * k;
            armL.xRot -= 0.5F * k;
            body.xRot += 0.18F * k;
        }
        // traseras: andan o se doblan hacia delante (sentada)
        legR.y += 2.5F * s;
        legL.y += 2.5F * s;
        legR.xRot = -c * 1.0F * w - 1.35F * s;
        legL.xRot = c * 1.0F * w - 1.35F * s;

        // cola: cuelga andando, se apoya en el suelo sentada, y se mece
        tail.y += 3.5F * s;
        tail.xRot = -0.35F - 0.2F * s;
        tail2.xRot = 0.15F + 0.2F * s;
        tail3.xRot = 0.2F;
        tail.yRot = Mth.sin(age * 0.12F) * 0.12F + c * 0.3F * w;
        tail2.yRot = Mth.sin(age * 0.12F - 0.8F) * 0.16F;
        tail3.yRot = Mth.sin(age * 0.12F - 1.6F) * 0.2F;

        // hablar: la mandibula se abre a golpes y la cabeza acompana
        if (e.isTalking()) {
            jaw.xRot = 0.12F + 0.32F * Math.abs(Mth.sin(age * 0.95F));
            head.zRot = Mth.sin(age * 0.35F) * 0.07F;
            head.xRot += Mth.sin(age * 0.5F) * 0.05F;
        }
        // tumbada: barriga al suelo, manitas delante, patas estiradas atras, cabeza apoyada de lado y la cola enroscada
        if (l > 0.0F) {
            float breath = Mth.sin(age * 0.07F) * 0.12F;
            body.y += 3.6F * l + breath * l;
            neck.xRot = Mth.lerp(l, neck.xRot, 0.55F);
            neck.yRot = Mth.lerp(l, neck.yRot, 0.25F);
            head.xRot = Mth.lerp(l, head.xRot, -0.1F);
            head.yRot = Mth.lerp(l, head.yRot, 0.3F);
            head.zRot = Mth.lerp(l, head.zRot, 0.3F);
            armR.xRot = Mth.lerp(l, armR.xRot, -1.35F);
            armL.xRot = Mth.lerp(l, armL.xRot, -1.35F);
            legR.y += 3.0F * l;
            legL.y += 3.0F * l;
            legR.xRot = Mth.lerp(l, legR.xRot, 1.35F);
            legL.xRot = Mth.lerp(l, legL.xRot, 1.35F);
            tail.y += 5.0F * l;
            tail.xRot = Mth.lerp(l, tail.xRot, 0.0F);
            tail2.xRot = Mth.lerp(l, tail2.xRot, 0.0F);
            tail3.xRot = Mth.lerp(l, tail3.xRot, 0.0F);
            tail.yRot = Mth.lerp(l, tail.yRot, 0.7F);
            tail2.yRot = Mth.lerp(l, tail2.yRot, 0.9F + breath);
            tail3.yRot = Mth.lerp(l, tail3.yRot, 1.0F);
        }
        lids.visible = e.isAsleep() && l > 0.5F;
        // orejas que se mueven de vez en cuando
        float twitch = (e.tickCount + e.getId() * 37) % 90 < 4 ? 0.35F : 0.0F;
        earR.zRot = -twitch;
        earL.zRot = twitch * 0.5F;
    }
}
