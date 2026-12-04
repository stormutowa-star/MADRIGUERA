# La Madriguera — notas para la próxima IA (o la próxima sesión)

Mod de historia para **Minecraft 1.21.1 + Forge 52.1.21** (Java 21). Unas nutrias que hablan te invitan a su
madriguera antes de que llegue «la Marea», una tormenta violeta que dura **dos días de juego** y arrasa el mundo.
Todo el texto del juego está en **español**. Lee esto antes de tocar nada: no hace falta leer todo el código.

## Lo que el usuario quiere (preferencias firmes)

- **No probar nada.** Compilar sí; arrancar el juego, un servidor o `runClient`, no: «déjame eso a mí».
- Nunca aceptar el EULA de Minecraft por el usuario.
- Las nutrias **no** hacen sonido al hablar (se quitó a propósito); solo chat + animación de boca.
- Puerta de la madriguera: **circular de verdad**, a tamaño nutria; el jugador tiene que **agacharse** para pasar.
- Ambiente **cozy**: luz cálida **en puntos** (fogata propia + lámparas de aceite + velas), rincones en penumbra; nada de tinte por toda la pantalla ni fogata vanilla. Los halos son planos emisivos (`forge_data` block_light 15) en los modelos `fogata.json`/`lampara.json`.
- Bigotes: 3 cajas finas por lado, en abanico (arriba sube, abajo baja); no deben cruzarse.
- La tormenta se debe oír **amortiguada, desde bajo tierra**, no encima.
- Diálogos variados, con pausas largas entre líneas, misterio, y un final abierto para próximos capítulos.
- Arquitectura **Data-Oriented Design + ECS** (tablas struct-of-arrays, sistemas que recorren datos).
- **El mar existe**: delante del faro hay mar de verdad (el océano del mundo). La historia dice que el mar **se ha apartado** del
  cabo (un anillo de fondo al descubierto, y el agua quieta más allá, sin olas), nunca que «se fue» o «desapareció».
- **La bufanda de Ruma se lleva puesta**: clic derecho, va en el pecho y se ve en el cuello (`item/ScarfItem` + `client/ScarfLayer`).
- **Poderes del jugador por teclado** (nada de un objeto «Ki» en la mano), con animación de brazos.
- **Tu super saiyajin**: tu **propio pelo** de la skin se vuelve dorado y de él crecen las puntas (como DMZ); nada de palos encima del pelo negro.
- **Super saiyajin del abuelo**: se le **eriza su propio pelaje** (mechones cortos y juntos por cabeza, nuca, mejillas, lomo y cola,
  más largos en la coronilla), dorado. Nada de 3 o 4 púas pegadas en la cabeza.

## Compilar e instalar

```bash
./gradlew build                      # jar en build/libs/madriguera-1.0.0.jar
cp build/libs/madriguera-1.0.0.jar "C:/Users/Storm/AppData/Roaming/.minecraft/mods/"
```

Los recursos (`src/main/resources/assets/madriguera/`) se **generan** con Python (Pillow, numpy, soundfile):

```bash
python tools/gen_assets.py   # texturas, modelos, blockstates, idioma, sounds.json
python tools/gen_sounds.py   # todos los .ogg (sintetizados, nada grabado)
```

No edites a mano los JSON/PNG/OGG generados: cambia el script y regenera. Excepción: el ki de DragonMineZ
(`tools/dmz/`, sonidos, texturas del aura y su shader, copiados de su GitHub, GPL-3.0); `gen_assets.py` los copia tal cual.

## Comandos en el juego

- `/madriguera aqui` — excava la madriguera delante del jugador y empieza la historia.
- `/madriguera reiniciar` — borra el estado de la historia (los bloques y el terreno arrasado se quedan).
- `/madriguera fase <n>` — salta a una fase (ver `Phase.java`, 0–26; desde la 18 te lleva al faro y lo levanta; la 20 os sienta a la mesa, la 21 lanza la cinemática; la 23 te pone junto a la cápsula, la 24 en la torre con Iker y Lía, la 25 en el salón de la madriguera con Ruma, la 26 cuando Ruma ya se ha ido; del 27 al 34 el capítulo final, dando por hecho lo anterior: 27 sales de la madriguera, 28 la torre en ruinas, 29 la ira, 30 el combate ya transformado, 31 el abuelo vencido, 32 las esferas, 33 Nácar, 34 el epílogo); útil para que el usuario pruebe trozos. Desde 11 (TRAIL) fuerza la decisión «ayudar».
- `/madriguera ir` — te lleva a la entrada.
- `/madriguera decidir ayudar|ignorar` — lo ejecutan los botones del chat en la decisión de la muchacha (sin permisos).
- `/madriguera corazon si|no` — lo ejecuta la ventana de la confesión de Nerea (`client/LoveScreen`, sin permisos).
- `/madriguera deseo` — lo ejecuta la ventana del deseo de Nácar (`client/WishScreen`, sin permisos).

