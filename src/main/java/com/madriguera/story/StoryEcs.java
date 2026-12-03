package com.madriguera.story;

import com.madriguera.ecs.Ecs;
import java.util.UUID;
import net.minecraft.core.BlockPos;

/**
 * Mundo ECS de la historia (servidor).
 * ACTOR  = una nutria (rol + UUID de la entidad de Minecraft).
 * ROUTE  = la nutria camina en linea recta de punto en punto (sin pathfinder); si 'guide', espera al jugador rezagado.
 * HOME   = su sitio en la casa: cuando no tiene ruta y esta lejos de el, se le da una ruta corta para volver.
 * SPEECH = una frase pendiente con retardo (entidad efimera).
 * FOLLOW = sigue al jugador mas cercano con el pathfinder de vanilla (Nerea camino de la torre).
 * CHORE  = una tarea por etapas: andar a un sitio, hacer algo un rato (con su animacion y efectos) y pasar a la siguiente.
 * Cambiar de comportamiento es cambiar de componentes, no de clase.
 */
public final class StoryEcs extends Ecs {
    public static final long ACTOR = 1L << 1, ROUTE = 1L << 2, HOME = 1L << 3, SPEECH = 1L << 4, CHORE = 1L << 5, FOLLOW = 1L << 6;

    /** Etapa de una tarea: ruta (null = junto al jugador mas cercano), a donde mira, ticks de trabajo, efecto y frase al acabar. */
    public record Step(BlockPos[] path, BlockPos look, int ticks, int fx, String line) {
    }

    // ACTOR
    public final int[] role;
    public final UUID[] uuid;
    // ROUTE
    public final BlockPos[][] path;
    public final int[] wp;
    public final int[] waited;
    public final boolean[] guide;
    public final int[] hold;
    public final int[] stuck;
    public final double[] best;
    // HOME
    public final BlockPos[] home;
    /** Segundos seguidos sin encontrar la entidad con su sitio ya cargado (se perdio al guardar: se repone). */
    public final int[] gone;
    // CHORE
    public final Step[][] steps;
    public final int[] step;
    /** Ticks de trabajo que quedan; -1 = etapa por empezar, -2 = andando hacia ella. */
    public final int[] left;
    // SPEECH
    public final int[] delay;
    public final int[] speaker;
    public final String[] text;

    public StoryEcs(int cap) {
        super(cap);
        role = new int[cap];
        uuid = new UUID[cap];
        path = new BlockPos[cap][];
        wp = new int[cap];
        waited = new int[cap];
        guide = new boolean[cap];
        hold = new int[cap];
        stuck = new int[cap];
        best = new double[cap];
        home = new BlockPos[cap];
        gone = new int[cap];
        steps = new Step[cap][];
        step = new int[cap];
        left = new int[cap];
        delay = new int[cap];
        speaker = new int[cap];
        text = new String[cap];
    }

    public int actor(int r) {
        for (int e = 0; e < hi(); e++) {
            if (has(e, ACTOR) && role[e] == r) {
                return e;
            }
        }
        return -1;
    }

    public int spawnActor(int r, UUID id) {
        int e = spawn(ACTOR);
        role[e] = r;
        uuid[e] = id;
        gone[e] = 0;
        return e;
    }

    /** Pone a andar a la nutria por esos puntos tras 'delay' ticks. */
    public void route(int e, BlockPos[] points, boolean waitForPlayer, int delay) {
        add(e, ROUTE);
        path[e] = points;
        wp[e] = 0;
        waited[e] = 0;
        guide[e] = waitForPlayer;
        hold[e] = delay;
        stuck[e] = 0;
        best[e] = Double.MAX_VALUE;
    }

    public void setHome(int e, BlockPos spot) {
        add(e, HOME);
        home[e] = spot;
    }

    public void chore(int e, Step... s) {
        add(e, CHORE);
        steps[e] = s;
        step[e] = 0;
        left[e] = -1;
    }

    public void say(int who, String line, int afterTicks) {
        int e = spawn(SPEECH);
        if (e >= 0) {
            speaker[e] = who;
            text[e] = line;
            delay[e] = afterTicks;
        }
    }
}
