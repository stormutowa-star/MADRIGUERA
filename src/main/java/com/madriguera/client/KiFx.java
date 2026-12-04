package com.madriguera.client;

import com.madriguera.MadrigueraMod;
import com.madriguera.Reg;
import com.madriguera.entity.BigotesEntity;
import com.madriguera.entity.NutriaEntity;
import com.madriguera.story.Net;
import com.madriguera.story.Phase;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import org.joml.Matrix4f;

/**
 * El ki del capitulo final (cliente): los rayos (ondas y el choque, que manda el servidor con Net.beam), el aura del abuelo y
 * la tuya mientras estas transformado (el aura de DMZ), la cupula de luz donde duerme Pipo, las tres esferas que suben y
 * Nacar, el dragon de las mareas (no es entidad: se dibuja aqui, como el Ahogado), y en pantalla el destello y el borde
 * dorado de la ira.
 */
@EventBusSubscriber(modid = MadrigueraMod.MODID, value = Dist.CLIENT)
public final class KiFx {
    // rayos vivos (struct-of-arrays): extremos, ancho, de quien, vida que queda y vida total
    private static final List<Vec3> BEAM_A = new ArrayList<>(), BEAM_B = new ArrayList<>();
    private static final List<float[]> BEAM_INFO = new ArrayList<>(); // {ancho, jugador (1/0), vida, vida total}
    private static final RandomSource R = RandomSource.create();
    private static final ResourceLocation NACAR_TEX = Reg.id("textures/entity/nacar.png"), NACAR_GLOW = Reg.id("textures/entity/nacar_brillo.png");
    private static float flash, flashO;
    /** La onda te ha tirado al suelo (tumbado) hasta que te transformas. */
    static boolean downed;
    /** Tick (de este reloj) en que empezo la ira: las puntas del pelo crecen desde ahi (RageLayer). */
    private static int rageSince = -1000;
    /** La esfera que rompe el mundo, al soltarla: desde donde cae, su radio y ticks desde que la solto (-1 = no). */
    private static Vec3 dropFrom;
    private static float dropR;
    private static int dropT = -1;
    private static int age;
    /** Nacar: donde, desde que tick de su escena, si se esta yendo (ticks) y hasta cuando mueve la boca. */
    private static BlockPos dragonAt;
    private static int dragonT, dragonOut = -1, mouthUntil;
    private static ModelPart nacar;
    // cuando aparece el agua (cuerpo) y cuando esta entero, en ticks de la escena (Script: DRAGON 300 y 560)
    private static final int FORM_START = 300, FORM_END = 560, SEGMENTS = 90;

    private KiFx() {
    }

    // ================================================================== red

    public static void onBeam(Vec3 a, Vec3 b, float width, boolean player, int life) {
        BEAM_A.add(a);
        BEAM_B.add(b);
        BEAM_INFO.add(new float[]{width, player ? 1.0F : 0.0F, life, life});
    }

    public static void onSpot(int kind, BlockPos pos, int t) {
        if (kind == Net.SPOT_DRAGON) {
            dragonAt = pos;
            dragonT = t;
            dragonOut = -1;
        }
    }

    static void onPhase(int ph) {
        if (ph != Phase.DRAGON) {
            dragonAt = null;
        }
        if (ph != Phase.REVEAL && ph != Phase.RAGE) {
            downed = false;
        }
        if (ph != Phase.REVEAL) {
            dropT = -1;
        }
    }

