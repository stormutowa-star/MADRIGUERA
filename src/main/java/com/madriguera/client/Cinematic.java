package com.madriguera.client;

import com.madriguera.MadrigueraMod;
import com.madriguera.Reg;
import com.madriguera.story.Cine;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayDeque;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import org.joml.Matrix4f;

/**
 * La cinematica del capitulo 4 (cliente). El servidor manda la orden (Net.cine) con la base del faro y el borde de la sima;
 * desde ahi todo va por tablas: los planos de camara (SHOTS), las pistas de animacion del Ahogado (G_*) y del abuelo (B_*),
 * y los sucesos de cada tick (sonidos del ki de DragonMineZ, particulas, sacudidas, destellos).
 * El Ahogado y el abuelo transformado no son entidades: se dibujan aqui (RenderLevelStageEvent) con sus modelos.
 * La camara es un Marker que no esta en el mundo: se coloca en cada fotograma (RenderTickEvent) y Minecraft mira desde el.
 * Lo que se viene abajo del faro lo hace el servidor (Story.roofSystem), con bloques que caen de verdad.
 */
@EventBusSubscriber(modid = MadrigueraMod.MODID, value = Dist.CLIENT)
public final class Cinematic {
    static boolean active;
    /** Ticks desde el inicio (el servidor y el cliente cuentan a la vez desde Net.cine). */
    static int t;
    static String sub;
    static int subT;
    static float flash;
    private static float shake, fov = 70.0F, roll;
    private static Vec3 base, sima, dir, top, home;
    private static Marker cam;
    private static boolean hideGui;
    private static CameraType camType;
    private static GiganteModel giant;
    private static Otter otter;
    private static final ArrayDeque<Vec3> TRAIL = new ArrayDeque<>();
    private static final RandomSource R = RandomSource.create();
    private static final float K = 3.6F / 16.0F; // del pixel del modelo del Ahogado al bloque
    private static final ResourceLocation GIANT_TEX = Reg.id("textures/entity/gigante.png");
    private static final ResourceLocation GIANT_GLOW = Reg.id("textures/entity/gigante_brillo.png");
    private static final ResourceLocation OTTER_TEX = Reg.id("textures/entity/nutria_abuelo.png");
    private static final ResourceLocation OTTER_SSJ = Reg.id("textures/entity/nutria_abuelo_ssj.png");

    private Cinematic() {
    }

    // ================================================================== pistas de animacion: {tick, valor, tick, valor, ...}

    /** Interpola una pista con suavizado entre claves; antes de la primera y despues de la ultima, se queda quieta. */
    static float kf(float tt, float[] k) {
        if (tt <= k[0]) {
            return k[1];
        }
        for (int i = 2; i < k.length; i += 2) {
            if (tt <= k[i]) {
                float u = (tt - k[i - 2]) / (k[i] - k[i - 2]);
                u = u * u * (3.0F - 2.0F * u);
                return k[i - 1] + (k[i + 1] - k[i - 1]) * u;
            }
        }
        return k[k.length - 1];
    }

    // ---- el Ahogado: distancia recorrida desde el centro de la sima hacia el faro, altura de los pies sobre el borde,
    // inclinacion (+ hacia delante), brazos (- hacia delante/arriba), apertura de brazos, antebrazos, cabeza, mandibula y piernas
    private static final float[] G_U = {0, 0, 150, 0.6F, 175, 1.8F, 240, 6.2F, 262, 8.0F, 445, 8.0F, 470, 9.6F, 485, 9.6F, 510, 11.2F,
        955, 11.2F, 975, 10.6F, 1035, 7.6F, 1050, 6.9F, 1075, 5.2F, 1100, 4.0F};
    private static final float[] G_H = {0, -16, 60, -11.0F, 140, -6.0F, 160, -5.0F, 200, -3.4F, 240, -0.9F, 262, 0, 1040, 0, 1056, -1.2F,
        1078, -6.5F, 1110, -17};
    private static final float[] G_PITCH = {0, 0.1F, 120, 0.15F, 160, 0.45F, 235, 0.5F, 262, 0.12F, 290, 0, 350, 0, 368, -0.22F, 420, -0.18F,
        440, 0, 452, 0.12F, 470, 0.04F, 492, 0.12F, 510, 0, 940, 0, 966, 0.3F, 1030, 0.22F, 1046, -0.35F, 1078, -1.45F, 1110, -1.6F};
    private static final float[] G_ARM = {0, 0, 90, -0.4F, 135, -2.7F, 152, -1.35F, 235, -1.0F, 262, -0.15F, 300, 0, 360, 0, 372, -0.7F,
        425, -0.6F, 440, 0, 940, 0, 958, -1.55F, 1035, -1.6F, 1050, -2.5F, 1100, -2.9F};
    private static final float[] G_SPREAD = {0, 0.1F, 360, 0.1F, 372, 0.75F, 425, 0.7F, 440, 0.12F, 940, 0.12F, 958, 0.22F, 1040, 0.25F, 1060, 0.6F};
    private static final float[] G_FORE = {0, -0.2F, 135, -0.1F, 152, -0.6F, 262, -0.25F, 368, -1.1F, 425, -1.0F, 440, -0.25F, 958, -0.35F, 1040, -0.3F};
    private static final float[] G_COVER = {690, 0, 702, -2.3F, 735, -2.2F, 760, 0};
    private static final float[] G_SWING = {440, 0, 452, 0.35F, 470, 0, 492, -0.35F, 510, 0};
    private static final float[] G_HEADP = {0, 0.35F, 200, 0.1F, 300, -0.05F, 360, 0, 372, -0.7F, 425, -0.65F, 440, 0, 520, -0.55F, 700, -0.5F,
        712, 0.35F, 740, -0.4F, 950, -0.25F, 1040, 0.3F, 1060, -0.6F};
    private static final float[] G_HEADY = {280, 0, 300, 0.45F, 330, -0.35F, 352, 0, 690, 0, 702, 0.5F, 740, 0};
    private static final float[] G_JAW = {0, 0.05F, 365, 0.05F, 375, 0.95F, 422, 0.9F, 432, 0.15F, 960, 0.15F, 968, 0.65F, 1035, 0.7F, 1048, 1.0F};
    private static final float[] G_LEGR = {0, 0, 160, 0, 180, -1.3F, 215, -0.9F, 240, 0, 445, 0, 458, -0.55F, 470, 0, 960, 0, 970, -0.45F,
        1035, -0.45F, 1046, 0.6F};
    private static final float[] G_LEGL = {0, 0, 185, 0, 205, -1.2F, 235, -0.5F, 255, 0, 485, 0, 498, -0.55F, 510, 0, 960, 0, 970, 0.35F,
        1035, 0.35F, 1046, -0.4F};

