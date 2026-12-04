package com.madriguera.client;

import com.madriguera.MadrigueraMod;
import com.madriguera.story.Net;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import org.lwjgl.glfw.GLFW;

/**
 * Tus poderes por teclado (solo mientras dura la ira): la tecla del ki (R por defecto, se cambia en Controles).
 * Pulsar y soltar: una rafaga (un brazo adelante, alternando). Mantener: cargas una onda con las manos juntas en la
 * cadera (tiemblan cuando ya esta cargada); soltar: la lanzas con los dos brazos estirados. En el choque, aporrearla.
 * Lo decide el servidor (Duel); aqui solo se lee la tecla, se manda y se anima.
 */
@EventBusSubscriber(modid = MadrigueraMod.MODID, value = Dist.CLIENT)
public final class KiKeys {
    public static final KeyMapping KI = new KeyMapping("key.madriguera.ki", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, "key.categories.madriguera");
    /** Igual que Duel.CHARGE_MIN: desde aqui es una onda y no una rafaga. */
    static final int CHARGE_MIN = 14;
    /** Ticks que llevas cargando (-1 = no cargas), y lo que queda de la animacion de la onda y de la rafaga. */
    static int charge = -1, fireT, blastT;
    static boolean blastRight = true;
    private static boolean wasDown, hidArms;

    private KiKeys() {
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.END || mc.isPaused()) {
            return;
        }
        fireT = Math.max(0, fireT - 1);
        blastT = Math.max(0, blastT - 1);
        boolean able = FxDirector.rage && mc.player != null && !mc.player.isSpectator();
        boolean down = able && mc.screen == null && KI.isDown();
        if (down && !wasDown) {
            charge = 0;
            Net.key(Net.KEY_PRESS, 0);
        } else if (down) {
            charge++;
            if (charge >= CHARGE_MIN && (charge == CHARGE_MIN || charge % 3 == 0)) {
                Net.key(Net.KEY_CHARGE, charge);
            }
        } else if (wasDown) {
            if (able) {
                Net.key(Net.KEY_RELEASE, Math.max(0, charge));
                if (charge >= CHARGE_MIN) {
                    fireT = 16;
                } else {
                    blastT = 7;
                    blastRight = !blastRight;
                }
            }
            charge = -1;
        }
        wasDown = down;
    }

    /** Si tus brazos tienen una pose del ki ahora mismo (solo el jugador local: shortcut, los demas jugadores no la ven). */
    static boolean posing(AbstractClientPlayer p) {
        return FxDirector.rage && p == Minecraft.getInstance().player && (charge >= 3 || fireT > 0 || blastT > 0);
    }

    /** Con pose: los brazos de vanilla no se dibujan; los dibuja RageLayer en la pose del ki. */
    @SubscribeEvent
    public static void onRenderPre(RenderLivingEvent.Pre<?, ?> e) {
        if (e.getEntity() instanceof AbstractClientPlayer p && posing(p) && e.getRenderer().getModel() instanceof PlayerModel<?> m) {
            arms(m, false);
            hidArms = true;
        }
    }

    @SubscribeEvent
    public static void onRenderPost(RenderLivingEvent.Post<?, ?> e) {
        if (hidArms && e.getRenderer().getModel() instanceof PlayerModel<?> m) {
            arms(m, true);
            hidArms = false;
        }
    }

    static void arms(PlayerModel<?> m, boolean on) {
        m.rightArm.visible = on;
        m.leftArm.visible = on;
        m.rightSleeve.visible = on;
        m.leftSleeve.visible = on;
    }

    /** La pose del ki sobre los brazos del modelo (mirando hacia donde mira la cabeza). */
    static void pose(PlayerModel<?> m, float pt, float age) {
        float hy = m.head.yRot, hx = m.head.xRot;
        if (fireT > 0) {
            // la onda: los dos brazos estirados hacia delante, las palmas juntas; empuja al salir y luego aguanta
            float push = Mth.clamp((16 - fireT + pt) / 4.0F, 0.0F, 1.0F);
            m.rightArm.xRot = Mth.lerp(push, -0.4F, hx - Mth.HALF_PI);
            m.leftArm.xRot = Mth.lerp(push, -0.75F, hx - Mth.HALF_PI);
            m.rightArm.yRot = Mth.lerp(push, 0.25F, hy - 0.2F);
            m.leftArm.yRot = Mth.lerp(push, 0.85F, hy + 0.2F);
            m.rightArm.zRot = 0.0F;
            m.leftArm.zRot = 0.0F;
        } else if (charge >= 3) {
            // cargando: las manos juntas en la cadera derecha, una sobre otra; cuando ya es una onda, tiemblan
            float shake = charge >= CHARGE_MIN ? Mth.sin(age * 2.7F) * 0.04F : 0.0F;
            m.rightArm.xRot = -0.4F + shake;
            m.rightArm.yRot = 0.25F;
            m.rightArm.zRot = 0.1F;
            m.leftArm.xRot = -0.75F - shake;
            m.leftArm.yRot = 0.85F;
            m.leftArm.zRot = 0.0F;
        } else if (blastT > 0) {
            // rafaga: un brazo sale recto hacia delante y vuelve
            float k = Mth.sin(Mth.clamp((7 - blastT + pt) / 7.0F, 0.0F, 1.0F) * Mth.PI);
            var arm = blastRight ? m.rightArm : m.leftArm;
            arm.xRot = Mth.lerp(k, arm.xRot, hx - Mth.HALF_PI);
            arm.yRot = Mth.lerp(k, arm.yRot, hy);
            arm.zRot = 0.0F;
        }
        m.rightSleeve.copyFrom(m.rightArm);
        m.leftSleeve.copyFrom(m.leftArm);
    }
}
