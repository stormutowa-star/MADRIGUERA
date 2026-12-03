package com.madriguera.story;

/**
 * La cinematica del capitulo 4 (fase ALZA): tiempos y geometria compartidos por el servidor (derrumbe, miradas,
 * subtitulos del guion) y el cliente (camara, el Ahogado, el abuelo, el ki). 20 ticks = 1 s.
 * Las posiciones son relativas al centro de la base del faro (Coast.faro + 0,5): x hacia el este, z hacia el sur.
 */
public final class Cine {
    /** Duracion total; al acabar, la camara vuelve al jugador. */
    public static final int LEN = 1440;
    // el Ahogado
    public static final int T_RISE = 60, T_SLAM = 150, T_OUT = 260, T_ROAR = 365, T_STEP1 = 445, T_STEP2 = 485;
    // el abuelo: aparece en lo alto, se quita las gafas, se transforma, carga y lanza
    public static final int T_TOP = 440, T_GLASSES = 525, T_POWER = 600, T_SSJ = 700, T_KAME = 820, T_FIRE = 952, T_HIT = 966;
    public static final int T_FALL = 1035, T_SPLASH = 1078, T_GAZE = 1180, T_CROUCH = 1300, T_LAUNCH = 1320;

    /**
     * Altura del fuste (igual que Coast.H) y donde se pone el abuelo: de pie en el borde norte de la cupula (sobre la mitad
     * alta del escalon de cobre). Desde ahi ve el fondo al descubierto por encima de la galeria, y desde la arena se le ve a el.
     */
    public static final int H = 26;
    public static final double[] TOP = {0.0, H + 5, -1.75};
    /** La sima en mitad del fondo que dejo el mar al apartarse: centro, radio, hondura y a cuanto queda el agua bajo el borde. */
    public static final int SIMA_X = -13, SIMA_Z = -27, SIMA_R = 7, SIMA_DEPTH = 14, SIMA_WATER = 3;
    /**
     * Donde estais los tres: abajo, en la arena que dejo el mar al apartarse, a 23 bloques de la torre (mas cerca, la galeria del faro
     * tapa la cupula). Mirando a la sima, Nerea a tu izquierda y Anselmo a tu derecha.
     */
    public static final double[] PLAYER = {7.0, -22.0}, NEREA = {6.7, -20.6}, ANSELMO = {7.6, -23.4};

    private Cine() {
    }
}
