package com.madriguera.ecs;

import java.util.Arrays;

/**
 * Nucleo ECS orientado a datos.
 * Una entidad es solo un indice. Sus componentes son bits en {@link #mask}; los datos viven en arrays
 * paralelos (struct-of-arrays) declarados por la subclase. Los sistemas son bucles planos sobre esos arrays.
 */
public class Ecs {
    public static final long ALIVE = 1L;
    public final int cap;
    public final long[] mask;
    private final int[] free;
    private int freeTop;
    private int hi;

    public Ecs(int cap) {
        this.cap = cap;
        this.mask = new long[cap];
        this.free = new int[cap];
        clear();
    }

    public final void clear() {
        Arrays.fill(mask, 0L);
        for (int i = 0; i < cap; i++) {
            free[i] = cap - 1 - i;
        }
        freeTop = cap;
        hi = 0;
    }

    /** Crea una entidad con esos componentes; -1 si no queda sitio. */
    public final int spawn(long components) {
        if (freeTop == 0) {
            return -1;
        }
        int e = free[--freeTop];
        mask[e] = components | ALIVE;
        if (e >= hi) {
            hi = e + 1;
        }
        return e;
    }

    public final void kill(int e) {
        if (mask[e] != 0L) {
            mask[e] = 0L;
            free[freeTop++] = e;
        }
    }

    public final boolean has(int e, long components) {
        return (mask[e] & (components | ALIVE)) == (components | ALIVE);
    }

    public final void add(int e, long c) {
        mask[e] |= c;
    }

    public final void remove(int e, long c) {
        mask[e] &= ~(c & ~ALIVE);
    }

    /** Uno mas que el indice vivo mas alto: los sistemas recorren [0, hi). */
    public final int hi() {
        return hi;
    }

    public final int count(long components) {
        int n = 0;
        for (int e = 0; e < hi; e++) {
            if (has(e, components)) {
                n++;
            }
        }
        return n;
    }

    /** Comprobacion rapida del reciclaje de indices; se ejecuta una vez al cargar el mod. */
    public static void selfCheck() {
        Ecs w = new Ecs(4);
        int a = w.spawn(2L), b = w.spawn(4L);
        if (a != 0 || b != 1 || !w.has(a, 2L) || w.has(a, 4L)) throw new IllegalStateException("ecs spawn");
        w.kill(a);
        w.kill(a);
        if (w.spawn(8L) != 0 || w.spawn(8L) != 2 || w.count(8L) != 2) throw new IllegalStateException("ecs reuse");
        w.remove(b, 4L);
        if (!w.has(b, 0L) || w.has(b, 4L)) throw new IllegalStateException("ecs remove");
    }
}