    /** Suelta la esfera: cae desde donde la tenia hasta el suelo (unos 24 bloques) en 16 ticks. */
    static void drop() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        for (Entity en : mc.level.entitiesForRendering()) {
            if (en instanceof BigotesEntity b) {
                dropR = bombRadius(b, 0.0F);
                dropFrom = bombCenter(b, en.position(), dropR);
                dropT = 0;
            }
        }
    }

    /** La esfera que crece entre sus manos mientras las tiene al cielo (unos 10 s hasta su tamano: mas grande que la torre). */
    private static float bombRadius(BigotesEntity b, float pt) {
        return 0.6F + 6.4F * Mth.clamp((b.tickCount - b.actSince + pt) / 200.0F, 0.0F, 1.0F);
    }

    private static Vec3 bombCenter(BigotesEntity b, Vec3 feet, float r) {
        return feet.add(0.0, 3.6 + r, 0.0);
    }

    static void rageStarted() {
        rageSince = age;
    }

    static int rageAge() {
        return age - rageSince;
    }

    static void flash(float k) {
        flash = Math.max(flash, k);
    }

    static void dragonLeaves() {
        if (dragonAt != null && dragonOut < 0) {
            dragonOut = 0;
        }
    }

    // ================================================================== tick

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.END || mc.isPaused()) {
            return;
        }
        ClientLevel level = mc.level;
        if (level == null) {
            BEAM_A.clear();
            BEAM_B.clear();
            BEAM_INFO.clear();
            dragonAt = null;
            return;
        }
        age++;
        if (mc.player != null) {
            // tumbado en la ceniza (como al ir a gatas): no te levantas hasta la ira
            mc.player.setForcedPose(downed ? net.minecraft.world.entity.Pose.SWIMMING : null);
        }
        if (dropT >= 0 && ++dropT > 60) {
            dropT = -1;
        }
        flashO = flash;
        flash *= 0.88F;
        for (int i = BEAM_INFO.size() - 1; i >= 0; i--) {
            if (--BEAM_INFO.get(i)[2] <= 0) {
                BEAM_A.remove(i);
                BEAM_B.remove(i);
                BEAM_INFO.remove(i);
            }
        }
        if (dragonAt == null) {
            return;
        }
        dragonT++;
        Vec3 c = Vec3.atCenterOf(dragonAt);
        if (dragonOut >= 0 && ++dragonOut > 70) {
            dragonAt = null;
            return;
        }
        // el agua sube de las grietas y se retuerce hacia el cielo mientras toma forma; al irse, llueve
        if (dragonT > FORM_START - 40 && dragonT < FORM_END) {
            for (int i = 0; i < 6; i++) {
                double a = R.nextDouble() * Math.PI * 2, r = 4 + R.nextDouble() * 6;
                level.addParticle(ParticleTypes.SPLASH, c.x + Math.cos(a) * r, c.y - 15.5, c.z + Math.sin(a) * r, 0.0, 0.5, 0.0);
                level.addParticle(ParticleTypes.BUBBLE_COLUMN_UP, c.x + Math.cos(a) * r, c.y - 15.0 + R.nextDouble() * 12, c.z + Math.sin(a) * r, 0, 0.2, 0);
            }
        }
        if (dragonOut >= 0) {
            for (int i = 0; i < 30; i++) {
                level.addParticle(ParticleTypes.FALLING_WATER, c.x + R.nextGaussian() * 9, c.y + R.nextDouble() * 8 - 4, c.z + R.nextGaussian() * 9, 0, 0, 0);
            }
            for (int i = 0; i < 6; i++) {
                level.addParticle(ParticleTypes.SPLASH, c.x + R.nextGaussian() * 8, c.y + R.nextGaussian() * 6, c.z + R.nextGaussian() * 8, 0, 0.1, 0);
            }
        }
    }

    /** Cuando habla Nacar, mueve la boca (sus lineas llegan por el chat como las de todos). */
    @SuppressWarnings("removal") // shortcut: Forge 52 aun no tiene sustituto para los mensajes de sistema; revisar al cambiar de Forge
    @SubscribeEvent
    public static void onChat(ClientChatReceivedEvent.System e) {
        String s = e.getMessage().getString();
        if (dragonAt != null && s.startsWith("Nácar")) {
            mouthUntil = age + Mth.clamp(s.length() * 2, 30, 110);
        }
    }

    // ================================================================== dibujo

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent e) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }
        float pt = e.getPartialTick();
        Vec3 cam = e.getCamera().getPosition();
        if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            if (dragonAt != null) {
                drawDragon(mc.renderBuffers().bufferSource(), cam, dragonT + pt);
            }
            return;
        }
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        VertexConsumer vc = buf.getBuffer(RenderType.lightning());
        Matrix4f m = new Matrix4f();
        float tt = age + pt;
        for (int i = 0; i < BEAM_INFO.size(); i++) {
            float[] in = BEAM_INFO.get(i);
            float k = Mth.clamp((in[2] - pt) / Math.min(in[3], 6.0F), 0.0F, 1.0F), w = in[0] * k;
            Vec3 a = BEAM_A.get(i).subtract(cam), b = BEAM_B.get(i).subtract(cam);
            boolean you = in[1] > 0.5F;
            float[] mid = you ? new float[]{0.55F, 0.85F, 1.0F} : new float[]{1.0F, 0.85F, 0.3F};
            float[] out = you ? new float[]{0.25F, 0.5F, 1.0F} : new float[]{1.0F, 0.6F, 0.08F};
            Cinematic.beam(vc, m, a, b, w * 0.35F, 1.0F, 1.0F, you ? 1.0F : 0.85F, 0.95F, tt, 0.0F);
            Cinematic.beam(vc, m, a, b, w * 0.7F, mid[0], mid[1], mid[2], 0.55F, tt, 0.06F);
            Cinematic.beam(vc, m, a, b, w * 1.05F, out[0], out[1], out[2], 0.3F, tt, 0.1F);
            Cinematic.beam(vc, m, a, b, w * 1.6F, out[0] * 0.6F, out[1] * 0.6F, out[2], 0.14F, tt, 0.14F);
            float hr = w * (1.5F + 0.2F * Mth.sin(tt * 1.9F));
            Cinematic.sphere(vc, m, b, hr * 0.5F, 1.0F, 1.0F, 1.0F, 0.9F);
            Cinematic.sphere(vc, m, b, hr, mid[0], mid[1], mid[2], 0.45F);
        }
        // tu ki mientras cargas una onda (tecla del ki): una bola azul en las manos que crece
        if (KiKeys.charge >= 3 && mc.player != null) {
            Vec3 look = mc.player.getViewVector(pt), right = look.cross(new Vec3(0, 1, 0));
            right = right.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : right.normalize();
            Vec3 hands = mc.player.getEyePosition(pt).add(look.scale(0.75)).add(0.0, -0.45, 0.0).add(right.scale(0.28)).subtract(cam);
            float r = 0.06F + 0.3F * Mth.clamp((KiKeys.charge + pt) / 60.0F, 0.0F, 1.0F) * (1.0F + 0.08F * Mth.sin(tt * 1.7F));
            Cinematic.sphere(vc, m, hands, r * 0.55F, 1.0F, 1.0F, 1.0F, 0.95F);
            Cinematic.sphere(vc, m, hands, r, 0.55F, 0.85F, 1.0F, 0.5F);
            Cinematic.sphere(vc, m, hands, r * 1.6F, 0.2F, 0.45F, 1.0F, 0.2F);
        }
        int ph = FxDirector.phase;
        // la esfera que rompe el mundo: crece entre sus manos al cielo; al soltarla cae y, al tocar el suelo, estalla
        if (ph == Phase.REVEAL && dropT < 0) {
            for (Entity en : level.entitiesForRendering()) {
                if (en instanceof BigotesEntity b && b.act() == BigotesEntity.RAISE) {
                    float r = bombRadius(b, pt);
                    bomb(vc, m, bombCenter(b, b.getPosition(pt), r).subtract(cam), r, tt, 1.0F);
                }
            }
        } else if (dropT >= 0 && dropFrom != null) {
            float k = (dropT + pt) / 16.0F;
            if (k < 1.0F) {
                bomb(vc, m, dropFrom.add(0.0, -24.0 * k * k, 0.0).subtract(cam), dropR, tt, 1.0F);
            } else {
                float boom = (dropT + pt - 16.0F) / 30.0F; // la onda: se hincha y se apaga
                if (boom < 1.0F) {
                    bomb(vc, m, dropFrom.add(0.0, -24.0, 0.0).subtract(cam), dropR + boom * 40.0F, tt, 1.0F - boom);
                }
            }
        }
        // Pipo duerme en una cupula de luz dorada hasta que el abuelo se va
        if (ph >= Phase.NORTH6 && ph <= Phase.FALL) {
            for (Entity en : level.entitiesForRendering()) {
                if (en instanceof NutriaEntity n && n.role() == 2 && n.lying() == 2 && n.distanceToSqr(cam) < 96 * 96) {
                    Vec3 c = n.getPosition(pt).add(0.0, 0.3, 0.0).subtract(cam);
                    float pulse = 1.0F + 0.04F * Mth.sin(tt * 0.15F);
                    Cinematic.sphere(vc, m, c, 1.15F * pulse, 1.0F, 0.8F, 0.25F, 0.16F);
                    Cinematic.sphere(vc, m, c, 0.95F * pulse, 1.0F, 0.95F, 0.6F, 0.08F);
                }
            }
        }
        // las tres esferas: suben, giran y, cuando Nacar se va, salen disparadas cada una por un lado
        if (dragonAt != null) {
            Vec3 c = Vec3.atCenterOf(dragonAt).subtract(cam);
            float d = dragonT + pt, rise = Mth.clamp(d / 200.0F, 0.0F, 1.0F);
            float away = dragonOut < 0 ? 0.0F : (dragonOut + pt) / 40.0F;
            if (away < 1.0F) {
                for (int i = 0; i < 3; i++) {
                    double ang = d * 0.05 + i * Math.PI * 2 / 3;
                    double r = 1.6 + away * 40.0;
                    Vec3 s = c.add(Math.cos(ang) * r, -10.0 + 8.0 * rise * rise * (3 - 2 * rise) + away * 12.0, Math.sin(ang) * r);
                    Cinematic.sphere(vc, m, s, 0.32F, 1.0F, 0.97F, 0.92F, 0.95F);
                    Cinematic.sphere(vc, m, s, 0.5F, 0.4F, 1.0F, 0.9F, 0.35F);
                }
            }
        }
        buf.endBatch(RenderType.lightning());
        // auras: la del abuelo (dorada) y la tuya mientras dura la ira
        for (Entity en : level.entitiesForRendering()) {
            if (en instanceof BigotesEntity b && b.form() != BigotesEntity.DOWN) {
                boolean big = b.form() == BigotesEntity.TRUE;
                float flare = b.act() == BigotesEntity.CHARGE || b.act() == BigotesEntity.BEAM || b.act() == BigotesEntity.RAISE ? 1.25F : 1.0F;
                DmzAura.draw(e.getCamera(), b.getPosition(pt), (big ? 2.5F : 1.0F) * flare, big ? 3.2F : 0.9F, DmzAura.SSJ, 1.0F,
                    tt * 0.5F * flare, tt);
            } else if (FxDirector.rage && en instanceof AbstractClientPlayer p && !p.isSpectator()) {
                DmzAura.draw(e.getCamera(), p.getPosition(pt), 1.45F, 1.8F, DmzAura.SSJ, 0.9F, tt * 0.6F, tt);
            }
        }
    }

    /** La esfera de ki dorada: nucleo blanco, capas doradas que tiemblan. */
    private static void bomb(VertexConsumer vc, Matrix4f m, Vec3 c, float r, float tt, float a) {
        float w = 1.0F + 0.04F * Mth.sin(tt * 1.3F);
        Cinematic.sphere(vc, m, c, r * 0.55F * w, 1.0F, 1.0F, 0.95F, 0.9F * a);
        Cinematic.sphere(vc, m, c, r * 0.8F * w, 1.0F, 0.88F, 0.35F, 0.55F * a);
        Cinematic.sphere(vc, m, c, r * w, 1.0F, 0.7F, 0.1F, 0.3F * a);
        Cinematic.sphere(vc, m, c, r * 1.35F, 1.0F, 0.55F, 0.05F, 0.12F * a);
    }

    // ================================================================== Nacar

    /**
     * Nacar, el dragon de las mareas: un cuerpo de nacar y espuma que sube enroscado desde el suelo (90 tramos a lo largo de
     * una espiral que respira), aletas en el lomo, y la cabeza (craneo, hocico, mandibula que se mueve al hablar, cuernos de
     * coral, crin de espuma y bigotes largos) mirandote. Se forma de la cola a la cabeza; al irse, se encoge y llueve.
     */
    private static void drawDragon(MultiBufferSource.BufferSource buf, Vec3 cam, float d) {
        if (nacar == null) {
            nacar = nacarLayer().bakeRoot();
        }
        float grow = Mth.clamp((d - FORM_START) / (FORM_END - FORM_START), 0.0F, 1.0F);
        float shrink = dragonOut < 0 ? 1.0F : 1.0F - Mth.clamp(dragonOut / 60.0F, 0.0F, 1.0F);
        if (grow <= 0.0F || shrink <= 0.0F) {
            return;
        }
        Vec3 c = Vec3.atCenterOf(dragonAt);
        RenderType body = RenderType.entityCutoutNoCull(NACAR_TEX), glow = RenderType.eyes(NACAR_GLOW);
        VertexConsumer vb = buf.getBuffer(body);
        ModelPart seg = nacar.getChild("seg"), fin = nacar.getChild("fin"), head = nacar.getChild("head");
        int light = LightTexture.FULL_BRIGHT;
        for (int i = SEGMENTS - 1; i >= 1; i--) {
            float s = i / (float) (SEGMENTS - 1);
            if (1.0F - s > grow * 1.02F) {
                continue; // aun no ha subido hasta aqui
            }
            Vec3 p = spine(c, s, d), q = spine(c, s - 1.0F / (SEGMENTS - 1), d);
            Vec3 tan = q.subtract(p);
            double len = tan.length();
            tan = tan.scale(1.0 / Math.max(1.0E-4, len));
            float w = (2.4F * (1.0F - 0.7F * s) + 0.1F * Mth.sin(d * 0.2F + i)) * shrink;
            PoseStack ps = new PoseStack();
            ps.translate(p.x - cam.x, p.y - cam.y, p.z - cam.z);
            ps.mulPose(Axis.YP.rotation((float) Math.atan2(tan.x, tan.z)));
            ps.mulPose(Axis.XP.rotation((float) -Math.asin(Mth.clamp(tan.y, -1.0, 1.0))));
            ps.pushPose();
            ps.scale(w, w, (float) Math.max(w, len * 1.2) * shrink);
            seg.render(ps, vb, light, OverlayTexture.NO_OVERLAY);
            ps.popPose();
            if (i % 5 == 0) {
                ps.scale(w * 0.7F, w * 0.7F, w * 0.7F);
                fin.render(ps, vb, light, OverlayTexture.NO_OVERLAY);
            }
        }
        if (grow >= 0.98F) {
            Vec3 h = spine(c, 0.0F, d);
            Minecraft mc = Minecraft.getInstance();
            Vec3 you = mc.player != null ? mc.player.getEyePosition() : h.add(0, -10, 10);
            Vec3 v = you.subtract(h);
            PoseStack ps = new PoseStack();
            ps.translate(h.x - cam.x, h.y - cam.y, h.z - cam.z);
            ps.mulPose(Axis.YP.rotation((float) Math.atan2(v.x, v.z) + Mth.PI));
            ps.mulPose(Axis.XP.rotation(-0.35F + Mth.sin(d * 0.05F) * 0.05F));
            float k = 3.0F * shrink;
            ps.scale(k, k, k);
            ps.scale(-1.0F, -1.0F, 1.0F);
            ModelPart jaw = head.getChild("snout").getChild("jaw");
            jaw.xRot = age < mouthUntil ? 0.25F + 0.25F * Math.abs(Mth.sin(d * 0.6F)) : 0.05F;
            for (int i = 0; head.hasChild("whisker" + i); i++) {
                head.getChild("whisker" + i).yRot = (i % 2 == 0 ? 1 : -1) * (0.5F + 0.12F * Mth.sin(d * 0.07F + i));
                head.getChild("whisker" + i).xRot = 0.2F + 0.15F * Mth.sin(d * 0.05F + i * 1.3F);
            }
            head.render(ps, vb, light, OverlayTexture.NO_OVERLAY);
            buf.endBatch(body);
            head.render(ps, buf.getBuffer(glow), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            buf.endBatch(glow);
        } else {
            buf.endBatch(body);
        }
    }

    /** Un punto de la espina (s = 0 la cabeza, 1 la punta de la cola) en este instante: una espiral que sube y respira. */
    private static Vec3 spine(Vec3 c, float s, float d) {
        double th = Math.PI * 2 * 1.6 * s + d * 0.012;
        double r = 7.0 + 2.5 * s;
        double y = 3.0 - 19.0 * s + Math.sin(d * 0.06 - s * 14.0) * 0.7;
        return c.add(Math.cos(th) * r, y, Math.sin(th) * r);
    }

    /** Las piezas de Nacar (UV en nacar.png, 128x128; tools/gen_assets.py, nacar()). */
    static LayerDefinition nacarLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        // los tramos y las aletas se dibujan sin dar la vuelta al modelo: +Y es arriba (la aleta va sobre el lomo)
        root.addOrReplaceChild("seg", CubeListBuilder.create().texOffs(0, 0).addBox(-8.0F, -8.0F, -8.0F, 16.0F, 16.0F, 16.0F), PartPose.ZERO);
        root.addOrReplaceChild("fin", CubeListBuilder.create().texOffs(0, 32).addBox(-0.5F, 6.0F, -6.0F, 1.0F, 16.0F, 12.0F), PartPose.ZERO);
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 64).addBox(-7.0F, -6.0F, -9.0F, 14.0F, 12.0F, 18.0F)
            .texOffs(100, 0).addBox(-6.5F, -3.5F, -9.3F, 3.0F, 2.0F, 1.0F).texOffs(100, 0).addBox(3.5F, -3.5F, -9.3F, 3.0F, 2.0F, 1.0F), PartPose.ZERO);
        PartDefinition snout = head.addOrReplaceChild("snout", CubeListBuilder.create().texOffs(64, 64).addBox(-5.0F, -4.0F, -16.0F, 10.0F, 8.0F, 16.0F),
            PartPose.offset(0.0F, 1.0F, -8.0F));
        snout.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(64, 88).addBox(-4.5F, 0.0F, -15.0F, 9.0F, 3.0F, 15.0F),
            PartPose.offset(0.0F, 4.0F, 0.0F));
        // cuernos de coral: dos ramas por lado, hacia atras y hacia fuera
        float[][] horns = {{-5.0F, -6.0F, 2.0F, 0.55F, -0.45F}, {5.0F, -6.0F, 2.0F, 0.55F, 0.45F}, {-3.5F, -6.0F, 5.0F, 0.9F, -0.2F},
            {3.5F, -6.0F, 5.0F, 0.9F, 0.2F}};
        for (int i = 0; i < horns.length; i++) {
            float[] h = horns[i];
            head.addOrReplaceChild("horn" + i, CubeListBuilder.create().texOffs(0, 96).addBox(-1.5F, -1.5F, 0.0F, 3.0F, 3.0F, 14.0F),
                PartPose.offsetAndRotation(h[0], h[1], h[2], h[3], h[4], 0.0F));
        }
        // bigotes largos que flotan (los anima drawDragon)
        float[][] wh = {{-4.5F, 1.0F, -22.0F}, {4.5F, 1.0F, -22.0F}};
        for (int i = 0; i < wh.length; i++) {
            head.addOrReplaceChild("whisker" + i, CubeListBuilder.create().texOffs(40, 96).addBox(-0.5F, -0.5F, 0.0F, 1.0F, 1.0F, 24.0F),
                PartPose.offset(wh[i][0], wh[i][1], wh[i][2]));
        }
        // la crin de espuma: el mismo pelaje erizado que el abuelo, pero blanco y largo
        float[][] mane = new float[18][];
        for (int i = 0; i < mane.length; i++) {
            float side = i % 2 == 0 ? -1 : 1, row = i / 2;
            mane[i] = new float[]{side * (2.0F + row * 0.55F), -5.8F + row * 0.9F, 2.0F + row * 0.8F, -1.0F - row * 0.06F, side * (0.4F + row * 0.1F),
                5.0F + NutriaModel.jit(i, 9) * 1.5F, 2.0F};
        }
        NutriaModel.fur(head, mane);
        return LayerDefinition.create(mesh, 128, 128);
    }

    // ================================================================== pantalla

    /** Capa del HUD (ClientSetup): el destello blanco y, mientras dura la ira, un borde dorado que late. */
    static void hud(GuiGraphics g, DeltaTracker dt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui && flash < 0.01F) {
            return;
        }
        int w = g.guiWidth(), h = g.guiHeight();
        if (FxDirector.rage && mc.player != null && !mc.player.isSpectator()) {
            float pulse = 0.5F + 0.5F * Mth.sin((age + dt.getGameTimeDeltaPartialTick(false)) * 0.12F);
            int a = (int) (60 + 40 * pulse), band = h / 5;
            g.fillGradient(0, 0, w, band, a << 24 | 0xFFC21A, 0x00FFC21A);
            g.fillGradient(0, h - band, w, h, 0x00FFC21A, a << 24 | 0xFFC21A);
        }
        float f = Mth.lerp(dt.getGameTimeDeltaPartialTick(false), flashO, flash);
        if (f > 0.01F) {
            g.fill(0, 0, w, h, ((int) (Math.min(1.0F, f) * 255) << 24) | 0xFFFFFF);
        }
    }
}
