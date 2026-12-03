package com.madriguera.client;

import com.madriguera.MadrigueraMod;
import com.madriguera.Reg;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import java.io.IOException;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;
import org.joml.Matrix4f;

/**
 * El aura de DragonMineZ, tal cual: su shader "aura" (bandas de color segun la intensidad de la textura y fundido entre
 * fotogramas), sus texturas originales (kakarot_aura = 4 fotogramas, sparking_effects encima, kakarot_cross cuando se mira
 * desde muy arriba o muy abajo) y la misma colocacion que su AuraRenderer en modo 2D: un cartel que gira sobre el eje
 * vertical hacia la camara, se inclina un poco al mirarlo desde abajo y se funde con la cruz en el suelo si la vista es empinada.
 * Ficheros en tools/dmz (GitHub de DragonMineZ, GPL-3.0).
 */
@EventBusSubscriber(modid = MadrigueraMod.MODID, bus = Bus.MOD, value = Dist.CLIENT)
public final class DmzAura {
    static ShaderInstance shader;
    private static VertexBuffer quad, ground;
    private static final ResourceLocation MAIN = Reg.id("textures/entity/aura/kakarot_aura.png");
    private static final ResourceLocation SPARK = Reg.id("textures/entity/aura/sparking_effects.png");
    private static final ResourceLocation CROSS = Reg.id("textures/entity/aura/kakarot_cross.png");
    /** Super saiyajin en DMZ: auraColor #FFD700. */
    static final float[] SSJ = {1.0F, 0xD7 / 255.0F, 0.0F};
    /** El ki antes de transformarse: blanco azulado. */
    static final float[] BASE = {0.82F, 0.9F, 1.0F};

    private DmzAura() {
    }

    @SubscribeEvent
    public static void shaders(RegisterShadersEvent e) throws IOException {
        e.registerShader(new ShaderInstance(e.getResourceProvider(), Reg.id("aura"), DefaultVertexFormat.POSITION_TEX), s -> shader = s);
    }

    /** Las dos mallas de DMZ (AuraMeshFactory.getBillboardQuad / getGroundQuad). */
    private static VertexBuffer mesh(boolean flat) {
        VertexBuffer vb = new VertexBuffer(VertexBuffer.Usage.STATIC);
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        if (flat) {
            b.addVertex(-1.0F, 0.0F, -1.0F).setUv(0.0F, 0.0F);
            b.addVertex(-1.0F, 0.0F, 1.0F).setUv(0.0F, 1.0F);
            b.addVertex(1.0F, 0.0F, 1.0F).setUv(1.0F, 1.0F);
            b.addVertex(1.0F, 0.0F, -1.0F).setUv(1.0F, 0.0F);
        } else {
            b.addVertex(-1.0F, -1.0F, 0.0F).setUv(0.0F, 1.0F);
            b.addVertex(1.0F, -1.0F, 0.0F).setUv(1.0F, 1.0F);
            b.addVertex(1.0F, 1.0F, 0.0F).setUv(1.0F, 0.0F);
            b.addVertex(-1.0F, 1.0F, 0.0F).setUv(0.0F, 0.0F);
        }
        vb.bind();
        vb.upload(b.buildOrThrow());
        VertexBuffer.unbind();
        return vb;
    }

    /** DMZ applyAuraColors: nucleo casi blanco y tres bandas del color del aura cada vez mas transparentes. */
    private static void colors(float[] c) {
        shader.safeGetUniform("color1").set(Mth.lerp(0.55F, c[0], 1.0F), Mth.lerp(0.55F, c[1], 1.0F), Mth.lerp(0.55F, c[2], 1.0F), 1.0F);
        shader.safeGetUniform("color2").set(c[0] * 1.75F, c[1] * 1.75F, c[2] * 1.75F, 1.0F);
        shader.safeGetUniform("color3").set(c[0] * 1.45F, c[1] * 1.45F, c[2] * 1.45F, 0.95F);
        shader.safeGetUniform("color4").set(c[0] * 1.1F, c[1] * 1.1F, c[2] * 1.1F, 0.8F);
    }

    /** DMZ cameraTilt: el cartel se inclina hacia la camara, pero cada vez menos a partir de 40 grados. */
    private static float tilt(Vec3 up, Vec3 facing) {
        double len = facing.length();
        if (len < 1.0E-6) {
            return 0.0F;
        }
        double elev = Math.asin(Mth.clamp(facing.dot(up) / len, -1.0, 1.0));
        double limit = Math.toRadians(40.0);
        return (float) (elev - limit * Math.tanh(elev / limit));
    }

