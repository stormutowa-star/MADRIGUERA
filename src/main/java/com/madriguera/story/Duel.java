package com.madriguera.story;

import com.madriguera.Reg;
import com.madriguera.entity.BigotesEntity;
import com.madriguera.entity.KiBlastEntity;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * El combate final (fase DUEL): el abuelo en su forma real contra ti transformado. Sin IA de vanilla: este sistema lo mueve
 * (vuela a tu alrededor) y elige ataques de una tabla struct-of-arrays (aviso, tiempo activo, enfriamiento, desde que tramo
 * de vida sale y con que peso). Por debajo del 15 % de vida ya no le entra nada: solo le acaba el choque de ondas de su
 * ataque final (FINAL), que ganas aporreando el clic derecho con el ki. Si lo pierdes, te levantas y vuelve a intentarlo.
 * No puedes morir en la pelea (Story.onDeath): la ira te levanta, y el se cura un poco.
 * El estado es estatico (se pierde al cerrar el servidor: el combate sigue desde «pensando», con la vida que tenga).
 */
public final class Duel {
    public static final double BOSS_HP = 600.0;
    /** Vida (fraccion) por debajo de la cual solo le acaba el choque de ondas. */
    static final float FLOOR = 0.15F;

    // ------------------------------------------------------------------ tabla de ataques
    static final int VOLLEY = 0, RUSH = 1, ONDA = 2, RAIN = 3, BLINK = 4, FINAL = 5;
    static final String[] NAME = {"rafaga", "embestida", "onda", "lluvia", "parpadeo", "onda final"};
    /** Ticks de aviso (se ve venir), ticks activo, enfriamiento despues, tramo minimo (1 = desde el principio, 2 = media vida, 3 = final). */
    static final int[] WIND = {20, 24, 46, 24, 10, 100};
    static final int[] ACTIVE = {30, 22, 30, 50, 14, 30};
    static final int[] COOL = {30, 34, 46, 40, 26, 160};
    static final int[] TIER = {1, 1, 1, 2, 2, 3};
    static final int[] WEIGHT = {4, 3, 2, 3, 3, 0}; // la onda final nunca sale al azar
    /** Dano de cada golpe del abuelo (antes de la resistencia de la ira). */
    static final float HIT_BLAST = 5.0F, HIT_RUSH = 9.0F, HIT_BEAM = 4.0F, HIT_RAIN = 4.0F, HIT_BLINK = 8.0F, HIT_FINAL = 7.0F;
    /** Tu dano: rafaga, onda (minima y por tick de carga), y lo que empuja cada clic en el choque. */
    static final float YOU_BLAST = 9.0F, YOU_ONDA = 22.0F, YOU_ONDA_PER_TICK = 0.9F, CLASH_PUSH = 6.5F, CLASH_DRAIN = 0.42F;
    static final int CHARGE_MIN = 14, CLASH_MAX = 400;

    // ------------------------------------------------------------------ estado
    private static int atk = -1, at, cool = 60, tauntStep, lastFallTaunt;
    /** Ya ha dicho su primera frase y se ha puesto en su forma real (se rehace si el servidor se reinicia a mitad). */
    private static boolean greeted;
    private static Vec3 aim, finalSpot;
    private static boolean clash;
    private static float meter;
    private static int clashT;
    private static UUID clashWith;
    private static final Map<UUID, Long> BLAST_CD = new HashMap<>(), PRESS_CD = new HashMap<>();

    private Duel() {
    }

    static void reset() {
        atk = -1;
        at = 0;
        cool = 60;
        tauntStep = 0;
        greeted = false;
        clash = false;
        aim = null;
        finalSpot = null;
        BLAST_CD.clear();
        PRESS_CD.clear();
    }

