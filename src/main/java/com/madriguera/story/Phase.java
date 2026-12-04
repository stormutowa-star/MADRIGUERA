package com.madriguera.story;

/** Fases de la historia (compartidas por servidor y cliente). La tormenta (STORM + GIRL + STORM2) dura unos dos dias de juego. */
public final class Phase {
    public static final int IDLE = 0;
    public static final int OMEN = 1;     // el cielo cambia, las nutrias llaman
    public static final int INVITE = 2;   // te invitan y te guian por el tunel
    public static final int INSIDE = 3;   // dentro, puerta cerrada, calma
    public static final int STORM = 4;    // la Marea, dia 1
    public static final int GIRL = 5;     // una muchacha pide ayuda desde arriba: tu decides
    public static final int STORM2 = 6;   // la Marea, dia 2 (lo que pasa depende de la decision)
    public static final int AFTER = 7;    // silencio... y pasos, y una voz que imita
    public static final int DAWN = 8;     // amanece gris; la Marea lo ha arrasado todo
    public static final int RUINS = 9;    // fuera: el mundo destruido, la radio, final abierto
    public static final int DONE = 10;    // epilogo: la madriguera sigue, el mundo no (si la ayudaste, puente al capitulo 2)
    // ---- capitulo 2 (solo si le abriste a Nerea): la torre del norte
    public static final int TRAIL = 11;   // sigues las huellas de Nerea por el mundo arrasado
    public static final int ESCORT = 12;  // la encuentras herida; te sigue hasta la torre
    public static final int TOWER = 13;   // la torre: la voz tras la puerta, Iker, la radio que dice nombres
    public static final int END2 = 14;    // final abierto del capitulo 2; Nerea quiere ir a buscar a Anselmo
    // ---- capitulo 3: el faro
    public static final int ROAD = 15;    // camino de la costa con Nerea (el farol que nadie encendio)
    public static final int HEART = 16;   // el barco varado: Nerea se confiesa y tu decides (ventana en mitad de la pantalla)
    public static final int COAST = 17;   // el resto del camino hasta el faro
    public static final int FARO = 18;    // el mar se ha apartado del cabo; Anselmo baja de la linterna; «os vi llegar a los tres»
    public static final int END3 = 19;    // final abierto del capitulo 3 (y el puente al 4: Anselmo os mete en la casa)
    // ---- capitulo 4: lo que el mar escondia
    public static final int MESA = 20;    // la cena en la casa del farero; tiembla todo
    public static final int ALZA = 21;    // la cinematica: el Ahogado sale de la sima; el abuelo Bigotes, en lo alto del faro
    public static final int END4 = 22;    // final abierto del capitulo 4 (y el puente al 5: la sima escupe la capsula)
    // ---- capitulo 5: el descubrimiento
    public static final int POD = 23;     // la capsula de Lutra habla con la voz de Anselmo; luego, camino de la torre
    public static final int COUNCIL = 24; // en la torre: lo que sabe la nutria Pardo; luego, camino de la madriguera
    public static final int NEST = 25;    // la madriguera vacia: Ruma, moribunda
    public static final int END5 = 26;    // la radio con la voz de Pipo, la estela dorada; final abierto del capitulo 5 (y el puente al final)
    // ---- capitulo final: la forma real
    public static final int NORTH6 = 27;  // camino de la torre, donde cayo la estela, con Nerea y Anselmo
    public static final int REVEAL = 28;  // la torre en ruinas: el abuelo habla, se rompe la cara, su forma real; mata a todos y rompe el mundo
    public static final int RAGE = 29;    // tu: sus celulas, la ira, super saiyajin furia con la pupila blanca
    public static final int DUEL = 30;    // el combate (story/Duel)
    public static final int FALL = 31;    // el abuelo vencido: las tres esferas y Nacar; muere; Pipo despierta
    public static final int SPHERES = 32; // juntar las tres esferas
    public static final int DRAGON = 33;  // Nacar y el deseo: el mundo vuelve y los muertos tambien
    public static final int EPILOGUE = 34; // unos dias despues, en la madriguera: FIN
    public static final int LAST = EPILOGUE;

    /** Fases en las que arriba ruge la tormenta. */
    public static boolean storming(int p) {
        return p == STORM || p == GIRL || p == STORM2;
    }

    private Phase() {
    }
}
