package com.madriguera.client;

import com.madriguera.block.FaroLampBlock;
import com.madriguera.block.FaroLampEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import org.joml.Matrix4f;

/**
 * El haz del faro: dos conos de luz opuestos que giran (una vuelta cada 8 s). Mezcla aditiva (la del rayo de vanilla),
 * tres capas concentricas que se van apagando hacia la punta: el centro brilla mas y los bordes se deshacen en la niebla.
 */
public class FaroBeamRenderer implements BlockEntityRenderer<FaroLampEntity> {
    private static final float LEN = 46.0F;
    private static final float[][] LAYERS = {{1.0F, 26.0F}, {0.6F, 38.0F}, {0.28F, 60.0F}}; // ancho relativo, alfa

    public FaroBeamRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public void render(FaroLampEntity be, float partial, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        if (!be.getBlockState().getValue(FaroLampBlock.LIT) || be.getLevel() == null) {
            return;
        }
        float angle = ((be.getLevel().getGameTime() % 160L) + partial) * 2.25F;
        VertexConsumer vc = buf.getBuffer(RenderType.lightning());
        pose.pushPose();
        pose.translate(0.5F, 0.62F, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(angle));
        Matrix4f m = pose.last().pose();
        for (float side : new float[]{1.0F, -1.0F}) {
            for (float[] l : LAYERS) {
                cone(vc, m, side, l[0], (int) l[1]);
            }
        }
        pose.popPose();
    }

    /** Un cono de seccion cuadrada a lo largo de X (side = sentido), de 0,3 a LEN; cada cara por las dos caras. */
    private static void cone(VertexConsumer vc, Matrix4f m, float side, float k, int alpha) {
        float x0 = 0.3F * side, x1 = LEN * side;
        float w0 = 0.28F * k, w1 = 4.0F * k, h0 = 0.25F * k, h1 = 2.2F * k;
        float[][] faces = {
            {h0, -w0, h0, w0, h1, w1, h1, -w1},     // arriba: y, z-, y, z+ (cerca) / lejos
            {-h0, -w0, -h0, w0, -h1, w1, -h1, -w1}, // abajo
        };
        for (float[] f : faces) {
            quad(vc, m, x0, f[0], f[1], x0, f[2], f[3], x1, f[4], f[5], x1, f[6], f[7], alpha);
        }
        quad(vc, m, x0, -h0, w0, x0, h0, w0, x1, h1, w1, x1, -h1, w1, alpha);     // lado z+
        quad(vc, m, x0, -h0, -w0, x0, h0, -w0, x1, h1, -w1, x1, -h1, -w1, alpha); // lado z-
    }

    private static void quad(VertexConsumer vc, Matrix4f m, float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz, int alpha) {
        // cerca: luz calida y llena; lejos: transparente
        for (int pass = 0; pass < 2; pass++) {
            if (pass == 0) {
                v(vc, m, ax, ay, az, alpha);
                v(vc, m, bx, by, bz, alpha);
                v(vc, m, cx, cy, cz, 0);
                v(vc, m, dx, dy, dz, 0);
            } else {
                v(vc, m, dx, dy, dz, 0);
                v(vc, m, cx, cy, cz, 0);
                v(vc, m, bx, by, bz, alpha);
                v(vc, m, ax, ay, az, alpha);
            }
        }
    }

    private static void v(VertexConsumer vc, Matrix4f m, float x, float y, float z, int a) {
        vc.addVertex(m, x, y, z).setColor(255, 236, 180, a);
    }

    @Override
    public boolean shouldRenderOffScreen(FaroLampEntity be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 192;
    }
}
