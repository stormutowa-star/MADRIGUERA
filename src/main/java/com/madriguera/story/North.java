package com.madriguera.story;

import com.madriguera.Reg;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Capitulo 2, geometria y obras: el campamento donde se esconde Nerea y la torre del norte donde esta Iker.
 * Ambos al norte (-Z) de la boca de la madriguera, un poco desviados para que el camino no sea una recta.
 * Se construyen cuando el jugador se acerca (el chunk ya esta cargado), una sola vez (BurrowData.campY / towerY).
 */
public final class North {
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    /** Alto del muro de la torre. El suelo del primer piso (a FLOOR2) tapa el cielo a la planta baja. */
    static final int H = 17, FLOOR2 = 8;

    private North() {
    }

    // ------------------------------------------------------------------ donde

    static BlockPos campXZ(Burrow b) {
        BlockPos m = b.outside(0);
        return new BlockPos(m.getX() + 24, 0, m.getZ() - 170);
    }

    static BlockPos towerXZ(Burrow b) {
        BlockPos m = b.outside(0);
        return new BlockPos(m.getX() - 12, 0, m.getZ() - 330);
    }

    /** Pistas a 1/3 y 2/3 del camino de la boca al campamento. */
    static BlockPos sign(Burrow b, int i) {
        BlockPos m = b.outside(0), c = campXZ(b);
        double k = (i + 1) / 3.0;
        return new BlockPos((int) Math.round(m.getX() + (c.getX() - m.getX()) * k) + (i == 0 ? -6 : 5), 0,
            (int) Math.round(m.getZ() + (c.getZ() - m.getZ()) * k));
    }

    static double distXZ(Entity e, BlockPos p) {
        double dx = e.getX() - (p.getX() + 0.5), dz = e.getZ() - (p.getZ() + 0.5);
        return Math.sqrt(dx * dx + dz * dz);
    }

    static BlockPos camp(BurrowData d) {
        return campXZ(d.burrow).atY(d.campY);
    }

    static BlockPos tower(BurrowData d) {
        return towerXZ(d.burrow).atY(d.towerY);
    }

    // sitios dentro y alrededor de la torre (c = centro, a la altura del suelo; la puerta da al sur, hacia la madriguera)
    static BlockPos door(BlockPos c) {
        return c.offset(0, 0, 4);
    }

    static BlockPos doorFront(BlockPos c) {
        return c.offset(0, 0, 6);
    }

    /** Iker espera aqui, justo detras de la puerta. */
    static BlockPos behindDoor(BlockPos c) {
        return c.offset(0, 0, 2);
    }

    /** Donde Nerea le abraza. */
    static BlockPos hugSpot(BlockPos c) {
        return c.offset(0, 0, 3);
    }

    static BlockPos ikerStool(BlockPos c) {
        return c.offset(-2, 0, 0);
    }

    static BlockPos girlStool(BlockPos c) {
        return c.offset(-2, 0, 1);
    }

    /** Sus sitios: el suelo junto a su taburete (como home(GIRL) en la madriguera). */
    static BlockPos ikerHome(BlockPos c) {
        return c.offset(-1, 0, 0);
    }

    static BlockPos girlHome(BlockPos c) {
        return c.offset(-1, 0, 1);
    }

    static BlockPos radio(BlockPos c) {
        return c.offset(2, 1, -2);
    }

    /** Capitulo 5: Lia Pardo, junto al fuego (al lado del heno), y Anselmo, al otro lado de la lumbre. */
    static BlockPos pardoHome(BlockPos c) {
        return c.offset(1, 0, 1);
    }

    static BlockPos anselmoHome(BlockPos c) {
        return c.offset(1, 0, -1);
    }

