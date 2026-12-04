package com.madriguera.story;

import java.util.ArrayList;
import java.util.List;

/**
 * El guion entero como una tabla (struct-of-arrays): fase, tick dentro de la fase, condicion, quien habla, texto y accion.
 * El ScriptSystem solo recorre la tabla; no hay un objeto por linea ni logica dentro de los datos.
 * Para anadir una linea: una llamada b()/si()/no() mas. 20 ticks = 1 segundo; un dia de Minecraft = 24000 ticks.
 */
public final class Script {
    // quien habla (0..2 son las nutrias, iguales que Burrow.ELDER/MOTHER/KID; 4 = Burrow.GIRL; 9 = Burrow.PARDO)
    public static final int NARR = 3, GIRL = 4, RADIO = 5, VOICE = 6, IKER = 7, ANSELMO = 8, PARDO = 9, POD = 10, BOSS = 11, NACAR = 12;
    public static final String[] NAMES = {"Abuelo Bigotes", "Mamá Ruma", "Pipo", "", "Nerea", "Radio", "Voz al otro lado", "Iker", "Anselmo",
        "Lía Pardo", "Cápsula", "Bigotes", "Nácar"};

    // condicion de la linea segun lo que decidiste con la muchacha (HELPED/REFUSED) o en el barco varado (LOVED/FRIENDS)
    public static final int ANY = 0, HELPED = 1, REFUSED = 2, LOVED = 3, FRIENDS = 4;

    // acciones
    public static final int NONE = 0, START_GUIDE = 1, CLOSE_DOOR = 2, OPEN_DOOR = 3, GIVE_SOUP = 4, KID_HIDE = 5, KID_RETURN = 6,
        STORM_ON = 7, STORM_OFF = 8, NEXT = 9, MORNING = 10, TITLE_END = 11, TITLE_OMEN = 12, TITLE_DAY1 = 13, TITLE_DAY2 = 14,
        TITLE_RUINS = 15, GIRL_SPAWN = 16, DECIDE = 17, TIMEOUT = 18, GIRL_IN = 19, GIRL_TAKEN = 20, RAVAGE = 21, OTTERS_OUT = 22,
        GIRL_LEAVE = 23, NOTE_DROP = 24, GIRL_KNOCK = 25,
        // tareas con animacion (Story.act las convierte en un CHORE): lo que alguien dice que va a hacer, lo hace
        CHORE_LOG = 26, BAKE = 27, SERVE_BREAD = 28, KID_TO_MOM = 29, BLANKET = 30, KID_LAP = 31, KID_ELDER = 32, MAP_CROSS = 33,
        GIRL_RUSH = 34, GIVE_MAP = 35,
        // capitulo 2
        GIVE_STONE = 36, TITLE_CH2 = 37, TRAIL_START = 38, BANDAGE = 39, FOLLOW_ON = 40, GIRL_TO_DOOR = 41, TOWER_KNOCK = 42,
        TOWER_OPEN = 43, REUNION = 44, TITLE_END2 = 45,
        // capitulo 3
        TITLE_CH3 = 46, ROAD_START = 47, GIRL_STOP = 48, LOVE_ASK = 49, KISS = 50, TITLE_COUPLE = 51, GIRL_TO_FARO = 52,
        ANSELMO_DOWN = 53, LAMP_OFF = 54, TITLE_END3 = 55, CHALK = 56,
        // capitulo 4
        TITLE_CH4 = 57, TO_TABLE = 58, QUAKE = 59, CINE = 60, ROOF = 61, TITLE_END4 = 62,
        // capitulo 5
        TITLE_CH5 = 63, POD_SPIT = 64, AT_POD = 65, POD_ON = 66, AT_TOWER = 67, AT_NEST = 68, GIVE_SCARF = 69, RUMA_DIES = 70,
        STREAK = 71, TITLE_END5 = 72, POD_OFF = 73,
        // capitulo final (las acciones van de 74 a 99: de FX_BASE en adelante son efectos de cliente)
        TITLE_CH6 = 74, RUINS_SET = 75, FACE_CRACK = 76, TRUE_FORM = 77, KILL_LIA = 78, KILL_IKER = 79, KILL_ANSELMO = 80, KILL_NEREA = 81,
        WORLD_BREAK = 82, RAGE_ON = 83, BOSS_DOWN = 84, RAGE_OFF = 85, BOSS_GONE = 86, PIPO_WAKE = 87, SPHERES_OUT = 88, SUMMON = 89,
        WISH_ASK = 90, WISH_GRANT = 91, DRAGON_GONE = 92, EPILOGUE_SET = 93, FINISH_SCARF = 94, TITLE_FIN = 95, PIPO_SLEEP = 96;
    /** Capitulo 5: tick de END4 en que la sima escupe la capsula (antes de que el narrador la describa no se puede llegar a ella). */
    public static final int SPIT_AT = 2500;
    /** Acciones que son efectos de cliente: codigo FX = accion - FX_BASE. */
    public static final int FX_BASE = 100;
    public static final int FX_THUNDER = 101, FX_STEPS = 102, FX_STEPS_AWAY = 103, FX_KNOCK = 104, FX_SCRATCH = 105, FX_MIMIC = 106,
        FX_OMEN = 107, FX_KNOCK_OUT = 108, FX_SCRATCH_OUT = 110, FX_RUMBLE = 111, FX_LOVE = 112, FX_QUAKE = 113, FX_RATTLE = 114,
        FX_BREAK = 115, FX_FLASH = 116, FX_WISH = 117, FX_RAGE = 118, FX_DRAGON_OUT = 119, FX_DROP = 120;

    public static final int[] PH, AT, COND, WHO, ACT;
    public static final String[] TXT;

    public static final String[] CALLS = {
        "¡Eh! ¡Eh, tú, el alto! ¡Aquí!",
        "¡Por aquí! ¡Junto al montículo con flores!",
        "¡No te quedes ahí plantado, que ya viene!",
        "¡Ven, rápido! ¡Antes de que se ponga morado del todo!"
    };
    public static final String[] NAGS = {
        "¡Vamos, no te quedes atrás!",
        "¡Agáchate al pasar la puerta, que es de nuestro tamaño!",
        "¡Date prisa! ¿No oyes cómo cruje el cielo?"
    };
    public static final String[] WARN = {
        "¡¿Pero qué haces ahí fuera?! ¡Vuelve abajo, ahora!",
        "¡La Marea te va a tragar! ¡Baja!",
        "¡No te quedes fuera! ¡Ahí arriba no se respira!"
    };
    /** Charla al hacer clic, por rol: antes de entrar, durante la estancia y despues de la Marea. */
    public static final String[][] CHAT_EARLY = {
        {"¡Luego hablamos! Ahora sígueme.", "No hay tiempo, ¡abajo!"},
        {"Corre, cielo, que se nos echa encima.", "¡Adentro, adentro!"},
        {"¡Vamos! ¡Que viene la Marea!", "¡Te echo una carrera hasta la puerta!"}
    };
    public static final String[][] CHAT = {
        {"Esta chimenea la levantó mi abuelo, piedra a piedra, con piedras del río.",
            "En la madriguera siempre hay sitio para uno más.",
            "Si algún día oyes llamar a la puerta de noche... piénsalo dos veces.",
            "Las raíces del roble viejo nos cuidan desde hace cien años.",
            "¿Ves esas cruces en el mapa de la estantería? No preguntes todavía.",
            "Échale un tronco al fuego si baja. Pero uno solo: la leña tiene que durar dos días.",
            "Mis gafas eran de mi padre. Las encontró en la orilla después de la otra Marea.",
            "Duerme si puedes. Yo no he dormido en una Marea en mi vida."},
        {"¿Quieres más sopa? Queda en la olla.",
            "Ponte cerca del fuego, que en los rincones hace frío.",
            "Pipo, deja de morder el cojín.",
            "Las camas de heno huelen a río. Duermen de maravilla.",
            "Mi madre decía que una casa con el fuego encendido no la encuentra nada malo.",
            "Estoy tejiendo una bufanda para ti. Será roja. O lo que salga.",
            "No le hagas mucho caso al abuelo cuando cuenta historias de miedo. Bueno. Un poco sí."},
        {"¿Sabes nadar? ¡Yo sí! Bueno, casi.",
            "¡Mira, una piedra brillante! Es para ti. Bueno, no, es mía.",
            "El abuelo dice que la Marea tiene ojos. Yo no le creo. Bueno, un poco.",
            "¡Me gusta que estés aquí!",
            "¿Tú también oyes como si alguien rascara dentro de las paredes? ...Seguro que son raíces.",
            "Cuando sea mayor voy a tener una radio que hable todo el rato.",
            "¿Me cuentas cómo es tu casa? ¿Tiene chimenea? ¿Es redonda?"}
    };
    public static final String[][] CHAT_LATE = {
        {"La Marea no se ha ido. Se ha quedado mirando.", "Habrá que poner más cruces en el mapa.",
            "Abajo aguantamos. Arriba... arriba ya veremos.", "Si oyes la radio decir tu nombre, no contestes."},
        {"Siempre habrá un sillón y un plato de sopa para ti.", "Hay que volver a plantar. Algo crecerá. Siempre crece algo.",
            "Ve con cuidado ahí fuera, cielo."},
        {"¿Dónde está el bosque? ¿Se lo ha comido la Marea?", "¡Los cristales morados brillan de noche! ...Me dan miedo.",
            "¿Vas a ir a la torre del norte? ¿Me traerás algo?"}
    };
    /** Clic en Nerea: fuera pidiendo ayuda, dentro durante la Marea, y despues. */
    public static final String[][] CHAT_GIRL = {
        {"¡Por favor, ayúdame! ¡Abre la puerta!", "¡Viene detrás de mí, no mires atrás!"},
        {"Gracias por abrirme. No sé qué habría pasado.", "Iker tiene diecinueve años y se cree invencible. Seguro que está bien. Seguro.",
            "En el pueblo decían que la Marea era un cuento de viejos. Míranos.", "Nunca había estado tan cerca de un fuego tan pequeño y tan calentito.",
            "Pipo me ha regalado una piedra brillante. Dice que no se la devuelva nunca.", "¿Tú también la oyes? Esa respiración, arriba... No. Nada. Perdona."},
        {"No era él. No era su voz. Era casi su voz.", "No me sueltes la mano hasta que salga el sol, ¿vale?"},
        {"Tengo que encontrar a Iker. Si alguien sabe dónde está, es el viejo del faro.", "Gracias. De verdad. Me abriste cuando nadie lo habría hecho.",
            "Si llego a la torre del norte, haré que la radio diga tu nombre. Así sabrás que es de verdad."},
        // capitulo 2: camino de la torre, y en la torre
        {"Ve delante tú. Yo te sigo. Despacio, pero te sigo.", "Si me quedo atrás, no te pares. Bueno, sí. Párate un poco.",
            "Iker se ríe como un burro. Ya lo oirás.", "Cada vez que pisas uno de esos cristales suena como si alguien chasqueara la lengua."},
        {"Está vivo. Está vivo y sigue siendo igual de tonto.", "No le digas a Iker que lloré. Bueno, ya lo sabe.",
            "Esa radio... no la toques, ¿vale?", "Gracias. Te lo digo otra vez porque una no basta."},
        // capitulo 3: camino del faro (antes de confesarse, o si le dijiste que no) y de novios
        {"El aire sabe a sal. Hacía tanto que no lo notaba...", "Si me ves mirar atrás, dime algo. Lo que sea.",
            "Iker y yo veníamos a este cabo a coger lapas. Él siempre se cortaba los pies.", "Gracias por venir. Ya sé que te lo digo mucho."},
        {"(te da un beso en la mejilla) Por si acaso.", "No me sueltes la mano. Ni aunque te lo pida.",
            "Me gusta cómo dices mi nombre. Dilo otra vez. ...¿Ves? Así.",
            "Cuando lleguemos al faro, tú y yo vamos a tener una conversación muy larga. Con croquetas.",
            "Si esa cosa imita tu voz, sabré que no eres tú. Tú nunca me hablas con prisa."}
    };
    public static final String[] CHAT_IKER = {
        "Nere dice que le abriste la puerta en mitad de la Marea. Estás loco. Gracias.",
        "Anselmo decía que el faro es lo último que se apaga. Esta noche sigue encendido. No sé si eso es bueno.",
        "No subas al tejado de noche. Desde arriba se ven las siluetas. Y ellas te ven a ti.",
        "Si te quedas, hay sitio. Si te vas, ve por el río. Nunca por los caminos."
    };
    /** La ventana de la confesion (LoveScreen): lo que dice Nerea y las dos respuestas. */
    public static final String LOVE_QUOTE = "Hacía tanto tiempo que no tenía a nadie... Ni pareja, ni nadie con quien hablar de mi vida, "
        + "ni con quien sentirme protegida. Contigo sí. Y creo... creo que me estoy sintiendo atraída por ti. ¿Tú también?";
    public static final String LOVE_YES = "Yo también", LOVE_NO = "Lo siento, yo no";
    public static final String[] CHAT_ANSELMO = {
        "El faro es lo último que se apaga. Eso decía mi padre. Mi padre no conoció la Marea.",
        "No subas a la linterna de noche. Desde arriba se ve todo. Y todo te ve a ti.",
        "El mar se apartó del cabo la segunda noche. Sin ruido, como quien recoge una manta. Y ahí se quedó, quieto, mirando.",
        "¿Un caramelo de eucalipto? Siempre llevo. Es lo único que no ha cambiado.",
        "Si la radio dice tu nombre, apágala. Si no se apaga... sal de la habitación."
    };
    /** Capitulo 5: Anselmo despues de oir su propia voz en la capsula. */
    public static final String[] CHAT_ANSELMO_5 = {
        "Sesenta años encendiendo la luz para que los barcos no se perdieran. Y el barco que importaba llegó por el cielo.",
        "Mi padre juraba que el Ahogado era bueno. Que solo salía cuando algo malo pisaba la orilla. Nadie le creyó. Yo tampoco.",
        "No me mires así, muchacho. Las piernas viejas aguantan más de lo que parece. Lo que no aguanta es otra cosa.",
        "Si vuelves a oír mi voz por una radio... pregúntale algo que solo sepa yo. Mi caramelo favorito. Es de eucalipto. No se lo digas a nadie."
    };
    /** Lia Pardo, la nutria del valle que llego sola a la torre. */
    public static final String[] CHAT_PARDO = {
        "Mis padres cavaron un agujero muy hondo. Me metieron dentro y dijeron «ahora volvemos». Eso fue hace siete días.",
        "Iker me deja dormir en el heno de abajo. Ronca como un oso. Pero me gusta, así sé que sigue ahí.",
        "¿Tú conoces a Pipo? Me han dicho que tiene una piedra brillante. Yo también tengo una. Es más bonita, seguro.",
        "Los pastores no hablan mucho. Uno reza. El otro cuenta las ovejas que ya no tiene.",
        "El abuelo de las gafas olía a río y a hierro. Como cuando te muerdes la lengua."
    };
    /** Clic en Ruma en el capitulo 5: antes de morir, y despues. */
    public static final String[] CHAT_RUMA_5 = {
        "(apenas un susurro) ...¿Pipo? ¿Has traído a Pipo?",
        "(te aprieta un dedo con la zarpa) No te vayas todavía.",
        "(con los ojos medio cerrados) El fuego... alguien tiene que echar un tronco al fuego."
    };
    /** La ventana del deseo (WishScreen): lo que dice Nacar y el deseo que pides. */
    public static final String WISH_QUOTE = "Pide un deseo, hijo de dos mundos. Solo uno. Lo que pidas, las mareas de este mundo lo traerán.";
    public static final String WISH = "Que este mundo vuelva a ser como era. Y que vuelvan todos los que él mató.";
    /** Lo que se le dice al jugador al transformarse: como se pelea (barra de accion y chat). */
    public static final String RAGE_HELP = "(Vuelas con doble salto. Golpéale cuerpo a cuerpo. Tecla del ki (R, se cambia en Controles): "
        + "púlsala, una ráfaga; mantenla y suéltala, una onda. Si te lanza su onda final, contesta con la tuya y aporrea la tecla.)";
    /** Lo que dice el abuelo en pleno combate (story/Duel): al empezar, a 3/4, a la mitad, a 1/4, onda final, si caes, si ganas el choque. */
    public static final String[] DUEL_TAUNTS = {
        "Ven, entonces. Enséñame qué te han dejado mis células.",
        "Pegas como Ruma. Con rabia y sin mirar.",
        "¡Basta! ¡Esta no es tu guerra, forastero!",
        "¿Por qué no te quedas en el suelo? ¡Todos se quedan en el suelo!",
        "¡Si no puedo volver a casa... no volverá nadie!",
        "Quédate en el suelo. Hazme ese favor.",
        "No... No puede ser... ¡Eres más fuerte que yo!"
    };
    public static final String RUMA_GONE = "Ruma no se mueve. Ya no respira. Parece dormida, hecha un ovillo junto a la chimenea apagada.";
    /** Capitulo 3, por cercania: el farol que nadie encendio (camino del barco) y las huellas del reves (camino del faro). */
    public static final String[] ROAD_SIGNS = {
        "En mitad de la nada, un poste con un farol de barco colgado. Está encendido. La mecha es nueva. Alrededor no hay ni una huella.",
        "Huellas de bota que bajan del cabo hacia la orilla. Y vuelven. Pero las que vuelven están del revés: los talones delante."
    };
    /** Pistas del camino hasta Nerea (por cercania): la cinta, las otras huellas y su campamento. */
    public static final String[] TRAIL_SIGNS = {
        "Junto a un tronco quemado hay algo rojo enganchado en la corteza: una cinta de pelo. La de Nerea.",
        "Aquí las huellas de Nerea se mezclan con otras. Más largas. Mucho más largas. Dan vueltas alrededor de las suyas... y luego se alejan.",
        "Entre los cristales violetas, una lona tendida sobre dos troncos. Debajo, alguien encogido junto a un fuego apagado."
    };
    /** Clic en la radio, por grupo de fase: antes, durante la tormenta, despues (la voz que imita) y el mundo destruido. */
    public static final String[][] RADIO_IDLE = {
        {"kzzt... (estática, y muy al fondo una música de acordeón que se pierde)", "...kzzt... previsión: cielos despejados... kzzt..."},
        {"...kzzt... busquen refugio bajo tierra... kzzt...", "...no es agua... repito... kzzt...", "kzzzzzt... (solo ruido, como lluvia dentro de la caja)",
            "...kzzt... no se acerquen a la costa... kzzt..."},
        {"...aquí Radio Faro... aquí Radio Faro... aquí Radio Faro...", "...kzzt... (una respiración, muy cerca del micrófono. Nada más.)",
            "...abre... kzzt... abre la puerta..."},
        {"...kzzt... torre del norte... por el río... kzzt...", "...¿hay alguien ahí? ¿Alguien? kzzt...",
            "...las siluetas se han parado. Todas miran hacia el mismo sitio... kzzt...", "kzzt... (estática. Y debajo, muy bajito, alguien tararea.)"}
    };

