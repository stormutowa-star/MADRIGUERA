package com.madriguera.client;

import com.madriguera.ecs.Ecs;

/**
 * Mundo ECS de efectos (cliente). Todo son arrays planos.
 * POS + VEL       = algo que se mueve (unos pasos que cruzan el techo).
 * EMIT            = suena cada 'period' ticks, 'count' veces; con DUST suelta tierra del techo al sonar.
 * LIFE            = muere al llegar a 0.
 * SHAKE           = sacude la camara con amplitud 'amp' que se apaga con la vida.
 * DUST (sin EMIT) = lluvia de tierra continua mientras vive.
 */
final class FxEcs extends Ecs {
    static final long POS = 1L << 1, VEL = 1L << 2, EMIT = 1L << 3, LIFE = 1L << 4, SHAKE = 1L << 5, DUST = 1L << 6;

    final double[] x, y, z;
    final float[] vx, vy, vz;
    final int[] sound, period, timer, count;
    final float[] vol, dvol, pitch;
    final int[] life, maxLife;
    final float[] amp;
    final int[] dust;

    FxEcs(int cap) {
        super(cap);
        x = new double[cap];
        y = new double[cap];
        z = new double[cap];
        vx = new float[cap];
        vy = new float[cap];
        vz = new float[cap];
        sound = new int[cap];
        period = new int[cap];
        timer = new int[cap];
        count = new int[cap];
        vol = new float[cap];
        dvol = new float[cap];
        pitch = new float[cap];
        life = new int[cap];
        maxLife = new int[cap];
        amp = new float[cap];
        dust = new int[cap];
    }

    int emitter(double px, double py, double pz, int snd, float v, float p, int delay, int every, int times) {
        int e = spawn(POS | EMIT);
        if (e < 0) {
            return -1;
        }
        x[e] = px;
        y[e] = py;
        z[e] = pz;
        sound[e] = snd;
        vol[e] = v;
        dvol[e] = 0.0F;
        pitch[e] = p;
        timer[e] = delay;
        period[e] = every;
        count[e] = times;
        dust[e] = 0;
        return e;
    }

    void shake(float a, int ticks) {
        int e = spawn(SHAKE | LIFE);
        if (e >= 0) {
            amp[e] = a;
            life[e] = maxLife[e] = ticks;
        }
    }

    void dustFall(int perTick, int ticks) {
        int e = spawn(DUST | LIFE);
        if (e >= 0) {
            dust[e] = perTick;
            life[e] = maxLife[e] = ticks;
        }
    }
}
