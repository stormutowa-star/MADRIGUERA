# Recursos originales de DragonMineZ (DMZ)

Copiados tal cual del repositorio oficial https://github.com/DragonMineZ/dragonminez (rama `main`,
`src/main/resources/assets/dragonminez/`), licencia GNU GPL v3.0. Créditos: equipo de DragonMineZ.

- `sounds/`: el ki de DMZ (aura_start, ki_charge_loop, transform_on, ki_kame_charge, ki_kame_fire,
  ki_explosion_impact, ki_sparks, kiblast_shoot, knockback_character). 44,1 kHz, sin tocar.
- `textures/`: el aura 2D de DMZ (`kakarot_aura.png` = 4 fotogramas de intensidad, `sparking_effects.png`,
  `kakarot_cross.png` para cuando se mira desde arriba o abajo).
- `shaders/`: el shader `aura` de DMZ (bandas de color por intensidad, interpolación entre fotogramas).

`tools/gen_assets.py` los copia a `src/main/resources/assets/madriguera/` (el shader con el espacio de nombres cambiado
a `madriguera:aura`). No los edites: si DMZ los cambia, vuelve a descargarlos.
