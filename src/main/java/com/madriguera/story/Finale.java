package com.madriguera.story;

import static com.madriguera.story.North.footing;
import static com.madriguera.story.North.hash;
import static com.madriguera.story.North.set;

import com.madriguera.Reg;
import com.madriguera.entity.BigotesEntity;
import com.madriguera.entity.MuchachaEntity;
import com.madriguera.entity.NutriaEntity;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Capitulo final (servidor): la torre en ruinas y su crater, el abuelo en escena (donde esta y hacia donde mira en cada
 * momento), las cuatro muertes, la ruptura del mundo, tu transformacion (efectos, vuelo y el ki en la mano), las tres esferas,
 * Nacar y el deseo (los muertos vuelven donde cayeron) y el epilogo en la madriguera. El combate en si es story/Duel.
 * Todo se puede repetir sin romper nada: cada obra se marca en BurrowData.signs, y cada actor que falta se repone.
 */
final class Finale {
    /** Indices de BurrowData.deadAt. */
    static final int DEAD_NEREA = 0, DEAD_ANSELMO = 1, DEAD_IKER = 2, DEAD_LIA = 3;
    /** Bit de BurrowData.signs: la torre ya esta en ruinas y el crater hecho. */
    static final int RUINS_READY = 256;
    /** El crater esta delante de la torre (al sur, por donde llegais), a esta distancia de su centro. */
    static final int ARENA_Z = 18, ARENA_R = 13;
    private static final DustParticleOptions GOLD = new DustParticleOptions(new Vector3f(1.0F, 0.84F, 0.0F), 2.0F);
    private static final List<Holder<MobEffect>> RAGE_EFFECTS = List.of(MobEffects.DAMAGE_BOOST, MobEffects.MOVEMENT_SPEED,
        MobEffects.DAMAGE_RESISTANCE, MobEffects.REGENERATION, MobEffects.FIRE_RESISTANCE);
    private static final int[] RAGE_AMP = {3, 1, 1, 0, 0};
    /** Donde se aparece Nacar (sobre ti al juntar las esferas). Se reenvia al volver a entrar. */
    static BlockPos dragonAt;
    private static int bossMissing;
    /** El abuelo apunta antes de disparar: a quien va a matar (rol e indice de deadAt), cuando dispara y a donde mira hasta cuando. */
    private static int strikeRole = -1, strikeIdx;
    private static long strikeAt, aimUntil;
    private static Vec3 aim;

    private Finale() {
    }

    // ================================================================== sitios

    static BlockPos arena(BurrowData d) {
        return North.tower(d).offset(0, 0, ARENA_Z);
    }

    /** El abuelo, de pie en el piso de arriba de la torre (ya sin tejado), de espaldas al camino. */
    private static Vec3 towerTop(BurrowData d) {
        return Vec3.atBottomCenterOf(North.tower(d).above(North.FLOOR2 + 1));
    }

    static BigotesEntity boss(ServerLevel sl, BurrowData d) {
        return d.boss != null && sl.getEntity(d.boss) instanceof BigotesEntity b && b.isAlive() ? b : null;
    }

    private static Mob actor(ServerLevel sl, int role) {
        int e = Story.W.actor(role);
        return e >= 0 && sl.getEntity(Story.W.uuid[e]) instanceof Mob m ? m : null;
    }

    /** Donde esta Pipo: en el crater desde que el abuelo lo trajo; en su sitio de la madriguera antes y en el epilogo. */
    static BlockPos pipoHome(BurrowData d) {
        return d.phase >= Phase.NORTH6 && d.phase <= Phase.FALL && d.towerY != Integer.MIN_VALUE ? arena(d) : d.burrow.home(Burrow.KID);
    }

    /** Pipo te sigue mientras buscas las esferas y delante de Nacar. */
    static boolean kidFollows(int phase) {
        return phase == Phase.SPHERES || phase == Phase.DRAGON;
    }

    /** El sitio de Lia: en la torre; en la escena del final, fuera, junto a la puerta; tras el deseo, donde cayo; en el epilogo, en la madriguera. */
    static BlockPos pardoHome(BurrowData d) {
        if (d.phase == Phase.EPILOGUE) {
            return d.burrow.at(8, -1, 0);
        }
        if (d.towerY == Integer.MIN_VALUE) {
            return null;
        }
        if (d.phase == Phase.DRAGON && d.deadAt[DEAD_LIA] != null) {
            return d.deadAt[DEAD_LIA];
        }
        return d.phase >= Phase.REVEAL ? North.tower(d).offset(2, 0, 8) : North.pardoHome(North.tower(d));
    }

    // ================================================================== obras

    /**
     * Una vez: la torre sin tejado ni piso alto de muro (el abuelo se ve de pie arriba), escombros alrededor, el crater
     * delante (un disco llano de ceniza negra con un reborde de cascotes), y la gente en su sitio: Iker y Lia fuera, junto a la
     * puerta; Pipo dormido en el centro del crater; el abuelo, arriba.
     */
    static void prepareRuins(ServerLevel sl, BurrowData d) {
        Story.ensureTowerFolk(sl, d);
        if ((d.signs & RUINS_READY) == 0) {
            d.signs |= RUINS_READY;
            d.setDirty();
            BlockPos c = North.tower(d), a = arena(d);
            // la torre: fuera todo lo que este por encima del piso de arriba (quedan muñones), y cascotes al pie
            for (int dx = -5; dx <= 5; dx++) {
                for (int dz = -5; dz <= 5; dz++) {
                    double r = Math.sqrt(dx * dx + dz * dz);
                    if (r > 4.6) {
                        continue;
                    }
                    for (int y = North.FLOOR2 + 1; y <= North.H + 1; y++) {
                        if (!(y == North.FLOOR2 + 1 && r > 3.5 && hash(dx, dz, y) % 4 == 0)) {
                            set(sl, c.offset(dx, y, dz), Blocks.AIR.defaultBlockState());
                        }
                    }
                }
            }
            // el crater: llano, negro en el centro, con cascotes en el borde
            for (int dx = -ARENA_R; dx <= ARENA_R; dx++) {
                for (int dz = -ARENA_R; dz <= ARENA_R; dz++) {
                    double r = Math.sqrt(dx * dx + dz * dz);
                    BlockPos col = a.offset(dx, 0, dz);
                    double fromTower = Math.sqrt(Math.pow(col.getX() - c.getX(), 2) + Math.pow(col.getZ() - c.getZ(), 2));
                    if (r > ARENA_R || fromTower <= 5.2) {
                        continue; // nunca la torre ni su puerta
                    }
                    int k = hash(dx, dz, 61);
                    footing(sl, col, Blocks.COARSE_DIRT.defaultBlockState(), 6);
                    BlockState top = r <= 4.0 ? (k % 3 == 0 ? Blocks.BASALT : Blocks.BLACKSTONE).defaultBlockState()
                        : r <= 8.0 ? (k % 4 == 0 ? Blocks.COAL_BLOCK : k % 4 == 1 ? Blocks.SOUL_SOIL : Blocks.BLACKSTONE).defaultBlockState()
                        : (k % 3 == 0 ? Blocks.SOUL_SOIL : Blocks.COARSE_DIRT).defaultBlockState();
                    set(sl, col.below(), top);
                    for (int y = 0; y <= 10; y++) {
                        set(sl, col.above(y), Blocks.AIR.defaultBlockState());
                    }
                    if (r > 7.0 && r < 8.6 && k % 3 == 0) {
                        set(sl, col, (k % 2 == 0 ? Blocks.COBBLED_DEEPSLATE : Blocks.CRACKED_STONE_BRICKS).defaultBlockState());
                    }
                }
            }
        }
        // la gente (se repone si falta)
        BlockPos c = North.tower(d);
        d.ikerHome = c.offset(-2, 0, 8);
        if (d.phase <= Phase.REVEAL) {
            for (int e = 0; e < Story.W.hi(); e++) {
                if (Story.W.has(e, StoryEcs.ACTOR) && (Story.W.role[e] == Burrow.IKER || Story.W.role[e] == Burrow.PARDO)) {
                    Story.chapter2Home(d, e);
                }
            }
        }
        if (Story.W.actor(Burrow.KID) < 0) {
            Story.spawnActorAt(sl, d, Burrow.KID, Vec3.atBottomCenterOf(arena(d)));
        }
        ensureBoss(sl, d, towerTop(d), BigotesEntity.OTTER);
    }

