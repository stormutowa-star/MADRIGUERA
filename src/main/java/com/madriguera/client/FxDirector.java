package com.madriguera.client;

import com.madriguera.MadrigueraMod;
import com.madriguera.Reg;
import com.madriguera.story.Burrow;
import com.madriguera.story.Phase;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

/**
 * Director de efectos del cliente. Recibe la fase del servidor, genera entidades FX segun una tabla de ambiente
 * y ejecuta los sistemas Motion -> Emit -> Dust -> Life/Shake cada tick. Tambien tine la niebla (la Marea) y sacude la camara.
 */
@EventBusSubscriber(modid = MadrigueraMod.MODID, value = Dist.CLIENT)
public final class FxDirector {
    // indices de sonido
    static final int VIENTO = 0, LLUVIA = 1, TRUENO = 2, CRUJIDO = 3, TIERRA = 4, PASO = 5, GOLPE = 6, ARANAZO = 7, IMITACION = 8, PRESAGIO = 9;
    static final SoundEvent[] SND = {Reg.VIENTO, Reg.LLUVIA, Reg.TRUENO, Reg.CRUJIDO, Reg.TIERRA, Reg.PASO, Reg.GOLPE, Reg.ARANAZO, Reg.IMITACION, Reg.PRESAGIO};
    // donde suena un ambiente
    static final int P_ABOVE = 0, P_CEIL = 1, P_PLAYER = 2, P_FAR = 3;
    static final long STORMY = bits(Phase.STORM, Phase.GIRL, Phase.STORM2);

    /**
     * Tabla de ambiente (struct-of-arrays): en que fases, que sonido, cada cuanto, donde, y si sacude o suelta tierra.
     * La tormenta suena arriba y lejos (encima del techo, con volumen bajo y ficheros ya muy filtrados): se oye como
     * se oye escondido bajo tierra, no como si estuvieras en mitad de ella.
     */
    static final long[] A_PHASES = {
        bits(Phase.OMEN, Phase.INVITE, Phase.INSIDE), STORMY, STORMY, STORMY,
        STORMY, STORMY, bits(Phase.AFTER), bits(Phase.AFTER), bits(Phase.RUINS, Phase.DONE, Phase.TRAIL, Phase.ESCORT, Phase.TOWER, Phase.END2, Phase.ROAD, Phase.HEART, Phase.COAST, Phase.FARO, Phase.END3, Phase.MESA, Phase.END4,
            Phase.POD, Phase.COUNCIL, Phase.NEST, Phase.END5, Phase.NORTH6, Phase.REVEAL, Phase.RAGE, Phase.FALL, Phase.SPHERES), bits(Phase.DONE)};
    static final int[] A_SOUND = {PRESAGIO, VIENTO, LLUVIA, TRUENO, CRUJIDO, TIERRA, PASO, CRUJIDO, PRESAGIO, PASO};
    static final int[] A_MIN = {420, 196, 196, 300, 400, 350, 700, 500, 900, 2400};
    static final int[] A_MAX = {800, 204, 204, 800, 900, 800, 1300, 900, 1800, 4800};
    static final int[] A_PLACE = {P_PLAYER, P_ABOVE, P_ABOVE, P_FAR, P_CEIL, P_CEIL, P_FAR, P_CEIL, P_PLAYER, P_FAR};
    static final float[] A_VOL = {0.9F, 0.75F, 0.6F, 1.5F, 0.5F, 0.45F, 0.5F, 0.4F, 0.5F, 0.6F};
    static final float[] A_SHAKE = {0.0F, 0.0F, 0.0F, 0.9F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F};
    static final int[] A_DUST = {0, 0, 0, 30, 0, 25, 0, 0, 0, 0};
    static final int[] aNext = new int[A_SOUND.length];

