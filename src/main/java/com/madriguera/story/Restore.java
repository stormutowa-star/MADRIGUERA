package com.madriguera.story;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * El deseo: lo que arraso la Marea (Ravage) vuelve a la vida. Solo en los chunks que la Marea arraso (RavagedChunks), por
 * anillos alrededor de cada jugador, unos pocos por tick (los hechos se guardan en «madriguera_restaurado»).
 * Los troncos quemados vuelven a ser robles con copa, el suelo seco se cubre de hierba y flores, los cristales violetas y el
 * sculk desaparecen. Nunca toca nada que no pusiera la Marea.
 */
final class Restore {
    static final int CHUNKS_PER_TICK = 3;
    private static final int FLAGS = Block.UPDATE_CLIENTS;

    private Restore() {
    }

    static void tick(ServerLevel sl, BurrowData d) {
        if (!d.restored) {
            return;
        }
        RavagedChunks ravaged = RavagedChunks.get(sl);
        Done done = Done.get(sl);
        int view = sl.getServer().getPlayerList().getViewDistance() + 1, n = 0;
        for (ServerPlayer p : sl.players()) {
            int pcx = p.chunkPosition().x, pcz = p.chunkPosition().z;
            for (int r = 0; r <= view && n < CHUNKS_PER_TICK; r++) {
                for (int i = -r; i <= r && n < CHUNKS_PER_TICK; i++) {
                    for (int j = -r; j <= r && n < CHUNKS_PER_TICK; j++) {
                        if (Math.max(Math.abs(i), Math.abs(j)) != r) {
                            continue;
                        }
                        int cx = pcx + i, cz = pcz + j;
                        long k = ChunkPos.asLong(cx, cz);
                        if (done.set.contains(k) || !ravaged.done.contains(k) || sl.getChunkSource().getChunkNow(cx, cz) == null) {
                            continue;
                        }
                        for (int b = 0; b < 256; b++) {
                            column(sl, (cx << 4) + (b & 15), (cz << 4) + (b >> 4));
                        }
                        done.set.add(k);
                        done.setDirty();
                        n++;
                    }
                }
            }
        }
    }

    private static void column(ServerLevel sl, int x, int z) {
        int top = sl.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, top, z);
        boolean crown = true; // el primer tronco quemado desde arriba lleva la copa
        for (int y = top; y > top - 40 && y > sl.getMinBuildHeight(); y--) {
            p.setY(y);
            BlockState s = sl.getBlockState(p);
            if (s.is(Blocks.STRIPPED_DARK_OAK_LOG)) {
                BlockState log = Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, s.getValue(RotatedPillarBlock.AXIS));
                sl.setBlock(p, log, FLAGS);
                if (crown && s.getValue(RotatedPillarBlock.AXIS) == net.minecraft.core.Direction.Axis.Y) {
                    leaves(sl, p.immutable());
                }
                crown = false;
                continue;
            }
            if (s.is(Blocks.AMETHYST_CLUSTER) || s.is(Blocks.SMALL_AMETHYST_BUD) || s.is(Blocks.AMETHYST_BLOCK) || s.is(Blocks.DEAD_BUSH)) {
                sl.setBlock(p, Blocks.AIR.defaultBlockState(), FLAGS);
                continue;
            }
            if (s.isAir() || s.is(Blocks.OAK_LEAVES)) {
                continue;
            }
            if (scar(s)) {
                sl.setBlock(p, Blocks.GRASS_BLOCK.defaultBlockState(), FLAGS);
                BlockPos up = p.above();
                if (sl.getBlockState(up).isAir()) {
                    int h = hash(x, z) % 40;
                    BlockState plant = h < 6 ? Blocks.SHORT_GRASS.defaultBlockState() : h == 6 ? Blocks.POPPY.defaultBlockState()
                        : h == 7 ? Blocks.DANDELION.defaultBlockState() : h == 8 ? Blocks.CORNFLOWER.defaultBlockState() : null;
                    if (plant != null) {
                        sl.setBlock(up, plant, FLAGS);
                    }
                }
            }
            return; // el suelo (restaurado o no): lo de debajo no lo toco
        }
    }

    /** Lo que deja la Marea en el suelo (Ravage.palette y su piedra que llora): vuelve a ser hierba. */
    private static boolean scar(BlockState s) {
        return s.is(Blocks.COARSE_DIRT) || s.is(Blocks.ROOTED_DIRT) || s.is(Blocks.TUFF) || s.is(Blocks.MUD) || s.is(Blocks.SOUL_SOIL)
            || s.is(Blocks.PACKED_MUD) || s.is(Blocks.SCULK) || s.is(Blocks.CRYING_OBSIDIAN);
    }

    /** Una copa redonda de roble alrededor de la punta del tronco (persistente: no se cae aunque no haya mas tronco). */
    private static void leaves(ServerLevel sl, BlockPos top) {
        BlockState leaf = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = -1; dy <= 2; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (dx * dx + dz * dz + dy * dy * 1.5 > 6.5) {
                        continue;
                    }
                    BlockPos q = top.offset(dx, dy, dz);
                    if (sl.getBlockState(q).isAir()) {
                        sl.setBlock(q, leaf, FLAGS);
                    }
                }
            }
        }
    }

    private static int hash(int a, int b) {
        int h = a * 73856093 ^ b * 19349663 ^ 52 * 83492791;
        return (h ^ (h >>> 13)) & 0x7fffffff;
    }

    /** Chunks ya restaurados. */
    static final class Done extends SavedData {
        final LongOpenHashSet set = new LongOpenHashSet();

        static Done get(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Done::new, Done::load, null), "madriguera_restaurado");
        }

        static Done load(CompoundTag tag, HolderLookup.Provider reg) {
            Done r = new Done();
            for (long c : tag.getLongArray("Done")) {
                r.set.add(c);
            }
            return r;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider reg) {
            tag.putLongArray("Done", set.toLongArray());
            return tag;
        }
    }
}