    /** El abuelo esta (y es el bueno): si no, se crea en 'at'. Espera 5 s por si solo es que su chunk aun esta cargando. */
    static BigotesEntity ensureBoss(ServerLevel sl, BurrowData d, Vec3 at, int form) {
        BigotesEntity b = boss(sl, d);
        if (b != null) {
            bossMissing = 0;
            return b;
        }
        if (!sl.hasChunkAt(BlockPos.containing(at)) || d.boss != null && ++bossMissing < 100) {
            return null;
        }
        bossMissing = 0;
        b = Reg.BIGOTES.create(sl);
        if (b == null) {
            return null;
        }
        b.setForm(form);
        b.moveTo(at.x, at.y, at.z, 180.0F, 0.0F);
        d.boss = b.getUUID(); // antes de entrar al mundo: onJoin solo deja pasar al abuelo bueno
        d.setDirty();
        sl.addFreshEntity(b);
        return b;
    }

    // ================================================================== disparadores y escena

    /** Camino de la torre: al acercarte se levanta la escena; al llegar al crater con Nerea, empieza. */
    static void northTrigger(ServerLevel sl, BurrowData d) {
        BlockPos tower = North.towerXZ(d.burrow);
        Entity g = Story.girl(sl);
        for (ServerPlayer p : sl.players()) {
            if (p.isSpectator()) {
                continue;
            }
            double dt = North.distXZ(p, tower);
            if (dt < 110 && sl.hasChunkAt(tower)) {
                prepareRuins(sl, d);
            }
            if (d.towerY != Integer.MIN_VALUE && (d.signs & RUINS_READY) != 0 && North.distXZ(p, arena(d)) < 24
                && (g == null || g.distanceToSqr(p) < 40 * 40)) {
                Story.setPhase(sl, d, Phase.REVEAL);
                return;
            }
        }
        if (d.t % 10 == 0) {
            Story.hint(sl, tower, "Donde cayó la estela");
        }
    }

    /**
     * Cada tick desde que se ve la torre hasta que el abuelo muere: donde esta y hacia donde mira; Pipo, dormido en su cupula.
     * (En el combate lo mueve Duel.)
     */
    static void sceneSystem(ServerLevel sl, BurrowData d) {
        if (d.towerY == Integer.MIN_VALUE || (d.signs & RUINS_READY) == 0 || d.phase == Phase.DUEL) {
            return;
        }
        BlockPos a = arena(d);
        Vec3 ac = Vec3.atBottomCenterOf(a);
        int t = d.t, rise = Script.lastAt(Phase.REVEAL, Script.WORLD_BREAK) - 260;
        boolean gone = d.phase == Phase.FALL && t >= Script.lastAt(Phase.FALL, Script.BOSS_GONE);
        if (!gone && d.phase <= Phase.FALL) {
            boolean trueForm = d.phase > Phase.REVEAL || t >= Script.lastAt(Phase.REVEAL, Script.TRUE_FORM);
            Vec3 spot;
            if (d.phase == Phase.FALL) {
                spot = Vec3.atBottomCenterOf(a.offset(0, 0, -5));
            } else if (!trueForm) {
                spot = towerTop(d);
            } else if (d.phase == Phase.REVEAL && t < rise || d.phase == Phase.RAGE && t >= Script.lastAt(Phase.RAGE, Script.RAGE_ON)) {
                spot = ac.add(0.0, d.phase == Phase.RAGE ? 6.0 : 4.0, d.phase == Phase.RAGE ? -7.0 : -4.0);
            } else {
                spot = ac.add(0.0, 24.0, 0.0); // en lo mas alto, con la esfera de luz entre las manos
            }
            BigotesEntity b = ensureBoss(sl, d, spot, d.phase == Phase.FALL ? BigotesEntity.DOWN : trueForm ? BigotesEntity.TRUE : BigotesEntity.OTTER);
            if (b != null) {
                if (d.phase == Phase.FALL) {
                    b.teleportTo(spot.x, spot.y, spot.z);
                    b.setForm(BigotesEntity.DOWN);
                } else {
                    Duel.glide(b, spot, 0.6);
                    ServerPlayer p = Story.nearestPlayer(sl, b);
                    boolean back = d.phase <= Phase.REVEAL && t < 700;
                    if (aim != null && sl.getGameTime() < aimUntil) {
                        Duel.face(b, aim); // apunta a quien va a matar (y se queda mirando un momento)
                    } else if (back || p == null) {
                        Duel.face(b, b.position().add(0.0, b.getEyeHeight(), -10.0)); // de espaldas: mirando al norte
                    } else {
                        Duel.face(b, p.getEyePosition());
                    }
                    if (d.phase == Phase.REVEAL && t >= rise || d.phase == Phase.RAGE && t < Script.lastAt(Phase.RAGE, Script.RAGE_ON)) {
                        b.setAct(BigotesEntity.RAISE);
                        if (t % 4 == 0) {
                            sl.sendParticles(ParticleTypes.END_ROD, b.getX(), b.getY() + 4.2, b.getZ(), 6, 1.5, 1.5, 1.5, 0.05);
                        }
                    } else if (b.act() == BigotesEntity.RAISE) {
                        b.setAct(BigotesEntity.IDLE);
                    }
                }
            }
        }
        if (strikeRole >= 0 && sl.getGameTime() >= strikeAt) {
            int role = strikeRole;
            strikeRole = -1;
            strike(sl, d, role, strikeIdx);
        }
        // Pipo duerme en una cupula de luz hasta que el abuelo se va
        boolean asleep = d.phase < Phase.FALL || d.phase == Phase.FALL && t < Script.lastAt(Phase.FALL, Script.PIPO_WAKE);
        if (asleep && sl.getGameTime() % 20 == 0 && actor(sl, Burrow.KID) instanceof NutriaEntity pipo && pipo.lying() != 2) {
            pipo.setLying(2);
        }
    }