    /** Primer hueco libre sobre el suelo en esa columna. */
    static int surfaceY(ServerLevel sl, BlockPos xz) {
        return sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, xz.getX(), xz.getZ());
    }

    // ------------------------------------------------------------------ obras

    /** Una lona sobre cuatro troncos quemados, un fuego apagado y cristales alrededor. Nerea se acurruca debajo, en c. */
    static void buildCamp(ServerLevel sl, BlockPos c) {
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                footing(sl, c.offset(dx, 0, dz), Blocks.PACKED_MUD.defaultBlockState(), 6);
                for (int y = 0; y <= 4; y++) {
                    set(sl, c.offset(dx, y, dz), Blocks.AIR.defaultBlockState());
                }
            }
        }
        BlockState post = Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        for (int dx : new int[]{-2, 2}) {
            for (int dz : new int[]{-1, 1}) {
                set(sl, c.offset(dx, 0, dz), post);
                set(sl, c.offset(dx, 1, dz), post);
            }
        }
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                set(sl, c.offset(dx, 2, dz), Blocks.SPRUCE_SLAB.defaultBlockState()); // la lona: le tapa el cielo
            }
        }
        set(sl, c.offset(0, 0, -1), Blocks.BROWN_CARPET.defaultBlockState());
        set(sl, c.offset(0, 0, 3), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        BlockState cluster = Blocks.AMETHYST_CLUSTER.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.UP);
        set(sl, c.offset(3, 0, -3), cluster);
        set(sl, c.offset(-3, 0, 2), cluster);
        set(sl, c.offset(3, 0, 3), Blocks.SMALL_AMETHYST_BUD.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.UP));
    }

    /** Torre redonda de piedra (radio 4), almenas rotas, puerta de hierro al sur, fuego, taburetes, radio y un piso de arriba. */
    static void buildTower(ServerLevel sl, BlockPos c) {
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                double r = Math.sqrt(dx * dx + dz * dz);
                if (r > 4.6) {
                    continue;
                }
                BlockPos col = c.offset(dx, 0, dz);
                boolean wall = r > 3.5;
                footing(sl, col, Blocks.STONE_BRICKS.defaultBlockState(), 16);
                if (!wall) {
                    set(sl, col.below(), Blocks.SPRUCE_PLANKS.defaultBlockState());
                }
                for (int h = 0; h <= H; h++) {
                    BlockPos p = col.above(h);
                    if (!wall) {
                        boolean floor = h == FLOOR2 && !(dx == 0 && dz == -3); // hueco de la escalera
                        set(sl, p, floor ? Blocks.SPRUCE_PLANKS.defaultBlockState() : Blocks.AIR.defaultBlockState());
                        continue;
                    }
                    int k = hash(dx, dz, h);
                    boolean broken = h >= H - 3 && k % 3 == 0 || h == H && ((dx + dz) & 1) == 0;
                    boolean window = (h == 4 || h == 11) && (dx == 0 || dz == 0) && !(dz > 0 && dx == 0 && h == 4);
                    BlockState stone = k % 5 == 0 ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState()
                        : k % 7 == 0 ? Blocks.CRACKED_STONE_BRICKS.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState();
                    set(sl, p, broken ? Blocks.AIR.defaultBlockState() : window ? Blocks.IRON_BARS.defaultBlockState() : stone);
                }
            }
        }
        // puerta de hierro (no se abre a mano: «atrancada por dentro»)
        BlockState door = Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH);
        set(sl, door(c), door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        set(sl, door(c).above(), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        for (int dz = 5; dz <= 7; dz++) {
            footing(sl, c.offset(0, 0, dz), Blocks.COARSE_DIRT.defaultBlockState(), 6);
            for (int y = 0; y <= 2; y++) {
                set(sl, c.offset(0, y, dz), Blocks.AIR.defaultBlockState());
            }
        }
        // escalera de mano al piso de arriba, pegada al muro norte
        for (int h = 0; h <= FLOOR2; h++) {
            set(sl, c.offset(0, h, -3), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
        }
        // planta baja: el fuego en medio, dos taburetes mirando al fuego, la radio, un barril con lampara, camas de heno
        set(sl, c, facing(Reg.FOGATA, Direction.SOUTH));
        set(sl, ikerStool(c), facing(Reg.TABURETE, Direction.EAST));
        set(sl, girlStool(c), facing(Reg.TABURETE, Direction.EAST));
        set(sl, c.offset(2, 0, -2), Blocks.BARREL.defaultBlockState());
        set(sl, radio(c), facing(Reg.RADIO, Direction.WEST));
        set(sl, c.offset(-2, 0, -2), Blocks.BARREL.defaultBlockState());
        set(sl, c.offset(-2, 1, -2), Reg.LAMPARA.defaultBlockState());
        set(sl, c.offset(2, 0, -1), Blocks.CHEST.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.WEST));
        set(sl, c.offset(2, 0, 1), Blocks.HAY_BLOCK.defaultBlockState());
        set(sl, c.offset(2, 0, 2), Blocks.HAY_BLOCK.defaultBlockState());
        set(sl, c.offset(2, 1, 1), Blocks.RED_CARPET.defaultBlockState());
        set(sl, c.offset(2, 1, 2), Blocks.WHITE_CARPET.defaultBlockState());
        // arriba: las camas de los que han bajado al rio
        for (int[] bed : new int[][]{{2, 0}, {2, 1}, {-2, 1}, {-2, 2}}) {
            set(sl, c.offset(bed[0], FLOOR2 + 1, bed[1]), Blocks.HAY_BLOCK.defaultBlockState());
            set(sl, c.offset(bed[0], FLOOR2 + 2, bed[1]), (bed[1] & 1) == 0 ? Blocks.BROWN_CARPET.defaultBlockState() : Blocks.LIGHT_GRAY_CARPET.defaultBlockState());
        }
        set(sl, c.offset(0, FLOOR2 + 1, 2), Reg.LAMPARA.defaultBlockState());
    }

    // ------------------------------------------------------------------ utilidades

    /** Rellena por debajo de p hasta dar con suelo firme (o 'depth' bloques), para que nada quede flotando. */
    static void footing(ServerLevel sl, BlockPos p, BlockState fill, int depth) {
        for (int k = 1; k <= depth; k++) {
            BlockPos q = p.below(k);
            BlockState s = sl.getBlockState(q);
            if (k > 1 && s.getFluidState().isEmpty() && s.isFaceSturdy(sl, q, Direction.UP)) {
                return;
            }
            set(sl, q, fill);
        }
    }

    static BlockState facing(Block b, Direction d) {
        return b.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, d);
    }

    static void set(ServerLevel sl, BlockPos p, BlockState s) {
        sl.setBlock(p, s, FLAGS);
    }

    static int hash(int a, int b, int c) {
        int h = a * 73856093 ^ b * 19349663 ^ c * 83492791;
        return (h ^ (h >>> 13)) & 0x7fffffff;
    }
}
