package com.madriguera.story;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Lo que deja la Marea: arrasa la superficie del mundo entero, de verdad y para siempre. Primero un circulo de radio 64
 * alrededor de la boca (lo que se ve al salir); despues, cada chunk cargado dentro de la distancia de vision de cada jugador
 * (tambien los nuevos que generes explorando) se arrasa una vez, del mas cercano al mas lejano, CHUNKS_PER_TICK por tick.
 * Los ya arrasados se guardan en RavagedChunks.
 * Hojas fuera, troncos quemados, plantas muertas, el suelo convertido en tierra seca, barro, toba y manchas de sculk,
 * y cristales violetas brotando aqui y alla. Solo toca terreno natural (nunca piedra, agua ni construcciones).
 * Se hace por trozos (PER_TICK columnas cada tick) para no congelar el servidor; el progreso se guarda en BurrowData.
 */
public final class Ravage {
    static final int R = 64, W = 2 * R + 1, TOTAL = W * W, PER_TICK = 160, CHUNKS_PER_TICK = 4;
    private static final int FLAGS = Block.UPDATE_CLIENTS;

    private Ravage() {
    }

    static boolean done(BurrowData d) {
        return d.ravage >= TOTAL;
    }

    static void tick(ServerLevel sl, BurrowData d) {
        if (d.restored) {
            Restore.tick(sl, d); // el deseo: la Marea ya no arrasa nada mas, y lo arrasado vuelve
            return;
        }
        if (d.ravage < 0) {
            return;
        }
        worldTick(sl, d);
        if (d.ravage >= TOTAL) {
            return;
        }
        BlockPos c = d.burrow.outside(0);
        int end = Math.min(TOTAL, d.ravage + PER_TICK);
        for (int i = d.ravage; i < end; i++) {
            int dx = i % W - R, dz = i / W - R, d2 = dx * dx + dz * dz;
            if (d2 <= R * R) {
                column(sl, c.getX() + dx, c.getZ() + dz, d2);
            }
        }
        d.ravage = end;
        d.setDirty();
    }

    /** El resto del mundo: por anillos alrededor de cada jugador, los chunks ya cargados (completos) que falten. */
    private static void worldTick(ServerLevel sl, BurrowData d) {
        RavagedChunks rc = RavagedChunks.get(sl);
        BlockPos c = d.burrow.outside(0);
        int view = sl.getServer().getPlayerList().getViewDistance() + 1, n = 0;
        for (ServerPlayer p : sl.players()) {
            int pcx = p.chunkPosition().x, pcz = p.chunkPosition().z;
            for (int r = 0; r <= view && n < CHUNKS_PER_TICK; r++) {
                for (int i = -r; i <= r && n < CHUNKS_PER_TICK; i++) {
                    for (int j = -r; j <= r && n < CHUNKS_PER_TICK; j++) {
                        if (Math.max(Math.abs(i), Math.abs(j)) != r) {
                            continue; // solo el borde del anillo
                        }
                        int cx = pcx + i, cz = pcz + j;
                        long k = ChunkPos.asLong(cx, cz);
                        if (rc.done.contains(k) || sl.getChunkSource().getChunkNow(cx, cz) == null) {
                            continue;
                        }
                        for (int b = 0; b < 256; b++) {
                            int x = (cx << 4) + (b & 15), z = (cz << 4) + (b >> 4), dx = x - c.getX(), dz = z - c.getZ();
                            column(sl, x, z, dx * dx + dz * dz);
                        }
                        rc.done.add(k);
                        rc.setDirty();
                        n++;
                    }
                }
            }
        }
    }

