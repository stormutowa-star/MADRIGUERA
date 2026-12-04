package com.madriguera.story;

import com.madriguera.MadrigueraMod;
import com.madriguera.Reg;
import com.madriguera.block.FaroLampBlock;
import com.madriguera.block.RoundDoorBlock;
import com.madriguera.entity.AnselmoEntity;
import com.madriguera.entity.BigotesEntity;
import com.madriguera.entity.IkerEntity;
import com.madriguera.entity.MuchachaEntity;
import com.madriguera.entity.NutriaEntity;
import com.madriguera.entity.SeatEntity;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.madriguera.story.StoryEcs.Step;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import org.joml.Vector3f;

/**
 * Director de la historia (servidor). Mantiene el ECS de actores y frases y ejecuta los sistemas cada tick:
 * Script -> Trigger -> Route -> Chore -> Follow -> Presence -> Home -> Speech -> Storm -> Ravage -> Sync.
 */
@EventBusSubscriber(modid = MadrigueraMod.MODID)
public final class Story {
    static final StoryEcs W = new StoryEcs(64);
    private static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};
    private static boolean actorsLoaded;
    private static int startDelay = -1;
    private static int warnCd;
    private static int insideWait;
    private static long radioCd;
    // efectos de las etapas de una tarea (StoryEcs.Step.fx)
    private static final int F_NONE = 0, F_SWING = 1, F_LOG = 2, F_STIR = 3, F_KNEAD = 4, F_OVEN_ON = 5, F_OVEN_OFF = 6, F_SOUP = 7,
        F_BREAD = 8, F_BLANKET = 9, F_LIE = 10, F_HOLD = 11, F_DRAW = 12, F_MAP = 13, F_LETIN = 14, F_LAP = 15, F_HUG = 16, F_SCARF = 17;
    /** Bits de BurrowData.signs del capitulo 5: la madriguera ya tiene su agujero, ya se ha visto, Ruma ha muerto. */
    static final int NEST_READY = 32, NEST_SEEN = 64, RUMA_DEAD = 128;

    private Story() {
    }

    /**
     * Nutrias que ya no existen para la historia, por rol (no por UUID: una entidad guardada en su chunk vuelve al cargarlo):
     * el abuelo en forma de nutria desde el capitulo 5 (en el final es BigotesEntity); Pipo, desde que se lo lleva hasta que
     * reaparece dormido en el crater (capitulo final).
     */
    static boolean gone(BurrowData d, int role) {
        return role == Burrow.ELDER && d.phase >= Phase.POD || role == Burrow.KID && d.phase >= Phase.POD && d.phase < Phase.NORTH6;
    }

    /** Lo que hace una nutria de la madriguera fuera de sus tareas: estar en su sitio, o (Pipo, buscando las esferas) seguirte. */
    private static void otterBehaviour(BurrowData d, int e) {
        if (W.role[e] == Burrow.KID && Finale.kidFollows(d.phase)) {
            W.remove(e, StoryEcs.HOME);
            W.add(e, StoryEcs.FOLLOW);
        } else {
            W.remove(e, StoryEcs.FOLLOW);
            W.setHome(e, homeOf(d, W.role[e]));
        }
    }

    // ================================================================== eventos

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.level instanceof ServerLevel sl) || sl.dimension() != Level.OVERWORLD) {
            return;
        }
        BurrowData d = BurrowData.get(sl);
        if (!d.built()) {
            if (startDelay > 0 && --startDelay == 0) {
                ServerPlayer p = firstPlayer(sl);
                if (p != null) {
                    begin(sl, d, p);
                } else {
                    startDelay = 200;
                }
            }
            return;
        }
        if (!actorsLoaded) {
            loadActors(d);
        }
        scriptSystem(sl, d);
        if (!d.built()) {
            return;
        }
        triggerSystem(sl, d);
        roofSystem(sl);
        streakSystem(sl);
        routeSystem(sl, d);
        choreSystem(sl, d);
        if (sl.getGameTime() % 10 == 0) {
            followSystem(sl, d);
        }
        if (sl.getGameTime() % 20 == 0) {
            presenceSystem(sl, d);
            homeSystem(sl, d);
        }
        speechSystem(sl, d);
        if (sl.getGameTime() % 20 == 0) {
            stormSystem(sl, d);
        }
        Ravage.tick(sl, d);
        if (sl.getGameTime() % 100 == 0) {
            syncAll(sl, d);
            d.setDirty();
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            ServerLevel ow = p.server.overworld();
            BurrowData d = BurrowData.get(ow);
            if (!d.built() && d.phase == Phase.IDLE && startDelay < 0) {
                startDelay = 600;
            }
            Net.state(p, d);
            if (d.asking) {
                // salio a mitad de la confesion o del deseo: la ventana vuelve a salir
                Net.fx(p, (d.phase == Phase.DRAGON ? Script.FX_WISH : Script.FX_LOVE) - Script.FX_BASE);
            }
            if (d.built()) {
                Finale.onLogin(p, d);
            }
            if (d.phase == Phase.ALZA && d.t < Cine.LEN && d.faroY != Integer.MIN_VALUE && d.simaY != Integer.MIN_VALUE) {
                Net.cine(p, Coast.faro(d), Coast.simaXZ(Coast.faro(d)).atY(d.simaY), d.t); // entro a mitad de la cinematica
            }
        }
    }

    /**
     * Un actor de la historia que ya no es el bueno (se repuso otro con presenceSystem y el viejo reaparece al cargar
     * su chunk) no entra en el mundo: nunca dos Nereas.
     */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent e) {
        Entity en = e.getEntity();
        if (!(en instanceof NutriaEntity || en instanceof MuchachaEntity || en instanceof IkerEntity || en instanceof AnselmoEntity
            || en instanceof BigotesEntity) || !(e.getLevel() instanceof ServerLevel sl) || sl.dimension() != Level.OVERWORLD) {
            return;
        }
        BurrowData d = BurrowData.get(sl);
        UUID u = en.getUUID();
        if (en instanceof BigotesEntity) {
            if (!u.equals(d.boss)) {
                e.setCanceled(true); // nunca dos abuelos
            }
            return;
        }
        boolean gone = en instanceof NutriaEntity n && gone(d, n.role());
        if (d.built() && (gone || !u.equals(d.girl) && !u.equals(d.iker) && !u.equals(d.anselmo) && !u.equals(d.pardo) && !Arrays.asList(d.otters).contains(u))) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent e) {
        W.clear();
        actorsLoaded = false;
        startDelay = -1;
        ROOF.clear();
        roofC = null;
        cineP = null;
        streakT = -1;
        Duel.reset();
        Finale.dragonAt = null;
    }

    /**
     * Desde que el abuelo rompe el mundo hasta que cae, nadie se muere: la ira te levanta (Duel.onPlayerDown).
     * Asi no hay respawn en la otra punta del mundo a mitad del combate.
     */
    @SubscribeEvent
    public static void onDeath(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(p.level() instanceof ServerLevel sl) || sl.dimension() != Level.OVERWORLD) {
            return;
        }
        BurrowData d = BurrowData.get(sl);
        if (d.built() && (d.rage || d.phase >= Phase.REVEAL && d.phase <= Phase.FALL)) {
            e.setCanceled(true);
            Duel.onPlayerDown(sl, d, p);
        }
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("madriguera")
            .then(Commands.literal("aqui").requires(s -> s.hasPermission(2)).executes(Story::cmdHere))
            .then(Commands.literal("ir").requires(s -> s.hasPermission(2)).executes(Story::cmdGo))
            .then(Commands.literal("reiniciar").requires(s -> s.hasPermission(2)).executes(Story::cmdReset))
            .then(Commands.literal("heno").requires(s -> s.hasPermission(2)).executes(Story::cmdHay))
            .then(Commands.literal("fase").requires(s -> s.hasPermission(2))
                .then(Commands.argument("n", IntegerArgumentType.integer(0, Phase.LAST)).executes(Story::cmdPhase)))
            // sin permisos: es lo que ejecutan los botones del chat
            .then(Commands.literal("decidir")
                .then(Commands.literal("ayudar").executes(c -> cmdDecide(c, Script.HELPED)))
                .then(Commands.literal("ignorar").executes(c -> cmdDecide(c, Script.REFUSED))))
            // sin permisos: lo ejecuta la ventana de la confesion de Nerea
            .then(Commands.literal("corazon")
                .then(Commands.literal("si").executes(c -> cmdLove(c, Script.LOVED)))
                .then(Commands.literal("no").executes(c -> cmdLove(c, Script.FRIENDS))))
            // sin permisos: lo ejecuta la ventana del deseo (WishScreen)
            .then(Commands.literal("deseo").executes(Story::cmdWish)));
    }

    private static int cmdHere(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        ServerLevel ow = p.server.overworld();
        if (p.level() != ow) {
            c.getSource().sendFailure(Component.literal("Solo en el mundo normal."));
            return 0;
        }
        BurrowData d = BurrowData.get(ow);
        removeActors(ow, d);
        begin(ow, d, p);
        c.getSource().sendSuccess(() -> Component.literal("Madriguera excavada. Las nutrias te esperan."), false);
        return 1;
    }

    private static int cmdGo(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        BurrowData d = BurrowData.get(p.server.overworld());
        if (!d.built()) {
            c.getSource().sendFailure(Component.literal("Todavia no hay madriguera. Usa /madriguera aqui."));
            return 0;
        }
        BlockPos o = d.burrow.outside(0).relative(d.burrow.fwd(), -3);
        p.teleportTo(p.server.overworld(), o.getX() + 0.5, o.getY() + 1, o.getZ() + 0.5, d.burrow.fwd().toYRot(), 0);
        return 1;
    }

    private static int cmdReset(CommandContext<CommandSourceStack> c) {
        ServerLevel ow = c.getSource().getServer().overworld();
        BurrowData d = BurrowData.get(ow);
        removeActors(ow, d);
        d.burrow = null;
        d.phase = Phase.IDLE;
        d.t = 0;
        d.guiding = false;
        d.kidHidden = false;
        d.choice = Script.ANY;
        d.deciding = false;
        d.ravage = -1;
        if (d.rage) {
            for (ServerPlayer p : ow.players()) {
                Finale.stripRage(p);
            }
        }
        if (d.boss != null && ow.getEntity(d.boss) instanceof BigotesEntity b) {
            b.discard();
        }
        resetChapter2(d);
        d.setDirty();
        W.clear();
        Duel.reset();
        ow.setWeatherParameters(6000, 0, false, false);
        syncAll(ow, d);
        c.getSource().sendSuccess(() -> Component.literal("Historia reiniciada (los bloques construidos y el terreno arrasado se quedan)."), false);
        return 1;
    }

    private static int cmdPhase(CommandContext<CommandSourceStack> c) {
        ServerLevel ow = c.getSource().getServer().overworld();
        BurrowData d = BurrowData.get(ow);
        if (!d.built()) {
            c.getSource().sendFailure(Component.literal("Primero /madriguera aqui."));
            return 0;
        }
        int n = IntegerArgumentType.getInteger(c, "n");
        if (Phase.storming(n) || n == Phase.AFTER) {
            ow.setWeatherParameters(0, 12000, true, false);
        }
        if (n > Phase.GIRL && d.choice == Script.ANY) {
            d.choice = Script.REFUSED;
        }
        if (n >= Phase.TRAIL) {
            d.choice = Script.HELPED; // el capitulo 2 solo existe si le abriste
        }
        d.asking = false;
        if (n > Phase.HEART && d.love == 0) {
            d.love = Script.LOVED;
        }
        if (n >= Phase.NORTH6 && c.getSource().getPlayer() != null) {
            jumpFinal(ow, d, c.getSource().getPlayer(), n);
            return 1;
        }
        if (n >= Phase.POD && c.getSource().getPlayer() != null) {
            jumpChapter5(ow, d, c.getSource().getPlayer(), n);
            return 1;
        }
        if (n >= Phase.FARO && c.getSource().getPlayer() != null) {
            // saltar al faro: se levanta (si hace falta) y te deja delante de la puerta
            ServerPlayer p = c.getSource().getPlayer();
            BlockPos xz = Coast.faroXZ(d.burrow);
            ow.getChunk(xz.getX() >> 4, xz.getZ() >> 4);
            ensureFaro(ow, d);
            BlockPos f = Coast.doorFront(Coast.faro(d)).south(4);
            p.teleportTo(ow, f.getX() + 0.5, f.getY(), f.getZ() + 0.5, 180.0F, 0.0F);
            if (n > Phase.FARO) {
                // capitulo 4: Nerea y Anselmo, abajo, delante de la puerta del faro (o ya sentados a la mesa)
                BlockPos fc = Coast.faro(d);
                d.follow = false;
                d.girlHome = Coast.girlSpot(fc);
                d.anselmoHome = Coast.anselmoFront(fc);
                setPhase(ow, d, n);
                placeActor(ow, d, Burrow.GIRL, Vec3.atBottomCenterOf(d.girlHome));
                placeActor(ow, d, Burrow.ANSELMO, Vec3.atBottomCenterOf(d.anselmoHome));
                if (n == Phase.MESA) {
                    act(ow, d, Script.TO_TABLE);
                    BlockPos[] g = Coast.toTable(fc, true), a = Coast.toTable(fc, false);
                    placeActor(ow, d, Burrow.GIRL, Vec3.atBottomCenterOf(g[g.length - 1]));
                    placeActor(ow, d, Burrow.ANSELMO, Vec3.atBottomCenterOf(a[a.length - 1]));
                    BlockPos in = fc.offset(10, 0, 1);
                    p.teleportTo(ow, in.getX() + 0.5, in.getY(), in.getZ() + 0.5, 0.0F, 10.0F);
                }
                return 1;
            }
        }
        setPhase(ow, d, n);
        return 1;
    }

    /**
     * /madriguera fase 23..26: te lleva a la capsula (y la hace salir), a la torre (con Iker y Lia), o al salon de la
     * madriguera (con su agujero y Ruma; en la 26, Ruma ya se ha ido). Nerea y Anselmo, siempre con vosotros.
     */
    private static void jumpChapter5(ServerLevel sl, BurrowData d, ServerPlayer p, int n) {
        emptyBurrow(sl, d, true);
        d.follow = false;
        Burrow b = d.burrow;
        BlockPos to;
        float yaw;
        if (n == Phase.POD) {
            BlockPos xz = Coast.faroXZ(b);
            sl.getChunk(xz.getX() >> 4, xz.getZ() >> 4);
            ensureFaro(sl, d);
            ensurePod(sl, d);
            BlockPos pod = Coast.pod(d);
            d.girlHome = Coast.podGirl(pod);
            d.anselmoHome = Coast.podAnselmo(pod);
            to = pod.offset(3, 0, 0);
            yaw = 90.0F; // mirando al oeste, a la escotilla
        } else if (n == Phase.COUNCIL) {
            BlockPos xz = North.towerXZ(b);
            sl.getChunk(xz.getX() >> 4, xz.getZ() >> 4);
            ensureTowerFolk(sl, d);
            BlockPos c = North.tower(d);
            d.girlHome = North.girlHome(c);
            d.anselmoHome = North.anselmoHome(c);
            to = North.behindDoor(c);
            yaw = 180.0F;
        } else {
            BlockPos h = b.at(6, 0, 0);
            sl.getChunk(h.getX() >> 4, h.getZ() >> 4);
            prepareNest(sl, d);
            if (n == Phase.END5) {
                d.signs |= RUMA_DEAD;
            }
            d.girlHome = b.nestSpot(Burrow.GIRL);
            d.anselmoHome = b.nestSpot(Burrow.ANSELMO);
            to = b.at(5, 0, 0);
            yaw = b.fwd().toYRot();
        }
        sl.getChunk(to.getX() >> 4, to.getZ() >> 4);
        p.stopRiding();
        p.teleportTo(sl, to.getX() + 0.5, to.getY(), to.getZ() + 0.5, yaw, 0.0F);
        setPhase(sl, d, n);
        placeActor(sl, d, Burrow.GIRL, Vec3.atBottomCenterOf(d.girlHome));
        placeActor(sl, d, Burrow.ANSELMO, Vec3.atBottomCenterOf(d.anselmoHome));
        if (n >= Phase.NEST && (W.actor(Burrow.MOTHER) < 0 || sl.getEntity(W.uuid[W.actor(Burrow.MOTHER)]) == null)) {
            spawnActorAt(sl, d, Burrow.MOTHER, Vec3.atBottomCenterOf(b.home(Burrow.MOTHER)));
        }
    }

    /**
     * /madriguera fase 27..34: el capitulo final desde cualquier punto, dando por hecho lo de antes (Ruma muerta, el abuelo y
     * Pipo fuera de la madriguera, la torre en ruinas, los cuatro caidos, el abuelo vencido...). Te deja donde empieza la escena.
     */
    private static void jumpFinal(ServerLevel sl, BurrowData d, ServerPlayer p, int n) {
        emptyBurrow(sl, d, false);
        d.follow = false;
        d.asking = false;
        d.restored = n >= Phase.EPILOGUE;
        if (d.restored) {
            d.signs &= ~RUMA_DEAD;
        } else {
            d.signs |= RUMA_DEAD;
        }
        if (d.rage && n != Phase.DUEL) {
            Finale.rageOff(sl, d);
        }
        if (n <= Phase.REVEAL) {
            Arrays.fill(d.deadAt, null); // los cuatro siguen vivos: la escena los vera caer
        }
        d.phase = n; // antes de levantar nada: quien puede existir depende de la fase (gone)
        Burrow b = d.burrow;
        BlockPos to;
        float yaw = 180.0F; // mirando al norte, hacia la torre
        if (n == Phase.NORTH6) {
            BlockPos h = b.at(6, 0, 0);
            sl.getChunk(h.getX() >> 4, h.getZ() >> 4);
            prepareNest(sl, d);
            to = b.outside(0);
        } else if (n == Phase.EPILOGUE) {
            to = b.at(5, 0, 0); // EPILOGUE_SET os pone a todos en su sitio
        } else {
            BlockPos xz = North.towerXZ(b);
            sl.getChunk(xz.getX() >> 4, xz.getZ() >> 4);
            Finale.prepareRuins(sl, d);
            BlockPos a = Finale.arena(d);
            sl.getChunk(a.getX() >> 4, a.getZ() >> 4);
            to = surface(sl, a.offset(0, 0, n == Phase.REVEAL ? 10 : 6));
            if (n >= Phase.RAGE) {
                Finale.fourFallen(sl, d);
            }
            if (n >= Phase.SPHERES && d.boss != null) {
                if (sl.getEntity(d.boss) instanceof BigotesEntity old) {
                    old.discard();
                }
                d.boss = null;
            }
            d.girlHome = a.offset(-2, 0, 9);
            d.anselmoHome = a.offset(2, 0, 9);
        }
        sl.getChunk(to.getX() >> 4, to.getZ() >> 4);
        p.stopRiding();
        p.teleportTo(sl, to.getX() + 0.5, to.getY(), to.getZ() + 0.5, yaw, 0.0F);
        setPhase(sl, d, n);
        if (n <= Phase.REVEAL) {
            BlockPos g = n == Phase.NORTH6 ? surface(sl, to.relative(b.right(), 2)) : d.girlHome;
            BlockPos an = n == Phase.NORTH6 ? surface(sl, to.relative(b.right(), -2)) : d.anselmoHome;
            placeActor(sl, d, Burrow.GIRL, Vec3.atBottomCenterOf(g));
            placeActor(sl, d, Burrow.ANSELMO, Vec3.atBottomCenterOf(an));
        }
        if (n == Phase.SPHERES || n == Phase.DRAGON) {
            placeActor(sl, d, Burrow.KID, Vec3.atBottomCenterOf(surface(sl, to.relative(b.right(), 1))));
        }
        if (n == Phase.DUEL) {
            Finale.act(sl, d, Script.RAGE_ON);
            Finale.ensureBoss(sl, d, Vec3.atBottomCenterOf(Finale.arena(d)).add(0.0, 6.0, -7.0), BigotesEntity.TRUE);
        } else if (n == Phase.SPHERES) {
            Finale.act(sl, d, Script.SPHERES_OUT);
        }
    }

    /** Pone a un actor de la historia en 'at' (lo crea si no esta): para saltar de fase con /madriguera fase. */
    static void placeActor(ServerLevel sl, BurrowData d, int role, Vec3 at) {
        int e = W.actor(role);
        Entity m = e >= 0 ? sl.getEntity(W.uuid[e]) : null;
        if (m == null) {
            spawnActorAt(sl, d, role, at);
            return;
        }
        m.stopRiding();
        W.remove(e, StoryEcs.ROUTE);
        m.teleportTo(at.x, at.y, at.z);
        if (m instanceof Mob mob) {
            arrived(sl, d, role, mob);
        }
    }

    /** Salta a la noche del dia 1, unos segundos antes de que Pipo pida dormir en el heno. */
    private static int cmdHay(CommandContext<CommandSourceStack> c) {
        ServerLevel ow = c.getSource().getServer().overworld();
        BurrowData d = BurrowData.get(ow);
        if (!d.built()) {
            c.getSource().sendFailure(Component.literal("Primero /madriguera aqui."));
            return 0;
        }
        for (int i = 0; i < Script.PH.length; i++) {
            if (Script.PH[i] == Phase.STORM && Script.TXT[i] != null && Script.TXT[i].contains("dormir en el heno")) {
                ow.setWeatherParameters(0, 12000, true, false);
                d.kidHidden = false;
                setPhase(ow, d, Phase.STORM);
                d.t = Math.max(0, Script.AT[i] - 60);
                return 1;
            }
        }
        c.getSource().sendFailure(Component.literal("No encuentro la escena del heno en el guion."));
        return 0;
    }

    private static int cmdDecide(CommandContext<CommandSourceStack> c, int choice) {
        ServerLevel ow = c.getSource().getServer().overworld();
        BurrowData d = BurrowData.get(ow);
        if (!d.built() || d.phase != Phase.GIRL || !d.deciding) {
            c.getSource().sendFailure(Component.literal("Ahora mismo no hay nada que decidir."));
            return 0;
        }
        decide(ow, d, choice);
        return 1;
    }

    private static int cmdWish(CommandContext<CommandSourceStack> c) {
        ServerLevel ow = c.getSource().getServer().overworld();
        BurrowData d = BurrowData.get(ow);
        if (!d.built() || d.phase != Phase.DRAGON || !d.asking) {
            c.getSource().sendFailure(Component.literal("Ahora mismo no hay nada que pedir."));
            return 0;
        }
        d.asking = false;
        d.setDirty();
        for (ServerPlayer p : ow.players()) {
            p.sendSystemMessage(Component.literal("Pides tu deseo.").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        }
        return 1;
    }

    private static int cmdLove(CommandContext<CommandSourceStack> c, int love) {
        ServerLevel ow = c.getSource().getServer().overworld();
        BurrowData d = BurrowData.get(ow);
        if (!d.built() || d.phase != Phase.HEART || !d.asking) {
            c.getSource().sendFailure(Component.literal("Ahora mismo no hay nada que responder."));
            return 0;
        }
        d.love = love;
        d.asking = false;
        d.setDirty();
        for (ServerPlayer p : ow.players()) {
            p.sendSystemMessage(Component.literal(love == Script.LOVED ? "Le dices: «Yo también»." : "Le dices que no sientes lo mismo.")
                .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        }
        return 1;
    }

    // ================================================================== arranque

    static ServerPlayer firstPlayer(ServerLevel sl) {
        for (ServerPlayer p : sl.players()) {
            if (!p.isSpectator()) {
                return p;
            }
        }
        return null;
    }

    static void begin(ServerLevel sl, BurrowData d, ServerPlayer p) {
        Burrow b = BurrowBuilder.plan(sl, p.blockPosition(), p.getDirection());
        BurrowBuilder.build(sl, b);
        d.burrow = b;
        d.guiding = false;
        d.kidHidden = false;
        d.choice = Script.ANY;
        d.deciding = false;
        d.ravage = -1;
        resetChapter2(d);
        W.clear();
        float yaw = b.fwd().getOpposite().toYRot();
        for (int role = 0; role < 3; role++) {
            NutriaEntity n = Reg.NUTRIA.create(sl);
            if (n == null) {
                continue;
            }
            n.setRole(role);
            BlockPos at = b.outside(role - 1);
            n.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0.0F);
            n.setYHeadRot(yaw);
            n.setYBodyRot(yaw);
            n.setCustomName(Component.literal(Script.NAMES[role]));
            d.otters[role] = n.getUUID(); // antes de entrar al mundo: onJoin solo deja pasar a los actores conocidos
            sl.addFreshEntity(n);
            W.spawnActor(role, n.getUUID());
        }
        actorsLoaded = true;
        setPhase(sl, d, Phase.OMEN);
    }

    private static void removeActors(ServerLevel sl, BurrowData d) {
        for (int i = 0; i < 3; i++) {
            if (d.otters[i] != null) {
                Entity e = sl.getEntity(d.otters[i]);
                if (e != null) {
                    e.discard();
                }
                d.otters[i] = null;
            }
        }
        if (d.girl != null) {
            Entity e = sl.getEntity(d.girl);
            if (e != null) {
                e.discard();
            }
            d.girl = null;
        }
        if (d.iker != null) {
            Entity e = sl.getEntity(d.iker);
            if (e != null) {
                e.discard();
            }
            d.iker = null;
        }
        if (d.anselmo != null) {
            Entity e = sl.getEntity(d.anselmo);
            if (e != null) {
                e.discard();
            }
            d.anselmo = null;
        }
        if (d.pardo != null) {
            Entity e = sl.getEntity(d.pardo);
            if (e != null) {
                e.discard();
            }
            d.pardo = null;
        }
    }

    private static void resetChapter2(BurrowData d) {
        d.follow = false;
        d.campY = Integer.MIN_VALUE;
        d.towerY = Integer.MIN_VALUE;
        d.signs = 0;
        d.girlHome = null;
        d.ikerHome = null;
        d.anselmoHome = null;
        d.love = 0;
        d.asking = false;
        d.restY = Integer.MIN_VALUE;
        d.faroY = Integer.MIN_VALUE;
        d.simaY = Integer.MIN_VALUE;
        d.podY = Integer.MIN_VALUE;
        d.boss = null;
        d.rage = false;
        d.restored = false;
        java.util.Arrays.fill(d.deadAt, null);
    }

    /** Nerea, Iker, Anselmo y Lia: fuera de la madriguera, su sitio (o seguirte) lo guarda BurrowData. */
    static boolean human(int role) {
        return role == Burrow.GIRL || role == Burrow.IKER || role == Burrow.ANSELMO || role == Burrow.PARDO;
    }

    /**
     * Capitulo 2 en adelante: Nerea, Iker, Anselmo y Lia no tienen sitio fijo en la madriguera; su sitio (o seguirte) lo
     * guarda BurrowData. Con d.follow te sigue Nerea; desde el final del capitulo 4, tambien Anselmo.
     */
    static void chapter2Home(BurrowData d, int e) {
        int role = W.role[e];
        boolean walker = role == Burrow.GIRL || role == Burrow.ANSELMO && d.phase >= Phase.END4;
        if (walker && d.follow) {
            W.remove(e, StoryEcs.HOME);
            W.add(e, StoryEcs.FOLLOW);
            return;
        }
        W.remove(e, StoryEcs.FOLLOW);
        BlockPos h = role == Burrow.GIRL ? d.girlHome : role == Burrow.IKER ? d.ikerHome
            : role == Burrow.PARDO ? Finale.pardoHome(d) : d.anselmoHome;
        if (h != null) {
            W.setHome(e, h);
        } else {
            W.remove(e, StoryEcs.HOME);
        }
    }

    /** Reconstruye el ECS a partir de lo guardado (al cargar el mundo). */
    private static void loadActors(BurrowData d) {
        W.clear();
        if (d.phase == Phase.END2 && d.t > 2000) {
            d.t = 200; // partida guardada al final del capitulo 2 (antes de existir el 3): que empiece el camino al faro
        }
        if (d.phase == Phase.END3 && d.t > 1200 && d.faroY != Integer.MIN_VALUE) {
            BlockPos[] a = Coast.toTable(Coast.faro(d), false);
            if (!a[a.length - 1].equals(d.anselmoHome)) {
                d.t = 200; // partida guardada al final del capitulo 3 (antes de existir el 4): que empiece el capitulo 4
            }
        }
        if (d.phase == Phase.END4 && d.t > Script.SPIT_AT + 100 && d.podY == Integer.MIN_VALUE) {
            d.t = 1880; // partida guardada al final del capitulo 4 (antes de existir el 5): que empiece el capitulo 5
        }
        if (d.phase == Phase.END5 && d.t > Script.lastAt(Phase.END5, Script.TITLE_END5) + 200) {
            d.t = Script.lastAt(Phase.END5, Script.TITLE_END5) + 20; // partida guardada al final del capitulo 5: que empiece el final
        }
        for (int role = 0; role < 3; role++) {
            if (gone(d, role)) {
                d.otters[role] = null;
            }
            if (d.otters[role] == null) {
                continue;
            }
            int e = W.spawnActor(role, d.otters[role]);
            if (d.phase >= Phase.INSIDE) {
                otterBehaviour(d, e);
            } else if (d.phase == Phase.INVITE && d.guiding) {
                W.route(e, guidePath(d.burrow, role), true, 20 * role);
            }
        }
        if (d.iker != null) {
            chapter2Home(d, W.spawnActor(Burrow.IKER, d.iker));
        }
        if (d.anselmo != null) {
            chapter2Home(d, W.spawnActor(Burrow.ANSELMO, d.anselmo));
        }
        if (d.pardo != null) {
            chapter2Home(d, W.spawnActor(Burrow.PARDO, d.pardo));
        }
        if (d.girl != null) {
            int e = W.spawnActor(Burrow.GIRL, d.girl);
            if (d.phase > Phase.RUINS) {
                chapter2Home(d, e);
            } else {
                W.setHome(e, homeOf(d, Burrow.GIRL));
            }
        }
        actorsLoaded = true;
    }

    static BlockPos homeOf(BurrowData d, int role) {
        Burrow b = d.burrow;
        if (role == Burrow.GIRL && d.choice != Script.HELPED) {
            return b.at(-3 - b.steps(), 0, b.steps()); // fuera, llamando a la puerta
        }
        if (d.phase == Phase.RUINS) {
            return b.outsideSpot(role);
        }
        return role == Burrow.KID && d.kidHidden ? b.hide() : role == Burrow.KID ? Finale.pipoHome(d) : b.home(role);
    }

    /** Ruta fija por el centro del tunel: delante de la puerta, la puerta, el rellano, la puerta del salon, el pasillo central y su sitio. */
    private static BlockPos[] guidePath(Burrow b, int role) {
        int n = b.steps();
        return new BlockPos[]{b.at(-3 - n, 0, n), b.mouthInner(), b.at(-1, 0, 0), b.door(), b.at(2, 0, 0), b.at(8, 0, 0), b.home(role)};
    }

    /** La misma ruta al reves, del salon hasta fuera. */
    private static BlockPos[] outPath(Burrow b, int role) {
        int n = b.steps();
        return new BlockPos[]{b.at(8, 0, 0), b.at(2, 0, 0), b.door(), b.at(-1, 0, 0), b.mouthInner(), b.at(-3 - n, 0, n), b.outsideSpot(role)};
    }

    static void setPhase(ServerLevel sl, BurrowData d, int phase) {
        d.phase = phase;
        d.t = 0;
        d.setDirty();
        if (phase == Phase.DUEL) {
            Duel.reset(); // cada combate empieza limpio
        }
        for (int e = 0; e < W.hi(); e++) {
            cancelChore(sl, e);
        }
        if (phase >= Phase.INSIDE) {
            for (int e = 0; e < W.hi(); e++) {
                if (W.has(e, StoryEcs.ACTOR) && human(W.role[e]) && phase > Phase.RUINS) {
                    chapter2Home(d, e);
                } else if (W.has(e, StoryEcs.ACTOR)) {
                    otterBehaviour(d, e);
                    W.guide[e] = false;
                }
            }
        }
        syncAll(sl, d);
    }

    // ================================================================== sistemas

    /** Recorre la tabla del guion y dispara lo que toca en este tick de la fase (saltando lo de la otra decision). */
    private static void scriptSystem(ServerLevel sl, BurrowData d) {
        if (d.asking) {
            return; // Nerea espera tu respuesta (LoveScreen): el guion no avanza
        }
        int phase = d.phase, t = d.t;
        boolean next = false;
        for (int i = 0; i < Script.PH.length; i++) {
            int cond = Script.COND[i];
            boolean ok = cond == Script.ANY || (cond == Script.LOVED || cond == Script.FRIENDS ? cond == d.love : cond == d.choice);
            if (Script.PH[i] != phase || Script.AT[i] != t || !ok) {
                continue;
            }
            if (Script.TXT[i] != null) {
                W.say(Script.WHO[i], Script.TXT[i], 0);
            }
            int act = Script.ACT[i];
            if (act == Script.NEXT) {
                next = true;
            } else if (act != Script.NONE) {
                act(sl, d, act);
            }
        }
        if (d.phase != phase) {
            return; // una accion ya cambio de fase (p. ej. TIMEOUT)
        }
        d.t++;
        if (next && phase < Phase.LAST) {
            setPhase(sl, d, phase + 1);
        }
    }

    private static void act(ServerLevel sl, BurrowData d, int act) {
        Burrow b = d.burrow;
        if (act > Script.FX_BASE) {
            for (ServerPlayer p : sl.players()) {
                Net.fx(p, act - Script.FX_BASE);
            }
            return;
        }
        switch (act) {
            case Script.START_GUIDE -> {
                if (d.guiding) {
                    return;
                }
                d.guiding = true;
                door(sl, b.mouthInner(), true);
                door(sl, b.door(), true);
                for (int e = 0; e < W.hi(); e++) {
                    if (W.has(e, StoryEcs.ACTOR) && W.role[e] != Burrow.GIRL) {
                        // en fila: el abuelo delante, luego mama y Pipo
                        W.route(e, guidePath(b, W.role[e]), true, 25 * W.role[e]);
                    }
                }
            }
            case Script.CLOSE_DOOR, Script.OPEN_DOOR -> {
                door(sl, b.door(), act == Script.OPEN_DOOR);
                door(sl, b.mouthInner(), act == Script.OPEN_DOOR);
            }
            case Script.GIVE_SOUP -> {
                // remueve la olla, te la trae y te la da en la mano
                if (!chore(sl, Burrow.MOTHER,
                    new Step(toKitchen(b), b.at(1, 6, 0), 60, F_STIR, null),
                    new Step(new BlockPos[]{b.at(5, 6, 0), b.at(5, 1, 0), null}, null, 15, F_SOUP,
                        "Toma, cielo. Sopa de almejas, recién hecha. Calienta hasta los bigotes."),
                    new Step(new BlockPos[]{b.at(8, 1, 0), homeOf(d, Burrow.MOTHER)}, null, 0, F_NONE, null))) {
                    give(sl, b, new ItemStack(Reg.SOPA, 2));
                }
            }
            case Script.CHORE_LOG -> chore(sl, Burrow.MOTHER,
                new Step(new BlockPos[]{b.at(10, 3, 0)}, b.at(11, 3, 0), 20, F_SWING, null), // coge un tronco del lenero
                new Step(new BlockPos[]{b.at(10, 0, 0)}, b.fire(), 30, F_LOG, null),
                new Step(new BlockPos[]{homeOf(d, Burrow.MOTHER)}, null, 0, F_NONE, null));
            case Script.BAKE -> chore(sl, Burrow.MOTHER,
                new Step(toKitchen(b), b.at(3, 5, 0), 300, F_KNEAD, null), // amasa en la mesa
                new Step(new BlockPos[0], b.at(2, 6, 0), 40, F_OVEN_ON, null), // al ahumador, que se enciende
                new Step(fromKitchen(b, d), null, 0, F_NONE, null));
            case Script.SERVE_BREAD -> chore(sl, Burrow.MOTHER,
                new Step(toKitchen(b), b.at(2, 6, 0), 40, F_OVEN_OFF, null),
                new Step(new BlockPos[]{b.at(5, 6, 0), b.at(5, 1, 0), null}, null, 15, F_BREAD,
                    "Pan de bellotas, recién salido. Cuidado, que quema."),
                new Step(new BlockPos[]{b.at(8, 1, 0), homeOf(d, Burrow.MOTHER)}, null, 0, F_NONE, null));
            case Script.KID_TO_MOM -> chore(sl, Burrow.KID,
                new Step(new BlockPos[]{b.at(9, 1, 0)}, b.home(Burrow.MOTHER), 500, F_NONE, null),
                new Step(new BlockPos[]{homeOf(d, Burrow.KID)}, null, 0, F_NONE, null));
            case Script.BLANKET -> chore(sl, Burrow.KID,
                new Step(new BlockPos[]{b.at(10, -1, 0), b.hayFoot()}, b.at(10, -6, 0), 30, F_SWING, null), // la saca del heno
                new Step(new BlockPos[]{b.at(10, -1, 0), b.at(8, 1, 0), b.at(8, 2, 0)}, b.girlSeat(), 20, F_BLANKET,
                    "¡Toma, Nerea! Es la manta buena, la de los domingos."),
                new Step(new BlockPos[]{homeOf(d, Burrow.KID)}, null, 0, F_NONE, null));
            case Script.KID_LAP -> chore(sl, Burrow.KID,
                new Step(new BlockPos[]{b.at(9, 1, 0), b.at(8, 2, 0)}, b.girlSeat(), 2100, F_LAP, null), // se sube a su regazo
                new Step(new BlockPos[]{homeOf(d, Burrow.KID)}, null, 0, F_NONE, null));
            case Script.KID_ELDER -> chore(sl, Burrow.KID,
                new Step(new BlockPos[]{b.at(10, -1, 0)}, b.home(Burrow.ELDER), 2100, F_LIE, null),
                new Step(new BlockPos[]{homeOf(d, Burrow.KID)}, null, 0, F_NONE, null));
            case Script.MAP_CROSS -> chore(sl, Burrow.KID,
                new Step(new BlockPos[]{b.at(8, -1, 0), b.at(6, -1, 0), b.at(4, -5, 0)}, b.at(4, -6, 1), 160, F_DRAW, null),
                new Step(new BlockPos[]{b.at(6, -1, 0), b.at(8, -1, 0), homeOf(d, Burrow.KID)}, null, 0, F_NONE, null));
            case Script.GIRL_RUSH -> {
                chore(sl, Burrow.GIRL,
                    new Step(new BlockPos[]{b.at(6, 1, 0), b.at(3, 0, 0), b.at(2, 0, 0)}, b.door(), 520, F_NONE, null),
                    new Step(new BlockPos[]{b.at(6, 1, 0), homeOf(d, Burrow.GIRL)}, null, 0, F_NONE, null));
                chore(sl, Burrow.MOTHER,
                    new Step(new BlockPos[]{b.at(8, 1, 0), b.at(5, 1, 0), b.at(3, 1, 0)}, b.at(2, 0, 0), 500, F_HOLD, null),
                    new Step(new BlockPos[]{b.at(5, 1, 0), b.at(8, 1, 0), homeOf(d, Burrow.MOTHER)}, null, 0, F_NONE, null));
            }
            case Script.GIVE_MAP -> chore(sl, Burrow.ELDER, new Step(new BlockPos[0], b.outsideSpot(Burrow.GIRL), 30, F_MAP, null));
            // ------------------------------------------------ capitulo 2
            case Script.GIVE_STONE -> {
                ItemStack stone = new ItemStack(Items.AMETHYST_SHARD);
                stone.set(DataComponents.CUSTOM_NAME, Component.literal("Piedra brillante de Pipo").withStyle(ChatFormatting.LIGHT_PURPLE));
                stone.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("«¡Luego me la devuelves!»")
                    .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC))));
                int kid = W.actor(Burrow.KID);
                if (kid >= 0 && sl.getEntity(W.uuid[kid]) instanceof Mob k) {
                    k.swing(InteractionHand.MAIN_HAND);
                }
                for (ServerPlayer p : sl.players()) {
                    ItemStack it = stone.copy();
                    if (!p.addItem(it)) {
                        p.drop(it, false);
                    }
                }
            }
            case Script.TITLE_CH2 -> title(sl, "Capítulo 2 — La torre del norte", "Sigue las huellas de Nerea", ChatFormatting.GRAY);
            case Script.TITLE_END2 -> title(sl, "La Madriguera — Capítulo 2", "Continuará...", ChatFormatting.GOLD);
            case Script.TRAIL_START -> {
                sl.setWeatherParameters(0, 20 * 60 * 6, true, false); // llovizna un rato; luego el tiempo va y viene
                // la Nerea del capitulo 1 (si no llego a irse del todo porque te alejaste) no puede quedarse junto a la madriguera
                if (girl(sl) instanceof MuchachaEntity old) {
                    old.discard();
                }
                int g = W.actor(Burrow.GIRL);
                if (g >= 0) {
                    W.kill(g);
                }
                d.girl = null;
                d.girlHome = null;
            }
            case Script.BANDAGE -> {
                if (girl(sl) instanceof MuchachaEntity g) {
                    g.swing(InteractionHand.MAIN_HAND);
                    sl.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.WHITE_WOOL)),
                        g.getX(), g.getY() + 0.2, g.getZ(), 10, 0.25, 0.1, 0.25, 0.02);
                    sound(sl, g.blockPosition(), SoundEvents.WOOL_PLACE, 0.8F);
                }
            }
            case Script.FOLLOW_ON, Script.ROAD_START -> {
                d.follow = true;
                d.girlHome = null;
                for (int e = 0; e < W.hi(); e++) {
                    if (W.has(e, StoryEcs.ACTOR) && human(W.role[e])) {
                        cancelChore(sl, e);
                        W.remove(e, StoryEcs.ROUTE);
                        chapter2Home(d, e); // Nerea (y desde el capitulo 5, Anselmo) pasan a seguirte
                    }
                }
                if (W.actor(Burrow.GIRL) < 0 && firstPlayer(sl) != null) {
                    spawnActorAt(sl, d, Burrow.GIRL, Vec3.atBottomCenterOf(behind(sl, firstPlayer(sl))));
                }
            }
            // ------------------------------------------------ capitulo 3
            case Script.TITLE_CH3 -> title(sl, "Capítulo 3 — El faro", "Busca a Anselmo", ChatFormatting.GRAY);
            case Script.TITLE_END3 -> title(sl, "La Madriguera — Capítulo 3", "Continuará...", ChatFormatting.GOLD);
            // ------------------------------------------------ capitulo 4
            case Script.TITLE_CH4 -> title(sl, "Capítulo 4 — Lo que el mar escondía", "Cena en el faro", ChatFormatting.GRAY);
            case Script.TITLE_END4 -> title(sl, "La Madriguera — Capítulo 4", "Continuará...", ChatFormatting.GOLD);
            // ------------------------------------------------ capitulo 5
            case Script.TITLE_CH5 -> {
                title(sl, "Capítulo 5 — El descubrimiento", "Lo que escondía el abuelo", ChatFormatting.GRAY);
                emptyBurrow(sl, d, true); // esa misma noche el abuelo vuelve a la madriguera y se lleva a Pipo
            }
            case Script.TITLE_END5 -> title(sl, "La Madriguera — Capítulo 5", "Continuará...", ChatFormatting.GOLD);
            case Script.POD_SPIT -> {
                if (d.faroY == Integer.MIN_VALUE) {
                    return;
                }
                boolean fresh = d.podY == Integer.MIN_VALUE;
                ensurePod(sl, d);
                if (fresh) {
                    // la sima revienta, escupe la capsula y esta cae humeando en el borde
                    BlockPos sima = Coast.simaXZ(Coast.faro(d)).atY(d.simaY - Cine.SIMA_WATER);
                    Vec3 pod = Vec3.atBottomCenterOf(Coast.pod(d));
                    sl.sendParticles(ParticleTypes.SPLASH, sima.getX() + 0.5, sima.getY() + 0.2, sima.getZ() + 0.5, 160, 2.5, 0.3, 2.5, 0.4);
                    sl.sendParticles(ParticleTypes.BUBBLE_POP, sima.getX() + 0.5, sima.getY() + 0.2, sima.getZ() + 0.5, 60, 2.0, 0.1, 2.0, 0.05);
                    sl.sendParticles(ParticleTypes.CLOUD, pod.x, pod.y + 1.5, pod.z, 60, 1.6, 1.0, 1.6, 0.05);
                    sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, pod.x, pod.y + 2.5, pod.z, 20, 1.2, 0.4, 1.2, 0.02);
                    sl.playSound(null, sima, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.AMBIENT, 4.0F, 0.5F);
                    sl.playSound(null, BlockPos.containing(pod), SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 2.5F, 0.5F);
                    sl.playSound(null, BlockPos.containing(pod), SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 2.0F, 0.6F);
                }
            }
            case Script.AT_POD -> {
                if (d.podY == Integer.MIN_VALUE) {
                    return;
                }
                BlockPos pod = Coast.pod(d);
                d.follow = false;
                d.girlHome = Coast.podGirl(pod);
                d.anselmoHome = Coast.podAnselmo(pod);
                homesHere(sl, d);
            }
            case Script.POD_ON, Script.POD_OFF -> {
                if (d.podY == Integer.MIN_VALUE) {
                    return;
                }
                BlockPos pod = Coast.pod(d);
                boolean on = act == Script.POD_ON;
                Coast.podPanel(sl, pod, on);
                Vec3 at = Vec3.atCenterOf(Coast.podPanel(pod));
                sl.sendParticles(on ? ParticleTypes.REVERSE_PORTAL : ParticleTypes.SMOKE, at.x, at.y, at.z, on ? 40 : 12, 0.4, 0.4, 0.4, 0.05);
                sl.playSound(null, Coast.podPanel(pod), on ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.5F, 0.7F);
            }
            case Script.AT_TOWER -> {
                ensureTowerFolk(sl, d);
                if (d.towerY == Integer.MIN_VALUE) {
                    return;
                }
                BlockPos c = North.tower(d);
                act(sl, d, Script.TOWER_OPEN); // por si se cerro: la puerta de hierro no se abre a mano
                d.follow = false;
                d.girlHome = North.girlHome(c);
                d.anselmoHome = North.anselmoHome(c);
                homesHere(sl, d);
            }
            case Script.AT_NEST -> {
                prepareNest(sl, d);
                d.follow = false;
                d.girlHome = b.nestSpot(Burrow.GIRL);
                d.anselmoHome = b.nestSpot(Burrow.ANSELMO);
                homesHere(sl, d);
            }
            case Script.GIVE_SCARF -> {
                // Anselmo va al telar, la descuelga con cuidado y te la pone en las manos
                if (!chore(sl, Burrow.ANSELMO,
                    new Step(new BlockPos[]{b.at(8, 1, 0), b.at(8, 5, 0), b.loomFront()}, b.loom(), 40, F_SWING, null),
                    new Step(new BlockPos[]{b.at(8, 5, 0), b.at(8, 2, 0), null}, null, 15, F_SCARF, null),
                    new Step(new BlockPos[]{b.nestSpot(Burrow.ANSELMO)}, null, 0, F_NONE, null))) {
                    give(sl, b, scarf());
                }
            }
            case Script.RUMA_DIES -> {
                d.signs |= RUMA_DEAD;
                d.setDirty();
                int m = W.actor(Burrow.MOTHER);
                if (m >= 0 && sl.getEntity(W.uuid[m]) instanceof NutriaEntity n) {
                    n.setLying(2); // cierra los ojos
                }
            }
            case Script.STREAK -> {
                Vec3 h = b.hallCenter();
                streakFrom = new Vec3(h.x, h.y + 70, h.z + 240); // de sur a norte, por encima del agujero del techo
                streakTo = new Vec3(h.x, h.y + 58, h.z - 420);
                streakT = 0;
            }
            case Script.TO_TABLE -> {
                if (d.faroY == Integer.MIN_VALUE) {
                    return;
                }
                BlockPos c = Coast.faro(d);
                var door = sl.getBlockState(Coast.cottageDoor(c));
                if (door.getBlock() instanceof DoorBlock db) {
                    db.setOpen(null, sl, door, Coast.cottageDoor(c), true);
                }
                d.follow = false;
                for (int role : new int[]{Burrow.GIRL, Burrow.ANSELMO}) {
                    BlockPos[] path = Coast.toTable(c, role == Burrow.GIRL);
                    if (role == Burrow.GIRL) {
                        d.girlHome = path[path.length - 1];
                    } else {
                        d.anselmoHome = path[path.length - 1];
                    }
                    int e = W.actor(role);
                    if (e >= 0) {
                        chapter2Home(d, e);
                        W.route(e, path, false, role == Burrow.GIRL ? 30 : 0); // Anselmo delante; Nerea le sigue
                    }
                }
            }
            case Script.QUAKE -> {
                if (d.faroY == Integer.MIN_VALUE) {
                    return;
                }
                if (d.simaY == Integer.MIN_VALUE) {
                    BlockPos s = Coast.simaXZ(Coast.faro(d));
                    sl.getChunk(s.getX() >> 4, s.getZ() >> 4);
                    d.simaY = Coast.buildSima(sl, Coast.faro(d)); // se abre mientras estais dentro
                    d.setDirty();
                }
                for (ServerPlayer p : sl.players()) {
                    Net.fx(p, Script.FX_QUAKE - Script.FX_BASE);
                }
            }
            case Script.CINE -> startCine(sl, d);
            case Script.ROOF -> roof(sl, d);
            case Script.TITLE_COUPLE -> {
                title(sl, "Nerea y tú", "Ahora sois pareja", ChatFormatting.RED);
                if (girl(sl) instanceof MuchachaEntity g) {
                    g.setCustomName(Component.literal(girlName(d)));
                }
            }
            case Script.GIRL_STOP -> {
                // se para delante de ti (si te habias adelantado, aparece a tu lado)
                ServerPlayer p = firstPlayer(sl);
                Entity g = girl(sl);
                d.follow = false;
                d.girlHome = g != null ? g.blockPosition() : p != null ? behind(sl, p) : null;
                if (g == null && d.girlHome != null) {
                    spawnActorAt(sl, d, Burrow.GIRL, Vec3.atBottomCenterOf(d.girlHome));
                }
                int e = W.actor(Burrow.GIRL);
                if (e >= 0) {
                    chapter2Home(d, e);
                }
                if (girl(sl) instanceof MuchachaEntity m && p != null) {
                    m.getNavigation().stop();
                    m.focus(p, 2400);
                }
            }
            case Script.LOVE_ASK -> {
                d.asking = true;
                d.setDirty();
                for (ServerPlayer p : sl.players()) {
                    Net.fx(p, Script.FX_LOVE - Script.FX_BASE);
                }
            }
            case Script.KISS -> kiss(sl);
            case Script.CHALK -> {
                if (d.restY != Integer.MIN_VALUE) {
                    Coast.chalk(sl, Coast.rest(d), "YA ES", "TARDE");
                }
            }
            case Script.GIRL_TO_FARO -> {
                if (d.faroY == Integer.MIN_VALUE) {
                    return;
                }
                d.follow = false;
                d.girlHome = Coast.girlSpot(Coast.faro(d));
                int g = W.actor(Burrow.GIRL);
                if (g < 0 || girl(sl) == null) {
                    spawnActorAt(sl, d, Burrow.GIRL, Vec3.atBottomCenterOf(d.girlHome));
                } else {
                    chapter2Home(d, g);
                    if (girl(sl) instanceof Mob m) {
                        m.getNavigation().stop();
                    }
                }
            }
            case Script.ANSELMO_DOWN -> {
                if (d.faroY == Integer.MIN_VALUE) {
                    return;
                }
                BlockPos c = Coast.faro(d);
                d.anselmoHome = Coast.anselmoFront(c);
                int a = W.actor(Burrow.ANSELMO);
                if (a >= 0) {
                    chapter2Home(d, a);
                    W.route(a, Coast.descent(c), false, 0);
                }
            }
            case Script.LAMP_OFF -> {
                if (d.faroY == Integer.MIN_VALUE) {
                    return;
                }
                BlockPos lamp = Coast.lamp(Coast.faro(d));
                var st = sl.getBlockState(lamp);
                if (st.getBlock() instanceof FaroLampBlock) {
                    sl.setBlock(lamp, st.setValue(FaroLampBlock.LIT, false), 3);
                }
                sl.playSound(null, lamp, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 4.0F, 0.5F);
            }
            case Script.GIRL_TO_DOOR -> {
                d.follow = false;
                d.girlHome = d.towerY != Integer.MIN_VALUE ? North.doorFront(North.tower(d)) : null;
                int g = W.actor(Burrow.GIRL);
                if (g >= 0) {
                    chapter2Home(d, g);
                    if (sl.getEntity(W.uuid[g]) instanceof Mob m) {
                        m.getNavigation().stop();
                    }
                }
            }
            case Script.TOWER_KNOCK -> {
                if (d.towerY != Integer.MIN_VALUE) {
                    BlockPos door = North.door(North.tower(d));
                    sl.playSound(null, door, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.6F, 0.6F);
                    sl.playSound(null, door, Reg.GOLPE, SoundSource.BLOCKS, 1.5F, 1.0F);
                }
                if (girl(sl) instanceof MuchachaEntity g) {
                    g.swing(InteractionHand.MAIN_HAND);
                }
            }
            case Script.TOWER_OPEN -> {
                if (d.towerY != Integer.MIN_VALUE) {
                    BlockPos door = North.door(North.tower(d));
                    var st = sl.getBlockState(door);
                    if (st.getBlock() instanceof DoorBlock db) {
                        db.setOpen(null, sl, st, door, true);
                    }
                }
            }
            case Script.REUNION -> {
                if (d.towerY == Integer.MIN_VALUE) {
                    return;
                }
                BlockPos c = North.tower(d);
                d.girlHome = North.girlHome(c);
                d.ikerHome = North.ikerHome(c);
                for (int e = 0; e < W.hi(); e++) {
                    if (W.has(e, StoryEcs.ACTOR) && (W.role[e] == Burrow.GIRL || W.role[e] == Burrow.IKER)) {
                        chapter2Home(d, e); // sus sitios nuevos, junto a los taburetes del fuego
                    }
                }
                // ella entra corriendo y se abrazan; luego cada uno a su taburete junto al fuego
                chore(sl, Burrow.GIRL,
                    new Step(new BlockPos[]{North.door(c), North.hugSpot(c)}, North.behindDoor(c), 240, F_HUG, null),
                    new Step(new BlockPos[]{North.girlHome(c)}, null, 0, F_NONE, null));
                chore(sl, Burrow.IKER,
                    new Step(new BlockPos[0], North.hugSpot(c), 280, F_HUG, null),
                    new Step(new BlockPos[]{North.ikerHome(c)}, null, 0, F_NONE, null));
            }
            case Script.KID_HIDE, Script.KID_RETURN -> {
                d.kidHidden = act == Script.KID_HIDE;
                int kid = W.actor(Burrow.KID);
                if (kid >= 0) {
                    cancelChore(sl, kid);
                    BlockPos spot = homeOf(d, Burrow.KID);
                    W.setHome(kid, spot);
                    W.route(kid, d.kidHidden ? new BlockPos[]{b.at(8, 0, 0), b.hayFoot(), spot}
                        : new BlockPos[]{b.hayFoot(), b.at(8, 0, 0), spot}, false, 0);
                    if (sl.getEntity(W.uuid[kid]) instanceof NutriaEntity n) {
                        n.setLying(0); // se tumba cuando llega al heno (routeSystem)
                    }
                }
            }
            // lluvia sin rayos: los rayos de verdad sonaban encima mismo y podian quemar la loma
            case Script.STORM_ON -> sl.setWeatherParameters(0, 20 * 60 * 50, true, false);
            case Script.STORM_OFF -> sl.setWeatherParameters(0, 20 * 60 * 3, true, false);
            case Script.MORNING -> {
                sl.setDayTime((sl.getDayTime() / 24000L + 1L) * 24000L);
                sl.setWeatherParameters(0, 20 * 60 * 6, true, false); // llovizna tras la Marea; despues escampa y vuelve a ratos (vanilla)
            }
            case Script.TITLE_OMEN -> title(sl, "Algo no va bien", "El cielo tiene un color extraño...", ChatFormatting.DARK_PURPLE);
            case Script.TITLE_DAY1 -> title(sl, "Día 1", "La Marea ruge arriba", ChatFormatting.DARK_PURPLE);
            case Script.TITLE_DAY2 -> title(sl, "Día 2", "Dos días y dos noches. Ni uno más.", ChatFormatting.DARK_PURPLE);
            case Script.TITLE_RUINS -> title(sl, "Lo que dejó la Marea", "No queda nada de lo que conocías", ChatFormatting.GRAY);
            case Script.TITLE_END -> title(sl, "La Madriguera — Capítulo 1", "Continuará...", ChatFormatting.GOLD);
            case Script.GIRL_SPAWN -> spawnGirl(sl, d);
            case Script.GIRL_KNOCK -> {
                for (ServerPlayer p : sl.players()) {
                    Net.fx(p, Script.FX_KNOCK_OUT - Script.FX_BASE);
                }
                if (girl(sl) instanceof MuchachaEntity g) {
                    g.swing(InteractionHand.MAIN_HAND);
                    g.talk(60);
                }
            }
            case Script.DECIDE -> {
                d.deciding = true;
                askChoice(sl);
            }
            case Script.TIMEOUT -> {
                if (d.deciding) {
                    decide(sl, d, Script.REFUSED);
                }
            }
            case Script.GIRL_IN -> {
                // Ruma sube a quitar la tranca; Nerea espera fuera hasta que se abre (F_LETIN)
                int g = W.actor(Burrow.GIRL);
                if (g >= 0) {
                    W.remove(g, StoryEcs.ROUTE);
                    W.setHome(g, b.at(-3 - b.steps(), 0, b.steps()));
                }
                int n = b.steps();
                if (!chore(sl, Burrow.MOTHER,
                    new Step(new BlockPos[]{b.at(8, 1, 0), b.at(2, 0, 0), b.door(), b.at(-1, 0, 0), b.mouthInner()}, b.at(-3 - n, 0, n), 40, F_LETIN, null),
                    new Step(new BlockPos[]{b.at(-1, 0, 0), b.door(), b.at(2, 0, 0), b.at(8, 1, 0), homeOf(d, Burrow.MOTHER)}, null, 0, F_NONE, null))) {
                    letIn(sl, b);
                }
            }
            case Script.GIRL_TAKEN -> {
                if (girl(sl) instanceof MuchachaEntity g) {
                    sl.sendParticles(ParticleTypes.SQUID_INK, g.getX(), g.getY() + 1.0, g.getZ(), 60, 0.4, 0.8, 0.4, 0.05);
                    sl.sendParticles(ParticleTypes.REVERSE_PORTAL, g.getX(), g.getY() + 1.0, g.getZ(), 80, 0.5, 1.0, 0.5, 0.1);
                    g.discard();
                }
                int g = W.actor(Burrow.GIRL);
                if (g >= 0) {
                    W.kill(g);
                }
                d.girl = null;
            }
            case Script.RAVAGE -> {
                if (d.ravage < 0) {
                    d.ravage = 0;
                }
            }
            case Script.OTTERS_OUT -> {
                for (int e = 0; e < W.hi(); e++) {
                    if (W.has(e, StoryEcs.ACTOR)) {
                        cancelChore(sl, e);
                        W.setHome(e, b.outsideSpot(W.role[e]));
                        W.route(e, outPath(b, W.role[e]), false, 20 + 30 * Math.min(W.role[e], 3));
                    }
                }
            }
            case Script.GIRL_LEAVE -> {
                int g = W.actor(Burrow.GIRL);
                if (g >= 0) {
                    cancelChore(sl, g);
                    // se va tierra adentro, hacia el norte de la historia: lejos de la boca, siguiendo el terreno
                    W.remove(g, StoryEcs.HOME);
                    W.route(g, new BlockPos[]{surface(sl, b.at(-9 - b.steps(), 0, 0)), surface(sl, b.at(-20 - b.steps(), 0, 0)),
                        surface(sl, b.at(-34 - b.steps(), 0, 0))}, false, 40);
                }
            }
            case Script.NOTE_DROP -> {
                Vec3 at = Vec3.atBottomCenterOf(b.outside(0)).add(0, 0.3, 0);
                ItemEntity note = new ItemEntity(sl, at.x, at.y, at.z, note());
                note.setUnlimitedLifetime();
                note.setDeltaMovement(Vec3.ZERO);
                sl.addFreshEntity(note);
            }
            default -> {
                if (act >= Script.TITLE_CH6) {
                    Finale.act(sl, d, act); // el capitulo final
                }
            }
        }
    }

    /** Mismo x/z, a ras de suelo (para que el salto de emergencia de una ruta nunca deje a nadie dentro de la tierra). */
    static BlockPos surface(ServerLevel sl, BlockPos p) {
        return new BlockPos(p.getX(), sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ()), p.getZ());
    }

    private static ItemStack note() {
        ItemStack s = new ItemStack(Items.PAPER);
        s.set(DataComponents.CUSTOM_NAME, Component.literal("Nota empapada").withStyle(ChatFormatting.WHITE));
        Style ink = Style.EMPTY.withColor(ChatFormatting.GRAY).withItalic(true);
        s.set(DataComponents.LORE, new ItemLore(List.of(
            Component.literal("«Si alguien encuentra esto: me llamo Nerea.").withStyle(ink),
            Component.literal("Busco a mi hermano Iker. Estaba en el faro.").withStyle(ink),
            Component.literal("Vi una luz bajo la colina y llamé.").withStyle(ink),
            Component.literal("Si oís mi voz después de hoy... no soy yo.»").withStyle(ink))));
        return s;
    }

    static Entity girl(ServerLevel sl) {
        int g = W.actor(Burrow.GIRL);
        return g >= 0 ? sl.getEntity(W.uuid[g]) : null;
    }

    private static void spawnGirl(ServerLevel sl, BurrowData d) {
        if (d.girl != null && sl.getEntity(d.girl) != null) {
            return;
        }
        Burrow b = d.burrow;
        MuchachaEntity g = Reg.MUCHACHA.create(sl);
        if (g == null) {
            return;
        }
        BlockPos at = b.at(-3 - b.steps(), 0, b.steps());
        float yaw = b.fwd().toYRot();
        g.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0.0F);
        g.setYHeadRot(yaw);
        g.setYBodyRot(yaw);
        g.setCustomName(Component.literal("Nerea"));
        d.girl = g.getUUID();
        sl.addFreshEntity(g);
        int old = W.actor(Burrow.GIRL);
        if (old >= 0) {
            W.kill(old);
        }
        int e = W.spawnActor(Burrow.GIRL, g.getUUID());
        W.setHome(e, homeOf(d, Burrow.GIRL));
    }

    private static void askChoice(ServerLevel sl) {
        MutableComponent help = Component.literal("[Abrirle la puerta]").withStyle(s -> s.withColor(ChatFormatting.GREEN).withBold(true)
            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/madriguera decidir ayudar"))
            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("Las nutrias le abrirán la puerta de arriba"))));
        MutableComponent refuse = Component.literal("[No abrir]").withStyle(s -> s.withColor(ChatFormatting.RED).withBold(true)
            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/madriguera decidir ignorar"))
            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("La puerta se queda cerrada"))));
        MutableComponent msg = Component.literal("¿Qué haces?  ").withStyle(ChatFormatting.YELLOW).append(help).append(Component.literal("   "))
            .append(refuse).append(Component.literal("   (o sube tú y abre la puerta)").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        for (ServerPlayer p : sl.players()) {
            p.sendSystemMessage(msg);
        }
    }

    static void decide(ServerLevel sl, BurrowData d, int choice) {
        if (d.phase != Phase.GIRL) {
            return;
        }
        d.choice = choice;
        d.deciding = false;
        for (ServerPlayer p : sl.players()) {
            p.sendSystemMessage(Component.literal(choice == Script.HELPED ? "Decides abrirle la puerta." : "Decides no abrir.")
                .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        }
        setPhase(sl, d, Phase.STORM2);
    }

    /** Condiciones que no son de tiempo: el jugador se acerca, entra, abre la puerta a Nerea, sale tras la Marea. */
    private static void triggerSystem(ServerLevel sl, BurrowData d) {
        Burrow b = d.burrow;
        if (d.phase >= Phase.POD && sl.getGameTime() % 20 == 0) {
            rumaSystem(sl, d);
        }
        if (d.phase >= Phase.RAGE && sl.getGameTime() % 20 == 0) {
            Finale.rageSystem(sl, d);
        }
        if (d.phase == Phase.OMEN) {
            BlockPos mouth = b.outside(0);
            boolean near = false;
            for (ServerPlayer p : sl.players()) {
                near |= p.distanceToSqr(Vec3.atCenterOf(mouth)) < 14 * 14;
            }
            if (near && d.t > 40) {
                setPhase(sl, d, Phase.INVITE);
            } else {
                if (d.t % 400 == 300) {
                    W.say(Burrow.ELDER, Script.CALLS[(d.t / 400) % Script.CALLS.length], 0);
                }
                if (d.t % 10 == 0) {
                    hint(sl, mouth, "Los silbidos");
                }
            }
        } else if (d.phase == Phase.INVITE) {
            boolean playerIn = false;
            for (ServerPlayer p : sl.players()) {
                playerIn |= b.inHall(p.blockPosition());
            }
            if (!playerIn) {
                insideWait = 0;
                return;
            }
            if (!d.guiding) {
                act(sl, d, Script.START_GUIDE);
            }
            boolean all = true;
            for (int e = 0; e < W.hi(); e++) {
                if (W.has(e, StoryEcs.ACTOR) && sl.getEntity(W.uuid[e]) instanceof NutriaEntity m && !b.inHall(m.blockPosition())) {
                    all = false;
                    if (insideWait >= 600) {
                        // atascada fuera mientras el jugador ya esta abajo: nadie la ve llegar
                        Vec3 h = Vec3.atBottomCenterOf(b.home(W.role[e]));
                        W.remove(e, StoryEcs.ROUTE);
                        m.teleportTo(h.x, h.y, h.z);
                    }
                }
            }
            if (all || ++insideWait > 600) {
                insideWait = 0;
                setPhase(sl, d, Phase.INSIDE);
            }
        } else if (d.phase == Phase.GIRL && d.t > 20) {
            // abrir tu mismo la puerta de arriba cuenta como ayudarla
            var s = sl.getBlockState(b.mouthInner());
            if (s.getBlock() instanceof RoundDoorBlock && s.getValue(RoundDoorBlock.OPEN)) {
                decide(sl, d, Script.HELPED);
            }
        } else if (d.phase == Phase.TRAIL) {
            trailTrigger(sl, d);
        } else if (d.phase == Phase.ESCORT) {
            escortTrigger(sl, d);
        } else if (d.phase == Phase.ROAD) {
            roadTrigger(sl, d);
        } else if (d.phase == Phase.HEART) {
            if (girl(sl) instanceof MuchachaEntity g && g.isKissing() && d.t % 8 == 0) {
                sl.sendParticles(ParticleTypes.HEART, g.getX(), g.getEyeY() + 0.4, g.getZ(), 1, 0.35, 0.2, 0.35, 0.0);
            }
        } else if (d.phase == Phase.COAST) {
            coastTrigger(sl, d);
        } else if (d.phase == Phase.FARO) {
            // los pasos de Anselmo en la escalera de caracol
            int a = W.actor(Burrow.ANSELMO);
            if (a >= 0 && W.has(a, StoryEcs.ROUTE) && d.t % 14 == 0 && sl.getEntity(W.uuid[a]) instanceof Mob m) {
                sound(sl, m.blockPosition(), Reg.PASO, 1.3F);
            }
        } else if (d.phase == Phase.END3) {
            // Anselmo os mete en casa: la cena empieza cuando entras
            if (d.faroY != Integer.MIN_VALUE && d.t > 700) {
                BlockPos c = Coast.faro(d);
                for (ServerPlayer p : sl.players()) {
                    if (!p.isSpectator() && Coast.inCottage(c, p.blockPosition())) {
                        setPhase(sl, d, Phase.MESA);
                        return;
                    }
                }
                if (d.t % 10 == 0) {
                    hint(sl, Coast.cottageDoor(c), "Casa del farero");
                }
            }
        } else if (d.phase == Phase.ALZA) {
            cineSystem(sl, d);
        } else if (d.phase == Phase.POD) {
            podTrigger(sl, d);
        } else if (d.phase == Phase.COUNCIL) {
            councilTrigger(sl, d);
        } else if (d.phase == Phase.NORTH6) {
            Finale.northTrigger(sl, d);
            Finale.sceneSystem(sl, d);
        } else if (d.phase == Phase.REVEAL || d.phase == Phase.RAGE || d.phase == Phase.FALL) {
            Finale.sceneSystem(sl, d);
        } else if (d.phase == Phase.DUEL) {
            Duel.tick(sl, d);
        } else if (d.phase == Phase.EPILOGUE) {
            Finale.epilogueActors(sl, d, false);
        } else if (d.phase == Phase.SPHERES) {
            Finale.spheresTrigger(sl, d);
        } else if (d.phase == Phase.END4 && d.simaY != Integer.MIN_VALUE && d.faroY != Integer.MIN_VALUE) {
            spitTrigger(sl, d);
            if (d.phase != Phase.END4) {
                return;
            }
            if (d.t == 1) {
                for (int role : new int[]{Burrow.GIRL, Burrow.ANSELMO}) {
                    int e = W.actor(role);
                    if (e >= 0 && sl.getEntity(W.uuid[e]) instanceof Mob m) {
                        busy(m, false);
                    }
                }
            }
            if (d.t % 50 == 0) {
                // la sima respira: burbujas grandes, de una en una
                BlockPos s = Coast.simaXZ(Coast.faro(d));
                double y = d.simaY - Cine.SIMA_WATER + 0.1;
                sl.sendParticles(ParticleTypes.BUBBLE_POP, s.getX() + 0.5, y, s.getZ() + 0.5, 14, 1.6, 0.05, 1.6, 0.02);
                sl.sendParticles(ParticleTypes.SPLASH, s.getX() + 0.5, y, s.getZ() + 0.5, 20, 1.2, 0.05, 1.2, 0.1);
                sl.playSound(null, s.atY(d.simaY - Cine.SIMA_WATER), SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.AMBIENT, 3.0F, 0.5F);
            }
        } else if (d.phase == Phase.DAWN && d.t > 1400 && Ravage.done(d)) {
            for (ServerPlayer p : sl.players()) {
                if (!b.underground(p.blockPosition()) && sl.canSeeSky(p.blockPosition().above())
                    && p.distanceToSqr(Vec3.atCenterOf(b.outside(0))) < 16 * 16) {
                    setPhase(sl, d, Phase.RUINS);
                    return;
                }
            }
        }
    }

    /**
     * Rutas: cada actor anda en linea recta hacia su siguiente punto con el MoveControl (sin pathfinder: la geometria
     * de la madriguera la construimos nosotros, asi que las rectas por el centro del tunel siempre son transitables).
     * Abre las puertas redondas que tenga delante. Si es guia y el jugador se ha quedado atras, le espera.
     * Red de seguridad: si en 80 ticks no se acerca al punto, salta a el.
     */
    private static void routeSystem(ServerLevel sl, BurrowData d) {
        for (int e = 0; e < W.hi(); e++) {
            if (!W.has(e, StoryEcs.ACTOR | StoryEcs.ROUTE) || !(sl.getEntity(W.uuid[e]) instanceof Mob m)) {
                continue;
            }
            if (W.hold[e] > 0) {
                W.hold[e]--;
                continue;
            }
            if (m.isPassenger()) {
                if (m.getVehicle() instanceof MuchachaEntity && m instanceof NutriaEntity n) {
                    n.setLying(0); // Pipo se despierta y baja del regazo
                }
                m.stopRiding(); // estaba sentada: se levanta para andar
            }
            m.ejectPassengers(); // si llevaba a Pipo en el regazo, lo baja antes

            BlockPos[] path = W.path[e];
            Vec3 t = Vec3.atBottomCenterOf(path[W.wp[e]]);
            double dx = t.x - m.getX(), dz = t.z - m.getZ(), h2 = dx * dx + dz * dz;
            if (h2 < 0.12 && Math.abs(t.y - m.getY()) < 1.2) {
                if (W.wp[e] == path.length - 1) {
                    W.remove(e, StoryEcs.ROUTE);
                    m.setZza(0.0F);
                    m.setDeltaMovement(0.0, m.getDeltaMovement().y, 0.0);
                    if (W.has(e, StoryEcs.CHORE)) {
                        continue; // ha llegado al sitio de una tarea: sigue choreSystem
                    }
                    arrived(sl, d, W.role[e], m);
                    if (W.role[e] == Burrow.GIRL && !W.has(e, StoryEcs.HOME) && d.phase >= Phase.RUINS) {
                        // Nerea se ha ido a buscar a su hermano: final abierto
                        m.discard();
                        W.kill(e);
                        d.girl = null;
                    }
                    continue;
                }
                W.wp[e]++;
                W.best[e] = Double.MAX_VALUE;
                W.stuck[e] = 0;
                t = Vec3.atBottomCenterOf(path[W.wp[e]]);
                dx = t.x - m.getX();
                dz = t.z - m.getZ();
                h2 = dx * dx + dz * dz;
            }
            if (h2 < 6.0 && sl.getBlockState(path[W.wp[e]]).getBlock() instanceof RoundDoorBlock) {
                RoundDoorBlock.setOpen(sl, path[W.wp[e]], true);
            }
            if (W.guide[e] && !d.burrow.inHall(m.blockPosition())) {
                ServerPlayer p = (ServerPlayer) sl.getNearestPlayer(m, 64);
                Vec3 hall = d.burrow.hallCenter();
                if (p != null && m.distanceTo(p) > 9 && Math.sqrt(p.distanceToSqr(hall)) > Math.sqrt(m.distanceToSqr(hall)) + 5) {
                    m.setZza(0.0F);
                    m.getLookControl().setLookAt(p, 30, 30);
                    if (W.role[e] == Burrow.ELDER && ++W.waited[e] % 160 == 0) {
                        W.say(Burrow.ELDER, Script.NAGS[(W.waited[e] / 160) % Script.NAGS.length], 0);
                    }
                    continue;
                }
            }
            if (h2 < W.best[e] - 0.01) {
                W.best[e] = h2;
                W.stuck[e] = 0;
            } else if (++W.stuck[e] > 80) {
                m.teleportTo(t.x, t.y, t.z);
                W.best[e] = Double.MAX_VALUE;
                W.stuck[e] = 0;
                continue;
            }
            m.getMoveControl().setWantedPosition(t.x, t.y, t.z, 1.0);
        }
    }

    /** Al llegar al final de una ruta: Pipo se hace un ovillo en el heno; Nerea se sienta en el taburete y se cierran las puertas. */
    private static void arrived(ServerLevel sl, BurrowData d, int role, Mob m) {
        Burrow b = d.burrow;
        if (role == Burrow.KID && m instanceof NutriaEntity n) {
            // la primera noche se duerme; despues de la Marea solo se esconde, con los ojos muy abiertos
            n.setLying(!d.kidHidden ? 0 : d.phase == Phase.STORM ? 2 : 1);
        } else if (role == Burrow.GIRL && b.inHall(m.blockPosition()) && (d.phase < Phase.DAWN || d.phase == Phase.EPILOGUE)) {
            if (d.phase < Phase.DAWN) {
                door(sl, b.door(), false); // durante la Marea, en cuanto ella se sienta, se cierra todo
                door(sl, b.mouthInner(), false);
            }
            sit(sl, m, b.girlSeat());
        } else if ((role == Burrow.GIRL || role == Burrow.ANSELMO) && (d.phase == Phase.END3 || d.phase == Phase.MESA)
            && d.faroY != Integer.MIN_VALUE) {
            // la cena en el faro: cada uno a su taburete
            BlockPos c = Coast.faro(d);
            BlockPos stool = role == Burrow.GIRL ? Coast.girlStool(c) : Coast.anselmoStool(c);
            if (m.blockPosition().closerThan(stool, 2.5)) {
                sit(sl, m, stool);
            }
        } else if (role == Burrow.ANSELMO && d.phase == Phase.EPILOGUE && m.blockPosition().closerThan(b.at(9, -3, 0), 2.5)) {
            sit(sl, m, b.at(9, -3, 0)); // el sillon de al lado del fuego
        } else if ((role == Burrow.GIRL || role == Burrow.IKER) && d.phase >= Phase.TOWER && d.phase < Phase.NORTH6 && d.towerY != Integer.MIN_VALUE) {
            BlockPos c = North.tower(d);
            BlockPos stool = role == Burrow.GIRL ? North.girlStool(c) : North.ikerStool(c);
            if (m.blockPosition().closerThan(stool, 2.5)) {
                sit(sl, m, stool);
            }
        }
    }

    /** Sentarse en un taburete o sillon: un asiento invisible encima (se guarda con quien lleva). */
    static void sit(ServerLevel sl, Mob m, BlockPos stool) {
        var st = sl.getBlockState(stool);
        if (st.getBlock() instanceof com.madriguera.block.SeatBlock && !SeatEntity.isTaken(sl, stool)) {
            SeatEntity seat = SeatEntity.at(sl, stool.getX() + 0.5, stool.getY() + 0.56, stool.getZ() + 0.5,
                st.getValue(com.madriguera.block.SeatBlock.FACING).toYRot());
            sl.addFreshEntity(seat);
            m.startRiding(seat, true);
        }
    }

    // ================================================================== capitulo 2: disparadores por cercania

    /** Las pistas del camino, el campamento (se construye al acercarte) y encontrarla. */
    private static void trailTrigger(ServerLevel sl, BurrowData d) {
        Burrow b = d.burrow;
        BlockPos camp = North.campXZ(b);
        for (ServerPlayer p : sl.players()) {
            if (p.isSpectator()) {
                continue;
            }
            for (int i = 0; i < 2; i++) {
                if ((d.signs & 1 << i) == 0 && North.distXZ(p, North.sign(b, i)) < 7) {
                    d.signs |= 1 << i;
                    W.say(Script.NARR, Script.TRAIL_SIGNS[i], 0);
                    BlockPos at = surface(sl, North.sign(b, i));
                    if (i == 0) {
                        ItemStack ribbon = new ItemStack(Items.RED_DYE);
                        ribbon.set(DataComponents.CUSTOM_NAME, Component.literal("Cinta de pelo de Nerea").withStyle(ChatFormatting.RED));
                        ItemEntity it = new ItemEntity(sl, at.getX() + 0.5, at.getY() + 0.3, at.getZ() + 0.5, ribbon);
                        it.setUnlimitedLifetime();
                        it.setDeltaMovement(Vec3.ZERO);
                        sl.addFreshEntity(it);
                    } else {
                        for (ServerPlayer q : sl.players()) {
                            Net.fx(q, Script.FX_OMEN - Script.FX_BASE); // zumbido: algo mas paso por aqui
                        }
                    }
                }
            }
            double dc = North.distXZ(p, camp);
            if (d.campY == Integer.MIN_VALUE && dc < 56 && sl.hasChunkAt(camp)) {
                d.campY = North.surfaceY(sl, camp);
                North.buildCamp(sl, North.camp(d));
                d.girlHome = North.camp(d);
                spawnActorAt(sl, d, Burrow.GIRL, Vec3.atBottomCenterOf(d.girlHome));
            }
            if ((d.signs & 4) == 0 && d.campY != Integer.MIN_VALUE && dc < 24) {
                d.signs |= 4;
                W.say(Script.NARR, Script.TRAIL_SIGNS[2], 0);
            }
            if (girl(sl) instanceof MuchachaEntity g && p.distanceToSqr(g) < 5 * 5) {
                setPhase(sl, d, Phase.ESCORT);
                return;
            }
        }
        if (d.t % 10 == 0) {
            BlockPos next = (d.signs & 1) == 0 ? North.sign(b, 0) : (d.signs & 2) == 0 ? North.sign(b, 1) : camp;
            hint(sl, next, "Huellas de Nerea");
        }
    }

    /** La torre se levanta cuando te acercas; al llegar con Nerea empieza la escena de la puerta. */
    private static void escortTrigger(ServerLevel sl, BurrowData d) {
        BlockPos tower = North.towerXZ(d.burrow);
        Entity g = girl(sl);
        for (ServerPlayer p : sl.players()) {
            if (p.isSpectator()) {
                continue;
            }
            double dt = North.distXZ(p, tower);
            if (d.towerY == Integer.MIN_VALUE && dt < 96 && sl.hasChunkAt(tower)) {
                d.towerY = North.surfaceY(sl, tower);
                BlockPos c = North.tower(d);
                North.buildTower(sl, c);
                d.ikerHome = North.behindDoor(c);
                spawnActorAt(sl, d, Burrow.IKER, Vec3.atBottomCenterOf(d.ikerHome));
            }
            if (d.follow && d.towerY != Integer.MIN_VALUE && dt < 14 && g != null && g.distanceToSqr(p) < 30 * 30) {
                setPhase(sl, d, Phase.TOWER);
                return;
            }
        }
        if (d.follow && d.t % 10 == 0) {
            hint(sl, tower, "Torre del norte");
        }
    }

    // ================================================================== capitulo 3: disparadores por cercania

    /** El farol que nadie encendio, el barco varado (se construye al acercarte) y llegar los dos: la confesion. */
    private static void roadTrigger(ServerLevel sl, BurrowData d) {
        Burrow b = d.burrow;
        BlockPos rest = Coast.restXZ(b), pole = Coast.sign(b, 0);
        Entity g = girl(sl);
        for (ServerPlayer p : sl.players()) {
            if (p.isSpectator()) {
                continue;
            }
            if ((d.signs & 8) == 0 && North.distXZ(p, pole) < 9 && sl.hasChunkAt(pole)) {
                d.signs |= 8;
                Coast.buildPole(sl, surface(sl, pole));
                W.say(Script.NARR, Script.ROAD_SIGNS[0], 0);
                W.say(Burrow.GIRL, "Alguien lo ha encendido para nosotros. ...O para que lo sigamos.", 160);
                for (ServerPlayer q : sl.players()) {
                    Net.fx(q, Script.FX_OMEN - Script.FX_BASE);
                }
            }
            double dr = North.distXZ(p, rest);
            if (d.restY == Integer.MIN_VALUE && dr < 56 && sl.hasChunkAt(rest)) {
                d.restY = North.surfaceY(sl, rest);
                Coast.buildRest(sl, Coast.rest(d));
            }
            if (d.restY != Integer.MIN_VALUE && dr < 7 && g != null && g.distanceToSqr(p) < 14 * 14) {
                setPhase(sl, d, Phase.HEART);
                return;
            }
        }
        if (d.t % 10 == 0) {
            hint(sl, (d.signs & 8) == 0 ? pole : rest, "Viento salado");
        }
    }

    /** Las huellas del reves, el faro (se levanta al acercarte, con Anselmo arriba) y llegar a su puerta. */
    private static void coastTrigger(ServerLevel sl, BurrowData d) {
        Burrow b = d.burrow;
        BlockPos faro = Coast.faroXZ(b), steps = Coast.sign(b, 1);
        for (ServerPlayer p : sl.players()) {
            if (p.isSpectator()) {
                continue;
            }
            if ((d.signs & 16) == 0 && North.distXZ(p, steps) < 8) {
                d.signs |= 16;
                W.say(Script.NARR, Script.ROAD_SIGNS[1], 0);
                for (ServerPlayer q : sl.players()) {
                    Net.fx(q, Script.FX_OMEN - Script.FX_BASE);
                }
            }
            if (North.distXZ(p, faro) < 110 && sl.hasChunkAt(faro)) {
                ensureFaro(sl, d);
            }
            if (d.faroY != Integer.MIN_VALUE && North.distXZ(p, Coast.doorFront(Coast.faro(d))) < 12) {
                setPhase(sl, d, Phase.FARO);
                return;
            }
        }
        if (d.t % 10 == 0) {
            hint(sl, faro, "Faro");
        }
    }

    /** Levanta el faro (una vez) y pone a Anselmo arriba, junto a la luz. */
    static void ensureFaro(ServerLevel sl, BurrowData d) {
        if (d.faroY != Integer.MIN_VALUE) {
            return;
        }
        d.faroY = North.surfaceY(sl, Coast.faroXZ(d.burrow));
        BlockPos c = Coast.faro(d);
        Coast.buildFaro(sl, c);
        d.anselmoHome = Coast.lantern(c);
        spawnActorAt(sl, d, Burrow.ANSELMO, Vec3.atBottomCenterOf(d.anselmoHome));
        d.setDirty();
    }

    // ================================================================== capitulo 5: el descubrimiento

    /** Donde va la estela dorada (de sur a norte) y su tick; -1 = no hay estela. */
    private static Vec3 streakFrom, streakTo;
    private static int streakT = -1;
    private static final int STREAK_LEN = 100;
    private static final DustParticleOptions GOLD = new DustParticleOptions(new Vector3f(1.0F, 0.84F, 0.0F), 4.0F);
    private static final DustParticleOptions GOLD_PALE = new DustParticleOptions(new Vector3f(1.0F, 0.91F, 0.62F), 3.0F);

    /**
     * La noche del capitulo 4 el abuelo vuelve a la madriguera y se lleva a Pipo: los dos dejan de existir para la historia
     * (si sus entidades estan en un chunk sin cargar, onJoin las cancela al cargarlo). Ruma se queda. Se puede llamar varias veces.
     */
    static void emptyBurrow(ServerLevel sl, BurrowData d, boolean kidToo) {
        for (int role : kidToo ? new int[]{Burrow.ELDER, Burrow.KID} : new int[]{Burrow.ELDER}) {
            if (d.otters[role] != null && sl.getEntity(d.otters[role]) instanceof Entity en) {
                en.stopRiding();
                en.discard();
            }
            d.otters[role] = null;
            int e = W.actor(role);
            if (e >= 0) {
                W.kill(e);
            }
        }
        d.kidHidden = false;
        d.setDirty();
    }

    /** La capsula, en el borde de la sima (abre la sima si aun no estaba). */
    private static void ensurePod(ServerLevel sl, BurrowData d) {
        if (d.podY != Integer.MIN_VALUE || d.faroY == Integer.MIN_VALUE) {
            return;
        }
        BlockPos c = Coast.faro(d);
        if (d.simaY == Integer.MIN_VALUE) {
            BlockPos s = Coast.simaXZ(c);
            sl.getChunk(s.getX() >> 4, s.getZ() >> 4);
            d.simaY = Coast.buildSima(sl, c);
        }
        BlockPos xz = Coast.podXZ(c);
        sl.getChunk(xz.getX() >> 4, xz.getZ() >> 4);
        d.podY = d.simaY; // el borde de la sima ya esta allanado: la capsula queda a su altura
        Coast.buildPod(sl, Coast.pod(d), c);
        d.setDirty();
    }

    /** La torre del norte (si no existia), con Iker junto a su taburete y Lia junto al fuego. */
    static void ensureTowerFolk(ServerLevel sl, BurrowData d) {
        if (d.towerY == Integer.MIN_VALUE) {
            d.towerY = North.surfaceY(sl, North.towerXZ(d.burrow));
            North.buildTower(sl, North.tower(d));
        }
        BlockPos c = North.tower(d);
        d.ikerHome = North.ikerHome(c);
        if (d.iker == null) {
            spawnActorAt(sl, d, Burrow.IKER, Vec3.atBottomCenterOf(d.ikerHome));
        }
        if (d.pardo == null) {
            spawnActorAt(sl, d, Burrow.PARDO, Vec3.atBottomCenterOf(North.pardoHome(c)));
        }
        d.setDirty();
    }

    /**
     * La madriguera vacia (una vez): el fuego apagado y frio, las dos puertas abiertas de par en par, las mantas de Pipo
     * revueltas y, en el techo del salon, el agujero redondo y de bordes quemados por donde salio volando el abuelo.
     */
    static void prepareNest(ServerLevel sl, BurrowData d) {
        if ((d.signs & NEST_READY) != 0) {
            return;
        }
        d.signs |= NEST_READY;
        d.setDirty();
        Burrow b = d.burrow;
        sl.setBlock(b.fire(), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false)
            .setValue(CampfireBlock.FACING, b.fwd().getOpposite()), 3);
        door(sl, b.mouthInner(), true);
        door(sl, b.door(), true);
        sl.setBlock(b.at(11, -5, 1), Blocks.AIR.defaultBlockState(), 3);
        sl.setBlock(b.at(10, -4, 0), Blocks.LIGHT_BLUE_CARPET.defaultBlockState(), 3);
        BlockPos h = b.hole();
        Vec3 hc = Vec3.atBottomCenterOf(h);
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                int x = h.getX() + dx, z = h.getZ() + dz;
                double dist = Math.sqrt(dx * dx + dz * dz);
                if (dist > 2.5) {
                    continue;
                }
                int top = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                for (int y = h.getY(); y < Math.max(top, h.getY() + 1) + 1; y++) {
                    BlockPos q = new BlockPos(x, y, z);
                    BlockState st = sl.getBlockState(q);
                    if (dist <= 1.6) {
                        if (!st.isAir()) {
                            sl.setBlock(q, Blocks.AIR.defaultBlockState(), 3);
                        }
                    } else if (!st.isAir() && st.getFluidState().isEmpty() && y < top) {
                        int k = (x * 31 + y * 17 + z * 13) & 3;
                        sl.setBlock(q, (k == 0 ? Blocks.COAL_BLOCK : k == 1 ? Blocks.BLACKSTONE : Blocks.BASALT).defaultBlockState(), 3);
                    }
                }
            }
        }
        sl.sendParticles(ParticleTypes.ASH, hc.x, hc.y - 1, hc.z, 40, 1.2, 0.5, 1.2, 0.01);
    }

    /** Tras cambiar d.girlHome / d.anselmoHome: que dejen de seguirte y vayan andando a su sitio nuevo. */
    static void homesHere(ServerLevel sl, BurrowData d) {
        for (int e = 0; e < W.hi(); e++) {
            if (W.has(e, StoryEcs.ACTOR) && (W.role[e] == Burrow.GIRL || W.role[e] == Burrow.ANSELMO)) {
                cancelChore(sl, e);
                W.remove(e, StoryEcs.ROUTE);
                chapter2Home(d, e);
                if (sl.getEntity(W.uuid[e]) instanceof Mob m) {
                    m.getNavigation().stop();
                }
            }
        }
    }

    /** La bufanda que Ruma estaba tejiendo para ti (capitulo 1: «Será roja. O lo que salga.»). */
    static ItemStack scarf() {
        ItemStack s = new ItemStack(Items.RED_WOOL);
        s.set(DataComponents.CUSTOM_NAME, Component.literal("Bufanda de Ruma (sin acabar)").withStyle(ChatFormatting.RED));
        Style ink = Style.EMPTY.withColor(ChatFormatting.GRAY).withItalic(true);
        s.set(DataComponents.LORE, new ItemLore(List.of(
            Component.literal("Roja, con una vuelta torcida y las agujas todavía puestas.").withStyle(ink),
            Component.literal("«Será roja. O lo que salga.»").withStyle(ink))));
        return s;
    }

    /** Fin del capitulo 4: la sima escupe la capsula; al llegar a su lado empieza el capitulo 5. */
    private static void spitTrigger(ServerLevel sl, BurrowData d) {
        if (d.podY == Integer.MIN_VALUE) {
            return;
        }
        BlockPos pod = Coast.pod(d);
        podSmoke(sl, d, pod);
        for (ServerPlayer p : sl.players()) {
            // no antes de que el narrador la describa (la sima la escupe y rueda un rato)
            if (d.t > Script.SPIT_AT + 240 && !p.isSpectator() && North.distXZ(p, pod) < 5.0 && Math.abs(p.getY() - pod.getY()) < 4) {
                setPhase(sl, d, Phase.POD);
                return;
            }
        }
        if (d.t % 10 == 0) {
            hint(sl, pod, "Lo que escupió la sima");
        }
    }

    private static void podSmoke(ServerLevel sl, BurrowData d, BlockPos pod) {
        if (d.t % 30 == 0) {
            Vec3 at = Vec3.atBottomCenterOf(pod).add(-1.5, 2.2, 0);
            sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y, at.z, 2, 0.6, 0.2, 0.6, 0.01);
        }
        if (d.t % 6 == 0 && Coast.podLit(sl, pod)) {
            // mientras habla, el panel late y suelta chispas violetas
            Vec3 at = Vec3.atCenterOf(Coast.podPanel(pod));
            sl.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x + 0.6, at.y, at.z, 3, 0.2, 0.4, 0.4, 0.02);
        }
    }

    /** La capsula y luego el camino a la torre: la torre (si hace falta) y su gente aparecen al acercarte; al llegar, la escena. */
    private static void podTrigger(ServerLevel sl, BurrowData d) {
        if (d.podY != Integer.MIN_VALUE) {
            podSmoke(sl, d, Coast.pod(d));
        }
        if (!d.follow) {
            return;
        }
        BlockPos tower = North.towerXZ(d.burrow);
        Entity g = girl(sl);
        for (ServerPlayer p : sl.players()) {
            if (p.isSpectator()) {
                continue;
            }
            double dt = North.distXZ(p, tower);
            if (dt < 96 && sl.hasChunkAt(tower) && (d.towerY == Integer.MIN_VALUE || d.iker == null || d.pardo == null)) {
                ensureTowerFolk(sl, d);
            }
            if (d.towerY != Integer.MIN_VALUE && dt < 14 && (g == null || g.distanceToSqr(p) < 30 * 30)) {
                setPhase(sl, d, Phase.COUNCIL);
                return;
            }
        }
        if (d.t % 10 == 0) {
            hint(sl, tower, "Torre del norte");
        }
    }

    /** De la torre a la madriguera: la loma con su agujero (se prepara al acercarte) y entrar en el salon. */
    private static void councilTrigger(ServerLevel sl, BurrowData d) {
        if (!d.follow) {
            return;
        }
        Burrow b = d.burrow;
        BlockPos mouth = b.outside(0);
        for (ServerPlayer p : sl.players()) {
            if (p.isSpectator()) {
                continue;
            }
            double dm = North.distXZ(p, mouth);
            if (dm < 80 && sl.hasChunkAt(b.hole()) && sl.hasChunkAt(mouth)) {
                prepareNest(sl, d);
            }
            if ((d.signs & NEST_READY) != 0 && (d.signs & NEST_SEEN) == 0 && dm < 28) {
                d.signs |= NEST_SEEN;
                W.say(Script.NARR, "Desde lejos ya se ve: la loma de la madriguera tiene un agujero en lo alto. Redondo, de bordes negros, "
                    + "como si algo hubiera salido de dentro hacia arriba. Y la puerta redonda está abierta de par en par.", 0);
                W.say(Burrow.GIRL, "Está abierta... Ruma nunca deja la puerta abierta. Nunca.", 180);
                for (ServerPlayer q : sl.players()) {
                    Net.fx(q, Script.FX_OMEN - Script.FX_BASE);
                }
            }
            if (b.inHall(p.blockPosition())) {
                setPhase(sl, d, Phase.NEST);
                return;
            }
        }
        if (d.t % 10 == 0) {
            hint(sl, mouth, "La madriguera");
        }
    }

    /**
     * Ruma, en el capitulo 5: hecha un ovillo junto a la chimenea, con los ojos abiertos; cuando muere, con los ojos cerrados.
     * Se mira cada segundo porque su entidad solo existe cuando su chunk esta cargado (se acuesta en cuanto aparece).
     */
    private static void rumaSystem(ServerLevel sl, BurrowData d) {
        // desde el capitulo 5 el abuelo y Pipo no existen: se borran por rol (no por UUID, que podia volver a quedar apuntado)
        // y tambien cualquier nutria que la historia no conozca
        boolean kidGone = gone(d, Burrow.KID);
        if (d.otters[Burrow.ELDER] != null || W.actor(Burrow.ELDER) >= 0 || kidGone && (d.otters[Burrow.KID] != null || W.actor(Burrow.KID) >= 0)) {
            emptyBurrow(sl, d, kidGone);
        }
        for (NutriaEntity o : sl.getEntities(Reg.NUTRIA, o -> gone(d, o.role())
            || !Arrays.asList(d.otters).contains(o.getUUID()) && !o.getUUID().equals(d.pardo))) {
            o.stopRiding();
            o.discard();
        }
        for (BigotesEntity o : sl.getEntities(Reg.BIGOTES, o -> !o.getUUID().equals(d.boss))) {
            o.discard(); // nunca dos abuelos
        }
        int e = W.actor(Burrow.MOTHER);
        if (e < 0 || !(sl.getEntity(W.uuid[e]) instanceof NutriaEntity n)) {
            return;
        }
        // tras el deseo vuelve a estar viva (y en el epilogo, de pie junto al fuego)
        boolean alive = d.restored;
        int lie = alive ? 0 : (d.signs & RUMA_DEAD) != 0 ? 2 : 1;
        if (n.lying() != lie) {
            n.setLying(lie);
        }
        n.busy = !alive;
    }

    /** La estela dorada: una cabeza de luz que cruza el cielo en STREAK_LEN ticks dejando polvo dorado (visible de lejos). */
    private static void streakSystem(ServerLevel sl) {
        if (streakT < 0 || streakFrom == null) {
            return;
        }
        float k = streakT / (float) STREAK_LEN;
        Vec3 at = streakFrom.lerp(streakTo, k);
        for (ServerPlayer p : sl.players()) {
            sl.sendParticles(p, GOLD, true, at.x, at.y, at.z, 24, 0.9, 0.9, 0.9, 0.0);
            sl.sendParticles(p, GOLD_PALE, true, at.x, at.y, at.z, 12, 0.4, 0.4, 0.4, 0.0);
            sl.sendParticles(p, ParticleTypes.END_ROD, true, at.x, at.y, at.z, 6, 0.3, 0.3, 0.3, 0.02);
            if (streakT % 3 == 0) {
                sl.sendParticles(p, ParticleTypes.FLASH, true, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
            }
            if (streakT == STREAK_LEN / 3) {
                // pasa por encima: un silbido de ki que se oye desde abajo
                sl.playSound(null, p.getX(), p.getY() + 12, p.getZ(), Reg.KI_AURA, SoundSource.AMBIENT, 1.6F, 0.8F);
                sl.playSound(null, p.getX(), p.getY() + 12, p.getZ(), SoundEvents.FIREWORK_ROCKET_LARGE_BLAST_FAR, SoundSource.AMBIENT, 2.0F, 0.5F);
            }
        }
        if (++streakT > STREAK_LEN) {
            streakT = -1;
        }
    }

    // ================================================================== capitulo 4: la cinematica del faro (lado servidor)

    /** Donde estais los tres al borde del cabo durante la cinematica (se calcula al empezar). */
    private static Vec3 cineP, cineG, cineA;
    private static float cineYaw;
    /** El derrumbe del techo del faro: plan pendiente (Coast.roofPlan), base del faro y ticks desde el despegue. */
    private static final List<int[]> ROOF = new ArrayList<>();
    private static BlockPos roofC;
    private static int roofT;

    /**
     * Fundido a negro en el cliente: os pone al borde del cabo, de cara al mar (Nerea a tu izquierda, Anselmo a tu derecha),
     * abre la sima si aun no estaba y manda a cada jugador la orden de empezar la cinematica.
     */
    private static void startCine(ServerLevel sl, BurrowData d) {
        if (d.faroY == Integer.MIN_VALUE) {
            return;
        }
        BlockPos c = Coast.faro(d);
        if (d.simaY == Integer.MIN_VALUE) {
            BlockPos s = Coast.simaXZ(c);
            sl.getChunk(s.getX() >> 4, s.getZ() >> 4);
            d.simaY = Coast.buildSima(sl, c);
            d.setDirty();
        }
        cineSpots(sl, c);
        for (ServerPlayer p : sl.players()) {
            if (!p.isSpectator()) {
                p.stopRiding();
                p.teleportTo(sl, cineP.x, cineP.y, cineP.z, cineYaw, -6.0F);
            }
        }
        d.follow = false;
        d.girlHome = BlockPos.containing(cineG);
        d.anselmoHome = BlockPos.containing(cineA);
        placeActor(sl, d, Burrow.GIRL, cineG);
        placeActor(sl, d, Burrow.ANSELMO, cineA);
        for (int role : new int[]{Burrow.GIRL, Burrow.ANSELMO}) {
            int e = W.actor(role);
            if (e >= 0) {
                chapter2Home(d, e);
            }
        }
        BlockPos sima = Coast.simaXZ(c).atY(d.simaY);
        for (ServerPlayer p : sl.players()) {
            Net.cine(p, c, sima, 0);
        }
    }

    private static void cineSpots(ServerLevel sl, BlockPos c) {
        cineP = Coast.cape(sl, c, Cine.PLAYER);
        cineG = Coast.cape(sl, c, Cine.NEREA);
        cineA = Coast.cape(sl, c, Cine.ANSELMO);
        // de cara a la sima
        double dx = Cine.SIMA_X - Cine.PLAYER[0], dz = Cine.SIMA_Z - Cine.PLAYER[1];
        cineYaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
    }

    /**
     * Mientras dura la cinematica: Nerea y Anselmo no se mueven de su sitio y miran a donde mira la camara
     * (la sima, el Ahogado, lo alto del faro, el cielo); el jugador no se aleja del borde.
     */
    private static void cineSystem(ServerLevel sl, BurrowData d) {
        if (d.faroY == Integer.MIN_VALUE || d.simaY == Integer.MIN_VALUE) {
            return;
        }
        BlockPos c = Coast.faro(d);
        if (cineP == null) {
            cineSpots(sl, c); // partida cargada a mitad de la cinematica
        }
        Vec3 base = new Vec3(c.getX() + 0.5, c.getY(), c.getZ() + 0.5);
        Vec3 sima = new Vec3(base.x + Cine.SIMA_X, d.simaY, base.z + Cine.SIMA_Z);
        Vec3 dir = base.subtract(sima).multiply(1, 0, 1).normalize();
        Vec3 top = base.add(Cine.TOP[0], Cine.TOP[1] + 0.6, Cine.TOP[2]);
        int t = d.t;
        Vec3 look = t < 250 ? sima.add(0, 2, 0)
            : t < 520 ? sima.add(dir.scale(10)).add(0, 8, 0)
            : t < 955 ? top
            : t < 1100 ? sima.add(dir.scale(8)).add(0, 4, 0)
            : t < 1180 ? sima
            : t < Cine.T_LAUNCH ? top
            : top.add(0, Math.min(70, (t - Cine.T_LAUNCH) * 2.5), 0);
        Vec3[] spots = {cineG, cineA};
        int[] roles = {Burrow.GIRL, Burrow.ANSELMO};
        for (int i = 0; i < 2; i++) {
            int e = W.actor(roles[i]);
            if (e < 0 || !(sl.getEntity(W.uuid[e]) instanceof Mob m)) {
                continue;
            }
            busy(m, true);
            m.getNavigation().stop();
            if (m.position().distanceToSqr(spots[i]) > 1.0) {
                m.stopRiding();
                m.teleportTo(spots[i].x, spots[i].y, spots[i].z);
            }
            m.getLookControl().setLookAt(look.x, look.y, look.z, 40.0F, 40.0F);
        }
        for (ServerPlayer p : sl.players()) {
            if (!p.isSpectator() && p.position().distanceToSqr(cineP) > 9.0) {
                p.teleportTo(sl, cineP.x, cineP.y, cineP.z, cineYaw, -6.0F);
            }
        }
    }

    /** El despegue: estalla la cupula y empieza el derrumbe en cascada (roofSystem). */
    private static void roof(ServerLevel sl, BurrowData d) {
        if (d.faroY == Integer.MIN_VALUE) {
            return;
        }
        roofC = Coast.faro(d);
        roofT = 0;
        ROOF.clear();
        ROOF.addAll(Coast.roofPlan());
        Vec3 top = Vec3.atBottomCenterOf(roofC.above(Cine.H + 5));
        sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, top.x, top.y + 1, top.z, 1, 0.0, 0.0, 0.0, 0.0);
        sl.sendParticles(ParticleTypes.CLOUD, top.x, top.y, top.z, 140, 2.6, 1.2, 2.6, 0.3);
        sl.sendParticles(ParticleTypes.FLASH, top.x, top.y + 1, top.z, 1, 0.0, 0.0, 0.0, 0.0);
        sl.playSound(null, BlockPos.containing(top), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 8.0F, 0.55F);
    }

    /**
     * Fisica del derrumbe: cada pieza del plan sale a su tick. La cupula y el pararrayos salen despedidos hacia arriba
     * (FallingBlockEntity con velocidad), el cristal estalla en esquirlas, los montantes y la barandilla se tuercen
     * hacia fuera y caen, y trozos del suelo de la galeria ceden y se desploman por dentro y por fuera de la torre.
     * Hacia el cabo (donde estais) los escombros vuelan menos: caen al pie del faro, no encima de nadie.
     */
    private static void roofSystem(ServerLevel sl) {
        if (roofC == null) {
            return;
        }
        RandomSource rnd = sl.random;
        for (java.util.Iterator<int[]> it = ROOF.iterator(); it.hasNext(); ) {
            int[] r = it.next();
            if (r[0] != roofT) {
                continue;
            }
            it.remove();
            BlockPos p = roofC.offset(r[1], r[2], r[3]);
            BlockState st = sl.getBlockState(p);
            if (st.isAir() || !st.getFluidState().isEmpty()) {
                continue;
            }
            double len = Math.sqrt(r[1] * r[1] + r[3] * r[3]);
            double ang = len < 0.1 ? rnd.nextDouble() * Math.PI * 2 : Math.atan2(r[3], r[1]);
            ang += (rnd.nextDouble() - 0.5) * 0.6;
            double ox = Math.cos(ang), oz = Math.sin(ang);
            double toCape = oz < 0 ? 0.4 : 1.0;
            if (r[4] == 1) {
                sl.destroyBlock(p, false);
                sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, st), p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5,
                    22, 0.35, 0.35, 0.35, 0.35);
                continue;
            }
            // al despegar empuja hacia abajo lo que pisa: la cupula se aplasta y se abre hacia fuera; solo el centro y el
            // pararrayos salen despedidos hacia arriba por la onda del ki
            boolean core = len < 1.2;
            double out = r[4] == 0 ? (core ? 0.08 : 0.15) + rnd.nextDouble() * 0.2 : r[4] == 2 ? 0.07 + rnd.nextDouble() * 0.12 : rnd.nextDouble() * 0.04;
            double up = r[4] == 0 ? (core ? 0.35 + rnd.nextDouble() * 0.3 : -0.12 - rnd.nextDouble() * 0.22)
                : r[4] == 2 ? 0.05 + rnd.nextDouble() * 0.12 : 0.0;
            FallingBlockEntity f = FallingBlockEntity.fall(sl, p, st);
            f.dropItem = false;
            f.setDeltaMovement(ox * out * toCape, up, oz * out * toCape);
            f.hurtMarked = true; // que el cliente reciba la velocidad ya, no en la siguiente sincronizacion
            if (r[4] == 3) {
                sl.sendParticles(ParticleTypes.POOF, p.getX() + 0.5, p.getY() + 0.2, p.getZ() + 0.5, 6, 0.4, 0.1, 0.4, 0.02);
            }
        }
        if (roofT < 90 && roofT % 3 == 0) {
            // crujidos, golpes y polvo mientras se viene abajo
            BlockPos at = roofC.offset(rnd.nextInt(9) - 4, Cine.H - rnd.nextInt(Cine.H), rnd.nextInt(9) - 4);
            SoundEvent snd = roofT % 9 == 0 ? SoundEvents.COPPER_BREAK : roofT % 9 == 3 ? SoundEvents.STONE_BREAK : SoundEvents.DEEPSLATE_BREAK;
            sl.playSound(null, at, snd, SoundSource.BLOCKS, 3.0F, 0.5F + rnd.nextFloat() * 0.3F);
            Vec3 top = Vec3.atBottomCenterOf(roofC.above(Cine.H + 1));
            sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, top.x, top.y, top.z, 4, 2.2, 1.0, 2.2, 0.015);
        }
        if (++roofT > 120 && ROOF.isEmpty()) {
            roofC = null;
        }
    }

    /**
     * El beso: te acercas a ella (quedais frente a frente, mirandoos), ella cierra los ojos y te echa los brazos al cuello.
     * Unos segundos sin poder andar: el momento es vuestro.
     */
    private static void kiss(ServerLevel sl) {
        if (!(girl(sl) instanceof MuchachaEntity g)) {
            return;
        }
        ServerPlayer p = nearestPlayer(sl, g);
        if (p == null) {
            return;
        }
        Vec3 dir = p.position().subtract(g.position()).multiply(1.0, 0.0, 1.0);
        dir = dir.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0.0F, g.getYRot()) : dir.normalize();
        Vec3 at = g.position().add(dir.scale(0.7));
        float yaw = (float) Math.toDegrees(Math.atan2(dir.x, -dir.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(g.getEyeY() - (g.getY() + p.getEyeHeight()), 0.7));
        p.teleportTo(sl, at.x, g.getY(), at.z, yaw, pitch);
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 140, 9, false, false));
        g.getNavigation().stop();
        g.focus(p, 400);
        g.kiss(150);
        sound(sl, g.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, 0.7F);
        sl.sendParticles(ParticleTypes.HEART, (g.getX() + p.getX()) / 2, g.getEyeY() + 0.3, (g.getZ() + p.getZ()) / 2, 5, 0.3, 0.2, 0.3, 0.0);
    }

    private static BlockPos behind(ServerLevel sl, ServerPlayer p) {
        return surface(sl, BlockPos.containing(p.position().subtract(p.getLookAngle().multiply(3.0, 0.0, 3.0))));
    }

    static String girlName(BurrowData d) {
        return d.love == Script.LOVED ? "Nerea ❤" : "Nerea";
    }

    /** Indicador en la barra de accion (cada medio segundo): flecha relativa a donde miras y metros que quedan. */
    static void hint(ServerLevel sl, BlockPos target, String what) {
        for (ServerPlayer p : sl.players()) {
            double dx = target.getX() + 0.5 - p.getX(), dz = target.getZ() + 0.5 - p.getZ();
            float rel = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-dx, dz)) - p.getYRot()); // 0 = delante, + = derecha
            String arrow = ARROWS[Math.floorMod(Math.round(rel / 45.0F), 8)];
            p.displayClientMessage(Component.literal(what + "  ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(arrow + " " + (int) Math.sqrt(dx * dx + dz * dz) + " m").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)), true);
        }
    }

    /**
     * Seguir: Nerea va detras del jugador mas cercano con el pathfinder de vanilla (fuera no hay rutas hechas a mano).
     * Si se queda muy atras (o la dejas en un chunk que se descarga), aparece a tu espalda.
     */
    private static void followSystem(ServerLevel sl, BurrowData d) {
        for (int e = 0; e < W.hi(); e++) {
            if (!W.has(e, StoryEcs.ACTOR | StoryEcs.FOLLOW) || W.has(e, StoryEcs.CHORE) || !(sl.getEntity(W.uuid[e]) instanceof Mob m)) {
                continue;
            }
            ServerPlayer p = nearestPlayer(sl, m);
            if (p == null) {
                continue;
            }
            if (m.isPassenger()) {
                m.stopRiding();
            }
            double d2 = m.distanceToSqr(p);
            if (d2 > 40 * 40) {
                Vec3 back = p.position().subtract(p.getLookAngle().multiply(3.0, 0.0, 3.0));
                BlockPos s = surface(sl, BlockPos.containing(back));
                m.getNavigation().stop();
                m.teleportTo(s.getX() + 0.5, s.getY(), s.getZ() + 0.5);
            } else if (d2 > 3.5 * 3.5) {
                m.getNavigation().moveTo(p, d2 > 12 * 12 ? 1.25 : 1.0);
            } else {
                m.getNavigation().stop();
            }
        }
    }

    static ServerPlayer nearestPlayer(ServerLevel sl, Entity m) {
        ServerPlayer best = null;
        for (ServerPlayer p : sl.players()) {
            if (!p.isSpectator() && (best == null || p.distanceToSqr(m) < best.distanceToSqr(m))) {
                best = p;
            }
        }
        return best;
    }

    /** Sin ruta y lejos de su sitio (empujada, o al cargar el mundo): se le da una ruta para volver. */
    private static void homeSystem(ServerLevel sl, BurrowData d) {
        for (int e = 0; e < W.hi(); e++) {
            if (!W.has(e, StoryEcs.ACTOR | StoryEcs.HOME) || W.has(e, StoryEcs.ROUTE) || W.has(e, StoryEcs.CHORE) || !(sl.getEntity(W.uuid[e]) instanceof Mob m)
                || m.getVehicle() instanceof SeatEntity) { // sentada en el taburete, al lado de su sitio: ya esta en casa
                continue;
            }
            Vec3 spot = Vec3.atBottomCenterOf(W.home[e]);
            double dx = spot.x - m.getX(), dz = spot.z - m.getZ();
            if (dx * dx + dz * dz < 1.0) {
                continue;
            }
            BlockPos[] path = new BlockPos[]{W.home[e]};
            boolean homeInside = d.burrow.underground(W.home[e]);
            if (homeInside && !d.burrow.inHall(m.blockPosition())) {
                // fuera del salon: retoma la ruta del tunel desde el punto mas cercano
                path = fromNearest(m, guidePath(d.burrow, W.role[e]), W.home[e]);
            } else if (!homeInside && d.burrow.underground(m.blockPosition())) {
                path = fromNearest(m, outPath(d.burrow, W.role[e]), W.home[e]);
            }
            W.route(e, path, false, 0);
        }
    }

    private static BlockPos[] fromNearest(Mob m, BlockPos[] full, BlockPos home) {
        full[full.length - 1] = home;
        int start = 0;
        for (int i = 1; i < full.length; i++) {
            if (m.distanceToSqr(Vec3.atBottomCenterOf(full[i])) < m.distanceToSqr(Vec3.atBottomCenterOf(full[start]))) {
                start = i;
            }
        }
        return Arrays.copyOfRange(full, start, full.length);
    }

    /** Frases pendientes: cuando vence su retardo, se dice (chat + boca). */
    private static void speechSystem(ServerLevel sl, BurrowData d) {
        for (int e = 0; e < W.hi(); e++) {
            if (!W.has(e, StoryEcs.SPEECH) || --W.delay[e] > 0) {
                continue;
            }
            speak(sl, d, W.speaker[e], W.text[e]);
            W.kill(e);
        }
    }

    /** La Marea: fuera, a cielo abierto, no se puede estar. */
    private static void stormSystem(ServerLevel sl, BurrowData d) {
        if (warnCd > 0) {
            warnCd -= 20;
        }
        if (!Phase.storming(d.phase) && d.phase != Phase.AFTER) {
            return;
        }
        boolean storm = Phase.storming(d.phase);
        for (ServerPlayer p : sl.players()) {
            if (p.isCreative() || p.isSpectator() || d.burrow.underground(p.blockPosition()) || !sl.canSeeSky(p.blockPosition().above())) {
                continue;
            }
            p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 80, 0, false, false));
            if (storm) {
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1, false, false));
                if (sl.getGameTime() % 40 == 0) {
                    p.hurt(sl.damageSources().magic(), 1.0F);
                }
            }
            if (warnCd <= 0 && p.distanceToSqr(Vec3.atCenterOf(d.burrow.mouthInner())) < 48 * 48) {
                warnCd = 400;
                W.say(Burrow.ELDER, Script.WARN[sl.random.nextInt(Script.WARN.length)], 0);
            }
        }
    }

    // ================================================================== tareas (CHORE)

    /** Le da una tarea al actor de ese rol (cancela la que tuviera). false si no esta en el mundo. */
    private static boolean chore(ServerLevel sl, int role, Step... steps) {
        int e = W.actor(role);
        if (e < 0 || !(sl.getEntity(W.uuid[e]) instanceof Mob)) {
            return false;
        }
        cancelChore(sl, e);
        W.remove(e, StoryEcs.ROUTE);
        W.chore(e, steps);
        return true;
    }

    static void cancelChore(ServerLevel sl, int e) {
        if (!W.has(e, StoryEcs.CHORE)) {
            return;
        }
        Step s = W.steps[e][W.step[e]];
        W.remove(e, StoryEcs.CHORE);
        if (sl.getEntity(W.uuid[e]) instanceof Mob m) {
            busy(m, false);
            if ((s.fx() == F_LIE || s.fx() == F_LAP) && W.left[e] >= 0 && m instanceof NutriaEntity n) {
                n.setLying(0);
                n.stopRiding();
            }
        }
    }

    /** Cocina: por el pasillo central y pegada a la pared derecha, sin tropezar con sillones ni taburetes. */
    private static BlockPos[] toKitchen(Burrow b) {
        return new BlockPos[]{b.at(8, 1, 0), b.at(5, 1, 0), b.at(5, 6, 0), b.at(3, 6, 0)};
    }

    private static BlockPos[] fromKitchen(Burrow b, BurrowData d) {
        return new BlockPos[]{b.at(5, 6, 0), b.at(5, 1, 0), b.at(8, 1, 0), homeOf(d, Burrow.MOTHER)};
    }

    /**
     * Cada etapa: andar por su ruta (ROUTE), y al llegar trabajar 'ticks' mirando a 'look' con su animacion y efectos;
     * al acabar, su efecto final y su frase, y la siguiente etapa. Sin etapas: vuelve a mandar HOME.
     */
    private static void choreSystem(ServerLevel sl, BurrowData d) {
        for (int e = 0; e < W.hi(); e++) {
            if (!W.has(e, StoryEcs.ACTOR | StoryEcs.CHORE) || W.has(e, StoryEcs.ROUTE) || !(sl.getEntity(W.uuid[e]) instanceof Mob m)) {
                continue;
            }
            Step s = W.steps[e][W.step[e]];
            if (W.left[e] == -1) {
                W.left[e] = -2;
                BlockPos[] path = resolve(sl, d.burrow, m, s.path());
                if (path.length > 0) {
                    W.route(e, path, false, 0);
                    continue;
                }
            }
            if (W.left[e] == -2) {
                W.left[e] = s.ticks();
                if (s.ticks() > 0) {
                    busy(m, true);
                    workStart(sl, d, m, s);
                }
            }
            if (W.left[e] > 0) {
                if (s.fx() != F_LIE && s.fx() != F_LAP) {
                    lookAt(sl, m, s.look());
                }
                workTick(sl, m, s, W.left[e]--);
                continue;
            }
            busy(m, false);
            if (s.ticks() > 0) {
                workEnd(sl, d, m, s);
            }
            if (s.line() != null) {
                W.say(W.role[e], s.line(), 0);
            }
            if (++W.step[e] < W.steps[e].length) {
                W.left[e] = -1;
            } else {
                W.remove(e, StoryEcs.CHORE);
                arrived(sl, d, W.role[e], m); // de vuelta en su sitio: Nerea se sienta, Pipo se acurruca si toca
            }
        }
    }

    /** Un null en la ruta = al lado del jugador que este dentro mas cerca (si no hay nadie, se salta). */
    private static BlockPos[] resolve(ServerLevel sl, Burrow b, Mob m, BlockPos[] path) {
        List<BlockPos> out = new ArrayList<>();
        for (BlockPos p : path) {
            if (p != null) {
                out.add(p);
                continue;
            }
            ServerPlayer pl = nearestInside(sl, b, m);
            if (pl != null) {
                Vec3 from = out.isEmpty() ? m.position() : Vec3.atBottomCenterOf(out.get(out.size() - 1));
                Vec3 dir = new Vec3(from.x - pl.getX(), 0, from.z - pl.getZ());
                dir = dir.lengthSqr() < 1.0E-4 ? b.fwdVec().reverse() : dir.normalize();
                out.add(BlockPos.containing(pl.getX() + dir.x * 1.1, pl.getY() + 0.2, pl.getZ() + dir.z * 1.1));
            }
        }
        return out.toArray(new BlockPos[0]);
    }

    private static ServerPlayer nearestInside(ServerLevel sl, Burrow b, Mob m) {
        ServerPlayer best = null;
        for (ServerPlayer p : sl.players()) {
            if (!p.isSpectator() && b.underground(p.blockPosition()) && (best == null || p.distanceToSqr(m) < best.distanceToSqr(m))) {
                best = p;
            }
        }
        return best;
    }

    private static void lookAt(ServerLevel sl, Mob m, BlockPos look) {
        Vec3 at;
        if (look != null) {
            at = Vec3.atCenterOf(look);
        } else {
            Entity p = sl.getNearestPlayer(m, 16);
            if (p == null) {
                return;
            }
            at = p.getEyePosition();
        }
        m.getLookControl().setLookAt(at.x, at.y, at.z, 30, 30);
        m.setYBodyRot((float) (Mth.atan2(at.z - m.getZ(), at.x - m.getX()) * Mth.RAD_TO_DEG) - 90.0F);
    }

    static void busy(Mob m, boolean on) {
        if (m instanceof NutriaEntity n) {
            n.busy = on;
        } else if (m instanceof MuchachaEntity g) {
            g.busy = on;
        } else if (m instanceof IkerEntity i) {
            i.busy = on;
        } else if (m instanceof AnselmoEntity a) {
            a.busy = on;
        }
    }

    private static void workStart(ServerLevel sl, BurrowData d, Mob m, Step s) {
        switch (s.fx()) {
            case F_LIE -> {
                if (m instanceof NutriaEntity n) {
                    n.setLying(2);
                }
                int el = W.actor(Burrow.ELDER); // el abuelo no le quita ojo
                if (el >= 0 && sl.getEntity(W.uuid[el]) instanceof Mob o) {
                    focus(o, m, s.ticks());
                }
            }
            case F_LAP -> {
                // trepa de verdad: va montado en Nerea (sentada en su taburete), hecho un ovillo sobre sus piernas
                if (m instanceof NutriaEntity n) {
                    n.setLying(2);
                }
                if (girl(sl) instanceof MuchachaEntity g) {
                    m.startRiding(g, true);
                    g.focus(m, s.ticks()); // y ella lo mira sin atreverse a moverse
                }
            }
            case F_OVEN_ON -> {
                m.swing(InteractionHand.MAIN_HAND);
                smoker(sl, s.look(), true);
                sound(sl, s.look(), SoundEvents.FLINTANDSTEEL_USE, 0.8F);
            }
            case F_NONE -> {
            }
            default -> m.swing(InteractionHand.MAIN_HAND);
        }
    }

    private static void workTick(ServerLevel sl, Mob m, Step s, int t) {
        int every = switch (s.fx()) {
            case F_SWING, F_LETIN -> 14;
            case F_STIR -> 16;
            case F_KNEAD -> 10;
            case F_DRAW -> 12;
            case F_HOLD -> 30;
            case F_HUG -> 25;
            default -> 0;
        };
        if (every > 0 && t % every == 0) {
            m.swing(InteractionHand.MAIN_HAND);
        }
        if (s.look() == null) {
            return;
        }
        Vec3 c = Vec3.atCenterOf(s.look());
        switch (s.fx()) {
            case F_STIR -> {
                if (t % 8 == 0) {
                    sl.sendParticles(ParticleTypes.SPLASH, c.x, c.y + 0.5, c.z, 4, 0.2, 0.05, 0.2, 0.0);
                    sl.sendParticles(ParticleTypes.BUBBLE_POP, c.x, c.y + 0.45, c.z, 2, 0.2, 0.02, 0.2, 0.0);
                }
                if (t % 30 == 0) {
                    sound(sl, s.look(), SoundEvents.GENERIC_SPLASH, 0.25F);
                }
            }
            case F_KNEAD -> {
                if (t % 10 == 0) {
                    sl.sendParticles(ParticleTypes.WHITE_ASH, c.x, c.y + 0.55, c.z, 5, 0.25, 0.05, 0.25, 0.01);
                    sl.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.WHEAT)), c.x, c.y + 0.6, c.z, 2, 0.15, 0.05, 0.15, 0.02);
                }
            }
            case F_OVEN_ON, F_OVEN_OFF -> {
                if (t % 6 == 0) {
                    sl.sendParticles(ParticleTypes.SMOKE, c.x, c.y + 0.6, c.z, 2, 0.15, 0.05, 0.15, 0.01);
                }
            }
            case F_DRAW -> {
                if (t % 40 == 0) {
                    sound(sl, s.look(), SoundEvents.VILLAGER_WORK_CARTOGRAPHER, 0.6F);
                }
            }
            default -> {
            }
        }
    }

    private static void workEnd(ServerLevel sl, BurrowData d, Mob m, Step s) {
        Burrow b = d.burrow;
        switch (s.fx()) {
            case F_LOG -> {
                m.swing(InteractionHand.MAIN_HAND);
                Vec3 f = Vec3.atCenterOf(b.fire());
                sl.sendParticles(ParticleTypes.FLAME, f.x, f.y, f.z, 20, 0.3, 0.25, 0.3, 0.02);
                sl.sendParticles(ParticleTypes.LAVA, f.x, f.y, f.z, 4, 0.2, 0.1, 0.2, 0.0);
                sound(sl, b.fire(), SoundEvents.WOOD_PLACE, 0.9F);
                sound(sl, b.fire(), SoundEvents.FIRECHARGE_USE, 0.3F);
            }
            case F_OVEN_OFF -> {
                m.swing(InteractionHand.MAIN_HAND);
                smoker(sl, s.look(), false);
                Vec3 c = Vec3.atCenterOf(s.look());
                sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, c.x, c.y + 0.6, c.z, 3, 0.1, 0.05, 0.1, 0.01);
            }
            case F_SOUP -> {
                m.swing(InteractionHand.MAIN_HAND);
                give(sl, b, new ItemStack(Reg.SOPA, 2));
            }
            case F_BREAD -> {
                m.swing(InteractionHand.MAIN_HAND);
                ItemStack bread = new ItemStack(Items.BREAD, 3);
                bread.set(DataComponents.CUSTOM_NAME, Component.literal("Pan de bellotas").withStyle(ChatFormatting.GOLD));
                give(sl, b, bread);
            }
            case F_BLANKET -> {
                m.swing(InteractionHand.MAIN_HAND);
                if (girl(sl) instanceof MuchachaEntity g) {
                    sl.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.RED_WOOL)),
                        g.getX(), g.getY() + 0.9, g.getZ(), 14, 0.3, 0.3, 0.3, 0.03);
                    sound(sl, g.blockPosition(), SoundEvents.WOOL_PLACE, 0.8F);
                }
            }
            case F_LIE, F_LAP -> {
                m.stopRiding();
                if (m instanceof NutriaEntity n) {
                    n.setLying(0);
                }
            }
            case F_MAP -> {
                m.swing(InteractionHand.MAIN_HAND);
                if (girl(sl) instanceof MuchachaEntity g) {
                    g.swing(InteractionHand.MAIN_HAND);
                }
                sound(sl, m.blockPosition(), SoundEvents.BOOK_PAGE_TURN, 0.8F);
            }
            case F_LETIN -> letIn(sl, b);
            case F_SCARF -> {
                m.swing(InteractionHand.MAIN_HAND);
                give(sl, b, scarf());
                sound(sl, m.blockPosition(), SoundEvents.WOOL_PLACE, 0.8F);
            }
            default -> {
            }
        }
    }

    /** Se abre la puerta de arriba y Nerea baja hasta su sitio junto al fuego. */
    private static void letIn(ServerLevel sl, Burrow b) {
        door(sl, b.mouthInner(), true);
        int g = W.actor(Burrow.GIRL);
        if (g >= 0) {
            W.setHome(g, b.home(Burrow.GIRL));
            W.route(g, guidePath(b, Burrow.GIRL), false, 40);
        }
    }

    static void give(ServerLevel sl, Burrow b, ItemStack stack) {
        for (ServerPlayer p : sl.players()) {
            if (b.underground(p.blockPosition())) {
                ItemStack it = stack.copy();
                if (!p.addItem(it)) {
                    p.drop(it, false);
                }
            }
        }
    }

    private static void smoker(ServerLevel sl, BlockPos pos, boolean lit) {
        var st = sl.getBlockState(pos);
        if (st.is(Blocks.SMOKER)) {
            sl.setBlock(pos, st.setValue(AbstractFurnaceBlock.LIT, lit), 3);
        }
    }

    static void sound(ServerLevel sl, BlockPos pos, SoundEvent snd, float vol) {
        sl.playSound(null, pos, snd, SoundSource.NEUTRAL, vol, 0.9F + sl.random.nextFloat() * 0.2F);
    }

    // ================================================================== actores perdidos

    /**
     * Si un actor con sitio en la casa no aparece aunque su sitio ya este cargado (p. ej. Nerea se perdio con un asiento
     * que no se guardaba), se repone alli a los 5 s. Asi una partida guardada nunca se queda sin personajes.
     */
    private static void presenceSystem(ServerLevel sl, BurrowData d) {
        for (int e = 0; e < W.hi(); e++) {
            boolean home = W.has(e, StoryEcs.ACTOR | StoryEcs.HOME), follow = W.has(e, StoryEcs.ACTOR | StoryEcs.FOLLOW);
            if (!home && !follow) {
                continue;
            }
            ServerPlayer p = follow ? firstPlayer(sl) : null;
            boolean ready = home ? sl.areEntitiesLoaded(ChunkPos.asLong(W.home[e])) : p != null;
            if (sl.getEntity(W.uuid[e]) != null || !ready) {
                W.gone[e] = 0;
                continue;
            }
            if (++W.gone[e] >= 5) {
                Vec3 at = home ? Vec3.atBottomCenterOf(W.home[e])
                    : Vec3.atBottomCenterOf(surface(sl, BlockPos.containing(p.position().subtract(p.getLookAngle().multiply(3.0, 0.0, 3.0)))));
                spawnActorAt(sl, d, W.role[e], at);
            }
        }
    }

    /**
     * Crea (o repone) la entidad de un actor en 'at' y la enlaza con su fila del ECS y con BurrowData.
     * El UUID se apunta antes de que entre al mundo: onJoin solo deja pasar a los actores conocidos.
     */
    static Mob spawnActorAt(ServerLevel sl, BurrowData d, int role, Vec3 at) {
        if (gone(d, role)) {
            return null; // el abuelo (y, en el capitulo 5, Pipo) ya no estan en la madriguera
        }
        Mob m = role == Burrow.GIRL ? Reg.MUCHACHA.create(sl) : role == Burrow.IKER ? Reg.IKER.create(sl)
            : role == Burrow.ANSELMO ? Reg.ANSELMO.create(sl) : Reg.NUTRIA.create(sl);
        if (m == null) {
            return null;
        }
        if (m instanceof NutriaEntity n) {
            n.setRole(role);
            n.setLying(role == Burrow.KID && d.kidHidden ? (d.phase == Phase.STORM ? 2 : 1)
                : role == Burrow.MOTHER && d.phase >= Phase.POD && !d.restored ? ((d.signs & RUMA_DEAD) != 0 ? 2 : 1)
                : role == Burrow.KID && d.phase >= Phase.NORTH6 && d.phase < Phase.FALL ? 2 : 0);
        }
        float yaw = d.burrow.fwd().getOpposite().toYRot();
        m.moveTo(at.x, at.y, at.z, yaw, 0.0F);
        m.setYHeadRot(yaw);
        m.setYBodyRot(yaw);
        m.setCustomName(Component.literal(role == Burrow.GIRL ? girlName(d) : Script.NAMES[role]));
        if (role == Burrow.GIRL) {
            d.girl = m.getUUID();
        } else if (role == Burrow.IKER) {
            d.iker = m.getUUID();
        } else if (role == Burrow.ANSELMO) {
            d.anselmo = m.getUUID();
        } else if (role == Burrow.PARDO) {
            d.pardo = m.getUUID();
        } else {
            d.otters[role] = m.getUUID();
        }
        d.setDirty();
        sl.addFreshEntity(m);
        int e = W.actor(role);
        if (e < 0) {
            e = W.spawnActor(role, m.getUUID());
        } else {
            W.uuid[e] = m.getUUID();
            W.gone[e] = 0;
            W.remove(e, StoryEcs.ROUTE | StoryEcs.CHORE);
        }
        if (human(role) && d.phase > Phase.RUINS) {
            chapter2Home(d, e);
        } else if (!W.has(e, StoryEcs.HOME) && !W.has(e, StoryEcs.FOLLOW)) {
            otterBehaviour(d, e);
        }
        arrived(sl, d, role, m); // repuesta en su sitio: Nerea se vuelve a sentar, Pipo se acurruca si toca
        return m;
    }

    // ================================================================== utilidades

    static void door(ServerLevel sl, BlockPos pos, boolean open) {
        RoundDoorBlock.setOpen(sl, pos, open);
    }

    static void speak(ServerLevel sl, BurrowData d, int who, String text) {
        MutableComponent msg;
        if (who == Script.NARR) {
            msg = Component.literal(text).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC);
        } else if (who == Script.RADIO) {
            msg = Component.literal("[Radio] ").withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.BOLD)
                .append(Component.literal(text).withStyle(Style.EMPTY.withColor(ChatFormatting.AQUA).withBold(false).withItalic(true)));
            if (d.built()) {
                sl.playSound(null, radioPos(d), Reg.RADIO_SND, SoundSource.BLOCKS, 1.0F, 1.0F);
            }
        } else if (who == Script.POD) {
            // la capsula habla con la voz de Anselmo, que aprendio por las radios
            msg = Component.literal("[" + Script.NAMES[who] + "] ").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD)
                .append(Component.literal(text).withStyle(Style.EMPTY.withColor(ChatFormatting.LIGHT_PURPLE).withBold(false).withItalic(true)));
            if (d.built() && d.podY != Integer.MIN_VALUE) {
                BlockPos panel = Coast.podPanel(Coast.pod(d));
                sl.playSound(null, panel, Reg.RADIO_SND, SoundSource.BLOCKS, 1.0F, 0.75F);
                sl.playSound(null, panel, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.0F, 0.6F);
            }
        } else if (who == Script.NACAR) {
            msg = Component.literal(Script.NAMES[who]).withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.BOLD)
                .append(Component.literal(": " + text).withStyle(Style.EMPTY.withColor(ChatFormatting.AQUA).withBold(false).withItalic(true)));
        } else if (who == Script.BOSS) {
            msg = Component.literal(Script.NAMES[who]).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                .append(Component.literal(": " + text).withStyle(ChatFormatting.YELLOW));
            if (d.built() && Finale.boss(sl, d) instanceof BigotesEntity b) {
                b.talk(Mth.clamp(text.length() * 2, 30, 110));
            }
        } else if (who == Script.VOICE) {
            msg = Component.literal(Script.NAMES[who] + ": ").withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC)
                .append(Component.literal(text).withStyle(ChatFormatting.RED, ChatFormatting.ITALIC));
        } else {
            ChatFormatting c = who == Burrow.ELDER ? ChatFormatting.GOLD : who == Burrow.MOTHER ? ChatFormatting.LIGHT_PURPLE
                : who == Burrow.GIRL ? ChatFormatting.RED : who == Burrow.IKER ? ChatFormatting.YELLOW
                : who == Burrow.ANSELMO ? ChatFormatting.BLUE : who == Burrow.PARDO ? ChatFormatting.GREEN : ChatFormatting.AQUA;
            msg = Component.literal(Script.NAMES[who]).withStyle(c, ChatFormatting.BOLD).append(Component.literal(": " + text).withStyle(ChatFormatting.WHITE));
            int e = W.actor(who);
            if (e >= 0 && sl.getEntity(W.uuid[e]) instanceof Mob m) {
                // si habla contigo ("forastero") te mira a ti; si no, a quien tenga al lado
                voice(sl, m, text, text.contains("forastero") ? sl.getNearestPlayer(m, 16) : null);
            }
        }
        for (ServerPlayer p : sl.players()) {
            p.sendSystemMessage(msg);
        }
    }

    /** De donde sale la voz de la radio: la de la madriguera, la de la torre o la de la casa del faro, segun por donde vaya la historia. */
    private static BlockPos radioPos(BurrowData d) {
        boolean tower = d.towerY != Integer.MIN_VALUE, faro = d.faroY != Integer.MIN_VALUE;
        if (d.phase >= Phase.NEST) {
            return d.burrow.radio();
        }
        if (d.phase >= Phase.COUNCIL && tower) {
            return North.radio(North.tower(d));
        }
        if (d.phase >= Phase.FARO && faro) {
            return Coast.radio(Coast.faro(d));
        }
        return d.phase >= Phase.TOWER && tower ? North.radio(North.tower(d)) : d.burrow.radio();
    }

    /** Boca + miradas: quien habla mira a 'to' (o al actor mas cercano), y los demas que estan cerca miran a quien habla. */
    private static void voice(ServerLevel sl, Mob m, String text, Entity to) {
        int ticks = Mth.clamp(text.length() * 2, 30, 110);
        if (m instanceof NutriaEntity n) {
            n.talk(ticks);
        } else if (m instanceof MuchachaEntity g) {
            g.talk(ticks);
        } else if (m instanceof AnselmoEntity a) {
            a.talk(ticks);
        }
        Entity near = null;
        for (int e = 0; e < W.hi(); e++) {
            if (W.has(e, StoryEcs.ACTOR) && sl.getEntity(W.uuid[e]) instanceof Mob o && o != m && o.distanceToSqr(m) < 12 * 12) {
                focus(o, m, ticks + 30);
                if (near == null || o.distanceToSqr(m) < near.distanceToSqr(m)) {
                    near = o;
                }
            }
        }
        focus(m, to != null ? to : near != null ? near : sl.getNearestPlayer(m, 16), ticks);
    }

    static void focus(Mob m, Entity at, int ticks) {
        if (at == null) {
            return;
        }
        if (m instanceof NutriaEntity n) {
            n.focus(at, ticks);
        } else if (m instanceof MuchachaEntity g) {
            g.focus(at, ticks);
        } else if (m instanceof IkerEntity i) {
            i.focus(at, ticks);
        } else if (m instanceof AnselmoEntity a) {
            a.focus(at, ticks);
        }
    }

    /** Clic derecho sobre una nutria. */
    public static void chatter(ServerLevel sl, NutriaEntity m, ServerPlayer p) {
        BurrowData d = BurrowData.get(p.server.overworld());
        int role = m.role();
        if (role == Burrow.MOTHER && d.phase >= Phase.POD && !d.restored && (d.signs & RUMA_DEAD) != 0) {
            p.sendSystemMessage(Component.literal(Script.RUMA_GONE).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            return;
        }
        String[] pool = role == Burrow.PARDO ? Script.CHAT_PARDO
            : role == Burrow.MOTHER && d.phase >= Phase.POD && !d.restored ? Script.CHAT_RUMA_5
            : d.phase == Phase.EPILOGUE ? Script.CHAT[role]
            : d.phase >= Phase.DAWN ? Script.CHAT_LATE[role] : d.phase >= Phase.INSIDE ? Script.CHAT[role] : Script.CHAT_EARLY[role];
        if (d.phase == Phase.AFTER) {
            pool = new String[]{"Shhh... (te pone una zarpa en los labios)"};
        }
        String line = pool[sl.random.nextInt(pool.length)];
        voice(sl, m, line, p);
        p.sendSystemMessage(Component.literal(Script.NAMES[role]).withStyle(ChatFormatting.YELLOW).append(Component.literal(": " + line).withStyle(ChatFormatting.WHITE)));
    }

    /** Clic derecho sobre Nerea. */
    public static void chatterGirl(ServerLevel sl, MuchachaEntity g, ServerPlayer p) {
        BurrowData d = BurrowData.get(p.server.overworld());
        if (g.isFallen()) {
            p.sendSystemMessage(Component.literal("Nerea no se mueve. Tiene los ojos cerrados y la mano todavía tibia.")
                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            return;
        }
        int k = d.phase <= Phase.GIRL ? 0 : d.phase == Phase.AFTER ? 2 : d.phase >= Phase.ROAD ? (d.love == Script.LOVED ? 7 : 6)
            : d.phase >= Phase.TOWER ? 5 : d.phase >= Phase.TRAIL ? 4
            : d.phase >= Phase.DAWN ? 3 : 1;
        String[] pool = Script.CHAT_GIRL[k];
        String line = pool[sl.random.nextInt(pool.length)];
        voice(sl, g, line, p);
        if (d.love == Script.LOVED) {
            sl.sendParticles(ParticleTypes.HEART, g.getX(), g.getEyeY() + 0.5, g.getZ(), 1, 0.2, 0.1, 0.2, 0.0);
        }
        p.sendSystemMessage(Component.literal("Nerea").withStyle(ChatFormatting.RED).append(Component.literal(": " + line).withStyle(ChatFormatting.WHITE)));
    }

    /** Clic derecho sobre Iker. */
    public static void chatterIker(ServerLevel sl, IkerEntity m, ServerPlayer p) {
        String line = Script.CHAT_IKER[sl.random.nextInt(Script.CHAT_IKER.length)];
        voice(sl, m, line, p);
        p.sendSystemMessage(Component.literal("Iker").withStyle(ChatFormatting.YELLOW).append(Component.literal(": " + line).withStyle(ChatFormatting.WHITE)));
    }

    /** Clic derecho sobre Anselmo. */
    public static void chatterAnselmo(ServerLevel sl, AnselmoEntity m, ServerPlayer p) {
        int ph = BurrowData.get(p.server.overworld()).phase;
        String[] pool = ph >= Phase.POD ? Script.CHAT_ANSELMO_5 : Script.CHAT_ANSELMO;
        String line = pool[sl.random.nextInt(pool.length)];
        voice(sl, m, line, p);
        p.sendSystemMessage(Component.literal("Anselmo").withStyle(ChatFormatting.BLUE).append(Component.literal(": " + line).withStyle(ChatFormatting.WHITE)));
    }

    /** Clic derecho sobre la radio: sintoniza un fragmento que depende de la fase. */
    public static void radio(ServerLevel sl, BlockPos pos, ServerPlayer p) {
        if (sl.getGameTime() < radioCd) {
            return;
        }
        radioCd = sl.getGameTime() + 50;
        BurrowData d = BurrowData.get(p.server.overworld());
        int ph = d.phase;
        int k = ph < Phase.STORM ? 0 : Phase.storming(ph) ? 1 : ph == Phase.AFTER ? 2 : 3;
        String[] pool = Script.RADIO_IDLE[k];
        sl.playSound(null, pos, Reg.RADIO_SND, SoundSource.BLOCKS, 1.0F, 0.9F + sl.random.nextFloat() * 0.2F);
        p.sendSystemMessage(Component.literal("[Radio] ").withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.BOLD)
            .append(Component.literal(pool[sl.random.nextInt(pool.length)]).withStyle(Style.EMPTY.withColor(ChatFormatting.AQUA).withBold(false).withItalic(true))));
    }

    static void title(ServerLevel sl, String title, String sub, ChatFormatting color) {
        for (ServerPlayer p : sl.players()) {
            p.connection.send(new ClientboundSetTitlesAnimationPacket(20, 80, 30));
            p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(sub).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC)));
            p.connection.send(new ClientboundSetTitleTextPacket(Component.literal(title).withStyle(color)));
        }
    }

    static void syncAll(ServerLevel sl, BurrowData d) {
        List<ServerPlayer> ps = sl.getServer().getPlayerList().getPlayers();
        for (ServerPlayer p : ps) {
            Net.state(p, d);
        }
    }
}