    /** DMZ applyAxisBillboard: base (derecha, arriba inclinado, hacia la camara) alrededor del eje 'up'. */
    private static boolean billboard(PoseStack ps, Camera cam, Vec3 up, Vec3 facing, float tilt, double pivot) {
        Vec3 fwd = facing.subtract(up.scale(facing.dot(up)));
        if (fwd.lengthSqr() < 1.0E-6) {
            Vec3 camUp = new Vec3(cam.getUpVector());
            fwd = camUp.subtract(up.scale(camUp.dot(up)));
            if (facing.dot(up) > 0.0) {
                fwd = fwd.scale(-1.0);
            }
        }
        if (fwd.lengthSqr() < 1.0E-6) {
            return false;
        }
        fwd = fwd.normalize();
        Vec3 right = up.cross(fwd).normalize();
        Vec3 cardUp = up;
        if (tilt != 0.0F) {
            double cos = Math.cos(tilt), sin = Math.sin(tilt);
            cardUp = up.scale(cos).subtract(fwd.scale(sin));
            fwd = fwd.scale(cos).add(up.scale(sin));
        }
        ps.translate(up.x * pivot, up.y * pivot, up.z * pivot);
        ps.last().pose().mul(new Matrix4f(
            (float) right.x, (float) right.y, (float) right.z, 0.0F,
            (float) cardUp.x, (float) cardUp.y, (float) cardUp.z, 0.0F,
            (float) fwd.x, (float) fwd.y, (float) fwd.z, 0.0F,
            0.0F, 0.0F, 0.0F, 1.0F));
        ps.translate(0.0, -pivot, 0.0);
        return true;
    }

    private static void drawMesh(VertexBuffer m, Matrix4f model, Matrix4f proj, ResourceLocation tex, float alpha) {
        shader.safeGetUniform("modelMatrix").set(model);
        shader.safeGetUniform("alp1").set(alpha);
        RenderSystem.setShaderTexture(0, tex);
        m.bind();
        m.drawWithShader(model, proj, shader);
    }

    /**
     * Dibuja un aura con los pies en 'feet'. size = la escala de DMZ (auraScale x 2,2: medio alto del cartel), height = alto de
     * quien la lleva (pivote de la inclinacion), phase = fase de la animacion (DMZ: ticks x 0,5), time = ticks (pulso del sparking).
     * Llamar en RenderLevelStageEvent (despues de lo translucido): usa la matriz de vista que haya en RenderSystem.
     */
    static void draw(Camera cam, Vec3 feet, float size, float height, float[] rgb, float alpha, float phase, float time) {
        if (shader == null || alpha <= 0.001F) {
            return;
        }
        if (quad == null) {
            quad = mesh(false);
            ground = mesh(true);
        }
        Vec3 camPos = cam.getPosition();
        Vec3 up = new Vec3(0.0, 1.0, 0.0);
        double baseLift = 0.05;
        Vec3 centre = feet.subtract(camPos).add(0.0, baseLift + 0.7 * size, 0.0);
        double cd = centre.length();
        Vec3 look = new Vec3(cam.getLookVector());
        float cross = 0.0F, squash = 1.0F;
        if (cd > 1.0E-4) {
            float elev = (float) Math.toDegrees(Math.asin(Mth.clamp(Math.abs(centre.y / cd), 0.0, 1.0)));
            elev = Math.max(elev, (float) Math.toDegrees(Math.asin(Mth.clamp(Math.abs(look.y), 0.0, 1.0))));
            if (elev > 45.0F) {
                float k = (elev - 45.0F) / 45.0F;
                cross = Mth.clamp(k * k, 0.0F, 1.0F);
                squash = 1.0F - cross * 0.5F;
            }
        }
        float fadeStart = Mth.clamp(size * 0.9F, 1.2F, 2.2F), fadeEnd = fadeStart * 0.4F;
        alpha *= (float) Mth.clamp((cd - fadeEnd) / (fadeStart - fadeEnd), 0.0, 1.0);
        if (alpha <= 0.001F) {
            return;
        }
        Matrix4f proj = RenderSystem.getProjectionMatrix();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(515);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        shader.safeGetUniform("speed").set(phase);
        shader.safeGetUniform("bloomMode").set(0.0F);
        colors(rgb);
        if (cross < 1.0F) {
            PoseStack ps = new PoseStack();
            ps.last().pose().set(RenderSystem.getModelViewMatrix());
            ps.translate(feet.x - camPos.x, feet.y - camPos.y + baseLift, feet.z - camPos.z);
            Vec3 facing = look.scale(-1.0);
            float tl = tilt(up, facing);
            if (billboard(ps, cam, up, facing, tl, tl < 0.0F ? height : 0.0)) {
                ps.scale(size, size * squash, size);
                ps.translate(0.0, 0.7, 0.0);
                drawMesh(quad, ps.last().pose(), proj, MAIN, (1.0F - cross) * alpha);
                float pulse = 1.0F + Mth.sin(time * 0.2F) * 0.05F;
                ps.scale(0.8F * pulse, 0.65F * pulse, 0.8F * pulse);
                ps.translate(0.0, -0.25, 0.0);
                drawMesh(quad, ps.last().pose(), proj, SPARK, (1.0F - cross) * alpha * 0.8F);
            }
        }
        if (cross > 0.0F) {
            PoseStack ps = new PoseStack();
            ps.last().pose().set(RenderSystem.getModelViewMatrix());
            ps.translate(feet.x - camPos.x, feet.y - camPos.y + baseLift, feet.z - camPos.z);
            if (billboard(ps, cam, up, look, 0.0F, 0.0)) {
                if (centre.dot(up) > 0.0) {
                    ps.mulPose(Axis.XP.rotationDegrees(180.0F));
                }
                ps.scale(size, 1.0F, size);
                drawMesh(ground, ps.last().pose(), proj, CROSS, cross * alpha);
            }
        }
        VertexBuffer.unbind();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }
}