## Mapa del código (`src/main/java/com/madriguera/`)

| Archivo | Qué hace |
|---|---|
| `MadrigueraMod` | Entrada del mod; corre `Ecs.selfCheck()` y `Script.selfCheck()` al arrancar. |
| `Reg` | Registro de bloques, ítems, entidades y sonidos (evento `RegisterEvent`). |
| `ecs/Ecs` | Núcleo ECS: máscara de componentes `long[]`, free-list, arrays SoA en subclases. |
| `story/Phase` | Fases: IDLE, OMEN, INVITE, INSIDE, STORM, GIRL, STORM2, AFTER, DAWN, RUINS, DONE; cap. 2: TRAIL, ESCORT, TOWER, END2; cap. 3: ROAD, HEART, COAST, FARO, END3; cap. 4: MESA, ALZA, END4; cap. 5: POD, COUNCIL, NEST, END5; final: NORTH6, REVEAL, RAGE, DUEL, FALL, SPHERES, DRAGON, EPILOGUE (`LAST`). |
| `story/Script` | **El guion entero como tabla**: fase, tick, condición, quién habla, texto, acción. Más pools de charla y radio. |
| `story/Story` | Director del servidor: sistemas Script → Trigger → Route → Home → Speech → Storm → Ravage → Sync; comandos. |
| `story/StoryEcs` | Componentes ACTOR / ROUTE / HOME / SPEECH (nutrias, Nerea y frases pendientes). |
| `story/Burrow` | Geometría en coordenadas locales (f = hacia dentro, r = derecha, y): salón, túnel, sitios de cada actor, radio, fuego. |
| `story/BurrowBuilder` | Construye la madriguera bloque a bloque (salón, loma, túnel, entrada, chimenea y muebles). |
| `story/BurrowData` | Estado persistente (`SavedData`): fase, tick, decisión, UUIDs, progreso del arrasado. |
| `story/Ravage` + `RavagedChunks` | Arrasa la superficie del **mundo entero** tras la Marea: radio 64 primero, luego por anillos alrededor de cada jugador, los chunks cargados que falten (4 por tick; los hechos se guardan). Solo terreno natural. |
| `story/Coast` | Capítulo 3: el farol, el barco varado y el faro (cabo, fondo que dejó el mar al apartarse, fuste rayado, caracol de 27 escalones, galería, linterna, cúpula, casa del farero, muelle). Capítulo 4: la sima. Capítulo 5: la cápsula de Lutra (`buildPod`, panel `podPanel`). |
| `story/Finale` | Capítulo final: la torre en ruinas y el cráter, dónde está el abuelo en cada escena (`sceneSystem`), las cuatro muertes (`slay`, guarda dónde cae cada uno en `BurrowData.deadAt`), la ruptura del mundo, la ira (`applyRage`/`stripRage`), las tres esferas, Nácar, el deseo (revive a los cuatro donde cayeron) y el epílogo. |
| `story/Duel` | El combate: tabla struct-of-arrays de ataques (ráfaga, embestida, onda, lluvia, parpadeo, onda final), suelo de vida del 15 % que solo rompe el choque de ondas (aporrear clic derecho), tu ki (`press`/`charging`/`release`), y no puedes morir (`onPlayerDown`). `selfCheck()` al arrancar. |
| `story/Restore` | El deseo: lo que arrasó la Marea vuelve (troncos con copa, hierba y flores, fuera cristales y sculk), chunk a chunk en los chunks de `RavagedChunks`. Con `restored`, `Ravage` deja de arrasar. |
| `story/North` | Capítulo 2: dónde están (y cómo se construyen) el campamento de Nerea (~170 al norte) y la torre del norte (~330). |
| `story/Net` | Paquetes servidor→cliente: estado (fase + geometría) y efectos puntuales (códigos FX). |
| `block/RoundDoorBlock` + `FachadaBlock` | Puerta circular: un bloque con modelo 3x2 + 5 bloques invisibles; techo a 1,625 → hay que agacharse. |
| `block/RadioBlock` | Radio vieja; clic = fragmento según la fase. Las emisiones del guion las dice el hablante `RADIO`. |
| `block/SeatBlock`, `ShapedBlock`, `EstufaBlock` | Sillón/taburete (sentarse), muebles con forma; la estufa ya no se usa en la madriguera. |
| `entity/BigotesEntity` | El abuelo del final (sin IA): forma `OTTER` (nutria dorada), `TRUE` (humanoide, 3,2 bloques, barra de jefe) y `DOWN` (vencido). Solo le hacen daño los jugadores en el combate (`Duel.allowedDamage`). |
| `entity/KiBlastEntity` | Las ráfagas de ki (las tuyas solo dañan al abuelo; las suyas, a los jugadores; no rompen bloques, no se guardan). `item/KiItem` ya no se da (sigue registrado para partidas viejas; se quita del inventario). |
| `client/KiKeys` | Tus poderes **por teclado** (tecla del ki, R por defecto): pulsar = ráfaga, mantener y soltar = onda, aporrear en el choque; manda `Net.key` al servidor y anima los brazos (manos en la cadera al cargar, brazos estirados al lanzar). |
| `client/SsjSkin` | Lee tu skin y repinta **tu propio pelo** en dorado (la paleta de la coronilla, en coronilla, nuca, lados y flequillo, cabeza y sombrero). |
| `entity/NutriaEntity`, `MuchachaEntity`, `IkerEntity` | Actores sin IA propia: la historia les dice adónde ir y cuándo hablar. Iker usa el `HumanoidModel` de vanilla (capa ZOMBIE) con `iker.png`. Nutria: rol 0 abuelo, 1 Ruma, 2 Pipo, 9 Lía Pardo (`nutria_pardo.png`). |
| `client/FxDirector` + `FxEcs` | Efectos de cliente: tabla de ambiente, sonidos, polvo, sacudida, niebla, ceniza, luz cálida de la chimenea. |
| `client/NutriaModel`, `MuchachaModel` (+ renderers) | Modelos; sus UV coinciden con las tablas de `tools/gen_assets.py`. NutriaModel lleva el pelaje erizado del super saiyajin (`fur()`, piezas `ssj` en cabeza, cuerpo y cola; `bristle()` lo hace crecer; oculto fuera de la cinemática). |
| `story/Cine` | Capítulo 4: tiempos (ticks) y geometría de la cinemática, compartidos por servidor y cliente. |
| `client/Cinematic` + `CinematicScreen` | La cinemática del faro: planos de cámara en tabla (`SHOTS`, anclas con su delante/derecha), pistas de animación (`G_*` el Ahogado, `B_*` el abuelo), sucesos por tick (sonidos DMZ, partículas, sacudidas), la onda (bola, rayo, estela) y las bandas negras con subtítulos. La cámara es un `Marker` fuera del mundo puesto con `setCameraEntity`. |
| `client/DmzAura` | Port del aura 2D de DragonMineZ: su shader `aura`, sus texturas y su colocación (cartel que gira, cruz al mirar empinado). |
| `client/GiganteModel` | El Ahogado (no es entidad: lo dibuja `Cinematic`). UV = `gigante()` en `gen_assets.py`. |
| `client/BigotesModel` + `BigotesRenderer` | La forma real del abuelo (UV = `bigotes_humano()`), con ojos que brillan; de nutria lo dibuja con `NutriaModel` posado a mano. |
| `client/KiFx` | Rayos de ki (`Net.beam`), auras DMZ del abuelo y tuya, la cúpula de Pipo, las esferas y **Nácar** (dragón por tramos en espiral; UV = `nacar()`), destello y borde dorado en el HUD. |
| `client/RageLayer` | Tu super saiyajin furia: tu cabeza otra vez con el pelo de `SsjSkin`, puntas gruesas que crecen de ese pelo al transformarte, ojos en blanco (fila 4 de la cara de la skin) y los brazos en la pose del ki. |
| `client/WishScreen` | La ventana del deseo. |