    private static void column(ServerLevel sl, int x, int z, int d2) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, sl.getMinBuildHeight(), z);
        if (!sl.isLoaded(p)) {
            return; // shortcut: los chunks sin cargar se quedan como estaban; con distancia de vision normal (>= 5) no pasa
        }
        int top = sl.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        boolean tree = false;
        int run = Integer.MIN_VALUE; // tope del tramo de tronco quemado que estamos bajando (MIN = ninguno)
        for (int y = top; y > top - 40 && y > sl.getMinBuildHeight(); y--) {
            p.setY(y);
            BlockState s = sl.getBlockState(p);
            boolean burnt = s.is(Blocks.STRIPPED_DARK_OAK_LOG); // de una pasada anterior: tambien puede estar flotando
            if (s.is(BlockTags.LEAVES)) {
                sl.setBlock(p, Blocks.AIR.defaultBlockState(), FLAGS);
                tree = true;
                continue;
            }
            if ((tree || burnt) && s.is(BlockTags.LOGS)) {
                if (!burnt) {
                    BlockState b = Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState();
                    if (s.hasProperty(RotatedPillarBlock.AXIS)) {
                        b = b.setValue(RotatedPillarBlock.AXIS, s.getValue(RotatedPillarBlock.AXIS));
                    }
                    sl.setBlock(p, b, FLAGS);
                }
                if (run == Integer.MIN_VALUE) {
                    run = y;
                }
                continue;
            }
            boolean plant = !s.isAir() && s.getFluidState().isEmpty() && plant(s);
            if (plant) {
                sl.setBlock(p, Blocks.AIR.defaultBlockState(), FLAGS);
            }
            if (s.isAir() || plant) {
                if (run != Integer.MIN_VALUE) {
                    fall(sl, x, z, run, y + 1); // sin nada debajo: el tramo cae
                    run = Integer.MIN_VALUE;
                }
                continue;
            }
            run = Integer.MIN_VALUE; // apoyado en algo solido
            if (!s.getFluidState().isEmpty()) {
                return;
            }
            if (ground(s)) {
                sl.setBlock(p, palette(x, z), FLAGS);
                if (d2 >= 36) {
                    decorate(sl, p, x, z);
                }
            }
            return; // suelo arrasado, o piedra/arena/construcciones del jugador: se quedan
        }
    }

    /** Troncos quemados sin apoyo: caen de verdad (bloques que caen, hacen dano al que pillen y se quedan donde aterrizan). */
    private static void fall(ServerLevel sl, int x, int z, int yTop, int yBottom) {
        for (int y = yBottom; y <= yTop; y++) {
            BlockPos at = new BlockPos(x, y, z);
            FallingBlockEntity f = FallingBlockEntity.fall(sl, at, sl.getBlockState(at));
            f.disableDrop();
            f.setHurtsEntities(2.0F, 20);
        }
    }

    private static boolean plant(BlockState s) {
        return s.canBeReplaced() || s.is(BlockTags.REPLACEABLE_BY_TREES) || s.is(BlockTags.FLOWERS) || s.is(BlockTags.SAPLINGS)
            || s.is(Blocks.SNOW) || s.is(Blocks.SWEET_BERRY_BUSH) || s.is(Blocks.BAMBOO) || s.is(Blocks.SUGAR_CANE)
            || s.is(Blocks.MOSS_CARPET) || s.is(Blocks.AZALEA) || s.is(Blocks.FLOWERING_AZALEA) || s.is(Blocks.CACTUS)
            || s.is(Blocks.LILY_PAD) || s.is(Blocks.PUMPKIN) || s.is(Blocks.MELON) || s.is(Blocks.BROWN_MUSHROOM_BLOCK)
            || s.is(Blocks.RED_MUSHROOM_BLOCK) || s.is(Blocks.MUSHROOM_STEM) || s.is(Blocks.BIG_DRIPLEAF)
            || s.is(Blocks.BIG_DRIPLEAF_STEM) || s.is(Blocks.CAVE_VINES) || s.is(Blocks.CAVE_VINES_PLANT);
    }

    private static boolean ground(BlockState s) {
        return s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.PODZOL) || s.is(Blocks.MYCELIUM) || s.is(Blocks.DIRT_PATH) || s.is(Blocks.MOSS_BLOCK)
            || s.is(Blocks.DIRT) || s.is(Blocks.COARSE_DIRT) || s.is(Blocks.ROOTED_DIRT) || s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.MUD);
    }

    private static BlockState palette(int x, int z) {
        if (hash(x >> 2, z >> 2, 9) % 9 == 0) {
            return Blocks.SCULK.defaultBlockState(); // manchas de "residuo" de la Marea
        }
        int h = hash(x, z, 1) % 20;
        Block b = h < 8 ? Blocks.COARSE_DIRT : h < 11 ? Blocks.ROOTED_DIRT : h < 13 ? Blocks.TUFF : h < 15 ? Blocks.MUD
            : h < 18 ? Blocks.SOUL_SOIL : Blocks.PACKED_MUD;
        return b.defaultBlockState();
    }

    /** Cristales violetas, matojos muertos y alguna piedra que llora. Nunca junto a la boca de la madriguera (d2 >= 36). */
    private static void decorate(ServerLevel sl, BlockPos ground, int x, int z) {
        BlockPos up = ground.above();
        if (!sl.getBlockState(up).isAir()) {
            return;
        }
        int k = hash(x, z, 7) % 600;
        BlockState cluster = Blocks.AMETHYST_CLUSTER.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.UP);
        if (k < 4) {
            int h = 1 + k % 3;
            for (int i = 0; i < h; i++) {
                sl.setBlock(up.above(i), Blocks.AMETHYST_BLOCK.defaultBlockState(), FLAGS);
            }
            sl.setBlock(up.above(h), cluster, FLAGS);
        } else if (k < 16) {
            sl.setBlock(up, cluster, FLAGS);
        } else if (k < 30) {
            sl.setBlock(up, Blocks.SMALL_AMETHYST_BUD.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.UP), FLAGS);
        } else if (k < 60) {
            sl.setBlock(up, Blocks.DEAD_BUSH.defaultBlockState(), FLAGS);
        } else if (k < 62) {
            sl.setBlock(ground, Blocks.CRYING_OBSIDIAN.defaultBlockState(), FLAGS);
        }
    }

    private static int hash(int a, int b, int c) {
        int h = a * 73856093 ^ b * 19349663 ^ c * 83492791;
        return (h ^ (h >>> 13)) & 0x7fffffff;
    }
}