    private static final List<Object[]> ROWS = new ArrayList<>();

    private static void row(int ph, int at, int cond, int who, String txt, int act) {
        ROWS.add(new Object[]{ph, at, cond, who, txt, act});
    }

    /** Linea para cualquier decision. */
    private static void b(int ph, int at, int who, String txt, int act) {
        row(ph, at, ANY, who, txt, act);
    }

    /** Solo si le abriste la puerta a Nerea. */
    private static void si(int ph, int at, int who, String txt, int act) {
        row(ph, at, HELPED, who, txt, act);
    }

    /** Solo si le dijiste a Nerea que tu tambien (sois novios). */
    private static void amor(int ph, int at, int who, String txt, int act) {
        row(ph, at, LOVED, who, txt, act);
    }

    /** Solo si le dijiste que no. */
    private static void amigos(int ph, int at, int who, String txt, int act) {
        row(ph, at, FRIENDS, who, txt, act);
    }

    /** Solo si no le abriste. */
    private static void no(int ph, int at, int who, String txt, int act) {
        row(ph, at, REFUSED, who, txt, act);
    }

    static {
        int O = Phase.OMEN, I = Phase.INVITE, H = Phase.INSIDE, S = Phase.STORM, G = Phase.GIRL, S2 = Phase.STORM2,
            A = Phase.AFTER, D = Phase.DAWN, R = Phase.RUINS;
        int E = 0, M = 1, K = 2, N = NARR, Ne = GIRL, Ra = RADIO, V = VOICE;

        // ------------------------------------------------------------------ presagio e invitacion
        b(O, 20, N, "El aire huele a hierro mojado. Los pájaros se han callado de golpe.", TITLE_OMEN);
        b(O, 21, -1, null, FX_OMEN);
        b(O, 220, N, "El cielo tiene un tinte raro, como un moratón que se extiende. Entre la hierba, alguien silba muy agudo...", NONE);

        b(I, 0, E, "¡Por fin! Llevamos toda la tarde silbándote.", NONE);
        b(I, 80, E, "¿No lo notas? El cielo se ha puesto del color de los moratones.", NONE);
        b(I, 180, M, "Viene la Marea. Los bigotes nunca fallan, y hoy no paran de temblar.", NONE);
        b(I, 280, K, "¡Entra con nosotros! ¡Tenemos chimenea y sopa!", NONE);
        b(I, 380, E, "Sígueme. Y agáchate al pasar la puerta, que la hicimos a nuestra medida, no a la tuya.", START_GUIDE);

        // ------------------------------------------------------------------ dentro, antes de la tormenta
        b(H, 0, E, "Ya está. Cierro bien la puerta... Aquí abajo no entra nada.", CLOSE_DOOR);
        b(H, 100, M, "Bienvenido a la madriguera, cielo. Siéntate junto al fuego; el sillón del medio es el más blandito.", NONE);
        b(H, 260, K, "¡Yo soy Pipo! Ella es mamá Ruma, y ese es el abuelo Bigotes. ¡Lleva gafas porque es muy listo!", NONE);
        b(H, 380, E, "Y porque ya no veo un pez a dos palmos, hijo.", NONE);
        b(H, 560, K, "¡Y tenemos radio! La encontró el abuelo en la orilla. ¡A veces habla sola!", NONE);
        b(H, 680, E, "Habla cuando alguien al otro lado habla, Pipo. Que no es lo mismo.", NONE);
        b(H, 900, M, "Voy a echar otro tronco al fuego. Cuando empiece, se oirá arriba como un animal enorme. No te asustes.", CHORE_LOG);
        b(H, 1100, E, "Aquí abajo no hay día ni noche, forastero. Solo el fuego. Ya te acostumbrarás.", NONE);
        b(H, 1300, N, "Arriba, la tierra respira. Algo enorme se acerca.", NONE);
        b(H, 1460, -1, null, NEXT);

        // ------------------------------------------------------------------ la Marea, dia 1 (~17 minutos)
        b(S, 0, N, "Un trueno hace temblar las raíces del techo. La Marea ha llegado.", STORM_ON);
        b(S, 1, -1, null, FX_THUNDER);
        b(S, 2, -1, null, TITLE_DAY1);
        b(S, 100, K, "¡Mamá!", NONE);
        b(S, 180, M, "Shhh, ya, ya. Ven aquí, al lado del fuego. Aquí no llega.", KID_TO_MOM);
        b(S, 700, E, "La última vez que vino la Marea yo era más pequeño que Pipo.", NONE);
        b(S, 860, E, "El cielo se volvió morado y el mundo entero se hundió en ella, como en tinta. Dicen que no es agua. Nadie sabe lo que es.", NONE);
        b(S, 1080, E, "Los que se quedaron fuera... bueno. Por eso las nutrias cavamos hondo.", NONE);
        b(S, 1700, Ra, "kzzt... aquí Radio Faro, frecuencia de emergencia... La marea violeta ha tocado la costa. No es agua. Repito: no es agua. Busquen refugio bajo tierra. No salgan. kzzt...", NONE);
        b(S, 1900, K, "¡La radio ha hablado! ¡Abuelo, la radio ha hablado!", NONE);
        b(S, 2040, E, "Radio Faro. El viejo Anselmo, el del faro, sigue vivo entonces. Bien por él.", NONE);
        // "Toma, cielo..." lo dice al llegar con la sopa (Story.act, GIVE_SOUP)
        b(S, 2700, M, "Espera, cielo, que te sirvo algo caliente de la olla.", GIVE_SOUP);
        b(S, 3500, K, "¿Por qué el fuego hace ruiditos?", NONE);
        b(S, 3640, E, "Porque está contento. Un fuego que crepita es un fuego que cuida de su casa.", NONE);
        b(S, 4500, N, "La lluvia golpea la tierra encima de vosotros, sorda, interminable. Aquí abajo suena como un corazón muy lejano.", NONE);
        b(S, 5300, M, "¿Tienes familia ahí fuera? Seguro que están bien. Seguro que encontraron un agujero.", NONE);
        b(S, 6100, -1, null, FX_THUNDER);
        b(S, 6140, K, "¡Ha temblado todo!", NONE);
        b(S, 6260, E, "Son las raíces del roble viejo. Aguantan. Llevan aguantando cien años.", NONE);
        b(S, 7100, N, "Por la rendija de la puerta de arriba se cuela un resplandor violeta. Luego, nada.", NONE);
        b(S, 7800, K, "Abuelo... ¿la Marea tiene ojos?", NONE);
        b(S, 7940, E, "...Cómete la sopa, Pipo.", NONE);
        b(S, 8800, Ra, "...kzzt... los pueblos del valle no responden. Si tiene un sótano, bájese. Si tiene un agujero, métase dentro. kzzt...", NONE);
        b(S, 9100, M, "Los pueblos del valle... Allí vivían los Pardo. Tenían una nutria pequeñita, de la edad de Pipo.", NONE);
        b(S, 9260, M, "...Seguro que cavaron a tiempo.", NONE);
        b(S, 10200, E, "¿Quieres oír una historia, forastero? Es la única que sé contar sin que me tiemble la voz. Bueno. Casi.", NONE);
        b(S, 10380, E, "En la Marea de mi infancia, mi hermano Nilo salió a buscar a nuestro padre. Nunca volvió.", NONE);
        b(S, 10560, E, "Bueno. Eso no es del todo verdad.", NONE);
        b(S, 10720, E, "La segunda noche, alguien llamó a la puerta con su voz. Mi madre no abrió.", NONE);
        b(S, 10880, K, "¿Y era él?", NONE);
        b(S, 11000, E, "...Llevo sesenta años preguntándomelo, hijo.", NONE);
        b(S, 11900, N, "El fuego chisporrotea. Por un momento, juraríais que algo se mueve dentro de la pared del fondo. Luego, nada.", NONE);
        b(S, 12700, K, "(bostezando) Mamá, ¿puedo dormir en el heno? Huele a río.", NONE);
        b(S, 12860, M, "Duerme, cariño. Yo vigilo el fuego.", KID_HIDE);
        b(S, 13900, N, "Pipo ronca bajito entre el heno. La tormenta no para.", NONE);
        b(S, 14700, E, "Ruma, ¿te acuerdas del mapa de las madrigueras?", NONE);
        b(S, 14860, M, "El de la estantería. El de las cruces.", NONE);
        b(S, 15020, E, "Cada cruz es una familia que dejó de contestar. Después de esta Marea habrá que poner más.", NONE);
        b(S, 15900, Ra, "...informes de luces bajo la superficie del mar. Las ciudades del sur se han quedado a oscuras. Todas a la vez... kzzt...", NONE);
        b(S, 16200, E, "Luces bajo el mar... Mi abuela decía que la Marea no se lleva a la gente. Se la queda mirando hasta que se parece a ella.", NONE);
        b(S, 17200, N, "El trueno más fuerte hasta ahora. Cae tierra del techo.", FX_THUNDER);
        b(S, 17300, M, "¡Pipo!", NONE);
        b(S, 17420, K, "(desde el heno) ¡Estoy bien! ...¿Ya es de día?", KID_RETURN);
        b(S, 17580, E, "Aquí abajo nunca es de día, Pipo. Pero falta poco para el segundo.", NONE);
        b(S, 18500, N, "Pasan las horas. El fuego baja, Ruma le echa leña. La tormenta sigue y sigue.", CHORE_LOG);
        b(S, 19300, M, "La Marea siempre dura dos días. Dos días y dos noches. Ni uno más.", NONE);
        b(S, 19480, E, "Y lo peor es al final de la primera noche. Siempre.", NONE);
        b(S, 20300, N, "Y entonces, entre el rugido, algo distinto. Un sonido que no es de tormenta.", FX_STEPS);
        b(S, 20700, -1, null, NEXT);

        // ------------------------------------------------------------------ la muchacha: tu decides
        b(G, 0, -1, null, GIRL_SPAWN);
        b(G, 20, V, "«¡¿Hay alguien?! ¡Por favor! ¡He visto la luz del farolillo!»", GIRL_KNOCK);
        b(G, 280, K, "¡Es una persona! ¡Una persona de verdad!", NONE);
        b(G, 420, E, "O algo que suena como una persona.", NONE);
        b(G, 600, V, "«¡Me llamo Nerea! ¡Vengo de la costa, la Marea viene detrás de mí! ¡Os lo suplico, abrid!»", GIRL_KNOCK);
        b(G, 800, M, "Abuelo... es una muchacha. Está sola ahí fuera, en la tormenta.", NONE);
        b(G, 960, E, "Sesenta años, Ruma. Sesenta años preguntándome si mi madre hizo bien.", NONE);
        b(G, 1120, E, "No me toca decidirlo a mí otra vez. Forastero... tú decides.", DECIDE);
        b(G, 1600, V, "«¡Por favor! ¡Me arde la piel! ¡Abrid!»", GIRL_KNOCK);
        b(G, 2200, K, "Se le está rompiendo la voz...", NONE);
        b(G, 2800, V, "«¡¿Por qué no abrís?! ¡Sé que estáis ahí!»", GIRL_KNOCK);
        b(G, 3400, N, "Los golpes se vuelven más débiles.", NONE);
        b(G, 3800, -1, null, TIMEOUT);

        // ------------------------------------------------------------------ la Marea, dia 2 (~18 minutos)
        b(S2, 0, -1, null, TITLE_DAY2);
        si(S2, 1, E, "...Está bien. ¡Ruma, la tranca! ¡Rápido!", GIRL_IN);
        si(S2, 240, N, "La puerta de arriba se abre y entra un golpe de viento violeta... y una muchacha empapada que baja los escalones a trompicones.", NONE);
        si(S2, 900, Ne, "Gracias... gracias. Pensé que nadie... Sois nutrias. Nutrias que hablan.", CLOSE_DOOR);
        si(S2, 1060, K, "¡Y tú eres una humana que habla! ¡Qué raro todo!", NONE);
        si(S2, 1260, M, "Ven junto al fuego, cielo, estás helada. Pipo, trae una manta.", BLANKET);
        si(S2, 1700, Ne, "Me llamo Nerea. Vengo del pueblo de la costa. De lo que queda de él.", CLOSE_DOOR);
        si(S2, 1900, E, "¿Qué viste allí, muchacha?", NONE);
        si(S2, 2100, Ne, "El mar se retiró. Muy lejos, como si tomara aire. Y luego volvió... morado.", NONE);
        si(S2, 2320, Ne, "No rompía como una ola. Caminaba. Os juro que caminaba.", NONE);
        si(S2, 2600, N, "Nadie dice nada. Solo crepita el fuego.", NONE);
        si(S2, 3400, Ne, "Mi hermano Iker se quedó en el faro con el viejo de la radio. Me dijo que corriera tierra adentro. Que no mirara atrás.", NONE);
        si(S2, 3600, K, "¡El faro! ¡La radio habla desde el faro!", NONE);
        si(S2, 3760, Ne, "...¿Tenéis radio?", NONE);
        no(S2, 1, E, "...No. Lo siento, muchacha. Lo siento de verdad.", NONE);
        no(S2, 200, V, "«¿Hola? ¡Os he oído! ¡Sé que estáis ahí! ¡Abrid, por favor!»", GIRL_KNOCK);
        no(S2, 500, K, "Abuelo, está llorando...", NONE);
        no(S2, 660, M, "Pipo, ven aquí. Tápate las orejas, cariño.", NONE);
        no(S2, 900, V, "«Por favor... por favor... solo hasta que pase...»", FX_SCRATCH_OUT);
        no(S2, 1300, N, "Un grito. Largo. El viento se lo lleva colina abajo.", GIRL_TAKEN);
        no(S2, 1500, N, "Y después, nada. Solo la tormenta.", NONE);
        no(S2, 1900, E, "(con la voz rota) Igual que mi madre. Igual que hace sesenta años.", NONE);
        no(S2, 2100, M, "Hiciste lo que creías correcto. Todos lo hicimos.", NONE);
        no(S2, 2700, K, "...¿Era una persona de verdad, abuelo?", NONE);
        no(S2, 2880, E, "No lo sé, Pipo. Y eso es lo peor. Que nunca se sabe.", NONE);
        b(S2, 4500, Ra, "Aquí Radio Faro. Segundo día. Desde el faro, la Marea cubre todo hasta el horizonte. Y hay... siluetas. Altas. Caminan dentro de ella. kzzt...", NONE);
        si(S2, 4800, Ne, "Es él. Es el viejo Anselmo. Entonces Iker... Iker tiene que estar con él.", NONE);
        no(S2, 4800, E, "Siluetas. Caminando dentro. Como decía mi abuela.", NONE);
        b(S2, 5700, M, "Voy a hacer pan de bellotas. Cuando las manos están ocupadas, la cabeza no piensa tanto.", BAKE);
        b(S2, 6600, N, "Huele a pan tostado y a leña de abeto. Por un rato, casi se os olvida lo que hay arriba.", SERVE_BREAD);
        si(S2, 7400, K, "Nerea, ¿en la costa hay nutrias?", NONE);
        si(S2, 7560, Ne, "Había. En el puerto. Robaban sardinas a los pescadores y todo el mundo las dejaba.", NONE);
        si(S2, 7760, K, "¡Yo también robaría sardinas!", NONE);
        si(S2, 7860, M, "Pipo.", NONE);
        no(S2, 7400, K, "Abuelo, ¿puedo poner una cruz en el mapa? Por ella.", NONE);
        no(S2, 7600, E, "...Ponla, hijo. Ponla.", MAP_CROSS);
        b(S2, 8600, E, "¿Sabes por qué las puertas de las madrigueras son redondas, forastero?", NONE);
        b(S2, 8780, E, "Porque lo que camina dentro de la Marea es alto. Muy alto. Y no sabe agacharse.", NONE);
        b(S2, 8940, K, "¡Por eso tuviste que agacharte tú para entrar!", NONE);
        b(S2, 9900, N, "Algo roza el techo. Despacio. Como una mano enorme buscando algo a tientas.", FX_STEPS);
        b(S2, 10060, M, "No hagáis ruido.", NONE);
        b(S2, 11000, N, "Nadie se mueve durante mucho rato. Solo el fuego se atreve a hacer ruido.", NONE);
        b(S2, 11800, E, "Ya se ha ido. Tranquilos. Ya se ha ido.", NONE);
        b(S2, 12800, Ra, "...repito: no abran la puerta a nadie que llame después de la segunda noche. No importa quién diga ser. No importa la voz que tenga. kzzt...", NONE);
        si(S2, 13100, Ne, "...Yo llamé antes de la segunda noche. ¿Verdad? ¿Verdad que sí?", NONE);
        si(S2, 13260, M, "Claro que sí, cielo. Tú eres tú. Se te nota en los ojos.", NONE);
        no(S2, 13100, K, "¿Ella llamó antes o después, abuelo?", NONE);
        no(S2, 13260, E, "...Antes, Pipo. Llamó antes.", NONE);
        b(S2, 14300, E, "Mi bisabuela cavó la primera galería con sus propias zarpas, cuando el roble viejo era un brote.", NONE);
        b(S2, 14480, E, "Decía que las raíces escuchan. Que si les hablas bajito, aguantan más.", NONE);
        b(S2, 14660, K, "(susurrando al techo) Aguantad, raíces. Por favor.", NONE);
        si(S2, 15700, N, "Pipo se ha quedado dormido con la cabeza en el regazo de Nerea. Ella no se atreve a moverse.", KID_LAP);
        no(S2, 15700, N, "Pipo se ha quedado dormido agarrado a la zarpa del abuelo. El abuelo mira la puerta. No parpadea.", KID_ELDER);
        b(S2, 16700, M, "La segunda noche ya está aquí. Se nota en el aire. Pesa más.", NONE);
        b(S2, 17600, N, "Un trueno. Otro. Otro más. La tierra entera tiembla.", FX_THUNDER);
        b(S2, 17720, -1, null, FX_THUNDER);
        b(S2, 17880, -1, null, FX_THUNDER);
        b(S2, 18100, E, "Es el final. Siempre ruge así antes de irse. Agarraos a algo.", NONE);
        b(S2, 19100, N, "La tormenta se aleja, rugiendo cada vez más bajo...", NONE);
        b(S2, 19900, -1, null, STORM_OFF);
        b(S2, 19901, -1, null, NEXT);

        // ------------------------------------------------------------------ despues: el silencio y lo que imita
        b(A, 0, N, "Silencio. Un silencio espeso, como de algodón.", NONE);
        b(A, 200, K, "¿Ya se fue?", NONE);
        b(A, 320, M, "Creo que sí, cariño...", NONE);
        b(A, 700, -1, null, FX_STEPS);
        b(A, 740, N, "Pasos. Encima del techo. Lentos. Pesados.", NONE);
        b(A, 900, E, "No hagáis ruido.", NONE);
        b(A, 1000, K, "(susurrando) Abuelo, eso no es un ciervo...", KID_HIDE);
        b(A, 1200, E, "Los ciervos no caminan sobre dos patas.", NONE);
        b(A, 1600, -1, null, FX_STEPS);
        b(A, 1900, N, "Toc. Toc. Toc. Alguien llama a la puerta del salón. A esta. La de dentro.", FX_KNOCK);
        b(A, 2050, M, "Nadie abre. Nadie. ¿Me oís? Nadie.", NONE);
        si(A, 2400, V, "«¿Nerea? Nerea, soy Iker. Te he encontrado. Abre, que hace frío.»", FX_MIMIC);
        si(A, 2560, Ne, "¡Iker! ¡Es Iker! ¡Abrid, es mi hermano!", NONE);
        si(A, 2680, E, "¡Muchacha, no! ¡Quieta!", NONE);
        si(A, 2800, N, "Nerea corre hacia la puerta. Ruma la sujeta del brazo con las dos zarpas.", GIRL_RUSH);
        si(A, 2960, M, "Escúchalo bien, cielo. Escúchalo bien. ¿Así habla tu hermano?", NONE);
        si(A, 3140, V, "«Nerea. Nerea. Nerea. Abre. Abre. Abre.»", FX_MIMIC);
        si(A, 3340, Ne, "(en un susurro) ...Iker nunca me llama Nerea. Me llama Nere.", NONE);
        no(A, 2400, V, "«¿Hola? ¡Os he oído! ¡Sé que estáis ahí! ¡Abrid, por favor!»", FX_MIMIC);
        no(A, 2600, K, "...¡Es la muchacha! ¡Ha vuelto!", NONE);
        no(A, 2760, E, "No, Pipo. Escúchala bien. Dice lo mismo. Exactamente lo mismo. Palabra por palabra.", NONE);
        no(A, 2960, V, "«Abrid, por favor. Abrid, por favor. Abrid, por favor.»", FX_MIMIC);
        no(A, 3200, M, "La Marea deja cosas atrás. Cosas que imitan. Y ella... ella le ha dado una voz nueva.", NONE);
        b(A, 3600, N, "Arañazos en la madera. Largos. Despacio.", FX_SCRATCH);
        b(A, 3800, -1, null, FX_KNOCK);
        b(A, 3950, M, "La puerta es de abeto viejo con tres capas de barro. Aguantará.", NONE);
        b(A, 4300, Ra, "...kzzt... aquí Radio Faro. Aquí Radio Faro. Aquí Radio Faro. Aquí Radio Faro. Aquí Ra—", NONE);
        b(A, 4500, E, "...Esa no es la voz de Anselmo. Esa no es su voz.", NONE);
        b(A, 4700, N, "Los pasos se alejan... colina arriba... hasta que ya no se oyen.", FX_STEPS_AWAY);
        b(A, 5100, E, "Esperaremos a que amanezca. Esas cosas nunca se quedan cuando sale el sol.", NONE);
        b(A, 5400, -1, null, NEXT);

        // ------------------------------------------------------------------ amanecer gris
        b(D, 0, N, "Pasan las horas junto al fuego. Nadie duerme.", MORNING);
        b(D, 120, -1, null, RAVAGE);
        b(D, 140, -1, null, FX_RUMBLE);
        b(D, 200, N, "Un rugido sordo, muy hondo, recorre la tierra. Las raíces del techo gimen. Luego, calma.", NONE);
        b(D, 600, N, "Por la rendija de la puerta de arriba entra, al fin, luz. Pero no es dorada. Es gris.", NONE);
        b(D, 800, E, "Ya está. Ya se ha ido del todo.", OPEN_DOOR);
        b(D, 801, -1, null, KID_RETURN);
        b(D, 960, K, "¡Hemos sobrevivido a la Marea! ¡Y tú también!", NONE);
        si(D, 1120, Ne, "Tengo que ver qué queda. Tengo que saber si se puede llegar al faro.", NONE);
        b(D, 1320, E, "Sal tú primero, forastero. Yo... no sé si quiero verlo.", NONE);
        // (sigue en RUINS cuando el jugador sale)

        // ------------------------------------------------------------------ fuera: lo que dejo la Marea
        b(R, 0, -1, null, TITLE_RUINS);
        b(R, 1, -1, null, OTTERS_OUT);
        b(R, 100, N, "Donde había hierba, hay tierra quemada. Donde había árboles, solo quedan troncos negros. El cielo es del color de la ceniza.", NONE);
        b(R, 400, N, "Aquí y allá brotan cristales violetas del suelo, como si la Marea hubiera echado raíces.", NONE);
        b(R, 800, K, "...¿Dónde está el bosque, abuelo?", NONE);
        b(R, 960, E, "Se lo ha llevado, Pipo. Como la otra vez. Como siempre.", NONE);
        b(R, 1200, M, "Las madrigueras aguantaron. Eso es lo que importa. Lo de abajo aguanta.", NONE);
        si(R, 1500, Ne, "El faro... desde aquí no se ve el faro.", NONE);
        si(R, 1700, E, "Toma, muchacha. El mapa de las madrigueras. Las que no tienen cruz... quizá te abran.", GIVE_MAP);
        si(R, 1900, Ne, "Gracias. A todos. A ti también. Me abriste cuando nadie lo habría hecho.", NONE);
        si(R, 2100, Ne, "Si Iker está vivo, está en la torre del norte. Y voy a encontrarlo.", GIRL_LEAVE);
        no(R, 1500, N, "Junto a la puerta, medio enterrado en el barro, hay algo. Un trozo de papel empapado.", NOTE_DROP);
        no(R, 1800, K, "Es... es de ella, ¿verdad?", NONE);
        no(R, 2000, E, "Léelo tú, forastero. Yo no puedo.", NONE);
        b(R, 2700, Ra, "...kzzt... si alguien escucha esto: la torre del norte sigue en pie. Hay supervivientes. Vengan por el río, nunca por los caminos. Y no abran a... kzzt...", NONE);
        b(R, 3000, K, "¡La torre del norte! ¡Abuelo, hay gente!", NONE);
        b(R, 3160, E, "Hay gente. O hay algo que quiere que creamos que hay gente.", NONE);
        b(R, 3360, M, "Sea lo que sea, hoy no. Hoy, sopa. Mañana, ya veremos.", NONE);
        b(R, 3600, E, "La Marea no se ha ido, forastero. Se ha quedado mirando. Pero tú y yo seguimos aquí. Algo es algo.", NONE);
        b(R, 3900, -1, null, TITLE_END);
        b(R, 3901, -1, null, NEXT);

        // ================================================================== CAPITULO 2: la torre del norte (si la ayudaste)
        int Dn = Phase.DONE, Tr = Phase.TRAIL, Es = Phase.ESCORT, To = Phase.TOWER, Ik = IKER;
        si(Dn, 500, K, "Abuelo... ¿y si Nerea no llega a la torre?", NONE);
        si(Dn, 680, E, "Ese mapa es viejo, Pipo. Hay barrancos que no salen en él. Y cosas que caminan que tampoco.", NONE);
        si(Dn, 900, M, "Forastero... tú le abriste la puerta. Eso te hace un poco responsable de ella. Ve tras ella, cielo.", NONE);
        si(Dn, 1080, K, "¡Toma! Mi piedra brillante. Para que te dé suerte. ¡Pero luego me la devuelves!", GIVE_STONE);
        si(Dn, 1260, E, "Ve hacia el norte y sigue sus huellas mientras el viento no las borre. Y si oyes a alguien llamarte por tu nombre... no contestes.", NONE);
        si(Dn, 1261, -1, null, NEXT);

        // ---- las huellas (las pistas y el campamento salen por cercania: Story.triggerSystem)
        b(Tr, 0, -1, null, TITLE_CH2);
        b(Tr, 1, -1, null, TRAIL_START);
        b(Tr, 160, N, "Las huellas de Nerea se adentran en la ceniza, hacia el norte. Pasos cortos, desiguales. Cojea.", NONE);
        b(Tr, 1400, N, "El viento silba entre los troncos quemados. Muy a lo lejos, algo contesta con el mismo silbido. Un segundo tarde.", NONE);

        // ---- la encuentras (empieza al llegar a su lado)
        b(Es, 0, Ne, "¡¿Quién anda ahí?! ...Ah. Eres tú. Eres tú de verdad.", NONE);
        b(Es, 180, Ne, "Me torcí el tobillo bajando un barranco. Llevo aquí desde ayer.", NONE);
        b(Es, 360, Ne, "Algo dio vueltas alrededor del fuego toda la noche. No se acercaba. Solo... daba vueltas. Y respiraba como respiro yo.", NONE);
        b(Es, 600, Ne, "¿Has venido a buscarme? ¿Tú? ¿Hasta aquí?", NONE);
        b(Es, 780, N, "Le vendas el tobillo con una tira de tela. Ella aprieta los dientes y no se queja.", BANDAGE);
        b(Es, 980, Ne, "Puedo andar. Despacio, pero puedo.", NONE);
        b(Es, 1120, Ne, "La torre está más al norte, pasando el río seco. Si Iker está vivo, está allí. Vamos. Tú delante.", FOLLOW_ON);
        b(Es, 2200, Ne, "Iker me enseñó a nadar en el puerto. Me tiraba al agua y gritaba «¡patalea, Nere, patalea!». Le odiaba.", NONE);
        b(Es, 2400, Ne, "...Le echo tanto de menos que me duele aquí, en el pecho.", NONE);
        b(Es, 3600, N, "El viento trae olor a sal. Imposible, tan lejos del mar.", NONE);
        b(Es, 4800, Ne, "¿Oyes eso? ...No. Nada. Sigue andando. Sigue andando.", NONE);
        b(Es, 6400, Ne, "Si Iker no está... no me dejes sola esta noche, ¿vale?", NONE);

        // ---- la torre (empieza al llegar con ella)
        b(To, 0, N, "La torre es de piedra vieja, más vieja que el pueblo. La puerta de hierro está cerrada por dentro. Alguien ha dibujado en ella una nutria con tiza.", NONE);
        b(To, 1, -1, null, GIRL_TO_DOOR);
        b(To, 300, Ne, "¡Iker! ¡IKER! ¡Soy yo! ¡Soy Nere!", TOWER_KNOCK);
        b(To, 560, V, "«...¿Nere?»", NONE);
        b(To, 760, V, "«Si eres Nere de verdad... ¿cómo me llamaba la abuela cuando rompía algo?»", NONE);
        b(To, 1000, Ne, "(riendo y llorando a la vez) ¡Desastre con patas! ¡Te llamaba desastre con patas!", NONE);
        b(To, 1220, N, "Silencio. Luego, el chirrido de una tranca. La puerta de hierro se abre.", TOWER_OPEN);
        b(To, 1300, Ik, "Nere...", REUNION);
        b(To, 1480, N, "Nerea se le echa al cuello. Él la abraza tan fuerte que la levanta del suelo. Ninguno de los dos dice nada en un buen rato.", NONE);
        b(To, 1900, Ik, "Anselmo me dijo que si sobrevivías vendrías aquí. Que la radio te guiaría.", NONE);
        b(To, 2100, Ne, "¿Y Anselmo? ¿Dónde está?", NONE);
        b(To, 2280, Ik, "Se quedó en el faro. Dijo que alguien tenía que seguir hablando por la radio, para que la gente supiera adónde ir.", NONE);
        b(To, 2500, Ik, "Hace dos noches la radio siguió hablando con su voz. Pero cuando yo le llamaba... ya no contestaba.", NONE);
        b(To, 2800, Ik, "Tú eres el de la madriguera, ¿no? Nere es la mayor de los dos, pero siempre ha sido la que se mete en líos. Gracias por traérmela.", NONE);
        b(To, 3080, Ne, "Me abriste la puerta. Y luego viniste a buscarme. No sé cómo se paga eso.", NONE);
        b(To, 3300, Ik, "Aquí hay sitio. Somos cuatro: dos pastores del valle y una nutria pequeña que llegó sola. Dice que se apellida Pardo. Han bajado al río a por agua.", NONE);
        b(To, 3700, Ra, "...kzzt... aquí Radio Faro... aquí Radio Faro... Nere... Nere, abre... kzzt...", NONE);
        b(To, 3900, Ik, "Lleva así desde ayer. Dice nombres. Nombres de gente que está aquí dentro.", NONE);
        b(To, 4100, Ne, "(en un susurro) Iker... nadie me llama Nere por la radio. Nadie más que tú.", NONE);
        b(To, 4400, N, "Fuera, muy lejos, hacia la costa, una luz se enciende y se apaga. Se enciende y se apaga. Como un faro.", NONE);
        b(To, 4700, -1, null, TITLE_END2);
        b(To, 4701, -1, null, NEXT);

        // ================================================================== CAPITULO 3: el faro
        int E2 = Phase.END2, Ro = Phase.ROAD, He = Phase.HEART, Co = Phase.COAST, Fa = Phase.FARO, An = ANSELMO;
        b(E2, 400, N, "Esa noche, en la torre, nadie duerme del todo. La radio sigue diciendo «Nere» muy bajito, cada vez más despacio.", NONE);
        b(E2, 700, Ne, "No puedo quedarme aquí sentada escuchando eso. Si Anselmo sigue vivo, está en el faro. Y si no lo está... necesito saberlo.", NONE);
        b(E2, 950, Ik, "Nere, no. El faro está en la costa. Nadie que haya bajado a la costa ha vuelto.", NONE);
        b(E2, 1150, Ne, "Por eso no voy a ir sola. (te mira) ...¿Vienes conmigo?", NONE);
        b(E2, 1380, Ik, "...Vale. Yo me quedo: los pastores y la nutria Pardo no pueden quedarse solos. Tú cuídamela, ¿eh? Es lo único que tengo.", NONE);
        b(E2, 1600, Ik, "Seguid el viento salado, hacia el nordeste. Y si veis una luz que no debería estar encendida... no os acerquéis.", NONE);
        b(E2, 1601, -1, null, NEXT);

        // ---- el camino (el farol y el barco varado salen por cercania: Story.roadTrigger)
        b(Ro, 0, -1, null, TITLE_CH3);
        b(Ro, 1, -1, null, ROAD_START);
        b(Ro, 200, N, "Salís de la torre con la primera luz. El viento ya no huele a ceniza: huele a sal y a algas podridas.", NONE);
        b(Ro, 900, Ne, "Anselmo nos daba caramelos de eucalipto cuando éramos pequeños. Decía que el faro era su barco, solo que no se movía.", NONE);
        b(Ro, 2000, Ne, "¿Te digo una tontería? Me gusta andar contigo. Aunque sea por aquí.", NONE);
        b(Ro, 3400, Ne, "¿Oyes el mar? ...Yo tampoco. Ya deberíamos oírlo.", NONE);

        // ---- el barco varado: la confesion (empieza al llegar los dos)
        b(He, 0, N, "Un barco de pesca volcado en mitad de la ceniza, a kilómetros del mar. En el casco, alguien ha escrito con tiza: «NO MIRÉIS ATRÁS».", GIRL_STOP);
        b(He, 260, Ne, "Espera. Para un momento. Necesito decirte una cosa antes de llegar... por si luego no puedo.", NONE);
        b(He, 520, Ne, "Desde que nos fuimos del puerto siempre he sido yo la que cuida de Iker. La que aguanta. Nunca he tenido a nadie que me cuidara a mí.", NONE);
        b(He, 800, Ne, "Hace tanto tiempo que no tenía pareja... ni a nadie con quien hablar de mi vida, o con quien sentirme protegida. Y contigo sí.", NONE);
        b(He, 1060, Ne, "Me abriste la puerta en mitad de la Marea. Viniste a buscarme. Me escuchas. Y creo... creo que me estoy sintiendo atraída por ti.", NONE);
        b(He, 1180, -1, null, LOVE_ASK); // el guion se para hasta que respondes en la ventana
        amor(He, 1240, N, "Das un paso hacia ella. Nerea contiene el aliento.", KISS);
        amor(He, 1330, N, "Le apartas un mechón de pelo de la cara y la besas en los labios. Ella te devuelve el beso, despacio, como si el mundo no se hubiera acabado.", NONE);
        amor(He, 1620, Ne, "(sonriendo, con la frente apoyada en la tuya) ...Vale. Entonces... ¿somos novios?", TITLE_COUPLE);
        amor(He, 1880, Ne, "Iker se va a reír de mí durante un año entero. Me da igual.", NONE);
        amigos(He, 1240, Ne, "...Vale. Vale, no pasa nada. Gracias por ser sincero conmigo.", NONE);
        amigos(He, 1500, Ne, "Olvídalo, ¿sí? Sigues siendo la persona en la que más confío de este mundo roto. Vamos.", NONE);
        b(He, 2149, -1, null, CHALK);
        b(He, 2150, N, "Al irte miras atrás sin querer. En el casco, debajo de la frase de tiza, ahora hay otra, con la misma letra: «YA ES TARDE».", FX_OMEN);
        b(He, 2300, -1, null, FOLLOW_ON);
        b(He, 2301, -1, null, NEXT);

        // ---- hasta el faro (las huellas del reves y la llegada: Story.coastTrigger)
        amor(Co, 300, Ne, "(te coge de la mano) No me sueltes, ¿vale? Ahora tengo una excusa.", NONE);
        amigos(Co, 300, Ne, "Gracias por no salir corriendo. De verdad.", NONE);
        b(Co, 1200, N, "El suelo se vuelve arena. Conchas vacías. Una red de pesca colgada de un árbol quemado, a la altura de un hombre.", NONE);
        amor(Co, 2400, Ne, "Cuando todo esto pase te llevo al bar de la señora Pili, en el puerto. Tiene las peores croquetas del mundo y me encantan.", NONE);
        amigos(Co, 2400, Ne, "Cuando todo esto pase te invito a croquetas en el puerto. Son malísimas. Te van a encantar.", NONE);
        b(Co, 3600, Ne, "Ahí. ¿La ves? La luz del faro. Gira. ...Es de día y gira.", NONE);

        // ---- el faro (empieza al llegar)
        b(Fa, 0, N, "El faro sigue en pie sobre el cabo, rayado de rojo y blanco. Pero el mar se ha apartado de él: alrededor del cabo hay un anillo de arena gris, barcas varadas y un muelle que termina en el aire. Más allá, el agua espera, lisa como un cristal. Ni una ola.", NONE);
        b(Fa, 1, -1, null, GIRL_TO_FARO);
        b(Fa, 300, Ne, "El mar... se ha echado atrás. No suena. No se mueve. Es como si le diera miedo acercarse al faro.", NONE);
        b(Fa, 560, N, "Arriba, en la linterna, la luz gira aunque es de día. La puerta del faro está entreabierta.", NONE);
        b(Fa, 800, Ne, "¡Anselmo! ¡ANSELMO! ¡Soy Nerea! ¡La hermana de Iker!", NONE);
        b(Fa, 1000, N, "Nada. Y luego, pasos en la escalera de caracol. Bajan despacio. Muy despacio.", ANSELMO_DOWN);
        b(Fa, 1700, An, "...Nerea. La de los Arrieta. Mírate. Creía que la Marea se os había llevado a todos.", NONE);
        b(Fa, 1900, Ne, "Iker está vivo, en la torre del norte. Y la radio... la radio habla con tu voz, Anselmo. Dice nombres.", NONE);
        b(Fa, 2150, An, "Lo sé. La oigo desde ahí arriba, todas las noches. Pero yo no he tocado el micrófono desde que el mar se apartó.", NONE);
        b(Fa, 2400, An, "Corté el cable con mis propias manos. Y la radio siguió hablando. Con mi voz. Mejor que yo.", NONE);
        b(Fa, 2650, An, "Esa cosa aprende, muchacha. Escucha por las radios, por todas. Aprendió mi voz igual que está aprendiendo la vuestra.", NONE);
        amor(Fa, 2900, An, "(mira vuestras manos, juntas) ...Vaya. Al menos algo bueno ha traído esta Marea.", NONE);
        amor(Fa, 3060, Ne, "(colorada hasta las orejas) Calla, Anselmo.", NONE);
        amigos(Fa, 2900, An, "Y tú, forastero. Tú eres el de la madriguera. La radio también dice tu nombre, ¿lo sabías?", NONE);
        b(Fa, 3300, An, "Pasad dentro, a la casa. He puesto la mesa.", NONE);
        b(Fa, 3480, Ne, "¿La mesa? ¿Cómo sabías que veníamos?", NONE);
        b(Fa, 3680, An, "Os vi llegar desde arriba. A los tres.", NONE);
        b(Fa, 3880, Ne, "(en un susurro) ...¿A los tres?", NONE);
        b(Fa, 4100, N, "Miras atrás, hacia la arena que dejó el mar al apartarse. En ella hay tres hileras de huellas. La de Nerea, la tuya... y otra, más larga, que se detiene justo detrás de ti.", FX_OMEN);
        b(Fa, 4400, N, "Arriba, con un chasquido seco, la luz del faro se apaga.", LAMP_OFF);
        b(Fa, 4600, An, "...Eso no lo he hecho yo.", NONE);
        b(Fa, 4900, -1, null, TITLE_END3);
        b(Fa, 4901, -1, null, NEXT);

        // ================================================================== CAPITULO 4: lo que el mar escondia
        int E3 = Phase.END3, Me = Phase.MESA, Al = Phase.ALZA, E4 = Phase.END4;
        b(E3, 300, -1, null, TITLE_CH4);
        b(E3, 420, N, "Nadie vuelve a encender la luz. Anselmo cierra la puerta del faro con dos vueltas de llave, aunque ninguno de los tres cree que sirva de algo.", NONE);
        b(E3, 700, An, "A la casa. La sopa se enfría igual con fin del mundo que sin él.", TO_TABLE);
        amor(E3, 1000, Ne, "(te tira de la mano) Vamos. No quiero quedarme aquí fuera ni un minuto más.", NONE);
        amigos(E3, 1000, Ne, "Vamos dentro. No quiero quedarme aquí fuera ni un minuto más.", NONE);
        // (la cena empieza cuando entras en la casa: Story.triggerSystem)

        // ---- la cena
        b(Me, 0, N, "La casa del farero huele a leña húmeda y a eucalipto. Hay tres platos en la mesa. Los tres humean, aunque Anselmo no ha bajado de la linterna en todo el día.", NONE);
        b(Me, 300, An, "Comed. Es caldo de lapas. Lo único que el mar dejó en las rocas al apartarse.", NONE);
        b(Me, 560, Ne, "Anselmo... el cuaderno del atril. Lo de hoy ya estaba escrito. Con tu letra.", NONE);
        b(Me, 820, An, "Con mi letra, sí.", NONE);
        b(Me, 960, An, "No me acuerdo de haberlo escrito. Cada mañana hay una página más. Yo solo la leo, como vosotros.", NONE);
        b(Me, 1240, N, "Fuera, el viento ha parado del todo. No se oye nada. Ni siquiera la ceniza al caer.", NONE);
        b(Me, 1440, An, "El mar no se ha retirado por miedo, ¿sabéis? Se ha apartado. Como se aparta la gente en el puerto cuando algo va a salir del agua.", NONE);
        b(Me, 1700, Ne, "¿Y qué sale del agua?", NONE);
        b(Me, 1880, N, "Anselmo no contesta. Se queda mirando la vela.", NONE);
        b(Me, 2060, An, "Hace tres noches subió alguien a la linterna. Una nutria vieja, con una bufanda verde. Estuvo una hora mirando el mar, quieta. Luego bajó y se fue sin decir nada.", NONE);
        b(Me, 2360, Ne, "¿Una nutria? ¿Aquí? Las madrigueras están a días de camino...", NONE);
        amor(Me, 2520, N, "Nerea te busca la mano por debajo de la mesa y no la suelta.", NONE);
        b(Me, 2700, N, "La llama de la vela se tumba hacia el norte, hacia el mar. No hay corriente. Es como si algo, fuera, respirara hacia dentro.", FX_RATTLE);
        b(Me, 2900, -1, null, QUAKE);
        b(Me, 2920, N, "Primero tintinean los platos. Luego toda la casa. De la arena que dejó el mar sube un ruido muy hondo, como un casco de barco arrastrándose sobre piedra.", NONE);
        b(Me, 3120, An, "Eso no es el faro.", NONE);
        b(Me, 3260, An, "Abajo, a la arena. Desde el cabo no se ve el fondo. Y no os separéis.", NONE);
        b(Me, 3400, -1, null, NEXT);

        // ---- la cinematica (Cine.java: los ticks de aqui van al compas de la camara)
        b(Al, 0, -1, null, CINE);
        b(Al, 40, N, "Bajáis corriendo a la arena. Entre el cabo y el agua, el fondo que el mar dejó al descubierto se ha hundido en una sima redonda. Dentro hay agua. Negra. Hierve sin calor.", NONE);
        b(Al, 290, N, "Es un hombre. O lo fue. Lleva el mar encima: percebes, jirones de red, una cadena de ancla enrollada en el brazo.", NONE);
        b(Al, 430, An, "(en voz baja) El Ahogado. Mi padre juraba que lo había visto, de niño, en la otra Marea. Nadie le creyó.", NONE);
        b(Al, 540, N, "En lo alto del faro apagado, junto al pararrayos, hay alguien de pie.", NONE);
        b(Al, 595, N, "El bigote en abanico. La bufanda verde. Las gafas de su padre, dobladas con cuidado. Es el abuelo Bigotes.", NONE);
        b(Al, 780, N, "Donde antes estaba la luz del faro, ahora brilla otra.", NONE);
        b(Al, 1120, N, "El agua de la sima se cierra sobre él. Sube vapor. Luego, nada.", NONE);
        b(Al, 1215, N, "El abuelo os mira. Primero a ti. Luego a Nerea. Luego a Anselmo. Uno a uno, despacio, como quien cuenta.", NONE);
        b(Al, Cine.T_LAUNCH, -1, null, ROOF);
        b(Al, Cine.LEN + 20, -1, null, NEXT);

        // ---- despues
        b(E4, 80, Ne, "Ese... ese era el abuelo. El de tu madriguera.", NONE);
        b(E4, 300, An, "Las nutrias viejas no vuelan, muchacho.", NONE);
        b(E4, 520, Ne, "Nos ha mirado como si no nos conociera.", NONE);
        b(E4, 740, An, "No. Nos ha mirado como quien cuenta cuántos quedan.", NONE);
        b(E4, 1000, N, "De la sima suben burbujas. Despacio. Grandes. Una cada vez, como una respiración.", NONE);
        b(E4, 1260, Ra, "...kzzt... aquí Radio Faro... Bigotes... Bigotes, ¿los has encontrado ya?... kzzt...", NONE);
        b(E4, 1480, Ne, "(en un susurro) ...¿Encontrado a quién?", NONE);
        b(E4, 1700, -1, null, TITLE_END4);

        // ================================================================== CAPITULO 5: el descubrimiento
        int Po = Phase.POD, Cn = Phase.COUNCIL, Ns = Phase.NEST, E5 = Phase.END5, Li = PARDO, Pd = POD;
        b(E4, 2000, -1, null, TITLE_CH5);
        b(E4, 2200, N, "Nadie se mueve de la arena. Arriba, el faro sin techo humea como una vela recién apagada.", NONE);
        b(E4, SPIT_AT, N, "La sima respira una vez más. Una burbuja enorme revienta en la superficie... y el agua escupe algo.", POD_SPIT);
        b(E4, SPIT_AT + 220, N, "Rueda por la arena, humeando, y se queda medio enterrado en el borde del pozo. Es redondo. Es blanco. Y no es una piedra.", NONE);
        b(E4, 2960, Ne, "¿Qué es eso? ...¿Eso estaba ahí abajo, con esa cosa?", NONE);
        b(E4, 3180, An, "Vamos a verlo. Despacio. Y si os digo que corráis, corréis. Sin mirar atrás.", FOLLOW_ON);
        // (la capsula empieza al llegar a su lado: Story.triggerSystem)

        // ---- la capsula: habla con la voz de Anselmo (POD = la capsula)
        b(Po, 0, N, "De cerca es más grande de lo que parecía: una esfera de metal blanco, chamuscada por un lado, medio enterrada en la arena. "
            + "La escotilla, con su ventanilla violeta, está arrancada y tirada a un par de pasos. Dentro solo cabe una nutria.", AT_POD);
        b(Po, 320, An, "Esto no lo ha hecho nadie de aquí. Ni de ningún sitio que yo conozca. Y he visto muchos barcos, muchacho.", NONE);
        b(Po, 580, Ne, "Mira el asiento. Está gastado, con la forma de alguien. Alguien se ha sentado aquí muchas veces... durante años.", NONE);
        b(Po, 860, N, "Te asomas a la escotilla. En cuanto metes la cabeza, el panel del fondo se enciende solo, violeta, y la esfera entera vibra como un gato que ronronea.", POD_ON);
        b(Po, 1100, N, "Algo te quema en el bolsillo: la piedra brillante de Pipo. Late despacio, al mismo ritmo que el panel.", NONE);
        b(Po, 1340, Pd, "...registro de a bordo. Hablaré con una voz de este mundo. No tengo otra.", NONE);
        b(Po, 1560, An, "(muy pálido) ...Esa es mi voz.", NONE);
        b(Po, 1800, Pd, "Origen: Lutra, cuarto mundo del sol rojo. Carga: una cría de la casta guerrera del agua, con células saiyajin injertadas.", NONE);
        b(Po, 2060, Ne, "¿Una cría? ¿Saiyajin...? ¿Qué es eso?", NONE);
        b(Po, 2240, Pd, "Las células saiyajin hacen fuerte a quien las lleva. Más fuerte cuanto más sufre. Más fuerte cuanto más odia. Y se heredan.", NONE);
        b(Po, 2520, Pd, "Costumbre de Lutra: las crías caen en un mundo con agua, crecen allí... y cuando son fuertes, lo abren.", NONE);
        b(Po, 2760, N, "Nadie dice nada. Abrir un mundo. La voz de Anselmo lo dice como quien dice abrir una lata de sardinas.", NONE);
        b(Po, 3000, Pd, "Primera Marea: llegada, hace sesenta y tres vueltas al sol de aquí. Una familia de nutrias recogió a la cría en la orilla "
            + "y le puso un nombre de este mundo: Bigotes.", NONE);
        b(Po, 3300, N, "Recuerdas al abuelo junto al fuego: su madre no le abrió la puerta a su hermano Nilo, la segunda noche de la otra Marea. "
            + "Pero a una cría que lloraba en la orilla... a esa sí le abrió.", NONE);
        b(Po, 3600, Pd, "Guardián del mar de este mundo: despierto. Neutralizado anoche por el piloto. Ya nada se interpone.", NONE);
        b(Po, 3860, An, "El Ahogado... no venía a por nosotros. Venía a por él. Y nosotros ahí abajo, mirando, como si nos estuviera salvando.", NONE);
        b(Po, 4100, Ne, "El mar no se apartó por miedo. Se apartó para dejar salir a su guardián.", NONE);
        b(Po, 4340, Pd, "Segunda Marea: en curso. Cuando este mundo se abra del todo, el camino de vuelta a Lutra quedará libre.", NONE);
        b(Po, 4600, Ne, "La Marea, los pueblos del valle, las ciudades a oscuras... ¿Todo eso es él?", NONE);
        b(Po, 4780, An, "Todo eso es él.", NONE);
        b(Po, 5000, Pd, "Pregunta pendiente al piloto: ¿los has encontrado ya? ...Respuesta recibida anoche: «Todos menos uno».", NONE);
        b(Po, 5220, N, "El panel parpadea y se apaga. La esfera deja de vibrar. La piedra de tu bolsillo se enfría poco a poco.", POD_OFF);
        b(Po, 5480, Ne, "Todos menos uno... ¿Uno de quiénes? ¿De qué está hablando?", NONE);
        b(Po, 5720, An, "No lo sé. Pero en la torre del norte hay una nutria que llegó sola del valle, la pequeña de los Pardo. "
            + "Si alguien vio al abuelo antes de la Marea, es ella.", NONE);
        b(Po, 6000, Ne, "Y en la torre está Iker. (se le quiebra la voz) Si Bigotes está contando cuántos quedamos... Iker está en la cuenta.", NONE);
        amor(Po, 6220, Ne, "(te aprieta la mano tan fuerte que duele) A la torre. Ahora. Contigo.", FOLLOW_ON);
        amigos(Po, 6220, Ne, "A la torre. Ahora. ...Vienes, ¿verdad?", FOLLOW_ON);
        b(Po, 6420, An, "Andando. Las piernas viejas van mejor si no se paran.", NONE);
        // el camino (la torre se levanta si hace falta y la escena empieza al llegar: Story.podTrigger)
        b(Po, 7000, N, "Por el camino nadie habla mucho. Anselmo se para de vez en cuando a recuperar el aliento y mira al cielo. Siempre al cielo.", NONE);
        b(Po, 7600, Ne, "Aquella noche, en la madriguera, el abuelo nos explicó por qué las puertas son redondas: porque lo que camina dentro de la Marea es alto, y no sabe agacharse.", NONE);
        b(Po, 7820, Ne, "Lo sabía tan bien... porque estaba hablando de sí mismo.", NONE);
        b(Po, 8800, An, "Esa torre la levantaron los abuelos de nuestros abuelos para ver venir a los barcos malos. Nunca se les ocurrió mirar hacia arriba.", NONE);

        // ---- la torre (empieza al llegar los tres)
        b(Cn, 0, N, "La torre sigue en pie. En la puerta de hierro, junto a la nutria de tiza, alguien ha dibujado otra cosa: un círculo con una cruz dentro.", AT_TOWER);
        b(Cn, 260, Ik, "¡Nere! ...¿Y ese es Anselmo? ¡Estás vivo, viejo cabezota!", NONE);
        b(Cn, 460, An, "Más o menos, chaval. Más o menos.", NONE);
        b(Cn, 700, Ne, "Iker, siéntate. Tienes que oír esto. El abuelo de la madriguera... no es de aquí. Vino del cielo, de cría, en una bola de metal. "
            + "Y la Marea es cosa suya.", NONE);
        b(Cn, 960, Ik, "...¿La nutria vieja? ¿La de las gafas y la bufanda verde? Nere, eso no tiene ningún...", NONE);
        b(Cn, 1140, Li, "Yo le vi.", NONE);
        b(Cn, 1300, N, "Junto al fuego, una nutria pequeña os mira con los ojos muy abiertos. Lleva una bufanda azul que le queda grande.", NONE);
        b(Cn, 1520, Li, "Me llamo Lía. Lía Pardo. Él vino a mi madriguera la noche antes de la Marea. Mis padres le dieron sopa, porque era viejo y tenía frío.", NONE);
        b(Cn, 1800, Li, "Le preguntó a mi padre cuántas familias quedaban en el valle. Y las iba apuntando en un mapa. Con cruces.", NONE);
        b(Cn, 2060, N, "El mapa de la estantería de la madriguera. «Cada cruz es una familia que dejó de contestar», decía el abuelo. "
            + "No dejaron de contestar: él las tachó antes.", NONE);
        b(Cn, 2340, Li, "Luego me miró a los ojos mucho rato. Me dolían. Y dijo: «Esta no. Esta no es de los míos». Y se fue. Esa noche vino la Marea.", NONE);
        b(Cn, 2620, An, "«De los míos». Buscaba a los suyos. A los que llevan su sangre... sus células.", NONE);
        b(Cn, 2860, Ne, "Todos menos uno... (se queda sin aire) Pipo. Pipo es su nieto.", NONE);
        b(Cn, 3060, Ik, "¿Y la madre? ¿La nutria que os abrió la puerta?", NONE);
        b(Cn, 3240, Ne, "Ruma. Se quedaron solos con él. Llevan días solos con él.", NONE);
        b(Cn, 3460, Ik, "La madriguera está al sur, a medio día de camino. Id ya. Yo no puedo dejar a estos solos: los pastores no se tienen en pie y Lía no tiene a nadie más.", NONE);
        b(Cn, 3720, Li, "¿Vais a buscar a Pipo? ...Decidle que yo también tengo una piedra brillante. Que se la enseño si vuelve.", NONE);
        amor(Cn, 3980, Ik, "(a ti, en voz baja) Oye. Cuídamela. Otra vez.", NONE);
        amor(Cn, 4140, Ne, "Me cuido yo sola, tonto. ...Pero gracias.", NONE);
        amigos(Cn, 3980, Ik, "(a ti, en voz baja) Oye. Tráemela de vuelta. Es lo único que tengo.", NONE);
        b(Cn, 4400, An, "Andando. Si al abuelo solo le falta uno, no nos va a esperar.", FOLLOW_ON);
        // el camino a la madriguera (la loma y su agujero, y entrar al salon: Story.councilTrigger)
        b(Cn, 5200, Ne, "Pipo me regaló una piedra brillante la primera noche. Y a ti otra, ¿verdad? Ese crío regala piedras como quien reparte abrazos.", NONE);
        b(Cn, 6400, N, "A medio camino, en la ceniza, hay huellas de nutria adulta. Van hacia el sur, hacia la madriguera. Pisadas tranquilas, sin prisa, de quien vuelve a casa.", NONE);
        amor(Cn, 7600, Ne, "Si llegamos tarde... (no termina la frase. Te coge de la mano y ya no la suelta)", NONE);

        // ---- la madriguera vacia (empieza al entrar en el salon)
        b(Ns, 0, N, "El salón está frío. El fuego, apagado. Por el agujero del techo entran la luz gris y un poco de ceniza, que cae despacio sobre la alfombra.", AT_NEST);
        b(Ns, 260, N, "El sitio del abuelo está vacío. Las mantas del heno de Pipo, revueltas. Y junto a la chimenea, en el suelo, hecha un ovillo... Ruma.", NONE);
        b(Ns, 480, Ne, "¡Ruma! ¡Ruma, somos nosotros!", NONE);
        b(Ns, 720, M, "(con un hilo de voz) ...Forastero. Has vuelto. Sabía que volverías. Siempre vuelve quien tiene adónde volver.", NONE);
        b(Ns, 980, M, "Vino anoche. Entró por la puerta, como siempre. Se sacudió la ceniza de los bigotes. Me dio un beso en la frente.", NONE);
        b(Ns, 1260, M, "Luego cogió a Pipo en brazos, dormido... y dijo que se lo llevaba a casa. A su casa de verdad. Más allá del cielo.", NONE);
        b(Ns, 1540, M, "Le mordí. Le mordí con todas mis fuerzas. Y él ni se movió. Solo me miró, triste. Como se mira un mueble viejo que ya no cabe en la casa nueva.", NONE);
        b(Ns, 1820, An, "(arrodillándose a su lado) Ruma, no hables. Guarda el aire.", NONE);
        b(Ns, 2000, M, "No... escuchadme. Dijo que para volver a su mundo tiene que romper este. Entero. Que la Marea solo era... levantar la tapa.", NONE);
        b(Ns, 2300, M, "Y cuando le mordí... se le rompió la cara. Como barro seco. Debajo había otra cosa. De pie, como vosotros. Alta, más alta que la puerta. Y dorada.", NONE);
        b(Ns, 2600, N, "Por el agujero del techo cae un poco más de ceniza. Nadie dice nada.", NONE);
        b(Ns, 2800, Ne, "(cogiéndole la zarpa) Vamos a traer a Pipo. Te lo prometo, Ruma. Te lo prometo.", NONE);
        // Anselmo va al telar a por la bufanda y te la da (Story.act, GIVE_SCARF)
        b(Ns, 3060, M, "La bufanda... la roja. La que te estaba tejiendo, forastero. Está en el telar. No me dio tiempo a acabarla.", GIVE_SCARF);
        b(Ns, 3560, M, "Cuidad de Pipo. Es... es muy pequeño para tener tanta fuerza.", NONE);
        b(Ns, 3820, N, "Ruma cierra los ojos. Respira una vez más, muy despacio, como cuando dormía junto al fuego. Y ya no vuelve a respirar.", RUMA_DIES);
        amor(Ns, 4100, N, "Nerea se abraza a ti y llora sin hacer ruido, con la cara escondida en tu hombro.", NONE);
        amigos(Ns, 4100, N, "Nerea se tapa la cara con las manos. Llora sin hacer ruido.", NONE);
        b(Ns, 4360, An, "Se ha ido como se van las madres. Pensando en otro.", NONE);
        b(Ns, 4600, -1, null, NEXT);

        // ---- despues: la radio, la estela dorada, el norte
        b(E5, 300, N, "Pasa un rato largo. Nadie se atreve a ser el primero en levantarse.", NONE);
        b(E5, 600, Ra, "...kzzt... ¿mamá? ...Mamá, el abuelo dice que desde aquí arriba el mundo parece una canica... que ya casi estamos... kzzt...", NONE);
        b(E5, 860, Ne, "¡Es Pipo! ¡Es su voz!", NONE);
        b(E5, 1060, An, "O algo que ha aprendido su voz. Ya no sabemos qué es qué, muchacha.", NONE);
        b(E5, 1300, Ra, "...kzzt... abuelo, ¿por qué brillas? ...¿Abuelo? Abuelo, me haces daño... kzzt...", NONE);
        b(E5, 1520, N, "La radio se calla de golpe.", STREAK);
        b(E5, 1580, N, "Por el agujero del techo entra una luz dorada: algo cruza el cielo, muy alto, de sur a norte, dejando una estela de fuego como un cometa.", NONE);
        b(E5, 1980, -1, null, FX_RUMBLE);
        b(E5, 2040, N, "Muy lejos, hacia el norte, el suelo retumba. Una sola vez. Como si algo enorme hubiera aterrizado.", NONE);
        b(E5, 2300, Ne, "Hacia el norte... (se pone blanca) La torre. Iker. ¡IKER!", NONE);
        b(E5, 2500, An, "Ya no se esconde. Ya no le hace falta.", NONE);
        amor(E5, 2740, Ne, "(te coge la cara con las dos manos) Pase lo que pase ahí arriba... tú y yo, juntos. ¿Me oyes? Juntos.", NONE);
        amigos(E5, 2740, Ne, "Pase lo que pase ahí arriba... no me dejes sola. Por favor.", NONE);
        b(E5, 3020, N, "Te llevas la mano al bolsillo. La piedra de Pipo arde. Y por un instante, solo un instante, ves tu propio pulso latir dorado bajo la piel.", FX_OMEN);
        b(E5, 3340, -1, null, TITLE_END5);

        // ================================================================== CAPITULO FINAL: la forma real
        int Nw = Phase.NORTH6, Rv = Phase.REVEAL, Rg = Phase.RAGE, Fl = Phase.FALL, Sp = Phase.SPHERES, Dr = Phase.DRAGON, Ep = Phase.EPILOGUE;
        int Bs = BOSS, Nc = NACAR;
        b(E5, 3700, -1, null, TITLE_CH6);
        b(E5, 3900, N, "Tapáis a Ruma con la manta buena, la de los domingos. Nerea saca del bolsillo la piedra brillante que le regaló Pipo, "
            + "la deja a su lado... y luego se lo piensa, y se la vuelve a guardar.", NONE);
        b(E5, 4200, An, "Hacia el norte, entonces. A la torre. Yo ya no tengo edad para correr, así que no me esperéis... pero tampoco me dejéis atrás.", NONE);
        amor(E5, 4460, Ne, "Si vamos, vamos juntos. Hasta el final.", NONE);
        amigos(E5, 4460, Ne, "Vamos. Y esta vez no nos separamos.", NONE);
        b(E5, 4600, -1, null, NEXT);

        // ---- camino de la torre (la torre en ruinas aparece al acercarte; la escena empieza al llegar: Finale.northTrigger)
        b(Nw, 0, -1, null, FOLLOW_ON);
        b(Nw, 200, N, "Salís de la madriguera. Hacia el norte, donde cayó la estela, el cielo tiene un brillo raro: dorado por debajo, "
            + "como un atardecer que no se acaba nunca.", NONE);
        b(Nw, 1400, Ne, "¿Y si Iker...? No. No lo digo. Si no lo digo, no pasa.", NONE);
        b(Nw, 2600, An, "De joven vi una tormenta de rayos sobre el mar. Pensé que nunca vería nada tan grande. ...Qué tonto era.", NONE);
        b(Nw, 3800, N, "La ceniza que cae ya no es gris. Es dorada. Y quema un poco al tocar la piel.", NONE);

        // ---- la torre: la forma real
        b(Rv, 0, N, "La torre del norte ha perdido el tejado y medio muro. Delante, un cráter humea en la ceniza, y en el fondo del cráter "
            + "una cúpula de luz dorada envuelve a alguien pequeño, hecho un ovillo.", RUINS_SET);
        b(Rv, 260, Ne, "¡Es Pipo! ¡PIPO!", NONE);
        b(Rv, 440, N, "Sobre los escombros hay una nutria vieja, de pie, de espaldas. El pelo de oro le ondea sin viento. La bufanda verde, deshilachada.", NONE);
        b(Rv, 700, Bs, "Llegáis tarde, forastero. Pero llegáis. Siempre has sido de los que vuelven.", NONE);
        b(Rv, 940, Ik, "¡Nere! ¡No os acerquéis! Cayó del cielo hace horas y no se ha movido. Solo... espera.", NONE);
        b(Rv, 1180, Bs, "Sesenta y tres años en este mundo. Me disteis sopa, una manta, un nombre. Os lo agradezco. De verdad que sí.", NONE);
        b(Rv, 1440, Bs, "Pero mi madre está al otro lado del cielo. Y este mundo es la única puerta que tengo.", NONE);
        b(Rv, 1680, An, "Nadie va a abrirte ninguna puerta, nutria.", NONE);
        b(Rv, 1880, Bs, "(con tristeza) Anselmo. Te robé la voz tantas noches... y nunca te di las gracias.", NONE);
        b(Rv, 2100, Li, "¡Devuélvenos a Pipo! ¡Él no quiere irse contigo!", NONE);
        b(Rv, 2300, Bs, "Pipo viene conmigo. Él sí es de los míos.", NONE);
        b(Rv, 2520, N, "El abuelo se lleva una zarpa a la cara. Tira. Y la cara se le agrieta como barro seco, de arriba abajo.", FACE_CRACK);
        b(Rv, 2760, N, "Debajo hay otra cosa. Se estira. Crece. Se pone de pie como una persona, más alto que la puerta de la torre: "
            + "una nutria con cuerpo de hombre, de pelo dorado y erizado, con los ojos del color del agua.", TRUE_FORM);
        b(Rv, 3020, Bs, "Esta es mi forma de verdad. La que me dio mi madre en Lutra. Perdonad que os la haya escondido tanto tiempo.", NONE);
        b(Rv, 3260, Bs, "Ahora, quietos. No quiero que esto os duela.", NONE);
        b(Rv, 3420, Li, "¡Pipo, despierta! ¡Pipo!", NONE);
        b(Rv, 3560, N, "Lía echa a correr hacia la cúpula. Él no se mueve: solo levanta un dedo.", KILL_LIA);
        b(Rv, 3800, Ik, "¡NO! ¡LÍA!", NONE);
        b(Rv, 3920, N, "Iker coge una piedra y corre hacia él, gritando. No llega a dar tres pasos.", KILL_IKER);
        b(Rv, 4160, Ne, "¡IKER! ¡IKEEER!", NONE);
        b(Rv, 4380, An, "(se pone delante de vosotros, con los brazos abiertos) Corred. Los dos. ¡CORRED!", NONE);
        b(Rv, 4560, N, "La luz le atraviesa. Anselmo cae de rodillas, despacio, como quien se sienta a descansar.", KILL_ANSELMO);
        amor(Rv, 4800, Ne, "(te agarra la cara con las dos manos) Mírame a mí. Solo a mí. No me sueltes la mano.", NONE);
        amigos(Rv, 4800, Ne, "¡Corre! ¡No mires atrás!", NONE);
        b(Rv, 5000, -1, null, KILL_NEREA); // pase lo que pase en el barco
        amor(Rv, 5000, N, "Nerea se pone delante de ti. No te da tiempo a apartarla.", NONE);
        amigos(Rv, 5000, N, "Nerea te empuja a un lado. La luz le da a ella.", NONE);
        b(Rv, 5200, N, "Nerea cae en tus brazos. Ya no pesa nada.", NONE);
        b(Rv, 5440, Bs, "Lo siento, forastero. A ti también te tenía cariño.", NONE);
        b(Rv, 5640, N, "Se eleva despacio hasta lo más alto. Levanta las dos manos, y entre ellas nace una esfera de luz más grande que la torre.", NONE);
        b(Rv, 5900, N, "Y la suelta.", FX_DROP); // la esfera cae (cliente: KiFx) y al tocar el suelo se rompe todo
        b(Rv, 5916, -1, null, WORLD_BREAK);
        b(Rv, 6100, N, "El mundo se rompe. El suelo se abre en grietas de luz, el cielo arde, la torre se deshace en polvo. Y la onda te pasa por encima.", NONE);
        b(Rv, 6400, N, "Silencio. Estás tirado en la ceniza. No sientes las piernas. A tu lado, la mano de Nerea, quieta.", NONE);
        b(Rv, 6600, -1, null, NEXT);

        // ---- tu: la ira
        b(Rg, 0, N, "Su ki te ha atravesado entero. Pero no te ha matado. Se ha quedado dentro de ti... y se ha juntado con lo que la cápsula "
            + "te dejó en la sangre cuando te asomaste.", NONE);
        b(Rg, 280, N, "La piedra de Pipo, en tu bolsillo, arde. Arde tanto que ya no duele.", NONE);
        b(Rg, 500, Bs, "¿Sigues vivo? ...Qué raro. Mis células prenden en ti. Como en un hijo de Lutra.", NONE);
        b(Rg, 740, N, "Piensas en Ruma, en su telar. En Iker riéndose como un burro. En Anselmo con los brazos abiertos. En Lía. En la mano de Nerea.", NONE);
        b(Rg, 1000, N, "Y algo se rompe dentro de ti. No es tristeza. Es ira.", NONE);
        b(Rg, 1160, -1, null, RAGE_ON);
        b(Rg, 1200, N, "Te levantas. El pelo se te eriza, dorado, y el aire a tu alrededor se enciende. Los ojos se te quedan en blanco: "
            + "sin pupila, solo luz.", NONE);
        b(Rg, 1460, Bs, "...Así que eras tú. El que faltaba.", NONE);
        b(Rg, 1700, N, RAGE_HELP, NONE);
        b(Rg, 1760, -1, null, NEXT);
        // (el combate no tiene guion fijo: lo lleva story/Duel, y al ganarlo pasa a FALL)

        // ---- el abuelo vencido
        b(Fl, 0, N, "La onda le atraviesa de lado a lado. El abuelo cae del cielo como una piedra y se estrella en la ceniza.", BOSS_DOWN);
        b(Fl, 260, N, "El oro se le apaga del pelo. Lo que queda en el suelo es una nutria vieja y pequeña, con una bufanda verde.", NONE);
        b(Fl, 420, N, "La ira se te apaga despacio, como un fuego sin leña. El pelo vuelve a caer.", RAGE_OFF);
        b(Fl, 660, Bs, "...Qué fuerte te has hecho, forastero. Más que yo. Como en los cuentos que le contaba a Pipo.", NONE);
        b(Fl, 920, Bs, "Escúchame, que me queda poco. Las piedras de Pipo... no son piedras. Son las esferas de este mundo. Tres.", NONE);
        b(Fl, 1200, Bs, "Pipo las encontró en la orilla, donde caí, y las fue regalando: una a ti, una a la muchacha, una a la pequeña de los Pardo.", NONE);
        b(Fl, 1460, Bs, "Júntalas bajo el cielo y llama a Nácar, la que vive bajo las mareas. Te concederá un deseo. Uno solo.", NONE);
        b(Fl, 1720, Bs, "Pídele lo que quieras. Que vuelvan. Que el mundo vuelva a ser verde. Yo... yo ya no voy a estar para verlo.", NONE);
        b(Fl, 1980, Bs, "Dile a Pipo que el abuelo...", NONE);
        b(Fl, 2140, N, "No termina la frase. Sus ojos se apagan, y su cuerpo se deshace en polvo dorado que sube hacia el cielo, muy arriba.", BOSS_GONE);
        b(Fl, 2420, N, "En el cráter, la cúpula de luz se apaga. Pipo abre los ojos.", PIPO_WAKE);
        b(Fl, 2620, K, "...¿Abuelo?", NONE);
        b(Fl, 2840, N, "No sabes qué decirle. Pipo mira el polvo dorado que sube. Luego te mira a ti, y se agarra a tu pierna sin decir nada.", NONE);
        b(Fl, 3100, K, "Las piedras brillantes... ¿son las del abuelo? Yo sé dónde están. Una la tienes tú.", SPHERES_OUT);
        b(Fl, 3320, -1, null, NEXT);

        // ---- las tres esferas (se cogen del suelo: Finale.spheresTrigger)
        b(Sp, 0, N, "La piedra de tu bolsillo ya no es violeta: es de nácar, con una estrella turquesa dentro. Y late. "
            + "Las otras dos laten con ella: sientes dónde están.", NONE);
        b(Sp, 300, K, "La de Nerea la llevaba en el bolsillo. Y la de Lía... Lía decía que la suya era más bonita que la mía.", NONE);

        // ---- Nacar y el deseo
        b(Dr, 0, N, "Las tres esferas se te escapan de las manos y suben, girando, hasta quedarse quietas en el aire. "
            + "El cielo se oscurece de golpe, como si alguien hubiera soplado el sol.", SUMMON);
        b(Dr, 300, N, "De las grietas del suelo sube agua. Agua de mar, fría y salada. Se retuerce hacia el cielo, y toma forma.", NONE);
        b(Dr, 560, Nc, "Soy Nácar, la que vive bajo las mareas de este mundo. Hace sesenta y tres años que nadie me llamaba.", NONE);
        b(Dr, 820, Nc, "El guardián que yo envié ya no está. El que lo hundió, tampoco. Y tú has juntado mis esferas.", NONE);
        b(Dr, 1080, K, "(escondido detrás de tu pierna) ...Es enorme.", NONE);
        b(Dr, 1260, Nc, "Pide un deseo, hijo de dos mundos. Solo uno.", WISH_ASK); // el guion espera tu deseo (WishScreen)
        b(Dr, 1320, N, "«" + WISH + "»", NONE);
        b(Dr, 1560, Nc, "Es un deseo grande. Pero es un buen deseo.", NONE);
        b(Dr, 1780, Nc, "Hecho.", WISH_GRANT);
        b(Dr, 2000, Nc, "Cuida de la orilla, hijo de dos mundos. Yo estaré debajo.", NONE);
        b(Dr, 2200, N, "Nácar se deshace en lluvia: una lluvia tibia que huele a sal y a hierba. Las tres esferas salen disparadas hacia el horizonte, "
            + "cada una por un lado.", DRAGON_GONE);
        b(Dr, 2460, N, "Donde cae la lluvia, la ceniza se vuelve tierra; la tierra, hierba. Los troncos negros echan hojas. Y en el cráter, alguien tose.", NONE);
        amor(Dr, 2700, Ne, "(tosiendo, con los ojos muy abiertos) ...¿Por qué me miras así? ¿Por qué lloras? ...Ven aquí, tonto.", NONE);
        amigos(Dr, 2700, Ne, "(tosiendo, con los ojos muy abiertos) ...¿Qué ha pasado? ¿Por qué lloras?", NONE);
        b(Dr, 2900, Ik, "¡Lía! ¡Lía, respira! ...Vale. Respira. Respira.", NONE);
        b(Dr, 3100, Li, "Me duele todo. Y tengo hambre.", NONE);
        b(Dr, 3300, An, "(sentado en la ceniza, mirando el cielo) Yo no me había muerto nunca. No lo recomiendo.", NONE);
        b(Dr, 3500, -1, null, NEXT);

        // ---- unos dias despues: la madriguera
        b(Ep, 0, -1, null, EPILOGUE_SET);
        b(Ep, 240, N, "La madriguera huele otra vez a sopa de almejas y a leña de abeto. El fuego crepita. Por la puerta redonda entra luz de verdad: "
            + "dorada, de tarde.", NONE);
        b(Ep, 520, M, "Siéntate junto al fuego, cielo. El sillón del medio es el más blandito. ...Te lo dije el primer día, ¿te acuerdas?", NONE);
        b(Ep, 800, Ik, "Nere dice que me morí. Yo solo me acuerdo de mucho frío y luego mucho calor. Y de que tenía razón: tú estás loco.", NONE);
        amor(Ep, 1060, Ne, "(se sienta a tu lado y apoya la cabeza en tu hombro) Me prometiste que no me soltarías la mano. Y no me la soltaste. Ni muerta.", NONE);
        amigos(Ep, 1060, Ne, "Gracias. Por abrir la puerta, por venir a buscarme... y por traerme de vuelta.", NONE);
        b(Ep, 1340, An, "El mar ha vuelto a la orilla. Esta mañana, desde el faro, he oído las olas. Había olvidado que sonaban así.", NONE);
        b(Ep, 1600, Li, "Pipo dice que las piedras brillantes se fueron volando. Que las cosas que brillan siempre vuelven a la orilla.", NONE);
        b(Ep, 1840, K, "Mamá... ¿el abuelo va a volver?", NONE);
        b(Ep, 2040, M, "(le acaricia la cabeza) No, cariño. Pero lo vamos a recordar. Lo bueno también. Que hubo mucho.", NONE);
        b(Ep, 2300, M, "Por cierto, cielo... dame la bufanda que llevas en el bolsillo. No me gusta dejar las cosas a medias.", NONE);
        b(Ep, 2560, N, "Ruma teje un rato junto al fuego, sin decir nada. Pipo se queda dormido en la alfombra, hecho una bola.", PIPO_SLEEP);
        b(Ep, 2800, M, "Ya está. Roja. Salió roja.", FINISH_SCARF);
        b(Ep, 3040, N, "Fuera, muy lejos, una radio vieja se enciende sola un momento. Solo estática. Y debajo, muy bajito, el rumor del mar.", NONE);
        b(Ep, 3300, Ne, "¿Y ahora qué?", NONE);
        b(Ep, 3480, M, "Ahora, sopa. Mañana... ya veremos.", NONE);
        b(Ep, 3800, -1, null, TITLE_FIN);

        int n = ROWS.size();
        PH = new int[n];
        AT = new int[n];
        COND = new int[n];
        WHO = new int[n];
        ACT = new int[n];
        TXT = new String[n];
        for (int i = 0; i < n; i++) {
            Object[] r = ROWS.get(i);
            PH[i] = (Integer) r[0];
            // los dos dias de tormenta se escriben comodos y se estiran un 15 %: STORM + GIRL + STORM2 ~ 48000 ticks = 2 dias de juego
            AT[i] = Phase.storming(PH[i]) && PH[i] != Phase.GIRL ? Math.round((Integer) r[1] * 1.15F) : (Integer) r[1];
            COND[i] = (Integer) r[2];
            WHO[i] = (Integer) r[3];
            TXT[i] = (String) r[4];
            ACT[i] = (Integer) r[5];
        }
        ROWS.clear();
    }