## La historia (resumen para continuar)

1. **OMEN/INVITE**: el cielo se pone morado; el abuelo Bigotes, mamá Ruma y Pipo te llaman y te guían (andando, sin teleport) por el túnel.
2. **INSIDE**: salón cozy con chimenea de piedra y fogata; presentan la radio («Radio Faro», el viejo Anselmo del faro).
3. **STORM (día 1)**: historias, la radio da partes del mundo; el abuelo cuenta lo de su hermano **Nilo** (llamó a la puerta con su voz en la otra Marea; su madre no abrió).
4. **GIRL**: **Nerea** (de la costa, busca a su hermano **Iker**) pide ayuda desde arriba. Botones en el chat, o abrir tú la puerta de arriba. Sin respuesta → cuenta como no abrir.
5. **STORM2 (día 2)**: ramas `si()`/`no()` del guion. Si la ayudaste, entra y se queda junto al fuego; si no, se la lleva la Marea.
6. **AFTER**: pasos encima y algo que imita voces (a Iker si ayudaste; a Nerea si no). La radio repite «aquí Radio Faro» en bucle: ya no es Anselmo.
7. **DAWN**: el mundo se arrasa (`Ravage`): hojas fuera, troncos quemados, tierra seca, sculk y cristales de amatista. Al salir el jugador → **RUINS**.
8. **RUINS → DONE**: el mundo destruido, ceniza y niebla gris. Nerea se va hacia la **torre del norte** (o encuentras su nota). La radio: «la torre del norte sigue en pie... y no abran a—». Título «Capítulo 1 — Continuará...».