    static final FxEcs W = new FxEcs(256);
    static final RandomSource R = RandomSource.create();
    static int phase;
    /** Capitulo final: los jugadores estan transformados (aura, pelo dorado y ojos en blanco: KiFx y RageLayer). */
    static boolean rage;
    static Burrow burrow;
    static int age;
    static float fog, fogO, shake;
    static final BlockParticleOption DIRT = new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.ROOTED_DIRT.defaultBlockState());

    private FxDirector() {
    }

    /** Mascara de fases (long: ya hay mas de 32). */
    private static long bits(int... ps) {
        long m = 0L;
        for (int p : ps) {
            m |= 1L << p;
        }
        return m;
    }

    // ================================================================== red

    public static void onState(int ph, boolean built, long origin, int dir, int steps, boolean rg) {
        if (ph != phase) {
            java.util.Arrays.fill(aNext, 0);
            KiFx.onPhase(ph);
        }
        phase = ph;
        if (rg && !rage) {
            KiFx.rageStarted(); // te transformas: el pelo crece desde ahora
        }
        rage = rg;
        burrow = built ? new Burrow(BlockPos.of(origin), Direction.from2DDataValue(dir), steps) : null;
    }

    public static void onFx(int code) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || burrow == null) {
            return;
        }
        Vec3 c = burrow.hallCenter();
        Vec3 rv = burrow.rightVec(), fv = burrow.fwdVec();
        double top = burrow.ceilY() + 2.5;
        switch (code) {
            case 1 -> { // trueno enorme
                W.emitter(c.x + R.nextInt(21) - 10, top + 8, c.z + R.nextInt(21) - 10, TRUENO, 3.0F, 0.95F + R.nextFloat() * 0.1F, 0, 1, 1);
                W.shake(2.2F, 50);
                W.dustFall(14, 50);
            }
            case 2 -> { // pasos que cruzan el techo de lado a lado
                int e = W.emitter(c.x - rv.x * 13, top, c.z - rv.z * 13, PASO, 1.4F, 0.95F, 0, 16, 17);
                if (e >= 0) {
                    W.add(e, FxEcs.VEL | FxEcs.DUST);
                    W.vx[e] = (float) (rv.x * 0.1);
                    W.vz[e] = (float) (rv.z * 0.1);
                    W.vy[e] = 0.0F;
                    W.dust[e] = 6;
                }
            }
            case 3 -> { // pasos que se alejan hacia la boca del tunel
                int e = W.emitter(c.x, top, c.z, PASO, 1.5F, 0.9F, 0, 18, 18);
                if (e >= 0) {
                    W.add(e, FxEcs.VEL | FxEcs.DUST);
                    W.vx[e] = (float) (-fv.x * 0.09);
                    W.vz[e] = (float) (-fv.z * 0.09);
                    W.vy[e] = 0.03F;
                    W.dvol[e] = -0.07F;
                    W.dust[e] = 3;
                }
            }
            case 4 -> { // toc toc toc ... toc toc toc
                BlockPos d = burrow.at(-1, 0, 1);
                W.emitter(d.getX() + 0.5, d.getY() + 0.5, d.getZ() + 0.5, GOLPE, 1.3F, 1.0F, 0, 9, 3);
                W.emitter(d.getX() + 0.5, d.getY() + 0.5, d.getZ() + 0.5, GOLPE, 1.5F, 0.9F, 55, 9, 3);
            }
            case 5 -> { // aranazos en la puerta
                BlockPos d = burrow.at(-1, 0, 1);
                W.emitter(d.getX() + 0.5, d.getY() + 0.3, d.getZ() + 0.5, ARANAZO, 1.2F, 1.0F, 0, 40, 3);
            }
            case 6 -> { // la voz que imita
                BlockPos d = burrow.at(-2, 0, 1);
                W.emitter(d.getX() + 0.5, d.getY() + 0.8, d.getZ() + 0.5, IMITACION, 1.4F, 1.0F, 0, 1, 1);
            }
            case 8 -> { // alguien llama a la puerta de fuera (lejos, al final del tunel)
                BlockPos d = burrow.mouthInner();
                W.emitter(d.getX() + 0.5, d.getY() + 0.8, d.getZ() + 0.5, GOLPE, 2.0F, 1.05F, 0, 9, 3);
                W.emitter(d.getX() + 0.5, d.getY() + 0.8, d.getZ() + 0.5, GOLPE, 2.2F, 0.95F, 45, 9, 4);
            }
            case 10 -> { // aranazos en la puerta de fuera
                BlockPos d = burrow.mouthInner();
                W.emitter(d.getX() + 0.5, d.getY() + 0.5, d.getZ() + 0.5, ARANAZO, 1.8F, 0.9F, 0, 40, 3);
            }
            case 11 -> { // la tierra entera ruge: la Marea arrasando la superficie
                W.emitter(c.x, top + 4, c.z, TRUENO, 2.0F, 0.55F, 0, 30, 4);
                W.shake(1.6F, 140);
                W.dustFall(18, 120);
            }
            case 12 -> Minecraft.getInstance().setScreen(new LoveScreen()); // Nerea se confiesa: ventana en mitad de la pantalla
            case 15 -> { // el abuelo rompe el mundo: todo tiembla, la luz lo llena todo, un rugido hondo
                LocalPlayer p = Minecraft.getInstance().player;
                if (p != null) {
                    W.emitter(p.getX(), p.getY() + 6, p.getZ(), TRUENO, 3.0F, 0.45F, 0, 30, 5);
                    level.playLocalSound(p.getX(), p.getY(), p.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.AMBIENT, 2.0F, 0.5F, false);
                }
                W.shake(3.2F, 160);
                KiFx.flash(1.0F);
                KiFx.downed = true; // la onda te tira al suelo
            }
            case 20 -> KiFx.drop(); // suelta la esfera
            case 16 -> KiFx.flash(0.85F); // destello blanco
            case 17 -> Minecraft.getInstance().setScreen(new WishScreen()); // Nacar: pide un deseo
            case 18 -> { // te transformas
                KiFx.downed = false;
                W.shake(1.8F, 50);
                KiFx.flash(1.0F);
            }
            case 19 -> KiFx.dragonLeaves(); // Nacar se deshace en lluvia
            case 13 -> { // capitulo 4: tiembla la casa del farero (se abre la sima en el fondo al descubierto)
                LocalPlayer p = Minecraft.getInstance().player;
                if (p != null) {
                    W.emitter(p.getX(), p.getY() + 1, p.getZ(), TRUENO, 2.0F, 0.5F, 0, 26, 4);
                    W.emitter(p.getX(), p.getY() + 2, p.getZ(), CRUJIDO, 1.2F, 0.7F, 10, 30, 3);
                    for (int i = 0; i < 4; i++) {
                        level.playLocalSound(p.getX(), p.getY() + 1, p.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS,
                            0.9F, 1.4F + R.nextFloat() * 0.5F, false); // los platos tintinean
                    }
                    for (int i = 0; i < 40; i++) {
                        level.addParticle(DIRT, p.getX() + R.nextGaussian() * 3, p.getY() + 2.6, p.getZ() + R.nextGaussian() * 3, 0, 0, 0);
                    }
                }
                W.shake(1.5F, 150);
            }
            case 14 -> { // la llama de la vela se tumba: un tintineo y un temblor apenas perceptible
                LocalPlayer p = Minecraft.getInstance().player;
                if (p != null) {
                    level.playLocalSound(p.getX(), p.getY() + 1, p.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.5F, 1.8F, false);
                    W.emitter(p.getX(), p.getY() + 3, p.getZ(), PRESAGIO, 0.8F, 0.6F, 0, 1, 1);
                }
                W.shake(0.25F, 40);
            }
            case 7 -> { // presagio: zumbido junto al jugador
                LocalPlayer p = Minecraft.getInstance().player;
                if (p != null) {
                    W.emitter(p.getX(), p.getY() + 2, p.getZ(), PRESAGIO, 1.2F, 0.9F, 0, 1, 1);
                }
            }
            default -> {
            }
        }
    }

    // ================================================================== tick

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        LocalPlayer player = mc.player;
        if (level == null || player == null) {
            W.clear();
            phase = 0;
            burrow = null;
            return;
        }
        if (mc.isPaused()) {
            return;
        }
        age++;
        boolean overworld = level.dimension() == Level.OVERWORLD;
        ambientSystem(level, player, overworld);
        motionSystem();
        emitSystem(level, player);
        dustSystem(level, player);
        shake = lifeSystem();
        weatherSystem(level, player, overworld);
    }

    /** Genera emisores de un solo disparo a partir de la tabla de ambiente. */
    private static void ambientSystem(ClientLevel level, LocalPlayer p, boolean overworld) {
        if (!overworld || burrow == null) {
            return;
        }
        boolean near = p.position().distanceToSqr(burrow.hallCenter()) < 60 * 60;
        for (int i = 0; i < A_SOUND.length; i++) {
            if ((A_PHASES[i] & (1L << phase)) == 0 || (A_PLACE[i] != P_PLAYER && !near)) {
                continue;
            }
            if (aNext[i] == 0) {
                aNext[i] = age + (i == 1 || i == 2 ? 1 : A_MIN[i] / 2 + R.nextInt(A_MIN[i]));
            }
            if (age < aNext[i]) {
                continue;
            }
            aNext[i] = age + A_MIN[i] + R.nextInt(A_MAX[i] - A_MIN[i] + 1);
            Vec3 at = place(A_PLACE[i], p);
            W.emitter(at.x, at.y, at.z, A_SOUND[i], A_VOL[i], 0.9F + R.nextFloat() * 0.2F, 0, 1, 1);
            if (A_SHAKE[i] > 0 && burrow.underground(p.blockPosition())) {
                W.shake(A_SHAKE[i] * (0.6F + R.nextFloat() * 0.6F), 30);
            }
            if (A_DUST[i] > 0) {
                if (A_PLACE[i] == P_CEIL) {
                    int e = W.spawn(FxEcs.POS | FxEcs.DUST | FxEcs.LIFE);
                    if (e >= 0) {
                        W.x[e] = at.x;
                        W.y[e] = at.y;
                        W.z[e] = at.z;
                        W.dust[e] = 3;
                        W.life[e] = W.maxLife[e] = A_DUST[i];
                    }
                } else {
                    W.dustFall(6, A_DUST[i]);
                }
            }
        }
    }

    private static Vec3 place(int where, LocalPlayer p) {
        Vec3 c = burrow.hallCenter();
        return switch (where) {
            case P_ABOVE -> new Vec3(p.getX() + R.nextInt(7) - 3, Math.max(burrow.ceilY() + 7, p.getY() + 9), p.getZ() + R.nextInt(7) - 3);
            case P_CEIL -> new Vec3(p.getX() + R.nextInt(9) - 4, burrow.ceilY() - 0.1, p.getZ() + R.nextInt(9) - 4);
            case P_FAR -> new Vec3(c.x + R.nextInt(31) - 15, burrow.ceilY() + 14, c.z + R.nextInt(31) - 15);
            default -> {
                float a = R.nextFloat() * Mth.TWO_PI;
                yield new Vec3(p.getX() + Mth.cos(a) * 8, p.getY() + 3, p.getZ() + Mth.sin(a) * 8);
            }
        };
    }

    private static void motionSystem() {
        for (int e = 0; e < W.hi(); e++) {
            if (W.has(e, FxEcs.POS | FxEcs.VEL)) {
                W.x[e] += W.vx[e];
                W.y[e] += W.vy[e];
                W.z[e] += W.vz[e];
            }
        }
    }

    private static void emitSystem(ClientLevel level, LocalPlayer p) {
        for (int e = 0; e < W.hi(); e++) {
            if (!W.has(e, FxEcs.POS | FxEcs.EMIT) || --W.timer[e] > 0) {
                continue;
            }
            float jitter = 0.94F + R.nextFloat() * 0.12F;
            if (W.vol[e] > 0.02F) {
                level.playLocalSound(W.x[e], W.y[e], W.z[e], SND[W.sound[e]], SoundSource.AMBIENT, W.vol[e], W.pitch[e] * jitter, false);
            }
            if (W.has(e, FxEcs.DUST) && burrow != null && burrow.underground(p.blockPosition())) {
                for (int i = 0; i < W.dust[e]; i++) {
                    level.addParticle(DIRT, W.x[e] + R.nextGaussian() * 0.6, burrow.ceilY() - 0.05, W.z[e] + R.nextGaussian() * 0.6, 0, 0, 0);
                }
            }
            W.vol[e] += W.dvol[e];
            W.timer[e] = W.period[e];
            if (--W.count[e] <= 0) {
                W.kill(e);
            }
        }
    }

    /** Tierra que cae del techo: continua (sin POS, alrededor del jugador) o en un punto (con POS). */
    private static void dustSystem(ClientLevel level, LocalPlayer p) {
        if (burrow == null || !burrow.underground(p.blockPosition())) {
            return;
        }
        for (int e = 0; e < W.hi(); e++) {
            if (!W.has(e, FxEcs.DUST | FxEcs.LIFE) || W.has(e, FxEcs.EMIT)) {
                continue;
            }
            boolean point = W.has(e, FxEcs.POS);
            for (int i = 0; i < W.dust[e]; i++) {
                double x = point ? W.x[e] + R.nextGaussian() * 0.4 : p.getX() + R.nextInt(11) - 5 + R.nextDouble();
                double z = point ? W.z[e] + R.nextGaussian() * 0.4 : p.getZ() + R.nextInt(11) - 5 + R.nextDouble();
                if (R.nextInt(3) == 0) {
                    level.addParticle(DIRT, x, burrow.ceilY() - 0.05, z, 0, 0, 0);
                }
            }
        }
    }

    /** Resta vida; devuelve la sacudida total de este tick. */
    private static float lifeSystem() {
        float total = 0.0F;
        for (int e = 0; e < W.hi(); e++) {
            if (!W.has(e, FxEcs.LIFE)) {
                continue;
            }
            if (W.has(e, FxEcs.SHAKE)) {
                float k = (float) W.life[e] / W.maxLife[e];
                total += W.amp[e] * k * k;
            }
            if (--W.life[e] <= 0) {
                W.kill(e);
            }
        }
        return total;
    }

    /** Fuera, durante la Marea: ceniza y chispas violetas en el aire; y el factor de niebla. */
    private static void weatherSystem(ClientLevel level, LocalPlayer p, boolean overworld) {
        BlockPos eye = BlockPos.containing(p.getEyePosition());
        boolean outside = overworld && level.canSeeSky(eye);
        float target = 0.0F;
        if (overworld && burrow != null) {
            target = switch (phase) {
                case Phase.OMEN, Phase.INVITE, Phase.INSIDE -> outside ? 0.45F : 0.0F;
                case Phase.STORM, Phase.GIRL, Phase.STORM2 -> outside ? 1.0F : 0.0F;
                case Phase.AFTER -> outside ? 0.7F : 0.0F;
                case Phase.DAWN, Phase.RUINS, Phase.DONE, Phase.TRAIL, Phase.ESCORT, Phase.TOWER, Phase.END2, Phase.ROAD, Phase.HEART, Phase.COAST, Phase.FARO, Phase.END3,
                    Phase.MESA, Phase.ALZA, Phase.END4, Phase.POD, Phase.COUNCIL, Phase.NEST, Phase.END5, Phase.NORTH6, Phase.FALL, Phase.SPHERES
                    -> outside ? 0.6F : 0.0F;
                case Phase.REVEAL, Phase.RAGE, Phase.DUEL -> outside ? 0.75F : 0.0F;
                case Phase.DRAGON -> outside ? 0.5F : 0.0F;
                default -> 0.0F;
            };
        }
        fogO = fog;
        fog += (target - fog) * 0.03F;
        if (outside && Phase.storming(phase) && burrow != null) {
            for (int i = 0; i < 10; i++) {
                double x = p.getX() + R.nextGaussian() * 7, y = p.getY() + R.nextDouble() * 6 - 1, z = p.getZ() + R.nextGaussian() * 7;
                level.addParticle(i < 7 ? ParticleTypes.ASH : ParticleTypes.REVERSE_PORTAL, x, y, z, 0.02, -0.01, 0.0);
            }
        } else if (outside && (phase == Phase.REVEAL || phase == Phase.RAGE || phase == Phase.DUEL) && burrow != null) {
            // el mundo roto: ceniza dorada y brasas que suben
            for (int i = 0; i < 8; i++) {
                double x = p.getX() + R.nextGaussian() * 9, y = p.getY() + R.nextDouble() * 8 - 2, z = p.getZ() + R.nextGaussian() * 9;
                level.addParticle(i < 4 ? ParticleTypes.ASH : i < 6 ? ParticleTypes.WHITE_ASH : ParticleTypes.SMALL_FLAME, x, y, z, 0.0, i >= 6 ? 0.04 : -0.02, 0.0);
            }
        } else if (outside && phase >= Phase.DAWN && phase < Phase.DRAGON && burrow != null) {
            // el mundo despues: ceniza que cae despacio y alguna chispa violeta suelta
            for (int i = 0; i < 6; i++) {
                double x = p.getX() + R.nextGaussian() * 9, y = p.getY() + R.nextDouble() * 8, z = p.getZ() + R.nextGaussian() * 9;
                level.addParticle(i < 4 ? ParticleTypes.ASH : i < 5 ? ParticleTypes.WHITE_ASH : ParticleTypes.REVERSE_PORTAL, x, y, z, 0.0, -0.02, 0.0);
            }
        }
    }

    // ================================================================== niebla y camara

    private static float fogK(double partial) {
        return (float) Mth.lerp(partial, fogO, fog);
    }

    private static float[] fogColor() {
        return switch (phase) {
            case Phase.STORM, Phase.GIRL, Phase.STORM2 -> new float[]{0.24F, 0.09F, 0.33F};
            case Phase.AFTER -> new float[]{0.33F, 0.31F, 0.37F};
            case Phase.DAWN, Phase.RUINS, Phase.DONE, Phase.TRAIL, Phase.ESCORT, Phase.TOWER, Phase.END2, Phase.ROAD, Phase.HEART, Phase.COAST, Phase.FARO, Phase.END3,
                Phase.MESA, Phase.ALZA, Phase.END4, Phase.POD, Phase.COUNCIL, Phase.NEST, Phase.END5, Phase.FALL, Phase.SPHERES
                -> new float[]{0.43F, 0.40F, 0.42F};
            case Phase.NORTH6 -> new float[]{0.58F, 0.47F, 0.30F}; // ceniza dorada: la estela cayo cerca
            case Phase.REVEAL, Phase.RAGE, Phase.DUEL -> new float[]{0.52F, 0.26F, 0.10F}; // el cielo arde
            case Phase.DRAGON -> new float[]{0.06F, 0.13F, 0.18F}; // noche de mar
            default -> new float[]{0.55F, 0.42F, 0.58F};
        };
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onFogColor(ViewportEvent.ComputeFogColor e) {
        float k = fogK(e.getPartialTick());
        if (k < 0.003F) {
            return;
        }
        float[] c = fogColor();
        e.setRed(Mth.lerp(k, e.getRed(), c[0]));
        e.setGreen(Mth.lerp(k, e.getGreen(), c[1]));
        e.setBlue(Mth.lerp(k, e.getBlue(), c[2]));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onFog(ViewportEvent.RenderFog e) {
        float k = fogK(e.getPartialTick());
        if (k < 0.003F) {
            return;
        }
        // en la cinematica la niebla se abre: el faro, la sima y el cielo tienen que verse enteros
        // en el final hay que ver al abuelo volando y a Nacar entero: la niebla se abre
        float far = Cinematic.active ? 170.0F : phase >= Phase.REVEAL && phase <= Phase.DRAGON ? 72.0F
            : Phase.storming(phase) ? 7.0F : phase == Phase.AFTER ? 22.0F : phase >= Phase.DAWN ? 40.0F : 48.0F;
        e.setNearPlaneDistance(Mth.lerp(k, e.getNearPlaneDistance(), -2.0F));
        e.setFarPlaneDistance(Mth.lerp(k, e.getFarPlaneDistance(), far));
        e.setCanceled(true);
    }

    /**
     * Penumbra: bajo tierra, los bordes de la pantalla se oscurecen un poco (menos cerca del fuego). No tine nada:
     * la luz calida va en puntos (fogata y lamparas, con su resplandor en el modelo), no repartida por toda la madriguera.
     * Capa del HUD registrada en ClientSetup (AddGuiOverlayLayersEvent).
     */
    static void firelight(GuiGraphics g, DeltaTracker dt) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || burrow == null || mc.options.hideGui || !burrow.underground(p.blockPosition())) {
            return;
        }
        float near = Mth.clamp(1.0F - (float) p.position().distanceTo(Vec3.atCenterOf(burrow.fire())) / 14.0F, 0.0F, 1.0F);
        int edge = (int) (110 * (1.0F - 0.4F * near));
        int w = g.guiWidth(), h = g.guiHeight(), band = h / 3;
        g.fillGradient(0, 0, w, band, edge << 24 | 0x0E0703, 0x000E0703);
        g.fillGradient(0, h - band, w, h, 0x000E0703, edge << 24 | 0x0E0703);
    }

    @SubscribeEvent
    public static void onCamera(ViewportEvent.ComputeCameraAngles e) {
        if (shake < 0.01F) {
            return;
        }
        float t = (float) (age + e.getPartialTick());
        e.setRoll(e.getRoll() + Mth.sin(t * 1.9F) * shake * 0.9F);
        e.setPitch(e.getPitch() + Mth.sin(t * 2.7F + 1.3F) * shake * 0.6F);
        e.setYaw(e.getYaw() + Mth.sin(t * 2.3F + 0.4F) * shake * 0.4F);
    }
}