    // ---- el abuelo: brazos (su cuerpo erguido esta a -1 rad; 0,75 = manitas delante, 1,5 = puños abajo y atras,
    // 2 = echados atras para cargar, -0,62 = estirados hacia delante, -1,55 = a la cara), apertura, inclinacion extra,
    // cabeza (+ abajo), giro de cabeza, agacharse y giro del cuerpo al cargar
    private static final float[] B_ARMR = {0, 0.75F, 525, 0.75F, 540, -1.55F, 555, -1.55F, 570, -0.2F, 585, 0.3F, 600, 0.75F, 615, 1.5F,
        700, 1.5F, 712, 1.2F, 760, 1.0F, 820, 1.0F, 845, 2.0F, 950, 2.0F, 956, -0.62F, 1090, -0.62F, 1120, 0.9F, 1300, 1.0F, 1310, 1.4F, 1322, 1.2F};
    private static final float[] B_ARML = {0, 0.75F, 600, 0.75F, 615, 1.5F, 700, 1.5F, 712, 1.2F, 760, 1.0F, 820, 1.0F, 845, 2.0F, 950, 2.0F,
        956, -0.62F, 1090, -0.62F, 1120, 0.9F, 1300, 1.0F, 1310, 1.4F, 1322, 1.2F};
    private static final float[] B_ZR = {0, -0.18F, 600, -0.18F, 615, 0.55F, 700, 0.55F, 712, 0.75F, 760, 0.4F, 820, 0.4F, 845, 0.05F, 950, 0.05F,
        956, -0.12F, 1090, -0.12F, 1120, 0.25F, 1300, 0.3F};
    private static final float[] B_ZL = {0, 0.18F, 600, 0.18F, 615, -0.55F, 700, -0.55F, 712, -0.75F, 760, -0.4F, 820, -0.4F, 845, 0.55F, 950, 0.55F,
        956, 0.12F, 1090, 0.12F, 1120, -0.25F, 1300, -0.3F};
    private static final float[] B_BODY = {0, 0, 600, 0, 640, 0.3F, 700, 0.32F, 706, -0.15F, 760, 0, 820, 0, 845, 0.1F, 950, 0.12F, 956, 0.28F,
        1090, 0.25F, 1120, 0, 1180, 0, 1200, 0.22F, 1300, 0.22F, 1310, 0.4F, 1322, -0.5F};
    private static final float[] B_HEADP = {0, 0, 520, 0.15F, 540, 0.25F, 600, 0.1F, 640, 0.45F, 698, 0.45F, 704, -0.35F, 740, 0.05F, 820, 0.15F,
        950, 0.35F, 1100, 0.3F, 1180, 0.3F, 1200, 0.6F, 1300, 0.6F, 1310, 0.2F, 1322, -0.5F};
    // os mira uno a uno: a ti, luego a Nerea, luego a Anselmo, y otra vez a ti (pesos de a quien mira)
    private static final float[] W_NEREA = {1212, 0, 1224, 1, 1240, 1, 1250, 0};
    private static final float[] W_ANSELMO = {1246, 0, 1258, 1, 1276, 1, 1288, 0};
    private static final float[] B_CROUCH = {600, 0, 640, 0.8F, 700, 0.8F, 706, -0.3F, 760, 0, 1300, 0, 1312, 1.2F, 1320, 0};
    private static final float[] B_TWIST = {820, 0, 845, 35, 950, 35, 956, 0};
    private static final float[] B_FACE = {1165, 0, 1190, 1, 1316, 1, 1326, 0};

    // ================================================================== planos de camara

    private static final int A_FARO = 0, A_P = 1, A_PF = 2, A_SIMA = 3, A_GHEAD = 4, A_GCHEST = 5, A_BIG = 6, A_BHEAD = 7, A_BEAM = 8;
    private static final float HH = Cine.H;
    /**
     * Cada plano: {inicio, fov0, fov1, giro0, giro1, ancla de la camara, x,y,z de salida, x,y,z de llegada, ancla de la mirada,
     * x,y,z de salida, x,y,z de llegada, orbita (0/1), radio0, radio1, angulo0, angulo1}. Las anclas tienen su propio "delante"
     * (z) y "derecha" (x); el plano dura hasta que empieza el siguiente y se mueve con suavizado.
     */
    private static final float[][] SHOTS = {
        // la sima: por detras de vosotros tres, mirando al agua negra
        {0, 70, 64, 0, 0, A_P, 0.8F, 2.0F, -3.6F, 0.5F, 1.9F, -2.8F, A_SIMA, 0, 0.5F, 0, 0, 1.5F, 0, 0, 0, 0, 0, 0},
        // sale del agua: camara baja en el borde, mirando arriba
        {60, 62, 55, 0, 0, A_SIMA, 3.0F, 0.7F, 9.6F, 2.2F, 0.6F, 8.7F, A_GHEAD, 0, -0.6F, 0, 0, -0.4F, 0, 0, 0, 0, 0, 0},
        // plano general de lado: se arrastra fuera y se pone en pie contra el cielo gris
        {200, 52, 48, 0, 0, A_SIMA, -17, 6, 5, -15, 5, 3.5F, A_GCHEST, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
        // vuestras caras
        {300, 58, 52, 0, 0, A_P, 0.35F, 1.5F, 3.0F, 0.25F, 1.55F, 2.5F, A_P, 0, 1.45F, 0, 0, 1.45F, 0, 0, 0, 0, 0, 0},
        // el rugido, desde abajo, la camara se ladea
        {365, 66, 58, 0, -5, A_GHEAD, 2.8F, -3.2F, 6.0F, 1.9F, -2.8F, 4.8F, A_GHEAD, 0, 0.3F, 0, 0, 0.3F, 0, 0, 0, 0, 0, 0},
        // teleobjetivo desde la arena: alguien de pie en lo alto del faro apagado
        {440, 18, 12, 0, 0, A_PF, -0.9F, 1.7F, -0.6F, -0.8F, 1.75F, -0.4F, A_BHEAD, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
        // primer plano: se quita las gafas
        {520, 48, 44, 0, 0, A_BHEAD, 0.4F, -0.05F, 1.35F, 0.3F, -0.02F, 1.15F, A_BHEAD, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
        // la transformacion: la camara le rodea por delante
        {600, 60, 72, 0, 0, A_BIG, 0, 0.4F, 0, 0, 1.3F, 0, A_BIG, 0, 0.15F, 0, 0, 0.25F, 0, 1, 3.0F, 2.5F, -100, 100},
        // desde detras de vosotros, bajo: vuestras siluetas abajo y el faro que se ha vuelto a encender, pero de otro color
        {760, 72, 70, 0, 0, A_PF, 0.6F, 0.9F, -4.0F, 0.5F, 0.85F, -3.4F, A_FARO, 0, 20, 0, 0, 20.5F, 0, 0, 0, 0, 0, 0},
        // por encima de su hombro: carga, y abajo el Ahogado levanta los brazos
        {820, 44, 38, 0, 0, A_BIG, 0.9F, 0.9F, -2.6F, 0.75F, 0.75F, -2.0F, A_GCHEST, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
        // de lado: la onda cruza el fondo al descubierto
        {952, 72, 70, 0, 0, A_BEAM, 15, 5, 0, 13, 4, 0, A_BEAM, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
        // abajo, delante del Ahogado: la para con las manos, le empuja, se cae a la sima
        {1000, 60, 64, 0, 0, A_SIMA, -4.5F, 0.8F, 15.5F, -5.0F, 0.6F, 14.0F, A_GCHEST, 0, 0, 0, 0, -1.0F, 0, 0, 0, 0, 0, 0},
        // el agua se cierra
        {1100, 55, 55, 0, 0, A_SIMA, 5, 9, 9, 4.4F, 7.5F, 7.8F, A_SIMA, 0, -2.5F, 0, 0, -2.5F, 0, 0, 0, 0, 0, 0},
        // desde lo alto, a su lado: os mira
        {1180, 34, 30, 0, 0, A_BIG, 1.2F, 1.6F, -0.8F, 1.1F, 1.5F, -0.6F, A_P, 0, 1.0F, 0, 0, 1.0F, 0, 0, 0, 0, 0, 0},
        // su cara: ojos de super saiyajin, ni una palabra
        {1240, 46, 42, 0, 0, A_BHEAD, 0, -0.15F, 1.05F, 0, -0.12F, 0.92F, A_BHEAD, 0, 0.02F, 0, 0, 0.02F, 0, 0, 0, 0, 0, 0},
        // desde la arena: despega y el techo del faro se viene abajo
        {1300, 40, 56, 0, 0, A_PF, 1.0F, 1.3F, 1.0F, 1.0F, 1.35F, 1.2F, A_FARO, 0, HH + 5, 0, 0, HH + 18, 0, 0, 0, 0, 0, 0},
        // los escombros, el polvo, y una estela dorada que se aleja
        {1350, 50, 50, 0, 0, A_PF, 2.0F, 1.5F, -1.0F, 2.4F, 1.7F, -1.8F, A_FARO, 0, HH + 4, 0, 0, HH + 10, 0, 0, 0, 0, 0, 0},
    };

    // ================================================================== arranque y final

    public static void start(BlockPos faro, BlockPos simaPos, int at) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }
        base = new Vec3(faro.getX() + 0.5, faro.getY(), faro.getZ() + 0.5);
        sima = new Vec3(base.x + Cine.SIMA_X, simaPos.getY(), base.z + Cine.SIMA_Z);
        dir = new Vec3(base.x - sima.x, 0.0, base.z - sima.z).normalize();
        top = base.add(Cine.TOP[0], Cine.TOP[1], Cine.TOP[2]);
        Vec3 h = FxDirector.burrow != null ? FxDirector.burrow.hallCenter().subtract(base) : new Vec3(-190.0, 0.0, 450.0);
        home = new Vec3(h.x, 0.0, h.z).normalize(); // hacia la madriguera
        if (!active) {
            hideGui = mc.options.hideGui;
            camType = mc.options.getCameraType();
        }
        active = true;
        t = at;
        sub = null;
        subT = 0;
        shake = 0.0F;
        flash = 0.0F;
        TRAIL.clear();
        cam = new Marker(EntityType.MARKER, mc.level);
        if (giant == null) {
            giant = new GiganteModel();
            otter = new Otter();
        }
        mc.options.hideGui = true;
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        mc.setScreen(new CinematicScreen());
    }

    static void stop() {
        Minecraft mc = Minecraft.getInstance();
        active = false;
        mc.options.hideGui = hideGui;
        if (camType != null) {
            mc.options.setCameraType(camType);
        }
        if (mc.player != null) {
            mc.setCameraEntity(mc.player);
        }
        if (mc.screen instanceof CinematicScreen) {
            mc.setScreen(null);
        }
    }

    // ================================================================== tick: sucesos

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !active) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            stop(); // salio del mundo a mitad: se le devuelve el HUD y la camara
            return;
        }
        if (mc.isPaused()) {
            return;
        }
        t++;
        if (t < Cine.LEN) {
            events(mc.level, t);
            if (mc.screen == null) {
                mc.setScreen(new CinematicScreen()); // nada de andar por ahi en mitad de la escena
            }
        } else if (t == Cine.LEN) {
            mc.setCameraEntity(mc.player);
        }
        if (t >= Cine.LEN + 24) {
            stop();
        }
        shake *= 0.9F;
        flash *= 0.86F;
        if (subT > 0) {
            subT--;
        }
        if (t >= Cine.T_LAUNCH) {
            TRAIL.addFirst(bigChest(t));
            while (TRAIL.size() > 34) {
                TRAIL.removeLast();
            }
        }
    }