9. **Capítulo 2 (solo si la ayudaste)** — DONE: las nutrias te mandan tras ella (Pipo te da su piedra). **TRAIL**: sigues sus huellas
   hacia el norte (pistas por cercanía: su cinta, otras huellas «mucho más largas», el campamento con lona); barra de acción con
   dirección y distancia. **ESCORT**: está herida (tobillo), se lo vendas y te sigue (`FOLLOW`, pathfinder de vanilla) hasta la torre.
   **TOWER**: la puerta de hierro atrancada, la voz que pregunta «¿cómo me llamaba la abuela?», Iker, el abrazo, Anselmo se quedó en el faro,
   una nutria Pardo entre los supervivientes, y la radio que dice «Nere». **END2**: «Capítulo 2 — Continuará...».

10. **Capítulo 3** — END2: Nerea quiere ir al faro; Iker se queda. **ROAD**: te sigue hacia el nordeste (el farol encendido sin huellas).
   **HEART**: el barco volcado con tiza («NO MIRÉIS ATRÁS»); Nerea se confiesa y sale `LoveScreen` en mitad de la pantalla
   (`LOVE_ASK` pausa el guion con `BurrowData.asking`). «Yo también» → `KISS` (te pone frente a ella, ojos cerrados `nerea_beso.png`,
   brazos al cuello, corazones) y `love = LOVED` (novios: nombre «Nerea ❤», charla y líneas `amor()`); «no» → `amigos()`.
   **COAST**: huellas del revés. **FARO**: el mar se ha apartado del cabo (anillo de arena, el agua quieta más allá); Anselmo baja la caracola; «os vi llegar a los tres»; la luz
   (`FaroLampBlock` + haz giratorio `FaroBeamRenderer`) se apaga sola. **END3**: «Capítulo 3 — Continuará...».