    /** Autocomprobacion al arrancar: la tabla esta completa, la onda final es la unica de su tramo y nunca sale al azar. */
    public static void selfCheck() {
        int n = NAME.length;
        if (WIND.length != n || ACTIVE.length != n || COOL.length != n || TIER.length != n || WEIGHT.length != n) {
            throw new IllegalStateException("Duel: la tabla de ataques tiene columnas de distinto largo");
        }
        for (int i = 0; i < n; i++) {
            if (WIND[i] <= 0 || ACTIVE[i] <= 0 || COOL[i] <= 0 || (TIER[i] == 3) != (i == FINAL) || (i == FINAL) != (WEIGHT[i] == 0)) {
                throw new IllegalStateException("Duel: ataque mal definido: " + NAME[i]);
            }
        }
        if (FLOOR <= 0.0F || FLOOR >= 0.5F || CLASH_PUSH <= CLASH_DRAIN * 2) {
            throw new IllegalStateException("Duel: el suelo de vida o el choque no se pueden ganar");
        }
    }

    // ================================================================== reglas de dano

    /** Lo que le entra al abuelo de un golpe: solo de jugadores, solo en el combate, y nunca por debajo del suelo. */
    public static float allowedDamage(ServerLevel sl, BigotesEntity b, DamageSource src, float amount) {
        BurrowData d = BurrowData.get(sl);
        if (d.phase != Phase.DUEL || !(src.getEntity() instanceof Player) || b.form() != BigotesEntity.TRUE || clash) {
            return 0.0F;
        }
        float floor = FLOOR * b.getMaxHealth();
        float allowed = Math.min(amount, b.getHealth() - floor);
        if (allowed <= 0.0F) {
            // ya no le entra nada: un destello dorado y una risa; le acaba la onda final
            sl.sendParticles(ParticleTypes.FLASH, b.getX(), b.getY() + 2.0, b.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
            sl.playSound(null, b.blockPosition(), Reg.KI_SPARKS, SoundSource.HOSTILE, 1.0F, 1.3F);
            if (atk != FINAL && atk >= 0 && sl.random.nextInt(4) == 0) {
                atk = -1;
                cool = 0; // le has puesto contra las cuerdas: va a por la onda final
            }
            return 0.0F;
        }
        return allowed;
    }

    /** La barra de vida del abuelo solo se ve en el combate. */
    public static boolean barVisible(ServerLevel sl) {
        return BurrowData.get(sl).phase == Phase.DUEL;
    }

    /** Ibas a caer: la ira te levanta (con un tercio de la vida) y el se cura un poco. Desde la ruptura del mundo hasta que cae. */
    static void onPlayerDown(ServerLevel sl, BurrowData d, ServerPlayer p) {
        p.setHealth(Math.max(4.0F, p.getMaxHealth() * 0.35F));
        p.invulnerableTime = 60;
        p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1, false, false));
        sl.sendParticles(ParticleTypes.FLASH, p.getX(), p.getY() + 1.0, p.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
        sl.playSound(null, p.blockPosition(), Reg.KI_AURA, SoundSource.PLAYERS, 1.5F, 0.8F);
        if (d.phase == Phase.DUEL) {
            BigotesEntity b = Finale.boss(sl, d);
            if (b != null) {
                b.setHealth(Math.min(b.getMaxHealth(), b.getHealth() + b.getMaxHealth() * 0.06F));
            }
            if (sl.getGameTime() - lastFallTaunt > 400) {
                lastFallTaunt = (int) sl.getGameTime();
                Story.W.say(Script.BOSS, Script.DUEL_TAUNTS[5], 0);
            }
        }
        p.displayClientMessage(Component.literal("Te levantas. La ira no te deja caer.").withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC), true);
    }

    // ================================================================== el combate (cada tick en DUEL)

    static void tick(ServerLevel sl, BurrowData d) {
        BigotesEntity b = Finale.boss(sl, d);
        ServerPlayer p = b != null ? Story.nearestPlayer(sl, b) : null;
        if (b == null || p == null) {
            return;
        }
        if (!greeted) {
            greeted = true;
            b.setForm(BigotesEntity.TRUE);
            Story.W.say(Script.BOSS, Script.DUEL_TAUNTS[0], 0);
        }
        float f = b.getHealth() / b.getMaxHealth();
        int step = f > 0.75F ? 0 : f > 0.5F ? 1 : f > 0.25F ? 2 : 3;
        if (step > tauntStep) {
            tauntStep = step;
            Story.W.say(Script.BOSS, Script.DUEL_TAUNTS[step], 0);
        }
        if (clash) {
            clashTick(sl, d, b);
            return;
        }
        // si te alejas mucho, te sigue de un salto
        if (b.distanceToSqr(p) > 48 * 48) {
            Vec3 near = p.position().add(flatLook(p).scale(10)).add(0, 4, 0);
            b.teleportTo(near.x, near.y, near.z);
            sl.playSound(null, b.blockPosition(), Reg.KI_KNOCK, SoundSource.HOSTILE, 1.5F, 1.2F);
        }
        int tier = f <= FLOOR + 0.01F ? 3 : f <= 0.5F ? 2 : 1;
        if (atk < 0) {
            hover(b, p, sl.getGameTime());
            b.setAct(BigotesEntity.IDLE);
            if (--cool <= 0) {
                atk = tier == 3 ? FINAL : pick(sl, tier);
                at = 0;
                aim = null;
                finalSpot = null;
            }
            return;
        }
        run(sl, d, b, p, tier);
        if (atk >= 0 && ++at >= WIND[atk] + ACTIVE[atk]) {
            cool = Math.round(COOL[atk] * (tier >= 2 ? 0.7F : 1.0F));
            atk = -1;
            b.setAct(BigotesEntity.IDLE);
        }
    }

    private static int pick(ServerLevel sl, int tier) {
        int total = 0;
        for (int i = 0; i < NAME.length; i++) {
            total += TIER[i] <= tier ? WEIGHT[i] : 0;
        }
        int r = sl.random.nextInt(Math.max(1, total));
        for (int i = 0; i < NAME.length; i++) {
            if (TIER[i] <= tier && WEIGHT[i] > 0 && (r -= WEIGHT[i]) < 0) {
                return i;
            }
        }
        return VOLLEY;
    }

    /** Entre ataque y ataque: da vueltas a tu alrededor, a unos 8 bloques y algo por encima, sin dejar de mirarte. */
    private static void hover(BigotesEntity b, ServerPlayer p, long time) {
        double a = time * 0.025 + b.getId();
        Vec3 target = p.position().add(Math.cos(a) * 8.0, 3.0 + Math.sin(time * 0.07) * 0.8, Math.sin(a) * 8.0);
        glide(b, target, 0.55);
        face(b, p.getEyePosition());
    }

    static void glide(BigotesEntity b, Vec3 target, double max) {
        Vec3 d = target.subtract(b.position());
        double len = d.length();
        if (len > max) {
            d = d.scale(max / len);
        } else {
            d = d.scale(0.35);
        }
        b.setPos(b.getX() + d.x, b.getY() + d.y, b.getZ() + d.z);
        b.setDeltaMovement(d);
    }

    static void face(BigotesEntity b, Vec3 at) {
        double dx = at.x - b.getX(), dy = at.y - b.getEyeY(), dz = at.z - b.getZ();
        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        float pitch = (float) -(Mth.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * Mth.RAD_TO_DEG);
        b.setYRot(yaw);
        b.setYHeadRot(yaw);
        b.setYBodyRot(yaw);
        b.setXRot(pitch);
    }

    /** Donde tiene las manos (para rafagas y ondas): delante del pecho. */
    static Vec3 hands(BigotesEntity b) {
        Vec3 f = Vec3.directionFromRotation(0.0F, b.getYRot());
        return b.position().add(f.scale(0.9)).add(0.0, b.form() == BigotesEntity.TRUE ? 2.0 : 0.5, 0.0);
    }

    /** Hacia donde mira en horizontal (si mira justo arriba o abajo, hacia donde tiene el cuerpo). */
    private static Vec3 flatLook(Player p) {
        Vec3 v = p.getLookAngle().multiply(1, 0, 1);
        return v.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0.0F, p.getYRot()) : v.normalize();
    }

    private static Vec3 playerHands(Player p) {
        return p.getEyePosition().add(p.getLookAngle().scale(0.8)).add(0.0, -0.35, 0.0);
    }

    private static void run(ServerLevel sl, BurrowData d, BigotesEntity b, ServerPlayer p, int tier) {
        int w = WIND[atk];
        boolean winding = at < w;
        int a = at - w; // tick dentro de la parte activa
        Vec3 hands = hands(b);
        switch (atk) {
            case VOLLEY -> {
                face(b, p.getEyePosition());
                b.setAct(BigotesEntity.BLAST);
                if (at == 0) {
                    sl.playSound(null, b.blockPosition(), Reg.KI_SPARKS, SoundSource.HOSTILE, 1.4F, 1.0F);
                }
                if (winding) {
                    sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, hands.x, hands.y, hands.z, 3, 0.2, 0.2, 0.2, 0.05);
                    hover(b, p, sl.getGameTime());
                } else if (a % 6 == 0) {
                    Vec3 lead = p.getEyePosition().add(p.getDeltaMovement().scale(6.0)).add(0.0, -0.4, 0.0);
                    Vec3 v = lead.subtract(hands).normalize().scale(1.15);
                    KiBlastEntity.shoot(sl, b, hands, v, HIT_BLAST, 0.42F, p, 0.03F);
                    b.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                }
            }
            case RUSH -> {
                if (winding) {
                    b.setAct(BigotesEntity.CHARGE);
                    face(b, p.getEyePosition());
                    if (at == 0) {
                        sl.playSound(null, b.blockPosition(), Reg.KI_AURA, SoundSource.HOSTILE, 1.6F, 1.1F);
                    }
                    sl.sendParticles(ParticleTypes.END_ROD, b.getX(), b.getY() + 1.6, b.getZ(), 4, 0.6, 1.2, 0.6, 0.08);
                } else {
                    b.setAct(BigotesEntity.PUNCH);
                    glide(b, p.position().add(0.0, 0.3, 0.0), 1.6);
                    face(b, p.getEyePosition());
                    if (b.distanceTo(p) < 2.6) {
                        hit(sl, b, p, HIT_RUSH, 1.6);
                        at = w + ACTIVE[atk]; // golpe dado: se acaba la embestida
                    }
                }
            }
            case ONDA -> beam(sl, b, p, winding, a, HIT_BEAM, 0.7F);
            case RAIN -> {
                b.setAct(BigotesEntity.RAISE);
                if (winding) {
                    glide(b, p.position().add(0.0, 12.0, 0.0), 0.8);
                    face(b, p.getEyePosition());
                } else if (a % 3 == 0) {
                    Vec3 drop = p.position().add(sl.random.nextGaussian() * 3.5, 0.0, sl.random.nextGaussian() * 3.5);
                    Vec3 from = hands.add(sl.random.nextGaussian(), 0.5, sl.random.nextGaussian());
                    KiBlastEntity.shoot(sl, b, from, drop.subtract(from).normalize().scale(1.0), HIT_RAIN, 0.36F, null, 0.0F);
                }
            }
            case BLINK -> {
                if (at == 0) {
                    // aparece a tu espalda con un chasquido: tienes medio segundo para apartarte
                    Vec3 back = p.position().subtract(flatLook(p).scale(2.6)).add(0.0, 0.2, 0.0);
                    sl.sendParticles(ParticleTypes.FLASH, b.getX(), b.getY() + 1.6, b.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
                    b.teleportTo(back.x, back.y, back.z);
                    sl.playSound(null, b.blockPosition(), Reg.KI_KNOCK, SoundSource.HOSTILE, 1.6F, 1.4F);
                }
                b.setAct(BigotesEntity.PUNCH);
                face(b, p.getEyePosition());
                if (at == w && b.distanceTo(p) < 3.2) {
                    hit(sl, b, p, HIT_BLINK, 1.3);
                }
            }
            case FINAL -> finalTick(sl, d, b, p, winding, a);
            default -> {
            }
        }
    }

    /** Onda: carga con aviso, apunta a donde estabas al soltarla (te puedes apartar) y quema lo que toque. */
    private static void beam(ServerLevel sl, BigotesEntity b, ServerPlayer p, boolean winding, int a, float dmg, float width) {
        Vec3 hands = hands(b);
        if (winding) {
            b.setAct(BigotesEntity.CHARGE);
            face(b, p.getEyePosition());
            if (at == 0) {
                sl.playSound(null, b.blockPosition(), Reg.KI_KAME_CHARGE, SoundSource.HOSTILE, 2.0F, 1.0F);
            }
            for (int i = 0; i < 2; i++) {
                Vec3 from = hands.add(sl.random.nextGaussian() * 1.4, sl.random.nextGaussian() * 1.4, sl.random.nextGaussian() * 1.4);
                Vec3 v = hands.subtract(from).scale(0.15);
                sl.sendParticles(ParticleTypes.END_ROD, from.x, from.y, from.z, 0, v.x, v.y, v.z, 1.0);
            }
            aim = p.getEyePosition().add(0.0, -0.3, 0.0);
            return;
        }
        if (a == 0) {
            sl.playSound(null, b.blockPosition(), Reg.KI_KAME_FIRE, SoundSource.HOSTILE, 2.5F, 0.9F);
        }
        b.setAct(BigotesEntity.BEAM);
        Vec3 dir = aim.subtract(hands).normalize();
        Vec3 end = hands.add(dir.scale(48.0));
        if (a % 2 == 0) {
            Net.beam(sl, hands, end, width, false, 4);
        }
        if (a % 4 == 0) {
            for (ServerPlayer q : sl.players()) {
                if (!q.isSpectator() && distToSegment(q.getBoundingBox().getCenter(), hands, end) < 1.4) {
                    hit(sl, b, q, dmg, 0.6);
                }
            }
        }
    }

    private static void hit(ServerLevel sl, BigotesEntity b, ServerPlayer p, float dmg, double knock) {
        p.hurt(sl.damageSources().mobAttack(b), dmg);
        Vec3 push = p.position().subtract(b.position()).multiply(1, 0, 1);
        push = push.lengthSqr() < 1.0E-4 ? flatLook(p).scale(-knock) : push.normalize().scale(knock);
        p.push(push.x, 0.35, push.z);
        p.hurtMarked = true;
        b.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        sl.sendParticles(ParticleTypes.EXPLOSION, p.getX(), p.getY() + 1.0, p.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
        sl.playSound(null, p.blockPosition(), Reg.KI_KNOCK, SoundSource.HOSTILE, 1.5F, 1.0F);
    }

    static double distToSegment(Vec3 p, Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double t = Mth.clamp(p.subtract(a).dot(ab) / Math.max(1.0E-6, ab.lengthSqr()), 0.0, 1.0);
        return p.distanceTo(a.add(ab.scale(t)));
    }

    // ================================================================== la onda final y el choque

    private static void finalTick(ServerLevel sl, BurrowData d, BigotesEntity b, ServerPlayer p, boolean winding, int a) {
        if (at == 0) {
            Vec3 away = b.position().subtract(p.position()).multiply(1, 0, 1);
            away = away.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : away.normalize();
            finalSpot = p.position().add(away.scale(16.0)).add(0.0, 6.0, 0.0);
            Story.W.say(Script.BOSS, Script.DUEL_TAUNTS[4], 0);
        }
        if (winding) {
            glide(b, finalSpot, 0.7);
            if (at % 10 == 0) {
                for (ServerPlayer q : sl.players()) {
                    q.displayClientMessage(Component.literal("¡Va a lanzar su onda final! Carga la tuya: mantén ").append(Component.keybind("key.madriguera.ki"))
                        .append(Component.literal(" y suéltala.")).withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD), true);
                }
            }
            if (at % 20 == 0) {
                Vec3 hands = hands(b);
                sl.sendParticles(ParticleTypes.FLASH, hands.x, hands.y, hands.z, 1, 0.0, 0.0, 0.0, 0.0);
            }
        }
        beam(sl, b, p, winding, a, HIT_FINAL, 1.1F);
    }

    /** Has soltado tu onda mientras el carga o lanza la suya: las dos se encuentran. */
    private static void startClash(ServerLevel sl, BigotesEntity b, ServerPlayer p) {
        clash = true;
        meter = 50.0F;
        clashT = 0;
        clashWith = p.getUUID();
        b.setAct(BigotesEntity.BEAM);
        face(b, p.getEyePosition());
        sl.playSound(null, b.blockPosition(), Reg.KI_KAME_FIRE, SoundSource.HOSTILE, 3.0F, 0.8F);
        sl.playSound(null, p.blockPosition(), Reg.KI_KAME_FIRE, SoundSource.PLAYERS, 3.0F, 1.1F);
        for (ServerPlayer q : sl.players()) {
            Net.fx(q, Script.FX_FLASH - Script.FX_BASE);
        }
    }

    private static void clashTick(ServerLevel sl, BurrowData d, BigotesEntity b) {
        ServerPlayer p = sl.getServer().getPlayerList().getPlayer(clashWith);
        if (p == null || p.level() != sl) {
            clash = false; // se fue: el choque se deshace y el abuelo vuelve a empezar
            atk = -1;
            cool = 80;
            return;
        }
        clashT++;
        meter -= CLASH_DRAIN;
        p.setDeltaMovement(Vec3.ZERO);
        p.hurtMarked = true;
        Vec3 ph = playerHands(p), bh = hands(b);
        face(b, p.getEyePosition());
        Vec3 meet = ph.lerp(bh, Mth.clamp(meter / 100.0F, 0.02F, 0.98F));
        if (clashT % 2 == 0) {
            Net.beam(sl, ph, meet, 0.9F, true, 3);
            Net.beam(sl, bh, meet, 1.1F, false, 3);
        }
        sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, meet.x, meet.y, meet.z, 8, 0.6, 0.6, 0.6, 0.4);
        sl.sendParticles(ParticleTypes.FIREWORK, meet.x, meet.y, meet.z, 3, 0.3, 0.3, 0.3, 0.2);
        if (clashT % 20 == 0) {
            sl.playSound(null, p.blockPosition(), Reg.KI_LOOP, SoundSource.PLAYERS, 1.6F, 1.0F);
        }
        int bars = Mth.clamp(Math.round(meter / 5.0F), 0, 20);
        p.displayClientMessage(Component.literal("¡APORREA ").append(Component.keybind("key.madriguera.ki")).append(Component.literal("!  "))
            .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
            .append(Component.literal("█".repeat(bars)).withStyle(ChatFormatting.AQUA))
            .append(Component.literal("█".repeat(20 - bars)).withStyle(ChatFormatting.DARK_RED)), true);
        if (meter >= 100.0F || clashT > CLASH_MAX && meter >= 50.0F) {
            win(sl, d, b, p);
        } else if (meter <= 0.0F || clashT > CLASH_MAX) {
            lose(sl, b, p);
        }
    }

    private static void win(ServerLevel sl, BurrowData d, BigotesEntity b, ServerPlayer p) {
        clash = false;
        atk = -1;
        Net.beam(sl, playerHands(p), b.position().add(0.0, 1.6, 0.0).add(b.position().subtract(p.position()).normalize().scale(30.0)), 1.4F, true, 30);
        sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, b.getX(), b.getY() + 1.6, b.getZ(), 2, 0.5, 0.5, 0.5, 0.0);
        sl.sendParticles(ParticleTypes.FLASH, b.getX(), b.getY() + 1.6, b.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
        sl.playSound(null, b.blockPosition(), Reg.KI_IMPACT, SoundSource.HOSTILE, 4.0F, 0.7F);
        sl.playSound(null, b.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 4.0F, 0.6F);
        Story.W.say(Script.BOSS, Script.DUEL_TAUNTS[6], 0);
        b.setHealth(1.0F);
        Story.setPhase(sl, d, Phase.FALL);
    }

    private static void lose(ServerLevel sl, BigotesEntity b, ServerPlayer p) {
        clash = false;
        atk = -1;
        cool = 160; // y vuelve a la carga con otra onda final
        Net.beam(sl, hands(b), p.getEyePosition().add(p.getEyePosition().subtract(hands(b)).normalize().scale(20.0)), 1.2F, false, 16);
        p.hurt(sl.damageSources().mobAttack(b), 12.0F);
        Vec3 push = p.position().subtract(b.position());
        push = push.lengthSqr() < 1.0E-4 ? flatLook(p).scale(-2.0) : push.normalize().scale(2.0);
        p.push(push.x, 0.5, push.z);
        p.hurtMarked = true;
        p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 30, 0, false, false));
        b.setHealth(Math.max(b.getHealth(), b.getMaxHealth() * 0.3F));
        Story.W.say(Script.BOSS, Script.DUEL_TAUNTS[5], 0);
    }

    // ================================================================== tu ki (KiItem)

    /** Pulsas la tecla del ki: en el choque, empuja; si no, empieza a cargar (KiKeys, en el cliente). */
    public static void press(ServerPlayer p) {
        if (!clash || !(p.level() instanceof ServerLevel sl) || BurrowData.get(sl).phase != Phase.DUEL) {
            return;
        }
        long now = sl.getGameTime();
        if (now - PRESS_CD.getOrDefault(p.getUUID(), 0L) < 2) {
            return; // un clic cada 2 ticks como mucho: ni macros ni rebotes
        }
        PRESS_CD.put(p.getUUID(), now);
        meter += CLASH_PUSH;
        sl.playSound(null, p.blockPosition(), Reg.KI_SPARKS, SoundSource.PLAYERS, 0.7F, 1.4F + sl.random.nextFloat() * 0.3F);
    }

    /** Mientras mantienes el clic: a partir de CHARGE_MIN ticks se nota que cargas una onda. */
    public static void charging(ServerPlayer p, int ticks) {
        if (!(p.level() instanceof ServerLevel sl) || !BurrowData.get(sl).rage || clash) {
            return;
        }
        if (ticks == CHARGE_MIN) {
            sl.playSound(null, p.blockPosition(), Reg.KI_KAME_CHARGE, SoundSource.PLAYERS, 1.2F, 1.2F);
        }
        if (ticks >= CHARGE_MIN && ticks % 3 == 0) {
            Vec3 h = playerHands(p);
            sl.sendParticles(ParticleTypes.END_ROD, h.x, h.y, h.z, 2, 0.15, 0.15, 0.15, 0.02);
        }
    }

    /** Sueltas el clic: rafaga si apenas cargaste, onda si cargaste; si el esta con su onda final, empieza el choque. */
    public static void release(ServerPlayer p, int ticks) {
        if (!(p.level() instanceof ServerLevel sl)) {
            return;
        }
        BurrowData d = BurrowData.get(sl);
        if (!d.rage || d.phase != Phase.DUEL || clash) {
            return;
        }
        BigotesEntity b = Finale.boss(sl, d);
        Vec3 from = playerHands(p), look = p.getLookAngle();
        if (ticks < CHARGE_MIN) {
            long now = sl.getGameTime();
            if (now - BLAST_CD.getOrDefault(p.getUUID(), 0L) < 5) {
                return;
            }
            BLAST_CD.put(p.getUUID(), now);
            boolean ahead = b != null && b.getBoundingBox().getCenter().subtract(from).normalize().dot(look) > 0.82;
            KiBlastEntity.shoot(sl, p, from, look.scale(2.0), YOU_BLAST, 0.32F, ahead ? b : null, 0.12F);
            return;
        }
        if (b != null && atk == FINAL && at >= 20 && at < WIND[FINAL] + 15) {
            startClash(sl, b, p);
            return;
        }
        float dmg = YOU_ONDA + (Math.min(ticks, 60) - CHARGE_MIN) * YOU_ONDA_PER_TICK;
        Vec3 end = from.add(look.scale(48.0));
        Net.beam(sl, from, end, 0.55F + Math.min(ticks, 60) / 120.0F, true, 12);
        sl.playSound(null, p.blockPosition(), Reg.KI_KAME_FIRE, SoundSource.PLAYERS, 2.0F, 1.15F);
        if (b != null) {
            Optional<Vec3> hit = b.getBoundingBox().inflate(1.2).clip(from, end);
            if (hit.isPresent() || distToSegment(b.getBoundingBox().getCenter(), from, end) < 1.8) {
                b.hurt(sl.damageSources().playerAttack(p), dmg);
                sl.sendParticles(ParticleTypes.EXPLOSION, b.getX(), b.getY() + 1.6, b.getZ(), 2, 0.4, 0.6, 0.4, 0.0);
                sl.playSound(null, b.blockPosition(), Reg.KI_IMPACT, SoundSource.HOSTILE, 2.0F, 1.0F);
            }
        }
    }
}
