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

No edites a mano los JSON/PNG/OGG generados: cambia el script y regenera.

## Comandos en el juego

- `/madriguera aqui` — excava la madriguera delante del jugador y empieza la historia.
- `/madriguera reiniciar` — borra el estado de la historia (los bloques y el terreno arrasado se quedan).
- `/madriguera fase <n>` — salta a una fase (ver `Phase.java`); útil para que el usuario pruebe trozos.
- `/madriguera ir` — te lleva a la entrada.
- `/madriguera decidir ayudar|ignorar` — lo ejecutan los botones del chat en la decisión de la muchacha (sin permisos).

## Mapa del código (`src/main/java/com/madriguera/`)

| Archivo | Qué hace |
|---|---|
| `MadrigueraMod` | Entrada del mod; corre `Ecs.selfCheck()` y `Script.selfCheck()` al arrancar. |
| `Reg` | Registro de bloques, ítems, entidades y sonidos (evento `RegisterEvent`). |
| `ecs/Ecs` | Núcleo ECS: máscara de componentes `long[]`, free-list, arrays SoA en subclases. |
| `story/Phase` | Fases: IDLE, OMEN, INVITE, INSIDE, STORM, GIRL, STORM2, AFTER, DAWN, RUINS, DONE. |
| `story/Script` | **El guion entero como tabla**: fase, tick, condición, quién habla, texto, acción. Más pools de charla y radio. |
| `story/Story` | Director del servidor: sistemas Script → Trigger → Route → Home → Speech → Storm → Ravage → Sync; comandos. |
| `story/StoryEcs` | Componentes ACTOR / ROUTE / HOME / SPEECH (nutrias, Nerea y frases pendientes). |
| `story/Burrow` | Geometría en coordenadas locales (f = hacia dentro, r = derecha, y): salón, túnel, sitios de cada actor, radio, fuego. |
| `story/BurrowBuilder` | Construye la madriguera bloque a bloque (salón, loma, túnel, entrada, chimenea y muebles). |
| `story/BurrowData` | Estado persistente (`SavedData`): fase, tick, decisión, UUIDs, progreso del arrasado. |
| `story/Ravage` | Arrasa la superficie (radio 64) tras la Marea, por trozos, solo terreno natural. |
| `story/Net` | Paquetes servidor→cliente: estado (fase + geometría) y efectos puntuales (códigos FX). |
| `block/RoundDoorBlock` + `FachadaBlock` | Puerta circular: un bloque con modelo 3x2 + 5 bloques invisibles; techo a 1,625 → hay que agacharse. |
| `block/RadioBlock` | Radio vieja; clic = fragmento según la fase. Las emisiones del guion las dice el hablante `RADIO`. |
| `block/SeatBlock`, `ShapedBlock`, `EstufaBlock` | Sillón/taburete (sentarse), muebles con forma; la estufa ya no se usa en la madriguera. |
| `entity/NutriaEntity`, `MuchachaEntity` | Actores sin IA propia: la historia les dice adónde ir y cuándo hablar. |
| `client/FxDirector` + `FxEcs` | Efectos de cliente: tabla de ambiente, sonidos, polvo, sacudida, niebla, ceniza, luz cálida de la chimenea. |
| `client/NutriaModel`, `MuchachaModel` (+ renderers) | Modelos; sus UV coinciden con las tablas de `tools/gen_assets.py`. |

## La historia (resumen para continuar)

1. **OMEN/INVITE**: el cielo se pone morado; el abuelo Bigotes, mamá Ruma y Pipo te llaman y te guían (andando, sin teleport) por el túnel.
2. **INSIDE**: salón cozy con chimenea de piedra y fogata; presentan la radio («Radio Faro», el viejo Anselmo del faro).
3. **STORM (día 1)**: historias, la radio da partes del mundo; el abuelo cuenta lo de su hermano **Nilo** (llamó a la puerta con su voz en la otra Marea; su madre no abrió).
4. **GIRL**: **Nerea** (de la costa, busca a su hermano **Iker**) pide ayuda desde arriba. Botones en el chat, o abrir tú la puerta de arriba. Sin respuesta → cuenta como no abrir.
5. **STORM2 (día 2)**: ramas `si()`/`no()` del guion. Si la ayudaste, entra y se queda junto al fuego; si no, se la lleva la Marea.
6. **AFTER**: pasos encima y algo que imita voces (a Iker si ayudaste; a Nerea si no). La radio repite «aquí Radio Faro» en bucle: ya no es Anselmo.
7. **DAWN**: el mundo se arrasa (`Ravage`): hojas fuera, troncos quemados, tierra seca, sculk y cristales de amatista. Al salir el jugador → **RUINS**.
8. **RUINS → DONE**: el mundo destruido, ceniza y niebla gris. Nerea se va hacia la **torre del norte** (o encuentras su nota). La radio: «la torre del norte sigue en pie... y no abran a—». Título «Capítulo 1 — Continuará...».

Ganchos abiertos para el capítulo 2: la torre del norte y sus supervivientes, Iker, el viejo Anselmo y su voz imitada,
el mapa de las madrigueras (cruces = familias que dejaron de contestar), algo que rasca dentro de las paredes,
los cristales violetas que «echan raíces», y la decisión guardada en `BurrowData.choice`.

## Cómo tocar la historia

- **Añadir/cambiar diálogo**: una llamada en el bloque `static` de `Script.java`: `b(fase, tick, quien, texto, accion)`;
  `si(...)` solo si ayudaste a Nerea, `no(...)` solo si no. 20 ticks = 1 s. En STORM/STORM2 los ticks se estiran ×1,15.
- **Nueva acción**: constante en `Script`, un `case` en `Story.act()`. Efecto de cliente: código ≥ `FX_BASE` y un `case` en `FxDirector.onFx()`.
- **Nueva fase**: constante en `Phase`, sus líneas en `Script`, salida (`NEXT` o un disparador en `Story.triggerSystem`), y su ambiente en la tabla de `FxDirector`.
- `Script.selfCheck()` falla al arrancar si una fase se queda sin salida o la tormenta no dura ~2 días.

## Trampas conocidas

- La puerta redonda: el modelo del bloque central dibuja toda la fachada 3x2 (elementos de −16 a 32, partidos en múltiplos de 16 para las UV).
  No pongas nada en el suelo justo delante (una alfombra levantaba al jugador 1/16 y ya no cabía agachado).
- Planos de grosor 0 en modelos de entidad parpadean (z-fighting) si se pintan las dos caras: pinta solo `front`, o usa cajas finas reales (bigotes).
- Forge 52.1.21 no trae `RenderGuiEvent`: las capas del HUD van con `AddGuiOverlayLayersEvent` (ver `ClientSetup`).
- La tormenta usa lluvia **sin** rayos (`setWeatherParameters(..., true, false)`): los rayos de vanilla sonaban encima y quemaban la loma.
- `Ravage` es permanente y solo toca chunks cargados.
