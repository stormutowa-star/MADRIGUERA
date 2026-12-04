package com.madriguera.client;

import com.madriguera.Reg;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.opengl.GL11;

/**
 * Tu propio pelo, en dorado: lee la skin que tienes cargada, reconoce el pelo de la cabeza (los colores de la coronilla,
 * y lo que se les parece en la nuca, encima de las orejas y el flequillo, en la cabeza y en la capa del sombrero) y lo
 * repinta en oro conservando sus luces y sombras. Las puntas del super saiyajin (RageLayer) salen de ese pelo.
 * Una textura por skin, hecha la primera vez que hace falta (en el hilo de dibujo).
 */
final class SsjSkin {
    private static final Map<ResourceLocation, ResourceLocation> CACHE = new HashMap<>();
    /** Oro oscuro (sombra del pelo) y oro claro (brillo): #FFD700 / #FFE89E de DMZ. */
    private static final int[] DARK = {190, 132, 26}, LIGHT = {255, 236, 150};

    private SsjSkin() {
    }

    /** La skin con el pelo dorado (o la misma skin si no se puede leer). */
    static ResourceLocation of(ResourceLocation skin) {
        return CACHE.computeIfAbsent(skin, SsjSkin::build);
    }

    private static ResourceLocation build(ResourceLocation skin) {
        try {
            AbstractTexture tex = Minecraft.getInstance().getTextureManager().getTexture(skin);
            RenderSystem.bindTexture(tex.getId());
            int w = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
            int h = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
            if (w < 64 || h < 32 || w % 64 != 0) {
                return skin;
            }
            NativeImage img = new NativeImage(w, h, false);
            img.downloadTexture(0, false);
            recolor(img, w / 64);
            ResourceLocation loc = Reg.id("piel_ssj/" + Integer.toHexString(skin.toString().hashCode()));
            Minecraft.getInstance().getTextureManager().register(loc, new DynamicTexture(img));
            return loc;
        } catch (RuntimeException ex) {
            return skin; // shortcut: si la skin no se deja leer, se queda tu pelo de siempre (las puntas doradas salen igual)
        }
    }

    /**
     * La paleta del pelo = lo que se ve en la coronilla (el sombrero si lo pinta, si no la cabeza). Se repinta lo que se
     * parezca a esa paleta en: coronilla y nuca enteras, los lados de arriba a 6 de 8 filas, y la frente (3 filas).
     */
    static void recolor(NativeImage img, int s) {
        int[] pal = new int[64];
        float lmin = 1.0F, lmax = 0.0F;
        int n = 0;
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 8; x++) {
                int hat = px(img, 40 + x, y, s), head = px(img, 8 + x, y, s);
                int c = alpha(hat) > 128 ? hat : head;
                if (alpha(c) < 128) {
                    continue;
                }
                pal[n++] = c;
                float l = lum(c);
                lmin = Math.min(lmin, l);
                lmax = Math.max(lmax, l);
            }
        }
        if (n == 0) {
            return;
        }
        float range = Math.max(0.12F, lmax - lmin);
        // {x0, y0, filas}: coronilla, nuca, lado derecho, lado izquierdo, frente
        int[][] faces = {{8, 0, 8}, {24, 8, 8}, {0, 8, 6}, {16, 8, 6}, {8, 8, 3}};
        for (int layer : new int[]{0, 32}) {
            for (int[] f : faces) {
                for (int y = 0; y < f[2]; y++) {
                    for (int x = 0; x < 8; x++) {
                        int u = f[0] + layer + x, v = f[1] + y, c = px(img, u, v, s);
                        if (alpha(c) == 0 || !near(c, pal, n)) {
                            continue;
                        }
                        float k = Math.max(0.0F, Math.min(1.0F, (lum(c) - lmin) / range * 0.8F + 0.2F));
                        int r = (int) (DARK[0] + (LIGHT[0] - DARK[0]) * k), g = (int) (DARK[1] + (LIGHT[1] - DARK[1]) * k),
                            b = (int) (DARK[2] + (LIGHT[2] - DARK[2]) * k);
                        int abgr = (alpha(c) << 24) | (b << 16) | (g << 8) | r;
                        for (int dy = 0; dy < s; dy++) {
                            for (int dx = 0; dx < s; dx++) {
                                img.setPixelRGBA(u * s + dx, v * s + dy, abgr);
                            }
                        }
                    }
                }
            }
        }
    }

    private static boolean near(int c, int[] pal, int n) {
        for (int i = 0; i < n; i++) {
            int dr = (c & 255) - (pal[i] & 255), dg = (c >> 8 & 255) - (pal[i] >> 8 & 255), db = (c >> 16 & 255) - (pal[i] >> 16 & 255);
            if (dr * dr + dg * dg + db * db < 30 * 30) {
                return true;
            }
        }
        return false;
    }

    /** NativeImage guarda ABGR. */
    private static int px(NativeImage img, int u, int v, int s) {
        return img.getPixelRGBA(u * s, v * s);
    }

    private static int alpha(int c) {
        return c >>> 24;
    }

    private static float lum(int c) {
        return (0.299F * (c & 255) + 0.587F * (c >> 8 & 255) + 0.114F * (c >> 16 & 255)) / 255.0F;
    }
}