    // ================================================================== acciones del guion

    static void act(ServerLevel sl, BurrowData d, int act) {
        Burrow b = d.burrow;
        switch (act) {
            case Script.TITLE_CH6 -> Story.title(sl, "Capítulo final — La forma real", "Por todos los que faltan", ChatFormatting.GRAY);
            case Script.RUINS_SET -> {
                prepareRuins(sl, d);
                BlockPos a = arena(d);
                d.follow = false;
                d.girlHome = a.offset(-2, 0, 9);
                d.anselmoHome = a.offset(2, 0, 9);
                Story.homesHere(sl, d);
            }
            case Script.FACE_CRACK -> {
                BigotesEntity boss = boss(sl, d);
                if (boss != null) {
                    boss.setAct(BigotesEntity.CRACK);
                    Vec3 h = boss.position().add(0.0, 0.8, 0.0);
                    sl.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, Blocks.TERRACOTTA.defaultBlockState()),
                        h.x, h.y, h.z, 40, 0.25, 0.25, 0.25, 0.1);
                    sl.playSound(null, boss.blockPosition(), SoundEvents.DECORATED_POT_SHATTER, SoundSource.HOSTILE, 2.0F, 0.6F);
                    sl.playSound(null, boss.blockPosition(), Reg.KI_SPARKS, SoundSource.HOSTILE, 1.5F, 0.8F);
                }
            }
            case Script.TRUE_FORM -> {
                BigotesEntity boss = ensureBoss(sl, d, towerTop(d), BigotesEntity.TRUE);
                if (boss != null) {
                    boss.setForm(BigotesEntity.TRUE);
                    boss.setAct(BigotesEntity.IDLE);
                    Vec3 h = boss.position().add(0.0, 1.6, 0.0);
                    sl.sendParticles(ParticleTypes.FLASH, h.x, h.y, h.z, 2, 0.0, 0.0, 0.0, 0.0);
                    sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, h.x, h.y, h.z, 1, 0.0, 0.0, 0.0, 0.0);
                    sl.sendParticles(GOLD, h.x, h.y, h.z, 160, 2.5, 2.5, 2.5, 0.2);
                    sl.playSound(null, boss.blockPosition(), Reg.KI_TRANSFORM, SoundSource.HOSTILE, 4.0F, 0.8F);
                    sl.playSound(null, boss.blockPosition(), Reg.KI_AURA, SoundSource.HOSTILE, 3.0F, 0.7F);
                }
                for (ServerPlayer p : sl.players()) {
                    Net.fx(p, Script.FX_FLASH - Script.FX_BASE);
                }
            }
            case Script.KILL_LIA -> slay(sl, d, Burrow.PARDO, DEAD_LIA);
            case Script.KILL_IKER -> slay(sl, d, Burrow.IKER, DEAD_IKER);
            case Script.KILL_ANSELMO -> slay(sl, d, Burrow.ANSELMO, DEAD_ANSELMO);
            case Script.KILL_NEREA -> slay(sl, d, Burrow.GIRL, DEAD_NEREA);
            case Script.WORLD_BREAK -> worldBreak(sl, d);
            case Script.RAGE_ON -> {
                d.rage = true;
                d.setDirty();
                for (ServerPlayer p : sl.players()) {
                    if (p.isSpectator()) {
                        continue;
                    }
                    applyRage(p);
                    p.setForcedPose(null); // te levantas
                    p.setHealth(p.getMaxHealth());
                    p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
                    p.removeEffect(MobEffects.BLINDNESS);
                    Net.fx(p, Script.FX_RAGE - Script.FX_BASE);
                    sl.playSound(null, p.blockPosition(), Reg.KI_TRANSFORM, SoundSource.PLAYERS, 4.0F, 1.0F);
                    sl.sendParticles(ParticleTypes.FLASH, p.getX(), p.getY() + 1.0, p.getZ(), 2, 0.0, 0.0, 0.0, 0.0);
                    sl.sendParticles(GOLD, p.getX(), p.getY() + 1.0, p.getZ(), 120, 1.5, 1.5, 1.5, 0.3);
                    for (int i = 0; i < 48; i++) {
                        double ang = i * Math.PI / 24;
                        sl.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.1, p.getZ(), 0, Math.cos(ang), 0.05, Math.sin(ang), 0.9);
                    }
                }
                Story.title(sl, "Super saiyajin — furia", "La pupila blanca", ChatFormatting.GOLD);
                Story.syncAll(sl, d);
            }
            case Script.BOSS_DOWN -> {
                BigotesEntity boss = ensureBoss(sl, d, Vec3.atBottomCenterOf(arena(d).offset(0, 0, -5)), BigotesEntity.DOWN);
                if (boss != null) {
                    boss.setForm(BigotesEntity.DOWN);
                    boss.setAct(BigotesEntity.IDLE);
                    Vec3 g = Vec3.atBottomCenterOf(arena(d).offset(0, 0, -5));
                    boss.teleportTo(g.x, g.y, g.z);
                    sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, g.x, g.y, g.z, 1, 0.0, 0.0, 0.0, 0.0);
                    sl.playSound(null, boss.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 3.0F, 0.7F);
                }
            }
            case Script.RAGE_OFF -> rageOff(sl, d);
            case Script.BOSS_GONE -> {
                BigotesEntity boss = boss(sl, d);
                if (boss != null) {
                    sl.sendParticles(GOLD, boss.getX(), boss.getY() + 0.3, boss.getZ(), 120, 0.4, 0.3, 0.4, 0.05);
                    sl.sendParticles(ParticleTypes.END_ROD, boss.getX(), boss.getY() + 0.3, boss.getZ(), 40, 0.3, 0.2, 0.3, 0.08);
                    sl.playSound(null, boss.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.HOSTILE, 1.5F, 0.5F);
                    boss.discard();
                }
                d.boss = null;
                d.setDirty();
            }
            case Script.PIPO_WAKE -> {
                if (actor(sl, Burrow.KID) instanceof NutriaEntity pipo) {
                    pipo.setLying(0);
                    ServerPlayer p = Story.nearestPlayer(sl, pipo);
                    if (p != null) {
                        pipo.focus(p, 600);
                    }
                }
            }
            case Script.SPHERES_OUT -> spheresOut(sl, d);
            case Script.SUMMON -> summon(sl, d);
            case Script.WISH_ASK -> {
                d.asking = true;
                d.setDirty();
                for (ServerPlayer p : sl.players()) {
                    Net.fx(p, Script.FX_WISH - Script.FX_BASE);
                }
            }
            case Script.WISH_GRANT -> wishGrant(sl, d);
            case Script.DRAGON_GONE -> {
                sl.setWeatherParameters(0, 20 * 60, true, false); // la lluvia tibia en la que se deshace
                for (ServerPlayer p : sl.players()) {
                    Net.fx(p, Script.FX_DRAGON_OUT - Script.FX_BASE);
                }
                dragonAt = null;
            }
            case Script.EPILOGUE_SET -> epilogue(sl, d);
            case Script.PIPO_SLEEP -> {
                if (actor(sl, Burrow.KID) instanceof NutriaEntity pipo) {
                    pipo.setLying(2);
                }
            }
            case Script.FINISH_SCARF -> {
                Mob ruma = actor(sl, Burrow.MOTHER);
                if (ruma != null) {
                    ruma.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                }
                for (ServerPlayer p : sl.players()) {
                    p.getInventory().clearOrCountMatchingItems(st -> (st.is(Items.RED_WOOL) || st.is(Reg.BUFANDA)) && st.has(DataComponents.CUSTOM_NAME)
                        && st.getHoverName().getString().startsWith("Bufanda de Ruma"), -1, p.inventoryMenu.getCraftSlots());
                    ItemStack s = finishedScarf();
                    if (!p.addItem(s)) {
                        p.drop(s, false);
                    }
                }
            }
            case Script.TITLE_FIN -> {
                Story.title(sl, "La Madriguera", "Fin", ChatFormatting.GOLD);
                for (ServerPlayer p : sl.players()) {
                    p.sendSystemMessage(Component.literal("— Fin —").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
                }
            }
            default -> {
            }
        }
    }

    /**
     * Uno de los cuatro cae: un dedo del abuelo, un rayo dorado, y se desploma (la muerte de vanilla). Se apunta donde cayo
     * (ahi se queda su esfera, si llevaba, y ahi vuelve a la vida con el deseo) y deja de existir para la historia.
     * Nerea y Anselmo se ponen antes entre tu y el.
     */
    private static void slay(ServerLevel sl, BurrowData d, int role, int idx) {
        BigotesEntity boss = boss(sl, d);
        Mob m = actor(sl, role);
        if (m == null && d.deadAt[idx] != null || m instanceof MuchachaEntity g && g.isFallen()) {
            return; // ya cayo: nadie muere dos veces
        }
        if (strikeRole >= 0) {
            strike(sl, d, strikeRole, strikeIdx); // el anterior aun no habia salido: que salga ya
        }
        ServerPlayer p = m != null ? Story.nearestPlayer(sl, m) : Story.firstPlayer(sl);
        if (m != null && boss != null && p != null && (role == Burrow.GIRL || role == Burrow.ANSELMO)) {
            Vec3 toBoss = boss.position().subtract(p.position()).multiply(1, 0, 1);
            toBoss = toBoss.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, -1) : toBoss.normalize();
            Vec3 front = p.position().add(toBoss.scale(role == Burrow.GIRL ? 1.1 : 2.2));
            BlockPos g = Story.surface(sl, BlockPos.containing(front));
            m.stopRiding();
            m.teleportTo(front.x, g.getY(), front.z);
        }
        Vec3 at = m != null ? m.position() : p != null ? p.position() : Vec3.atBottomCenterOf(arena(d));
        d.deadAt[idx] = BlockPos.containing(at);
        // primero se gira hacia el y levanta el dedo; el rayo sale medio segundo despues (sceneSystem -> strike)
        aim = at.add(0.0, 1.0, 0.0);
        aimUntil = sl.getGameTime() + 50;
        strikeRole = role;
        strikeIdx = idx;
        strikeAt = sl.getGameTime() + 10;
        if (boss != null) {
            boss.setAct(BigotesEntity.BLAST);
            Duel.face(boss, aim);
            sl.playSound(null, boss.blockPosition(), Reg.KI_SPARKS, SoundSource.HOSTILE, 1.5F, 1.2F);
        }
    }

    /** El rayo: le da y cae. Nerea se queda tendida (te caeras a su lado); los demas, la muerte de vanilla. */
    private static void strike(ServerLevel sl, BurrowData d, int role, int idx) {
        BigotesEntity boss = boss(sl, d);
        Mob m = actor(sl, role);
        Vec3 at = m != null ? m.position() : Vec3.atBottomCenterOf(d.deadAt[idx] != null ? d.deadAt[idx] : arena(d));
        if (boss != null) {
            boss.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            Duel.face(boss, at.add(0.0, 1.0, 0.0));
            Net.beam(sl, Duel.hands(boss), at.add(0.0, 1.0, 0.0), 0.32F, false, 10);
            sl.playSound(null, boss.blockPosition(), Reg.KI_BLAST, SoundSource.HOSTILE, 2.5F, 0.8F);
        }
        sl.sendParticles(ParticleTypes.FLASH, at.x, at.y + 1.0, at.z, 1, 0.0, 0.0, 0.0, 0.0);
        sl.sendParticles(GOLD, at.x, at.y + 1.0, at.z, 40, 0.4, 0.7, 0.4, 0.1);
        sl.playSound(null, BlockPos.containing(at), Reg.KI_IMPACT, SoundSource.HOSTILE, 2.0F, 1.0F);
        int e = Story.W.actor(role);
        if (role == Burrow.GIRL && m instanceof MuchachaEntity g) {
            // Nerea no desaparece: se queda tendida, con los ojos cerrados, hasta el deseo. Sin sitio ni a quien seguir.
            g.stopRiding();
            g.setFallen(true);
            g.getNavigation().stop();
            d.girlHome = null;
            if (e >= 0) {
                Story.W.remove(e, StoryEcs.HOME | StoryEcs.FOLLOW | StoryEcs.ROUTE | StoryEcs.CHORE);
            }
            d.setDirty();
            return;
        }
        // deja de existir para la historia antes de caer: nada lo repone
        if (e >= 0) {
            Story.W.kill(e);
        }
        if (role == Burrow.GIRL) {
            d.girl = null;
            d.girlHome = null;
        } else if (role == Burrow.IKER) {
            d.iker = null;
            d.ikerHome = null;
        } else if (role == Burrow.ANSELMO) {
            d.anselmo = null;
            d.anselmoHome = null;
        } else if (role == Burrow.PARDO) {
            d.pardo = null;
        }
        d.setDirty();
        if (m != null) {
            m.stopRiding();
            m.setInvulnerable(false);
            m.kill();
        }
    }

    /** Para saltar de fase: los cuatro ya han caido (sin escena): fuera de la historia, cada uno con su sitio apuntado. */
    static void fourFallen(ServerLevel sl, BurrowData d) {
        int[] roles = {Burrow.GIRL, Burrow.ANSELMO, Burrow.IKER, Burrow.PARDO};
        BlockPos a = arena(d);
        BlockPos[] spots = {a.offset(-1, 0, 8), a.offset(2, 0, 9), North.tower(d).offset(-2, 0, 9), a.offset(1, 0, 2)};
        for (int i = 0; i < roles.length; i++) {
            Mob m = actor(sl, roles[i]);
            if (d.deadAt[i] == null) {
                d.deadAt[i] = m != null ? m.blockPosition() : spots[i];
            }
            int e = Story.W.actor(roles[i]);
            if (e >= 0) {
                Story.W.kill(e);
            }
            if (m != null) {
                m.stopRiding();
                m.discard();
            }
        }
        d.girl = null;
        d.anselmo = null;
        d.iker = null;
        d.pardo = null;
        d.girlHome = null;
        d.anselmoHome = null;
        d.ikerHome = null;
        d.setDirty();
    }

    /**
     * La esfera de luz: la torre se deshace (parte cae de verdad), el suelo se agrieta en rayos de luz dorada alrededor del
     * crater, el cielo arde (cliente: FX_BREAK) y la onda te tumba: te deja con un hilo de vida y sin poder moverte.
     */
    private static void worldBreak(ServerLevel sl, BurrowData d) {
        if (d.towerY == Integer.MIN_VALUE) {
            return;
        }
        BlockPos c = North.tower(d), a = arena(d);
        int falling = 0;
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                if (dx * dx + dz * dz > 22) {
                    continue;
                }
                for (int y = 0; y <= North.H + 1; y++) {
                    BlockPos q = c.offset(dx, y, dz);
                    BlockState st = sl.getBlockState(q);
                    if (st.isAir() || !st.getFluidState().isEmpty()) {
                        continue;
                    }
                    if (y > 2 && falling < 140 && hash(dx, dz, y + 7) % 4 == 0) {
                        FallingBlockEntity f = FallingBlockEntity.fall(sl, q, st);
                        f.dropItem = false;
                        f.setDeltaMovement(dx * 0.06 + (sl.random.nextDouble() - 0.5) * 0.2, 0.3 + sl.random.nextDouble() * 0.4,
                            dz * 0.06 + (sl.random.nextDouble() - 0.5) * 0.2);
                        f.hurtMarked = true;
                        falling++;
                    } else if (y > 0 || hash(dx, dz, 3) % 2 == 0) {
                        sl.setBlock(q, Blocks.AIR.defaultBlockState(), 3);
                    }
                }
            }
        }
        // grietas de luz: ocho rayos que salen del crater
        for (int i = 0; i < 8; i++) {
            double ang = i * Math.PI / 4 + (hash(i, 5, 9) % 100) / 300.0;
            for (int s = 5; s <= 24; s++) {
                int x = a.getX() + (int) Math.round(Math.cos(ang) * s + Math.sin(s * 0.7 + i) * 0.8);
                int z = a.getZ() + (int) Math.round(Math.sin(ang) * s);
                BlockPos col = Story.surface(sl, new BlockPos(x, 0, z));
                if (Math.sqrt(Math.pow(x - c.getX(), 2) + Math.pow(z - c.getZ(), 2)) <= 5.2) {
                    continue;
                }
                set(sl, col.below(), (s % 3 == 0 ? Blocks.BLACKSTONE : Blocks.OCHRE_FROGLIGHT).defaultBlockState());
            }
        }
        Vec3 ac = Vec3.atBottomCenterOf(a);
        sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, ac.x, ac.y + 2, ac.z, 6, 6.0, 2.0, 6.0, 0.0);
        sl.sendParticles(ParticleTypes.FLASH, ac.x, ac.y + 6, ac.z, 3, 4.0, 4.0, 4.0, 0.0);
        sl.sendParticles(GOLD, ac.x, ac.y + 2, ac.z, 400, 10.0, 3.0, 10.0, 0.4);
        sl.playSound(null, a, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 8.0F, 0.5F);
        sl.playSound(null, a, Reg.KI_IMPACT, SoundSource.HOSTILE, 8.0F, 0.6F);
        for (ServerPlayer p : sl.players()) {
            Net.fx(p, Script.FX_BREAK - Script.FX_BASE);
            if (p.isSpectator() || p.isCreative() || p.distanceToSqr(ac) > 80 * 80) {
                continue;
            }
            p.setHealth(Math.min(p.getHealth(), 2.0F));
            BlockPos her = d.deadAt[DEAD_NEREA];
            if (her != null) {
                // la onda te tira al suelo, al lado de ella, mirandola
                BlockPos side = Story.surface(sl, her.offset(1, 0, 0));
                p.stopRiding();
                p.teleportTo(sl, side.getX() + 0.5, side.getY(), side.getZ() + 0.5, 90.0F, 30.0F);
            }
            p.setForcedPose(net.minecraft.world.entity.Pose.SWIMMING); // tumbado (el cliente hace lo mismo: KiFx)
            p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0, false, false));
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20 * 40, 6, false, false));
        }
    }

    // ================================================================== tu transformacion

    /** Super saiyajin furia: fuerza, velocidad, aguante, regeneracion; volar; el ki en la mano. */
    static void applyRage(ServerPlayer p) {
        for (int i = 0; i < RAGE_EFFECTS.size(); i++) {
            MobEffectInstance cur = p.getEffect(RAGE_EFFECTS.get(i));
            if (cur == null || !cur.isInfiniteDuration() || cur.getAmplifier() < RAGE_AMP[i]) {
                p.addEffect(new MobEffectInstance(RAGE_EFFECTS.get(i), MobEffectInstance.INFINITE_DURATION, RAGE_AMP[i], true, false, true));
            }
        }
        if (!p.getAbilities().mayfly || p.getAbilities().getFlyingSpeed() < 0.074F) {
            p.getAbilities().mayfly = true;
            p.getAbilities().setFlyingSpeed(0.075F);
            p.onUpdateAbilities();
        }
        // el ki va por teclado (KiKeys): fuera el objeto «Ki» de versiones anteriores
        if (p.getInventory().contains(st -> st.is(Reg.KI))) {
            p.getInventory().clearOrCountMatchingItems(st -> st.is(Reg.KI), -1, p.inventoryMenu.getCraftSlots());
        }
    }

    /** Se te pasa: fuera los efectos de la ira, el vuelo (con un rato de caida lenta) y el ki. */
    static void stripRage(ServerPlayer p) {
        p.setForcedPose(null);
        for (Holder<MobEffect> e : RAGE_EFFECTS) {
            MobEffectInstance cur = p.getEffect(e);
            if (cur != null && cur.isInfiniteDuration()) {
                p.removeEffect(e);
            }
        }
        if (!p.isCreative() && !p.isSpectator() && p.getAbilities().mayfly) {
            boolean wasFlying = p.getAbilities().flying;
            p.getAbilities().mayfly = false;
            p.getAbilities().flying = false;
            if (wasFlying) {
                p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200, 0, false, false));
            }
        }
        p.getAbilities().setFlyingSpeed(0.05F);
        p.onUpdateAbilities();
        p.getInventory().clearOrCountMatchingItems(st -> st.is(Reg.KI), -1, p.inventoryMenu.getCraftSlots());
    }

    static void rageOff(ServerLevel sl, BurrowData d) {
        d.rage = false;
        d.setDirty();
        for (ServerPlayer p : sl.players()) {
            stripRage(p);
        }
        Story.syncAll(sl, d);
    }

    /** Cada segundo: mientras dura la ira, nadie la pierde (leche, otro mod...); cuando no, nadie se queda con el ki. */
    static void rageSystem(ServerLevel sl, BurrowData d) {
        for (ServerPlayer p : sl.players()) {
            if (p.isSpectator()) {
                continue;
            }
            if (d.rage) {
                applyRage(p);
            } else if (p.getInventory().contains(st -> st.is(Reg.KI))) {
                stripRage(p);
            }
        }
    }

    // ================================================================== las tres esferas

    /** La tuya sale de tu bolsillo (la piedra de Pipo se vuelve esfera); las otras dos, donde cayeron Nerea y Lia. */
    private static void spheresOut(ServerLevel sl, BurrowData d) {
        ServerPlayer p = Story.firstPlayer(sl);
        if (p != null && !held(sl, 0)) {
            p.getInventory().clearOrCountMatchingItems(st -> st.is(Items.AMETHYST_SHARD) && st.has(DataComponents.CUSTOM_NAME)
                && st.getHoverName().getString().contains("Pipo"), -1, p.inventoryMenu.getCraftSlots());
            ItemStack s = new ItemStack(Reg.ESFERAS[0]);
            if (!p.addItem(s)) {
                p.drop(s, false);
            }
        }
        for (int i = 1; i < 3; i++) {
            ItemEntity old = onGround(sl, i);
            if (old != null) {
                old.discard(); // una suelta de antes (otra prueba, otro sitio): la de ahora es la buena
            }
            if (!held(sl, i)) {
                drop(sl, i, nearSpot(sl, d, i, p));
            }
        }
    }

    /**
     * Delante de ti, a 3 pasos: a la izquierda la de Nerea, a la derecha la de Lia (sus cuerpos pueden no estar ya, asi que
     * no se espera a encontrarlos). Sin jugador, donde cayeron.
     */
    private static BlockPos nearSpot(ServerLevel sl, BurrowData d, int i, ServerPlayer p) {
        if (p == null) {
            return sphereSpot(d, i);
        }
        Vec3 f = Vec3.directionFromRotation(0.0F, p.getYRot()), r = new Vec3(-f.z, 0.0, f.x);
        return BlockPos.containing(p.position().add(f.scale(3.0)).add(r.scale(i == 1 ? -2.0 : 2.0)));
    }

    private static BlockPos sphereSpot(BurrowData d, int i) {
        BlockPos at = d.deadAt[i == 1 ? DEAD_NEREA : DEAD_LIA];
        return at != null ? at : arena(d).offset(i == 1 ? -2 : 2, 0, 2);
    }

    private static boolean held(ServerLevel sl, int i) {
        for (ServerPlayer p : sl.players()) {
            if (p.getInventory().contains(st -> st.is(Reg.ESFERAS[i]))) {
                return true;
            }
        }
        return false;
    }

    private static ItemEntity onGround(ServerLevel sl, int i) {
        List<? extends ItemEntity> l = sl.getEntities(EntityType.ITEM, ie -> ie.getItem().is(Reg.ESFERAS[i]));
        return l.isEmpty() ? null : l.get(0);
    }

    /** Una esfera en el suelo: brilla a traves de las paredes, no desaparece, no se rompe y no la tira nada. */
    private static void drop(ServerLevel sl, int i, BlockPos at) {
        BlockPos g = Story.surface(sl, at);
        ItemEntity it = new ItemEntity(sl, g.getX() + 0.5, g.getY() + 0.3, g.getZ() + 0.5, new ItemStack(Reg.ESFERAS[i]));
        it.setUnlimitedLifetime();
        it.setInvulnerable(true);
        it.setGlowingTag(true);
        it.setDeltaMovement(Vec3.ZERO);
        it.setPickUpDelay(20);
        sl.addFreshEntity(it);
        sl.sendParticles(ParticleTypes.END_ROD, g.getX() + 0.5, g.getY() + 0.6, g.getZ() + 0.5, 16, 0.2, 0.4, 0.2, 0.05);
    }

    /** Cada medio segundo: cuantas tienes; si alguna se ha perdido, vuelve a su sitio; con las tres, Nacar. */
    static void spheresTrigger(ServerLevel sl, BurrowData d) {
        if (d.t % 10 != 0) {
            return;
        }
        int have = 0;
        BlockPos next = null;
        ServerPlayer p0 = Story.firstPlayer(sl);
        for (int i = 0; i < 3; i++) {
            if (held(sl, i)) {
                have++;
                continue;
            }
            ItemEntity ie = onGround(sl, i);
            if (ie != null && p0 != null && ie.distanceToSqr(p0) > 40 * 40) {
                ie.discard(); // se quedo muy lejos (vuelas mucho): vuelve a aparecer junto a ti
                ie = null;
            }
            if (ie == null) {
                if (i == 0 && p0 != null) {
                    ItemStack s = new ItemStack(Reg.ESFERAS[0]);
                    if (!p0.addItem(s)) {
                        p0.drop(s, false);
                    }
                    continue;
                }
                BlockPos spot = nearSpot(sl, d, i, p0);
                if (sl.hasChunkAt(spot)) {
                    drop(sl, i, spot);
                }
                next = next == null ? spot : next;
            } else if (next == null || p0 != null && ie.distanceToSqr(p0) < p0.distanceToSqr(Vec3.atCenterOf(next))) {
                next = ie.blockPosition();
            }
        }
        if (have == 3) {
            Story.setPhase(sl, d, Phase.DRAGON);
            return;
        }
        if (d.t % 20 == 0) {
            // cada esfera en el suelo echa una columna de luz: se ven de lejos
            for (int i = 1; i < 3; i++) {
                ItemEntity ie = onGround(sl, i);
                if (ie != null) {
                    sl.sendParticles(ParticleTypes.END_ROD, ie.getX(), ie.getY() + 3.0, ie.getZ(), 24, 0.08, 2.5, 0.08, 0.0);
                }
            }
        }
        if (next != null) {
            Story.hint(sl, next, "Esferas " + have + "/3");
        }
    }

    // ================================================================== Nacar y el deseo

    private static void summon(ServerLevel sl, BurrowData d) {
        for (ServerPlayer p : sl.players()) {
            p.getInventory().clearOrCountMatchingItems(st -> {
                for (net.minecraft.world.item.Item e : Reg.ESFERAS) {
                    if (st.is(e)) {
                        return true;
                    }
                }
                return false;
            }, -1, p.inventoryMenu.getCraftSlots());
        }
        for (int i = 0; i < 3; i++) {
            for (ItemEntity ie : sl.getEntities(EntityType.ITEM, ie -> true)) {
                if (ie.getItem().is(Reg.ESFERAS[i])) {
                    ie.discard();
                }
            }
        }
        ServerPlayer p = Story.firstPlayer(sl);
        BlockPos base = p != null ? Story.surface(sl, p.blockPosition()) : arena(d);
        dragonAt = base.above(16);
        sl.setDayTime((sl.getDayTime() / 24000L) * 24000L + 18000L);
        sl.setWeatherParameters(20 * 60 * 5, 0, false, false);
        for (ServerPlayer q : sl.players()) {
            Net.spot(q, Net.SPOT_DRAGON, dragonAt, d.t);
            Net.fx(q, Script.FX_FLASH - Script.FX_BASE);
        }
        sl.playSound(null, base, SoundEvents.CONDUIT_ACTIVATE, SoundSource.AMBIENT, 4.0F, 0.6F);
    }

    /** Al volver a entrar en plena escena de Nacar. */
    static void onLogin(ServerPlayer p, BurrowData d) {
        // la bufanda de antes era lana roja con nombre: ahora es una bufanda de verdad, que se pone
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (st.is(Items.RED_WOOL) && st.has(DataComponents.CUSTOM_NAME) && st.getHoverName().getString().startsWith("Bufanda de Ruma")) {
                ItemStack scarf = new ItemStack(Reg.BUFANDA);
                scarf.applyComponents(st.getComponentsPatch());
                inv.setItem(i, scarf);
            }
        }
        if (d.phase == Phase.DRAGON && dragonAt == null && d.t < Script.lastAt(Phase.DRAGON, Script.DRAGON_GONE)) {
            dragonAt = Story.surface((ServerLevel) p.level(), p.blockPosition()).above(16);
        }
        if (d.phase == Phase.DRAGON && dragonAt != null) {
            Net.spot(p, Net.SPOT_DRAGON, dragonAt, d.t);
        }
        if (d.rage) {
            applyRage(p);
        } else if (d.phase >= Phase.RAGE) {
            stripRage(p);
        }
    }

    /** Hecho: el mundo empieza a restaurarse (story/Restore) y los cuatro vuelven donde cayeron. Ruma, en la madriguera. */
    private static void wishGrant(ServerLevel sl, BurrowData d) {
        d.restored = true;
        d.signs &= ~Story.RUMA_DEAD;
        d.follow = false;
        d.setDirty();
        for (ServerPlayer p : sl.players()) {
            Net.fx(p, Script.FX_FLASH - Script.FX_BASE);
        }
        int[] roles = {Burrow.GIRL, Burrow.ANSELMO, Burrow.IKER, Burrow.PARDO};
        for (int i = 0; i < roles.length; i++) {
            BlockPos at = d.deadAt[i] != null ? d.deadAt[i] : arena(d).offset(i - 2, 0, 6);
            at = Story.surface(sl, at);
            if (roles[i] == Burrow.GIRL) {
                d.girlHome = at;
            } else if (roles[i] == Burrow.ANSELMO) {
                d.anselmoHome = at;
            } else if (roles[i] == Burrow.IKER) {
                d.ikerHome = at;
            }
            Mob m = actor(sl, roles[i]);
            if (m instanceof MuchachaEntity g) {
                g.setFallen(false); // se levanta donde cayo
                int e = Story.W.actor(Burrow.GIRL);
                if (e >= 0) {
                    Story.chapter2Home(d, e);
                }
            } else if (m == null) {
                Story.spawnActorAt(sl, d, roles[i], Vec3.atBottomCenterOf(at));
            }
            sl.sendParticles(ParticleTypes.END_ROD, at.getX() + 0.5, at.getY() + 1.0, at.getZ() + 0.5, 30, 0.3, 0.8, 0.3, 0.05);
            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, at.getX() + 0.5, at.getY() + 1.0, at.getZ() + 0.5, 12, 0.4, 0.6, 0.4, 0.0);
        }
        sl.playSound(null, arena(d), SoundEvents.BEACON_POWER_SELECT, SoundSource.AMBIENT, 4.0F, 0.7F);
    }

    // ================================================================== epilogo

    /**
     * Unos dias despues: todos en la madriguera, el techo remendado y el fuego encendido otra vez. Te deja dentro, de
     * cara a la chimenea.
     */
    private static void epilogue(ServerLevel sl, BurrowData d) {
        Burrow b = d.burrow;
        BlockPos hall = b.at(6, 0, 0);
        sl.getChunk(hall.getX() >> 4, hall.getZ() >> 4);
        repairNest(sl, d);
        sl.setDayTime((sl.getDayTime() / 24000L + 1L) * 24000L + 11000L);
        sl.setWeatherParameters(20 * 60 * 20, 0, false, false);
        BlockPos in = b.at(5, 0, 0);
        for (ServerPlayer p : sl.players()) {
            if (!p.isSpectator()) {
                stripRage(p);
                p.stopRiding();
                p.teleportTo(sl, in.getX() + 0.5, in.getY(), in.getZ() + 0.5, b.fwd().toYRot(), 0.0F);
            }
        }
        d.rage = false;
        d.follow = false;
        d.kidHidden = false;
        d.girlHome = b.home(Burrow.GIRL);
        d.anselmoHome = b.at(8, -3, 0);
        d.ikerHome = b.at(6, 1, 0);
        d.setDirty();
        epilogueActors(sl, d, true);
        Story.placeActor(sl, d, Burrow.MOTHER, Vec3.atBottomCenterOf(b.home(Burrow.MOTHER)));
        if (actor(sl, Burrow.MOTHER) instanceof NutriaEntity ruma) {
            ruma.setLying(0);
            ruma.busy = false;
        }
        if (actor(sl, Burrow.KID) instanceof NutriaEntity pipo) {
            pipo.setLying(0);
        }
        Story.title(sl, "Unos días después", "La Madriguera", ChatFormatting.GOLD);
        Story.syncAll(sl, d);
    }

    /** El sillon junto al fuego (pared izquierda): el de Anselmo en el epilogo. */
    private static BlockPos anselmoChair(Burrow b) {
        return b.at(9, -3, 0);
    }

    private static BlockPos epilogueHome(BurrowData d, int role) {
        Burrow b = d.burrow;
        return switch (role) {
            case Burrow.GIRL -> b.home(Burrow.GIRL);
            case Burrow.ANSELMO -> b.at(8, -3, 0);
            case Burrow.IKER -> b.at(6, 1, 0);
            case Burrow.PARDO -> pardoHome(d);
            default -> b.home(Burrow.KID);
        };
    }

    /**
     * Todos en la madriguera: Nerea, Anselmo, Iker, Lia y Pipo. No se les trae desde la torre (moverlos 330 bloques a un
     * sitio que aun carga los perdia): se crean ahi mismo y el de la torre, si sigue cargado, se quita. Cada segundo, si falta
     * alguien o se ha quedado lejos de su sitio, aparece en el; y Anselmo, sentado en el sillon junto al fuego.
     * force = al empezar el epilogo (todos nuevos).
     */
    static void epilogueActors(ServerLevel sl, BurrowData d, boolean force) {
        if (!force && sl.getGameTime() % 20 != 0) {
            return;
        }
        Burrow b = d.burrow;
        for (int role : new int[]{Burrow.GIRL, Burrow.ANSELMO, Burrow.IKER, Burrow.PARDO, Burrow.KID}) {
            BlockPos home = epilogueHome(d, role);
            if (!force && !sl.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(home))) {
                continue; // su chunk aun no ha cargado sus entidades: igual ya esta ahi
            }
            Mob m = actor(sl, role);
            if (force || m == null || m.distanceToSqr(Vec3.atBottomCenterOf(home)) > 16 * 16) {
                if (m != null) {
                    m.stopRiding();
                    m.discard();
                }
                Story.spawnActorAt(sl, d, role, Vec3.atBottomCenterOf(home));
            }
        }
        Mob a = actor(sl, Burrow.ANSELMO);
        if (a != null && !(a.getVehicle() instanceof com.madriguera.entity.SeatEntity) && a.blockPosition().closerThan(anselmoChair(b), 3.0)) {
            Story.sit(sl, a, anselmoChair(b));
        }
        if (actor(sl, Burrow.KID) instanceof NutriaEntity pipo && d.t < Script.lastAt(Phase.EPILOGUE, Script.PIPO_SLEEP) && pipo.lying() != 0) {
            pipo.setLying(0);
        }
    }

    /** El techo del salon remendado (tablas, tierra y cesped encima), la fogata otra vez y la manta de Pipo en su sitio. */
    private static void repairNest(ServerLevel sl, BurrowData d) {
        Burrow b = d.burrow;
        sl.setBlock(b.fire(), Reg.FOGATA.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, b.fwd().getOpposite()), 3);
        if (sl.getBlockState(b.at(10, -4, 0)).is(Blocks.LIGHT_BLUE_CARPET)) {
            sl.setBlock(b.at(10, -4, 0), Blocks.AIR.defaultBlockState(), 3);
        }
        sl.setBlock(b.at(11, -5, 1), Blocks.LIGHT_BLUE_CARPET.defaultBlockState(), 3);
        BlockPos h = b.hole();
        BlockPos side = h.relative(b.right(), 4);
        int top = Math.max(h.getY() + 2, sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
            side.getX(), side.getZ()) - 1);
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                if (dx * dx + dz * dz > 6.25) {
                    continue;
                }
                for (int y = h.getY(); y <= top; y++) {
                    BlockPos q = new BlockPos(h.getX() + dx, y, h.getZ() + dz);
                    BlockState st = sl.getBlockState(q);
                    boolean burnt = st.is(Blocks.COAL_BLOCK) || st.is(Blocks.BLACKSTONE) || st.is(Blocks.BASALT);
                    if (!st.isAir() && !burnt) {
                        continue;
                    }
                    BlockState put = y == h.getY() ? Blocks.SPRUCE_PLANKS.defaultBlockState()
                        : y == top ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.DIRT.defaultBlockState();
                    sl.setBlock(q, put, 3);
                }
            }
        }
        // las puertas, abiertas: entra la luz de la tarde
        Story.door(sl, b.door(), true);
        Story.door(sl, b.mouthInner(), true);
    }

    private static ItemStack finishedScarf() {
        ItemStack s = new ItemStack(Reg.BUFANDA);
        s.set(DataComponents.CUSTOM_NAME, Component.literal("Bufanda de Ruma").withStyle(ChatFormatting.RED));
        Style ink = Style.EMPTY.withColor(ChatFormatting.GRAY).withItalic(true);
        s.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("«Será roja. O lo que salga.»").withStyle(ink),
            Component.literal("Salió roja.").withStyle(ink))));
        s.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        return s;
    }
}