    /** Autocomprobacion al arrancar: cada fase tiene salida, la decision tiene plazo y la tormenta dura ~2 dias de juego. */
    public static void selfCheck() {
        int[] exits = {Phase.INSIDE, Phase.STORM, Phase.STORM2, Phase.AFTER, Phase.RUINS, Phase.TOWER, Phase.END2, Phase.HEART, Phase.FARO,
            Phase.MESA, Phase.ALZA, Phase.NEST, Phase.END5, Phase.REVEAL, Phase.RAGE, Phase.FALL, Phase.DRAGON};
        for (int ph : exits) {
            if (lastAt(ph, NEXT) < 0) {
                throw new IllegalStateException("La fase " + ph + " no tiene NEXT");
            }
        }
        if (lastAt(Phase.ALZA, CINE) != 0 || lastAt(Phase.ALZA, ROOF) != Cine.T_LAUNCH || lastAt(Phase.ALZA, NEXT) <= Cine.LEN) {
            throw new IllegalStateException("La cinematica del faro: CINE en 0, ROOF al despegar y NEXT despues de Cine.LEN");
        }
        // capitulo 5: la capsula sale antes de que os pongais en marcha; Ruma se despide (bufanda) antes de morir, y muere antes de salir de NEST
        if (lastAt(Phase.END4, POD_SPIT) < 0 || lastAt(Phase.END4, POD_SPIT) > lastAt(Phase.END4, FOLLOW_ON)
            || lastAt(Phase.NEST, GIVE_SCARF) > lastAt(Phase.NEST, RUMA_DIES) || lastAt(Phase.NEST, RUMA_DIES) > lastAt(Phase.NEST, NEXT)
            || lastAt(Phase.END5, TITLE_END5) < 0) {
            throw new IllegalStateException("Capitulo 5: POD_SPIT antes de FOLLOW_ON, GIVE_SCARF antes de RUMA_DIES antes de NEXT, y TITLE_END5");
        }
        // capitulo final: cada muerte antes de romper el mundo; la ira despues; el abuelo cae, habla y luego se va; el deseo antes de concederse
        int brk = lastAt(Phase.REVEAL, WORLD_BREAK);
        for (int kill : new int[]{KILL_LIA, KILL_IKER, KILL_ANSELMO, KILL_NEREA}) {
            if (lastAt(Phase.REVEAL, kill) < 0 || lastAt(Phase.REVEAL, kill) > brk) {
                throw new IllegalStateException("Capitulo final: la muerte " + kill + " tiene que pasar antes de WORLD_BREAK");
            }
        }
        if (lastAt(Phase.REVEAL, TRUE_FORM) > lastAt(Phase.REVEAL, KILL_LIA) || lastAt(Phase.RAGE, RAGE_ON) < 0
            || lastAt(Phase.RAGE, RAGE_ON) > lastAt(Phase.RAGE, NEXT) || lastAt(Phase.FALL, RAGE_OFF) < 0
            || lastAt(Phase.FALL, BOSS_GONE) < lastAt(Phase.FALL, RAGE_OFF) || lastAt(Phase.FALL, SPHERES_OUT) > lastAt(Phase.FALL, NEXT)
            || lastAt(Phase.DRAGON, SUMMON) != 0 || lastAt(Phase.DRAGON, WISH_ASK) < 0 || lastAt(Phase.DRAGON, WISH_ASK) > lastAt(Phase.DRAGON, WISH_GRANT)
            || lastAt(Phase.EPILOGUE, EPILOGUE_SET) != 0 || lastAt(Phase.EPILOGUE, TITLE_FIN) < 0) {
            throw new IllegalStateException("Capitulo final: orden de TRUE_FORM, RAGE_ON/OFF, BOSS_GONE, SPHERES_OUT, SUMMON, WISH_ASK/GRANT o EPILOGUE_SET");
        }
        if (FX_DROP >= FX_BASE + 128 || PIPO_SLEEP >= FX_BASE) {
            throw new IllegalStateException("Las acciones tienen que quedar por debajo de FX_BASE y los efectos caber en un byte");
        }
        if (lastAt(Phase.HEART, LOVE_ASK) < 0 || lastAt(Phase.HEART, LOVE_ASK) > lastAt(Phase.HEART, KISS)) {
            throw new IllegalStateException("El barco necesita LOVE_ASK antes del beso");
        }
        int ask = lastAt(Phase.GIRL, DECIDE), timeout = lastAt(Phase.GIRL, TIMEOUT);
        if (ask < 0 || timeout <= ask) {
            throw new IllegalStateException("La decision de la muchacha necesita DECIDE y luego TIMEOUT");
        }
        int storm = lastAt(Phase.STORM, NEXT) + timeout + lastAt(Phase.STORM2, NEXT);
        if (storm < 44000 || storm > 52000) {
            throw new IllegalStateException("La Marea deberia durar ~48000 ticks (2 dias) y dura " + storm);
        }
        for (int i = 0; i < PH.length; i++) {
            if (WHO[i] >= 0 && (WHO[i] >= NAMES.length || TXT[i] == null)) {
                throw new IllegalStateException("Linea mal formada en la fila " + i);
            }
        }
    }

    static int lastAt(int ph, int act) {
        int at = -1;
        for (int i = 0; i < PH.length; i++) {
            if (PH[i] == ph && ACT[i] == act) {
                at = Math.max(at, AT[i]);
            }
        }
        return at;
    }

    private Script() {
    }
}