    private static void shake(float a) {
        shake = Math.max(shake, a);
    }

    /** Sonido de la escena: sin distancia, como una banda sonora (los del ki son los originales de DMZ). */
    private static void play(SoundEvent ev, float vol, float pitch) {
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(ev.getLocation(), SoundSource.MASTER, vol, pitch,
            SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE, 0.0, 0.0, 0.0, true));
    }

    private static void part(ClientLevel l, ParticleOptions p, Vec3 at, double dx, double dy, double dz) {
        l.addAlwaysVisibleParticle(p, at.x, at.y, at.z, dx, dy, dz);
    }

    private static Vec3 around(Vec3 c, double r) {
        return c.add((R.nextDouble() - 0.5) * 2 * r, 0.0, (R.nextDouble() - 0.5) * 2 * r);
    }

    private static void events(ClientLevel l, int t) {
        Vec3 water = sima.add(0.0, -Cine.SIMA_WATER + 0.1, 0.0);
        // la sima hierve hasta que se lo traga
        if (t < Cine.T_SPLASH + 100) {
            for (int i = 0; i < 3; i++) {
                part(l, ParticleTypes.SPLASH, around(water, Cine.SIMA_R - 1), 0.0, 0.1, 0.0);
            }
            part(l, ParticleTypes.BUBBLE_POP, around(water, Cine.SIMA_R - 1.5), 0.0, 0.05, 0.0);
            if (t % 4 == 0) {
                part(l, ParticleTypes.CLOUD, around(water, Cine.SIMA_R - 2), 0.0, 0.04, 0.0);
            }
        }
        // el agua le chorrea por todo el cuerpo mientras sale
        if (t > Cine.T_RISE && t < 420) {
            Vec3 feet = giantFeet(t);
            for (int i = 0; i < 4; i++) {
                Vec3 p = giantPoint(t, (R.nextDouble() - 0.5) * 3.0, 1.0 + R.nextDouble() * 7.0).add(around(Vec3.ZERO, 2.2));
                if (p.y > feet.y && p.y > water.y) {
                    part(l, ParticleTypes.FALLING_WATER, p, 0.0, 0.0, 0.0);
                }
            }
            if (t < 262) {
                for (int i = 0; i < 6; i++) {
                    part(l, ParticleTypes.SPLASH, around(giantPoint(t, 0.0, 0.0).multiply(1, 0, 1).add(0, water.y, 0), 3.0), 0.0, 0.2, 0.0);
                }
            }
        }
        switch (t) {
            case 1 -> {
                play(Reg.TRUENO, 1.0F, 0.5F);
                shake(1.2F);
            }
            case Cine.T_RISE -> {
                play(SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.0F, 0.5F);
                play(Reg.CRUJIDO, 1.0F, 0.6F);
                shake(0.9F);
            }
            case 100 -> play(SoundEvents.AMBIENT_UNDERWATER_EXIT, 1.0F, 0.5F);
            case Cine.T_SLAM -> {
                play(SoundEvents.WARDEN_ATTACK_IMPACT, 1.0F, 0.55F);
                play(SoundEvents.GENERIC_EXPLODE.value(), 0.6F, 0.5F);
                shake(2.2F);
                for (int side = -1; side <= 1; side += 2) {
                    Vec3 hand = giantHands(t).add(right().scale(side * 2.4));
                    for (int i = 0; i < 30; i++) {
                        part(l, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), around(hand, 1.5),
                            (R.nextDouble() - 0.5) * 0.4, R.nextDouble() * 0.5, (R.nextDouble() - 0.5) * 0.4);
                    }
                    for (int i = 0; i < 8; i++) {
                        part(l, ParticleTypes.POOF, around(hand, 1.2), 0.0, 0.08, 0.0);
                    }
                }
            }
            case 230 -> play(SoundEvents.WARDEN_EMERGE, 1.0F, 0.6F);
            case Cine.T_ROAR -> {
                play(SoundEvents.WARDEN_ROAR, 1.0F, 0.55F);
                play(SoundEvents.RAVAGER_ROAR, 1.0F, 0.5F);
                shake(2.6F);
            }
            case Cine.T_STEP1, Cine.T_STEP2 -> {
                play(SoundEvents.WARDEN_STEP, 1.0F, 0.45F);
                play(Reg.PASO, 1.0F, 0.5F);
                shake(1.8F);
                Vec3 foot = giantFeet(t).add(right().scale(t == Cine.T_STEP1 ? -1.0 : 1.0)).add(dir.scale(1.0));
                for (int i = 0; i < 24; i++) {
                    part(l, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), around(foot, 1.4),
                        (R.nextDouble() - 0.5) * 0.3, R.nextDouble() * 0.35, (R.nextDouble() - 0.5) * 0.3);
                }
                for (int i = 0; i < 10; i++) {
                    part(l, ParticleTypes.POOF, around(foot, 1.2), 0.0, 0.05, 0.0);
                }
            }
            case Cine.T_POWER -> play(Reg.KI_AURA, 1.0F, 1.0F);
            case 606, 651 -> play(Reg.KI_LOOP, 0.9F, 1.0F);
            case Cine.T_SSJ -> {
                play(Reg.KI_TRANSFORM, 1.0F, 1.0F);
                play(Reg.KI_SPARKS, 0.8F, 1.0F);
                play(Reg.TRUENO, 0.8F, 0.7F);
                flash = 1.0F;
                shake(2.4F);
                Vec3 c = bigChest(t);
                for (int i = 0; i < 70; i++) {
                    double a = R.nextDouble() * Math.PI * 2;
                    part(l, ParticleTypes.CLOUD, c.add(0, -0.3, 0), Math.cos(a) * 0.7, 0.02, Math.sin(a) * 0.7); // la onda expansiva
                    part(l, ParticleTypes.END_ROD, c, (R.nextDouble() - 0.5) * 0.6, (R.nextDouble() - 0.5) * 0.6, (R.nextDouble() - 0.5) * 0.6);
                }
            }
            case Cine.T_KAME -> play(Reg.KI_KAME_CHARGE, 1.0F, 1.0F);
            case Cine.T_FIRE -> {
                play(Reg.KI_KAME_FIRE, 1.0F, 1.0F);
                flash = 0.55F;
                shake(1.6F);
            }
            case Cine.T_HIT -> {
                play(Reg.KI_KNOCK, 1.0F, 0.8F);
                play(Reg.KI_SPARKS, 1.0F, 0.9F);
                play(SoundEvents.RAVAGER_STUNNED, 1.0F, 0.5F);
                shake(2.0F);
            }
            case 1010 -> play(SoundEvents.RAVAGER_HURT, 1.0F, 0.45F);
            case 1046 -> play(SoundEvents.RAVAGER_DEATH, 1.0F, 0.5F);
            case Cine.T_SPLASH -> {
                play(Reg.KI_IMPACT, 1.0F, 1.0F);
                play(SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.0F, 0.45F);
                play(SoundEvents.GENERIC_EXPLODE.value(), 1.0F, 0.6F);
                flash = 0.9F;
                shake(3.0F);
                part(l, ParticleTypes.EXPLOSION_EMITTER, water, 0.0, 0.0, 0.0);
                for (int i = 0; i < 160; i++) {
                    Vec3 p = around(water, Cine.SIMA_R - 1.5);
                    part(l, ParticleTypes.SPLASH, p, 0.0, 0.6 + R.nextDouble(), 0.0);
                    if (i % 2 == 0) {
                        part(l, ParticleTypes.FALLING_WATER, p.add(0, R.nextDouble() * 9.0, 0), 0.0, 0.0, 0.0);
                    }
                    if (i % 3 == 0) {
                        part(l, ParticleTypes.CLOUD, p, (R.nextDouble() - 0.5) * 0.3, 0.3 + R.nextDouble() * 0.4, (R.nextDouble() - 0.5) * 0.3);
                    }
                }
            }
            case Cine.T_CROUCH -> play(Reg.KI_AURA, 1.0F, 0.9F);
            case Cine.T_LAUNCH -> {
                play(Reg.KI_BLAST, 1.0F, 1.0F);
                play(Reg.KI_SPARKS, 0.7F, 1.1F);
                flash = 0.7F;
                shake(2.8F);
                for (int i = 0; i < 90; i++) {
                    double a = R.nextDouble() * Math.PI * 2;
                    part(l, ParticleTypes.CLOUD, top.add(0, 0.2, 0), Math.cos(a) * 0.9, 0.05, Math.sin(a) * 0.9);
                }
            }
            default -> {
            }
        }
        // el zumbido del aura mientras esta transformado (y cargandose antes)
        if (t > Cine.T_SSJ && t < Cine.T_LAUNCH + 60 && (t - Cine.T_SSJ) % 45 == 0 && (t < Cine.T_KAME || t > Cine.T_FIRE + 90)) {
            play(Reg.KI_LOOP, 0.45F, 1.0F);
        }
        // el ki levanta polvo y esquirlas del tejado mientras se carga
        if (t > Cine.T_POWER + 20 && t < Cine.T_SSJ) {
            shake(0.25F + (t - Cine.T_POWER) * 0.008F);
            part(l, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.WAXED_OXIDIZED_CUT_COPPER.defaultBlockState()), around(top, 1.6),
                0.0, 0.12 + R.nextDouble() * 0.1, 0.0);
            part(l, ParticleTypes.ELECTRIC_SPARK, around(bigChest(t), 0.5), 0.0, 0.05, 0.0);
        }
        if (t > Cine.T_SSJ && t < Cine.T_LAUNCH && t % 3 == 0) {
            part(l, ParticleTypes.ELECTRIC_SPARK, around(bigChest(t), 0.6).add(0, R.nextDouble() * 0.6 - 0.2, 0), 0.0, 0.04, 0.0);
        }
        // la bola: el ki se enrosca hacia ella
        if (t > Cine.T_KAME && t < Cine.T_FIRE) {
            Vec3 ball = ballPos(t);
            for (int i = 0; i < 2; i++) {
                Vec3 from = ball.add((R.nextDouble() - 0.5) * 2.4, (R.nextDouble() - 0.5) * 2.0, (R.nextDouble() - 0.5) * 2.4);
                Vec3 v = ball.subtract(from).scale(0.12);
                part(l, ParticleTypes.END_ROD, from, v.x, v.y, v.z);
            }
        }
        // el choque: chispas donde el Ahogado sujeta la onda, y polvo de los pies que se arrastran
        if (t > Cine.T_HIT && t < Cine.T_FALL + 10) {
            Vec3 hands = giantHands(t);
            for (int i = 0; i < 3; i++) {
                part(l, ParticleTypes.ELECTRIC_SPARK, around(hands, 1.2).add(0, R.nextDouble() * 1.5 - 0.7, 0),
                    (R.nextDouble() - 0.5) * 0.6, R.nextDouble() * 0.4, (R.nextDouble() - 0.5) * 0.6);
                part(l, ParticleTypes.FIREWORK, around(hands, 0.8), (R.nextDouble() - 0.5) * 0.3, R.nextDouble() * 0.3, (R.nextDouble() - 0.5) * 0.3);
            }
            Vec3 feet = giantFeet(t);
            part(l, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), around(feet, 1.8), 0.0, 0.2, 0.0);
            part(l, ParticleTypes.POOF, around(feet, 1.6), 0.0, 0.03, 0.0);
            shake(0.7F);
        }
        // vapor sobre la sima despues
        if (t > Cine.T_SPLASH && t < Cine.T_SPLASH + 120 && t % 2 == 0) {
            part(l, ParticleTypes.CLOUD, around(water, Cine.SIMA_R - 1.5), 0.0, 0.08 + R.nextDouble() * 0.06, 0.0);
        }
        // la estela del vuelo
        if (t > Cine.T_LAUNCH) {
            Vec3 c = bigChest(t);
            for (int i = 0; i < 3; i++) {
                part(l, ParticleTypes.END_ROD, around(c, 0.5), 0.0, -0.05, 0.0);
                part(l, ParticleTypes.FIREWORK, around(c, 0.4), 0.0, 0.0, 0.0);
            }
        }
    }

    // ================================================================== geometria animada

    private static Vec3 right() {
        return new Vec3(-dir.z, 0.0, dir.x);
    }

    private static Vec3 giantFeet(float tt) {
        return sima.add(dir.scale(kf(tt, G_U))).add(0.0, kf(tt, G_H), 0.0);
    }

    /** Un punto del Ahogado en su marco (f hacia delante, y hacia arriba, en bloques) con su inclinacion. */
    private static Vec3 giantPoint(float tt, double f, double y) {
        double p = kf(tt, G_PITCH);
        double f2 = f * Math.cos(p) + y * Math.sin(p), y2 = y * Math.cos(p) - f * Math.sin(p);
        return giantFeet(tt).add(dir.scale(f2)).add(0.0, y2, 0.0);
    }

    private static Vec3 giantHead(float tt) {
        return giantPoint(tt, 1.7, 7.6);
    }

    private static Vec3 giantChest(float tt) {
        return giantPoint(tt, 0.2, 5.8);
    }

    /** Entre las dos manos: hombro + brazo + antebrazo segun los angulos de las pistas. */
    private static Vec3 giantHands(float tt) {
        double a = kf(tt, G_ARM), b = a + kf(tt, G_FORE);
        double f = 0.11 - Math.sin(a) * 2.9 - Math.sin(b) * 3.5;
        double y = 6.98 - Math.cos(a) * 2.9 - Math.cos(b) * 3.5;
        return giantPoint(tt, f, y);
    }

    private static Vec3 bigFeet(float tt) {
        if (tt < Cine.T_LAUNCH) {
            return top;
        }
        double s = tt - Cine.T_LAUNCH;
        double y = s <= 14 ? 1.6 * s + 0.03 * s * s : 28.28 + 0.8 * (s - 14);
        double h = s <= 10 ? 0.0 : Math.pow(s - 10, 1.5) * 0.55;
        return top.add(home.scale(h)).add(0.0, y, 0.0);
    }

    private static Vec3 bigChest(float tt) {
        return bigFeet(tt).add(0.0, 0.45, 0.0);
    }

    private static Vec3 bigHead(float tt) {
        return bigFeet(tt).add(bigFacing(tt).scale(0.18)).add(0.0, 0.78, 0.0);
    }

    /** Hacia donde mira el abuelo: al Ahogado; luego a vosotros; al despegar, hacia la madriguera. */
    private static Vec3 bigFacing(float tt) {
        if (tt >= Cine.T_LAUNCH + 6) {
            return home;
        }
        Vec3 g = giantChest(Math.min(tt, 1030)).subtract(top);
        Vec3 toGiant = new Vec3(g.x, 0.0, g.z).normalize();
        Vec3 p = playerSpot().subtract(top);
        Vec3 toYou = new Vec3(p.x, 0.0, p.z).normalize();
        float k = kf(tt, B_FACE);
        Vec3 v = toGiant.scale(1 - k).add(toYou.scale(k));
        return v.lengthSqr() < 1.0E-4 ? toYou : v.normalize();
    }

    /**
     * La mirada del final: {giro, cabeceo} de la cabeza para mirar a quien toque (W_NEREA / W_ANSELMO) en vez de a ti.
     * Desde 37 bloques de alto los tres estais casi en linea; los angulos de verdad se exageran para que se lea el gesto.
     */
    private static float[] gaze(float tt) {
        float wn = kf(tt, W_NEREA), wa = kf(tt, W_ANSELMO);
        if (wn + wa < 1.0E-3F) {
            return new float[]{0.0F, 0.0F};
        }
        Vec3 p = playerSpot().add(0.0, 1.5, 0.0);
        Vec3 n = new Vec3(base.x + Cine.NEREA[0], p.y, base.z + Cine.NEREA[1]);
        Vec3 a = new Vec3(base.x + Cine.ANSELMO[0], p.y, base.z + Cine.ANSELMO[1]);
        Vec3 target = p.scale(1.0F - wn - wa).add(n.scale(wn)).add(a.scale(wa));
        Vec3 eye = top.add(0.0, 0.78, 0.0), f = bigFacing(tt), r = new Vec3(-f.z, 0.0, f.x);
        Vec3 v = target.subtract(eye), vp = p.subtract(eye);
        float yaw = (float) Math.atan2(v.dot(r), v.dot(f));
        float pitch = (float) (Math.atan2(-v.y, Math.hypot(v.x, v.z)) - Math.atan2(-vp.y, Math.hypot(vp.x, vp.z)));
        return new float[]{Mth.clamp(yaw * 6.0F, -0.35F, 0.35F), Mth.clamp(pitch * 3.0F, -0.2F, 0.2F)};
    }

    private static Vec3 playerSpot() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null ? mc.player.position() : base.add(Cine.PLAYER[0], 0.0, Cine.PLAYER[1]);
    }

    /** La bola de la onda: junto a la cadera derecha mientras carga; delante de las manos al soltarla. */
    private static Vec3 ballPos(float tt) {
        Vec3 f = bigFacing(tt), r = new Vec3(-f.z, 0.0, f.x);
        Vec3 hip = top.add(0.0, 0.42, 0.0).add(r.scale(0.34)).add(f.scale(-0.1));
        Vec3 front = handsPos(tt);
        float k = Mth.clamp((tt - (Cine.T_FIRE - 4)) / 6.0F, 0.0F, 1.0F);
        return hip.lerp(front, k);
    }

    private static Vec3 handsPos(float tt) {
        Vec3 target = giantChest(tt).subtract(top).normalize();
        return top.add(0.0, 0.55, 0.0).add(target.scale(0.5));
    }

    /** Fin de la onda: sale de las manos y en 14 ticks llega a las manos del Ahogado; despues le sigue hasta el fondo. */
    private static Vec3 beamEnd(float tt) {
        Vec3 s = handsPos(tt), g = giantHands(tt);
        float k = Mth.clamp((tt - Cine.T_FIRE) / (Cine.T_HIT - Cine.T_FIRE), 0.0F, 1.0F);
        return s.lerp(g, k * k);
    }

    private static final float[] BEAM_R = {Cine.T_FIRE, 0.3F, Cine.T_HIT, 0.75F, 1070, 0.8F, 1090, 0.55F, 1112, 0.0F};

    // ================================================================== camara (cada fotograma)

    @SubscribeEvent
    public static void onFrame(TickEvent.RenderTickEvent.Pre e) {
        if (!active || t >= Cine.LEN || cam == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        float tt = t + e.getTimer().getGameTimeDeltaPartialTick(true);
        float[] s = SHOTS[0];
        for (float[] shot : SHOTS) {
            if (tt >= shot[0]) {
                s = shot;
            }
        }
        float end = Cine.LEN;
        for (float[] shot : SHOTS) {
            if (shot[0] > s[0]) {
                end = shot[0];
                break;
            }
        }
        float u = Mth.clamp((tt - s[0]) / (end - s[0]), 0.0F, 1.0F);
        u = u * u * (3.0F - 2.0F * u);
        Vec3 pos;
        if (s[19] > 0.5F) {
            Vec3[] fr = frame((int) s[5], tt);
            double ang = Math.toRadians(Mth.lerp(u, s[22], s[23])), rad = Mth.lerp(u, s[20], s[21]);
            pos = fr[0].add(fr[1].scale(Math.cos(ang) * rad)).add(fr[2].scale(Math.sin(ang) * rad))
                .add(0.0, Mth.lerp(u, s[7], s[10]), 0.0);
        } else {
            pos = at((int) s[5], tt, Mth.lerp(u, s[6], s[9]), Mth.lerp(u, s[7], s[10]), Mth.lerp(u, s[8], s[11]));
        }
        Vec3 look = at((int) s[12], tt, Mth.lerp(u, s[13], s[16]), Mth.lerp(u, s[14], s[17]), Mth.lerp(u, s[15], s[18]));
        fov = Mth.lerp(u, s[1], s[2]);
        roll = Mth.lerp(u, s[3], s[4]);
        Vec3 d = look.subtract(pos);
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90.0F;
        float pitch = (float) -(Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG);
        cam.setPos(pos.x, pos.y, pos.z);
        cam.xo = pos.x;
        cam.yo = pos.y;
        cam.zo = pos.z;
        cam.xOld = pos.x;
        cam.yOld = pos.y;
        cam.zOld = pos.z;
        cam.setYRot(yaw);
        cam.setXRot(pitch);
        cam.yRotO = yaw;
        cam.xRotO = pitch;
        if (mc.getCameraEntity() != cam) {
            mc.setCameraEntity(cam);
        }
    }

    /** Origen, delante y derecha de un ancla en este instante. */
    private static Vec3[] frame(int a, float tt) {
        Vec3 o, f;
        switch (a) {
            case A_P -> {
                o = playerSpot();
                Vec3 v = sima.subtract(o);
                f = new Vec3(v.x, 0.0, v.z).normalize();
            }
            case A_PF -> {
                o = playerSpot();
                Vec3 v = base.subtract(o);
                f = new Vec3(v.x, 0.0, v.z).normalize();
            }
            case A_SIMA -> {
                o = sima;
                f = dir;
            }
            case A_GHEAD -> {
                o = giantHead(tt);
                f = dir;
            }
            case A_GCHEST -> {
                o = giantChest(tt);
                f = dir;
            }
            case A_BIG -> {
                o = bigChest(tt);
                f = bigFacing(Math.min(tt, Cine.T_LAUNCH));
            }
            case A_BHEAD -> {
                o = bigHead(tt);
                f = bigFacing(Math.min(tt, Cine.T_LAUNCH));
            }
            case A_BEAM -> {
                Vec3 s = handsPos(tt), g = giantChest(tt);
                o = s.lerp(g, 0.5);
                Vec3 v = g.subtract(s);
                f = new Vec3(v.x, 0.0, v.z).normalize();
            }
            default -> {
                o = base;
                f = new Vec3(0.0, 0.0, -1.0);
            }
        }
        return new Vec3[]{o, f, new Vec3(-f.z, 0.0, f.x)};
    }

    private static Vec3 at(int a, float tt, double x, double y, double z) {
        Vec3[] fr = frame(a, tt);
        return fr[0].add(fr[2].scale(x)).add(0.0, y, 0.0).add(fr[1].scale(z));
    }

    @SubscribeEvent
    public static void onAngles(ViewportEvent.ComputeCameraAngles e) {
        if (!active || t >= Cine.LEN) {
            return;
        }
        float tt = (float) (t + e.getPartialTick());
        e.setRoll(roll + Mth.sin(tt * 1.9F) * shake * 0.9F);
        e.setPitch(e.getPitch() + Mth.sin(tt * 2.7F + 1.3F) * shake * 0.6F);
        e.setYaw(e.getYaw() + Mth.sin(tt * 2.3F + 0.4F) * shake * 0.4F);
    }

    @SubscribeEvent
    public static void onFov(ViewportEvent.ComputeFov e) {
        if (active && t < Cine.LEN) {
            e.setFOV(fov);
        }
    }

    @SubscribeEvent
    public static void onInput(MovementInputUpdateEvent e) {
        if (active) {
            e.getInput().forwardImpulse = 0.0F;
            e.getInput().leftImpulse = 0.0F;
            e.getInput().up = e.getInput().down = e.getInput().left = e.getInput().right = false;
            e.getInput().jumping = false;
            e.getInput().shiftKeyDown = false;
        }
    }

    /** Lo que dice el guion durante la cinematica sale como subtitulo (el chat esta oculto). */
    @SuppressWarnings("removal") // shortcut: Forge 52 aun no tiene sustituto para los mensajes de sistema; revisar al cambiar de Forge
    @SubscribeEvent
    public static void onChat(ClientChatReceivedEvent.System e) {
        if (active && !e.isOverlay()) {
            sub = e.getMessage().getString();
            subT = Math.max(120, sub.length() * 3);
        }
    }

    // ================================================================== dibujo

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent e) {
        if (!active || t >= Cine.LEN || giant == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        float tt = t + e.getPartialTick();
        Vec3 camPos = e.getCamera().getPosition();
        if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
            if (tt < 1115) {
                drawGiant(buf, camPos, tt);
            }
            if (tt < Cine.T_LAUNCH + 80) {
                drawOtter(buf, camPos, tt);
            }
        } else if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
            VertexConsumer vc = buf.getBuffer(RenderType.lightning());
            Matrix4f m = new Matrix4f();
            drawEnergy(vc, m, camPos, tt);
            buf.endBatch(RenderType.lightning());
            drawAura(e, tt);
        }
    }

    private static void drawGiant(MultiBufferSource.BufferSource buf, Vec3 camPos, float tt) {
        GiganteModel g = giant;
        g.reset();
        float tremble = tt > Cine.T_HIT && tt < Cine.T_FALL ? Mth.sin(tt * 1.7F) * 0.04F : 0.0F;
        float swing = kf(tt, G_SWING);
        g.torso.xRot += Mth.sin(tt * 0.05F) * 0.02F;
        g.armR.xRot = kf(tt, G_ARM) + kf(tt, G_COVER) + swing + tremble;
        g.armL.xRot = kf(tt - 3.0F, G_ARM) - swing - tremble;
        g.armR.zRot = kf(tt, G_SPREAD);
        g.armL.zRot = -kf(tt, G_SPREAD);
        g.foreR.xRot = kf(tt, G_FORE);
        g.foreL.xRot = kf(tt - 3.0F, G_FORE);
        g.head.xRot = kf(tt, G_HEADP);
        g.head.yRot = kf(tt, G_HEADY);
        g.jaw.xRot = kf(tt, G_JAW) + (tt > Cine.T_ROAR && tt < 425 ? Mth.sin(tt * 2.1F) * 0.06F : 0.0F);
        g.legR.xRot = kf(tt, G_LEGR);
        g.legL.xRot = kf(tt, G_LEGL);
        g.shinR.xRot = Math.max(0.0F, -g.legR.xRot) * 1.1F;
        g.shinL.xRot = Math.max(0.0F, -g.legL.xRot) * 1.1F;
        for (int i = 0; i < g.kelp.length; i++) {
            g.kelp[i].xRot += Mth.sin(tt * 0.07F + i) * 0.12F;
            g.kelp[i].zRot += Mth.sin(tt * 0.05F + i * 1.7F) * 0.08F;
        }
        Vec3 feet = giantFeet(tt);
        float yaw = (float) Math.toDegrees(Math.atan2(-dir.x, dir.z));
        PoseStack ps = new PoseStack();
        ps.translate(feet.x - camPos.x, feet.y - camPos.y, feet.z - camPos.z);
        ps.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
        ps.mulPose(Axis.XP.rotation(-(kf(tt, G_PITCH) + tremble)));
        ps.scale(K * 16.0F, K * 16.0F, K * 16.0F);
        ps.scale(-1.0F, -1.0F, 1.0F);
        ps.translate(0.0F, -1.501F, 0.0F);
        ClientLevel l = Minecraft.getInstance().level;
        // la onda le ilumina mientras la sujeta
        int light = tt > Cine.T_HIT && tt < 1090 ? LightTexture.FULL_BRIGHT
            : LevelRenderer.getLightColor(l, BlockPos.containing(giantChest(tt)));
        RenderType main = RenderType.entityCutoutNoCull(GIANT_TEX), glow = RenderType.eyes(GIANT_GLOW);
        g.root.render(ps, buf.getBuffer(main), light, OverlayTexture.NO_OVERLAY);
        buf.endBatch(main);
        g.root.render(ps, buf.getBuffer(glow), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        buf.endBatch(glow);
    }

    private static void drawOtter(MultiBufferSource.BufferSource buf, Vec3 camPos, float tt) {
        Otter o = otter;
        o.pose(tt);
        Vec3 feet = bigFeet(tt);
        Vec3 f = bigFacing(tt);
        float yaw = (float) Math.toDegrees(Math.atan2(-f.x, f.z)) + kf(tt, B_TWIST);
        float lean = tt > Cine.T_LAUNCH ? Mth.clamp((tt - Cine.T_LAUNCH - 8) / 20.0F, 0.0F, 1.0F) * 1.0F : 0.0F;
        float jit = tt > Cine.T_POWER + 40 && tt < Cine.T_SSJ ? (R.nextFloat() - 0.5F) * 0.03F : 0.0F;
        PoseStack ps = new PoseStack();
        ps.translate(feet.x - camPos.x + jit, feet.y - camPos.y, feet.z - camPos.z + jit);
        ps.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
        ps.mulPose(Axis.XP.rotation(-lean));
        ps.scale(0.78F, 0.78F, 0.78F);
        ps.scale(-1.0F, -1.0F, 1.0F);
        ps.translate(0.0F, -1.501F, 0.0F);
        boolean ssj = tt >= Cine.T_SSJ;
        int light = ssj ? LightTexture.FULL_BRIGHT : LevelRenderer.getLightColor(Minecraft.getInstance().level, BlockPos.containing(top.add(0, 1, 0)));
        RenderType rt = RenderType.entityCutoutNoCull(ssj ? OTTER_SSJ : OTTER_TEX);
        o.root.render(ps, buf.getBuffer(rt), light, OverlayTexture.NO_OVERLAY);
        buf.endBatch(rt);
    }

    /** El aura de DMZ: blanca y temblorosa mientras carga; dorada (#FFD700) desde que se transforma. */
    private static void drawAura(RenderLevelStageEvent e, float tt) {
        if (tt < Cine.T_POWER || tt > Cine.T_LAUNCH + 80) {
            return;
        }
        float phase = tt * 0.5F;
        if (tt < Cine.T_SSJ) {
            float k = (tt - Cine.T_POWER) / (Cine.T_SSJ - Cine.T_POWER);
            float flicker = 0.55F + 0.45F * (R.nextFloat() < 0.25F ? 0.3F : 1.0F);
            DmzAura.draw(e.getCamera(), bigFeet(tt), 1.0F + 0.35F * k, 0.9F, DmzAura.BASE, Mth.clamp(k * 1.6F, 0.0F, 0.85F) * flicker, phase * 1.4F, tt);
            return;
        }
        float size = tt < Cine.T_SSJ + 12 ? Mth.lerp((tt - Cine.T_SSJ) / 12.0F, 2.0F, 1.3F)
            : tt > Cine.T_KAME && tt < Cine.T_FIRE ? 1.4F + 0.12F * Mth.sin(tt * 0.6F)
            : tt >= Cine.T_FIRE && tt < 1095 ? 1.6F
            : tt > Cine.T_CROUCH && tt < Cine.T_LAUNCH ? Mth.lerp((tt - Cine.T_CROUCH) / 20.0F, 1.25F, 1.9F)
            : 1.25F;
        float speed = tt > Cine.T_KAME && tt < 1095 ? 1.6F : 1.0F;
        DmzAura.draw(e.getCamera(), bigFeet(tt), size, 0.9F, DmzAura.SSJ, 1.0F, phase * speed, tt);
    }

    /** La onda (bola, rayo y estela): capas aditivas de blanco, cian y azul que tiemblan. */
    private static void drawEnergy(VertexConsumer vc, Matrix4f m, Vec3 camPos, float tt) {
        if (tt > Cine.T_KAME && tt < Cine.T_FIRE + 4) {
            Vec3 c = ballPos(tt).subtract(camPos);
            float r = Mth.lerp(Mth.clamp((tt - Cine.T_KAME) / 120.0F, 0.0F, 1.0F), 0.03F, 0.34F) * (1.0F + 0.1F * Mth.sin(tt * 1.3F));
            sphere(vc, m, c, r * 0.45F, 1.0F, 1.0F, 1.0F, 0.95F);
            sphere(vc, m, c, r * 0.8F, 0.55F, 0.9F, 1.0F, 0.6F);
            sphere(vc, m, c, r * 1.3F, 0.25F, 0.55F, 1.0F, 0.32F);
            sphere(vc, m, c, r * 2.0F, 0.15F, 0.35F, 1.0F, 0.14F);
        }
        float br = kf(tt, BEAM_R);
        if (tt >= Cine.T_FIRE && br > 0.01F) {
            Vec3 a = handsPos(tt).subtract(camPos), b = beamEnd(tt).subtract(camPos);
            float w = 1.0F + 0.06F * Mth.sin(tt * 2.3F);
            beam(vc, m, a, b, br * 0.35F * w, 1.0F, 1.0F, 1.0F, 0.95F, tt, 0.0F);
            beam(vc, m, a, b, br * 0.7F * w, 0.55F, 0.9F, 1.0F, 0.55F, tt, 0.06F);
            beam(vc, m, a, b, br * 1.05F, 0.25F, 0.55F, 1.0F, 0.32F, tt, 0.1F);
            beam(vc, m, a, b, br * 1.6F, 0.15F, 0.35F, 1.0F, 0.14F, tt, 0.14F);
            // la cabeza de la onda, mas gorda, y el destello en las manos
            float hr = br * (1.6F + 0.2F * Mth.sin(tt * 1.9F));
            sphere(vc, m, b, hr * 0.5F, 1.0F, 1.0F, 1.0F, 0.9F);
            sphere(vc, m, b, hr, 0.45F, 0.8F, 1.0F, 0.45F);
            sphere(vc, m, b, hr * 1.7F, 0.2F, 0.45F, 1.0F, 0.18F);
            sphere(vc, m, a, br * 0.8F, 0.8F, 0.95F, 1.0F, 0.7F);
        }
        // la estela dorada del vuelo, siempre de cara a la camara
        if (TRAIL.size() > 1) {
            Vec3 prev = null;
            int i = 0, n = TRAIL.size();
            for (Vec3 p : TRAIL) {
                if (prev != null) {
                    float k0 = 1.0F - (i - 1) / (float) n, k1 = 1.0F - i / (float) n;
                    ribbon(vc, m, prev.subtract(camPos), p.subtract(camPos), 0.55F * k0, 0.55F * k1, 1.0F, 0.84F, 0.2F, 0.55F * k0, 0.55F * k1);
                    ribbon(vc, m, prev.subtract(camPos), p.subtract(camPos), 0.22F * k0, 0.22F * k1, 1.0F, 1.0F, 0.85F, 0.8F * k0, 0.8F * k1);
                }
                prev = p;
                i++;
            }
        }
    }

    private static void sphere(VertexConsumer vc, Matrix4f m, Vec3 c, float r, float cr, float cg, float cb, float a) {
        int rings = 10, segs = 14;
        for (int i = 0; i < rings; i++) {
            double t0 = Math.PI * i / rings, t1 = Math.PI * (i + 1) / rings;
            for (int j = 0; j < segs; j++) {
                double p0 = Math.PI * 2 * j / segs, p1 = Math.PI * 2 * (j + 1) / segs;
                vert(vc, m, c, r, t0, p0, cr, cg, cb, a);
                vert(vc, m, c, r, t1, p0, cr, cg, cb, a);
                vert(vc, m, c, r, t1, p1, cr, cg, cb, a);
                vert(vc, m, c, r, t0, p1, cr, cg, cb, a);
            }
        }
    }

    private static void vert(VertexConsumer vc, Matrix4f m, Vec3 c, float r, double th, double ph, float cr, float cg, float cb, float a) {
        vc.addVertex(m, (float) (c.x + r * Math.sin(th) * Math.cos(ph)), (float) (c.y + r * Math.cos(th)), (float) (c.z + r * Math.sin(th) * Math.sin(ph)))
            .setColor(cr * a, cg * a, cb * a, a);
    }

    /** Tubo de a a b con radio que ondula a lo largo y en el tiempo (wobble = cuanto ondula). */
    private static void beam(VertexConsumer vc, Matrix4f m, Vec3 a, Vec3 b, float r, float cr, float cg, float cb, float al, float tt, float wobble) {
        Vec3 ax = b.subtract(a);
        double len = ax.length();
        if (len < 1.0E-3) {
            return;
        }
        Vec3 n = ax.scale(1.0 / len);
        Vec3 u = Math.abs(n.y) < 0.9 ? n.cross(new Vec3(0, 1, 0)).normalize() : n.cross(new Vec3(1, 0, 0)).normalize();
        Vec3 v = n.cross(u);
        int segs = 16, steps = Math.max(2, (int) (len / 1.5));
        for (int s = 0; s < steps; s++) {
            double z0 = len * s / steps, z1 = len * (s + 1) / steps;
            float taper0 = (float) Math.min(1.0, z0 / 1.2 + 0.35), taper1 = (float) Math.min(1.0, z1 / 1.2 + 0.35);
            float r0 = r * taper0 * (1.0F + wobble * Mth.sin((float) z0 * 1.7F - tt * 1.1F));
            float r1 = r * taper1 * (1.0F + wobble * Mth.sin((float) z1 * 1.7F - tt * 1.1F));
            for (int j = 0; j < segs; j++) {
                double p0 = Math.PI * 2 * j / segs, p1 = Math.PI * 2 * (j + 1) / segs;
                ring(vc, m, a, n, u, v, z0, r0, p0, cr, cg, cb, al);
                ring(vc, m, a, n, u, v, z1, r1, p0, cr, cg, cb, al);
                ring(vc, m, a, n, u, v, z1, r1, p1, cr, cg, cb, al);
                ring(vc, m, a, n, u, v, z0, r0, p1, cr, cg, cb, al);
            }
        }
    }

    private static void ring(VertexConsumer vc, Matrix4f m, Vec3 a, Vec3 n, Vec3 u, Vec3 v, double z, float r, double p,
                             float cr, float cg, float cb, float al) {
        Vec3 q = a.add(n.scale(z)).add(u.scale(Math.cos(p) * r)).add(v.scale(Math.sin(p) * r));
        vc.addVertex(m, (float) q.x, (float) q.y, (float) q.z).setColor(cr * al, cg * al, cb * al, al);
    }

    private static void ribbon(VertexConsumer vc, Matrix4f m, Vec3 a, Vec3 b, float w0, float w1, float cr, float cg, float cb, float a0, float a1) {
        Vec3 d = b.subtract(a);
        Vec3 side = d.cross(a.scale(-1.0));
        if (side.lengthSqr() < 1.0E-8) {
            return;
        }
        side = side.normalize();
        Vec3 p0 = a.add(side.scale(w0)), p1 = a.subtract(side.scale(w0)), p2 = b.subtract(side.scale(w1)), p3 = b.add(side.scale(w1));
        vc.addVertex(m, (float) p0.x, (float) p0.y, (float) p0.z).setColor(cr * a0, cg * a0, cb * a0, a0);
        vc.addVertex(m, (float) p1.x, (float) p1.y, (float) p1.z).setColor(cr * a0, cg * a0, cb * a0, a0);
        vc.addVertex(m, (float) p2.x, (float) p2.y, (float) p2.z).setColor(cr * a1, cg * a1, cb * a1, a1);
        vc.addVertex(m, (float) p3.x, (float) p3.y, (float) p3.z).setColor(cr * a1, cg * a1, cb * a1, a1);
        // y por detras, para que se vea desde los dos lados
        vc.addVertex(m, (float) p3.x, (float) p3.y, (float) p3.z).setColor(cr * a1, cg * a1, cb * a1, a1);
        vc.addVertex(m, (float) p2.x, (float) p2.y, (float) p2.z).setColor(cr * a1, cg * a1, cb * a1, a1);
        vc.addVertex(m, (float) p1.x, (float) p1.y, (float) p1.z).setColor(cr * a0, cg * a0, cb * a0, a0);
        vc.addVertex(m, (float) p0.x, (float) p0.y, (float) p0.z).setColor(cr * a0, cg * a0, cb * a0, a0);
    }

    // ================================================================== el abuelo (modelo de NutriaModel + cresta)

    /** Las piezas del modelo de la nutria (mismas cajas y UV que NutriaModel) posadas a mano para la escena. */
    private static final class Otter {
        final ModelPart root, body, neck, head, jaw, armR, armL, legR, legL, tail, tail2, tail3;
        final ModelPart scarf, glasses, kerchief, flower, lids;
        final ModelPart[] fur, tufts;

        Otter() {
            root = NutriaModel.createLayer().bakeRoot();
            body = root.getChild("body");
            neck = body.getChild("neck");
            scarf = neck.getChild("scarf");
            head = neck.getChild("head");
            jaw = head.getChild("snout").getChild("jaw");
            glasses = head.getChild("glasses");
            kerchief = head.getChild("kerchief");
            flower = head.getChild("flower");
            lids = head.getChild("lids");
            fur = NutriaModel.furParts(root);
            tufts = NutriaModel.furTufts(fur);
            armR = body.getChild("arm_r");
            armL = body.getChild("arm_l");
            legR = root.getChild("leg_r");
            legL = root.getChild("leg_l");
            tail = root.getChild("tail");
            tail2 = tail.getChild("tail2");
            tail3 = tail2.getChild("tail3");
        }

        /** De pie sobre las patas traseras (la postura erguida de NutriaModel) y encima las pistas B_*. */
        void pose(float tt) {
            root.getAllParts().forEach(ModelPart::resetPose);
            boolean flying = tt > Cine.T_LAUNCH;
            float fly = flying ? Mth.clamp((tt - Cine.T_LAUNCH) / 8.0F, 0.0F, 1.0F) : 0.0F;
            glasses.visible = tt < Cine.T_GLASSES + 23;
            kerchief.visible = false;
            flower.visible = false;
            scarf.visible = true;
            lids.visible = tt >= Cine.T_POWER && tt < Cine.T_SSJ - 2;
            float tremble = tt > Cine.T_POWER + 40 && tt < Cine.T_SSJ ? Mth.sin(tt * 3.1F) * 0.03F : 0.0F;
            body.y += 2.0F + kf(tt, B_CROUCH);
            body.xRot = -1.0F + kf(tt, B_BODY) + Mth.sin(tt * 0.08F) * 0.025F + tremble - 0.45F * fly;
            neck.xRot = 0.55F;
            float[] gz = gaze(tt);
            head.xRot = 0.45F + kf(tt, B_HEADP) + gz[1];
            head.yRot = gz[0];
            head.zRot = gz[0] * 0.4F; // ladea la cabeza al pasar de uno a otro, como quien cuenta
            armR.xRot = Mth.lerp(fly, kf(tt, B_ARMR), 1.25F) + tremble;
            armL.xRot = Mth.lerp(fly, kf(tt, B_ARML), 1.25F) - tremble;
            armR.zRot = Mth.lerp(fly, kf(tt, B_ZR), 0.15F);
            armL.zRot = Mth.lerp(fly, kf(tt, B_ZL), -0.15F);
            legR.y += 2.5F * (1.0F - fly);
            legL.y += 2.5F * (1.0F - fly);
            legR.xRot = Mth.lerp(fly, -1.35F, -0.15F);
            legL.xRot = Mth.lerp(fly, -1.35F, -0.15F);
            tail.y += 3.5F * (1.0F - fly);
            tail.xRot = Mth.lerp(fly, -0.55F, 0.6F);
            tail2.xRot = 0.35F;
            tail3.xRot = 0.2F;
            float sway = tt > Cine.T_SSJ ? 0.25F : 0.12F; // con el ki, la cola no para quieta
            tail.yRot = Mth.sin(tt * 0.12F) * sway;
            tail2.yRot = Mth.sin(tt * 0.12F - 0.8F) * sway * 1.3F;
            tail3.yRot = Mth.sin(tt * 0.12F - 1.6F) * sway * 1.6F;
            jaw.xRot = 0.0F; // ni una palabra
            NutriaModel.bristle(fur, tufts, bristle(tt), tt);
        }

        /**
         * Cuanto se le eriza el pelaje: nada hasta que aprieta los dientes; luego se le va levantando, aun castano, a golpes
         * (con el temblor); al transformarse estalla dorado, un poco mas largo de la cuenta, y se queda erizado del todo.
         */
        private static float bristle(float tt) {
            float rise = Cine.T_POWER + 40;
            if (tt < rise) {
                return 0.0F;
            }
            if (tt < Cine.T_SSJ) {
                float k = (tt - rise) / (Cine.T_SSJ - rise);
                return 0.55F * k * k * (0.85F + 0.15F * Mth.sin(tt * 1.7F));
            }
            float a = (tt - Cine.T_SSJ) / 8.0F, b = (tt - Cine.T_SSJ - 8) / 18.0F;
            return a < 1.0F ? Mth.lerp(a, 0.55F, 1.25F) : b < 1.0F ? Mth.lerp(b * b * (3.0F - 2.0F * b), 1.25F, 1.0F) : 1.0F;
        }
    }
}