11. **Capítulo 4** — END3: título, Anselmo os mete en su casa (`TO_TABLE`: Nerea y él van a sus taburetes). **MESA** (empieza al
   entrar tú): la cena; el cuaderno se escribe solo con la letra de Anselmo; «el mar no se ha retirado por miedo: se ha apartado»; una nutria vieja con
   bufanda verde subió a la linterna hace tres noches. Tiembla todo (`QUAKE`: se abre la sima en el fondo al descubierto, `Coast.buildSima`).
   **ALZA** = la cinemática (`CINE` os pone en la arena, a 23 bloques de la torre): el **Ahogado** (semigigante del fondo del mar)
   sale de la sima, ruge y anda hacia el faro; en lo alto de la cúpula está el **abuelo Bigotes**: se quita las gafas, se transforma
   en super saiyajin (aura y sonidos originales de DMZ, colores DMZ #FFD700 / #FFE89E / #00FFFF) y le lanza una onda que lo hunde
   en la sima; os mira uno a uno sin decir nada y despega: el techo del faro se derrumba (`ROOF` + `Story.roofSystem`, bloques que
   caen de verdad, en cascada). **END4**: «las nutrias viejas no vuelan», «nos ha mirado como quien cuenta cuántos quedan», la sima
   respira, y la radio: «Bigotes, ¿los has encontrado ya?». «Capítulo 4 — Continuará...».

12. **Capítulo 5 — El descubrimiento** — END4 (tras el título): `TITLE_CH5` vacía la madriguera (el abuelo y Pipo dejan de existir:
   `emptyBurrow`); la sima escupe la **cápsula** (`POD_SPIT`, `Coast.buildPod`) y os acercáis. **POD**: la cápsula habla con la
   **voz de Anselmo** (hablante `POD`, «[Cápsula]»: era ella la que aprendía voces por las radios): el abuelo es una cría de **Lutra**
   (cuarto mundo del sol rojo), de la casta guerrera, con **células saiyajin** injertadas (fuerza con el sufrimiento y el odio; se
   heredan); llegó en la primera Marea y una familia de nutrias lo recogió en la orilla; el **Ahogado era el guardián del mar** (el mar
   se apartó para dejarlo salir) y el abuelo lo neutralizó; la segunda Marea «abre» el mundo para volver a Lutra; «¿los has encontrado
   ya? — Todos menos uno». La piedra de Pipo late con el panel. Nerea y **Anselmo te siguen** (`chapter2Home`: Anselmo también, desde END4)
   hasta la torre. **COUNCIL**: Iker y **Lía Pardo** (nutria del valle, rol/hablante 9): el abuelo visitó su madriguera antes de la Marea,
   apuntaba familias con cruces (las cruces del mapa), y le dijo «esta no es de los míos» → buscaba a los de su sangre: falta **Pipo**.
   Iker se queda. **NEST**: la madriguera vacía (`prepareNest`: fuego apagado, puertas abiertas, **agujero quemado en el techo**);
   **Ruma**, moribunda junto a la chimenea (tumbada, `rumaSystem`): el abuelo se llevó a Pipo «a su casa de verdad, más allá del cielo»,
   quiere romper este mundo para volver; al morderle «se le rompió la cara como barro seco: debajo, algo de pie, más alto que la puerta,
   y dorado» (adelanto de su forma humanoide). Anselmo trae del telar la **bufanda roja sin acabar** (`GIVE_SCARF`) y Ruma muere
   (`RUMA_DIES`, ojos cerrados). **END5**: la radio con la voz de Pipo («abuelo, ¿por qué brillas?»), una **estela dorada** cruza el
   cielo de sur a norte (`STREAK`, partículas que se ven de lejos), algo aterriza muy lejos hacia el norte (la torre, Iker), y tu
   pulso late dorado bajo la piel. «Capítulo 5 — Continuará...».

13. **Capítulo final — La forma real** (lo que decidió el usuario) — END5: título; tapáis a Ruma; NEXT. **NORTH6**: Nerea y Anselmo
   te siguen hacia la torre; al acercarte, `prepareRuins` (torre sin la parte de arriba, cráter delante, Pipo dormido en una cúpula de
   luz, Iker y Lía fuera, el abuelo dorado de pie arriba). **REVEAL**: el abuelo **habla** (hablante `BOSS`): Lutra, su madre, «este
   mundo es la única puerta»; se rompe la cara (`FACE_CRACK`) y sale su **forma real**: **nutria humanoide super saiyajin 1**
   (`TRUE_FORM`); mata a Lía, Iker, Anselmo y Nerea (`KILL_*`), y **rompe el mundo** (`WORLD_BREAK`: la torre se deshace, grietas de
   luz, te deja con un hilo de vida). **RAGE**: sus células prenden en ti (lo que la cápsula te dejó en la sangre) → **super saiyajin
   furia con la pupila blanca** (`RAGE_ON`: fuerza, velocidad, aguante, vuelo, el ki en la mano; «así que eras tú, el que faltaba»).
   **DUEL**: el combate (`Duel`). **FALL**: cae, vuelve a ser una nutria vieja, te habla de las **tres esferas** (eran las piedras
   brillantes de Pipo: la tuya, la de Nerea y la de Lía) y de **Nácar** (OC del usuario, nombre puesto por mí: dragón de las mareas, de
   nácar y espuma; envió al Ahogado), y se deshace en polvo dorado; Pipo despierta. **SPHERES**: las juntas (la tuya en el bolsillo,
   las otras donde cayeron ellas; brillan a través de las paredes, no se pierden). **DRAGON**: Nácar y el deseo (`WishScreen`): el mundo
   vuelve a ser verde (`Restore`) y los cuatro vuelven a la vida donde cayeron. **EPILOGUE**: unos días después, todos (Ruma también)
   en la madriguera remendada; Ruma acaba la bufanda («Salió roja»); «Ahora, sopa. Mañana... ya veremos». **Fin**.
Cabos sueltos que quedan tras el final (por si algún día hay más). Del capítulo 4: la tercera hilera de huellas, la luz que se apagó sola, la radio con el cable cortado. Ganchos del capítulo 3: el faro que se enciende y se apaga, la radio que dice nombres de los de dentro, la nutria Pardo,
los pastores que «han bajado al río». Ganchos que ya venían del capítulo 1: la torre del norte y sus supervivientes, Iker, el viejo Anselmo y su voz imitada,
el mapa de las madrigueras (cruces = familias que dejaron de contestar), algo que rasca dentro de las paredes,
los cristales violetas que «echan raíces», y la decisión guardada en `BurrowData.choice`.

## Cómo tocar la historia

- **Añadir/cambiar diálogo**: una llamada en el bloque `static` de `Script.java`: `b(fase, tick, quien, texto, accion)`;
  `si(...)` solo si ayudaste a Nerea, `no(...)` solo si no. 20 ticks = 1 s. En STORM/STORM2 los ticks se estiran ×1,15.
- **Lo que se anuncia, se hace**: si alguien dice que va a hacer algo (echar leña, sopa, pan, manta...), su acción es una
  *tarea* (`CHORE` en `StoryEcs`): etapas `Step(ruta, mirar a, ticks, efecto F_*, frase al acabar)` creadas en `Story.act()`
  y ejecutadas por `choreSystem` (andar → gesto `swing` + partículas/sonido → siguiente etapa → vuelve a casa). Un `null` en la ruta = junto al jugador.
- **Nueva acción**: constante en `Script`, un `case` en `Story.act()`. Efecto de cliente: código ≥ `FX_BASE` y un `case` en `FxDirector.onFx()`.
- **Nueva fase**: constante en `Phase`, sus líneas en `Script`, salida (`NEXT` o un disparador en `Story.triggerSystem`), y su ambiente en la tabla de `FxDirector`.
- `Script.selfCheck()` falla al arrancar si una fase se queda sin salida o la tormenta no dura ~2 días.

## Trampas conocidas

- La puerta redonda: el modelo del bloque central dibuja toda la fachada 3x2 (elementos de −16 a 32, partidos en múltiplos de 16 para las UV).
  No pongas nada en el suelo justo delante (una alfombra levantaba al jugador 1/16 y ya no cabía agachado).
- Planos de grosor 0 en modelos de entidad parpadean (z-fighting) si se pintan las dos caras: pinta solo `front`, o usa cajas finas reales (bigotes).
- Forge 52.1.21 no trae `RenderGuiEvent`: las capas del HUD van con `AddGuiOverlayLayersEvent` (ver `ClientSetup`).
- La tormenta usa lluvia **sin** rayos (`setWeatherParameters(..., true, false)`): los rayos de vanilla sonaban encima y quemaban la loma.
- `Ravage` es permanente y solo toca chunks cargados. Troncos quemados sin apoyo debajo caen como `FallingBlockEntity` (sin soltar item, hacen daño).
  El SavedData se llama `madriguera_arrasado2`: se cambió para repasar los chunks viejos con árboles flotando. Las pistas de camino (`Story.hint`) van en la barra de acción cada 10 ticks: flecha relativa a donde mira el jugador + metros.
- El asiento invisible (`SeatEntity`) **se guarda**: con `noSave()` Nerea, sentada en él, desaparecía al volver a entrar.
  `presenceSystem` repone cualquier actor que falte con su sitio ya cargado (arregla partidas viejas).
- Sonidos «desde dentro»: paso-bajo fuerte, pero el trueno necesita cuerpo en 80–500 Hz (ruido blanco en banda, no marrón puro):
  con todo por debajo de 80 Hz los altavoces solo dan un zumbido. Al tocar `gen_sounds.py`, mira el reparto por bandas.
- Pipo «en el regazo» va **montado** en Nerea (`F_LAP`); `MuchachaEntity` coloca al jinete sobre los muslos y no deja que la conduzca.
- Actores con UUID conocido: `Story.onJoin` cancela la entrada de cualquier nutria/Nerea/Iker que no sea el de `BurrowData`
  (p. ej. el viejo tras reponerlo). Por eso al crear uno se apunta su UUID **antes** de `addFreshEntity` (`spawnActorAt`).
- Modelo de Nerea: cintura 6, caderas 9; pecho y trasero = 3 cajas por lado que se estrechan (redondeado), la de dentro metida en el cuerpo
  para que no se despegue. UV en la zona libre (44..64, 16..33), compartidas por los dos lados (ver `gen_assets.py`).
- Lluvia: tras la Marea (MORNING, TRAIL_START) solo 6 min de llovizna; después el tiempo de vanilla (va y viene).
- Vanilla solo avanza la animación del brazo (`updateSwingTime`) en `Monster`: nutrias y Nerea lo llaman en su `aiStep`.
- `BurrowData.signs` es un campo de bits compartido: 1/2/4 pistas del cap. 2, 8/16 señales del cap. 3, 32 madriguera ya preparada
  (agujero, fuego apagado), 64 ya vista desde fuera, 128 Ruma ha muerto (cap. 5), 256 torre en ruinas (final). No reutilices esos bits.
- Las acciones del guion van de 0 a 99: de `FX_BASE` (100) en adelante son efectos de cliente (cabe un byte). Ya no queda sitio
  más que 97–99; si hace falta más, sube `FX_BASE` y todos los `FX_*` a la vez (`Script.selfCheck` lo vigila).
- Hay más de 32 fases: en el cliente las máscaras de fase son `long` (`FxDirector.bits`, `1L << fase`).
- Quién ya no existe se decide **por rol**, no por UUID (`Story.gone`): el abuelo-nutria desde el cap. 5 (en el final es
  `BigotesEntity`, con su propio UUID en `BurrowData.boss`); Pipo entre el cap. 5 y el final. Las entidades guardadas en su chunk
  vuelven al cargarlo: `onJoin` y `rumaSystem` las quitan.
- Desde que el abuelo rompe el mundo hasta que cae, los jugadores no mueren (`Story.onDeath` cancela y `Duel.onPlayerDown` te levanta).
  La ira (efectos infinitos, vuelo, el ki) se repone cada segundo y se quita al acabar o al entrar con ella ya terminada.
- `Duel` guarda su estado en estáticos: al reiniciar el servidor a mitad del combate sigue «pensando», con la vida que tenga el abuelo.
- Lía Pardo es una `NutriaEntity` con rol 9 (igual que `Burrow.PARDO` y el hablante `Script.PARDO`); el renderer usa la textura 3.
- Cinemática (cap. 4): desde el cabo la galería del faro tapa la cúpula; por eso estáis en la arena a ≥23 bloques de la torre y el abuelo
  en el borde norte de la cúpula. Si mueves a alguien, comprueba la línea de visión por encima del borde de la galería (radio 5, altura H).
- `RenderLevelStageEvent.getProjectionMatrix()` de Forge 52 trae la matriz de vista, no la de proyección: usa `RenderSystem.getProjectionMatrix()`
  y, para dibujar con VertexBuffer, `RenderSystem.getModelViewMatrix()` como vista.
- Con la cámara en el `Marker`, el jugador sí se dibuja (vanilla deja dibujar al LocalPlayer si es `minecraft.player`), no manda su posición
  (no es la cámara) y la vista en 3ª persona se fuerza a 1ª durante la escena (si no, la cámara se separa 4 bloques).
