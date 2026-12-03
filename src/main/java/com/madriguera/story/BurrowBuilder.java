package com.madriguera.story;

import com.madriguera.Reg;
import com.madriguera.block.RoundDoorBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.Heightmap;

/** Excava y amuebla la madriguera bloque a bloque en el mundo real (sin estructuras NBT). */
public final class BurrowBuilder {
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private final ServerLevel level;
    private final Burrow b;

    private BurrowBuilder(ServerLevel level, Burrow b) {
        this.level = level;
        this.b = b;
    }

    /** Busca un sitio delante del jugador donde la boca quede en tierra firme y el salon bajo suelo de verdad. */
    public static Burrow plan(ServerLevel level, BlockPos player, Direction facing) {
        Direction[] order = {facing, facing.getClockWise(), facing.getCounterClockWise(), facing.getOpposite()};
        Burrow best = null;
        int bestRise = Integer.MIN_VALUE;
        for (int dist : new int[]{14, 20, 26}) {
            for (Direction d : order) {
                Burrow b = fit(level, player.relative(d, dist), d);
                if (b == null) {
                    continue;
                }
                // cuanto sube el terreno justo detras de la puerta: una ladera esconde mejor la entrada
                BlockPos back = b.at(1 - b.steps(), 0, 0);
                int rise = Math.min(4, surface(level, back.getX(), back.getZ()) - (b.origin().getY() + b.steps()));
                if (rise > bestRise) {
                    best = b;
                    bestRise = rise;
                }
            }
            if (bestRise >= 2) {
                break;
            }
        }
        if (best != null) {
            return best;
        }
        BlockPos m = player.relative(facing, 14);
        int s = surface(level, m.getX(), m.getZ());
        return new Burrow(new BlockPos(m.getX(), s - 10, m.getZ()).relative(facing, 13), facing, 10);
    }

    private static int surface(ServerLevel level, int x, int z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
    }

    private static Burrow fit(ServerLevel level, BlockPos outside, Direction d) {
        int s = surface(level, outside.getX(), outside.getZ());
        if (!level.getFluidState(new BlockPos(outside.getX(), s - 1, outside.getZ())).isEmpty()) {
            return null;
        }
        for (int n = 9; n <= 15; n++) {
            // la boca exterior esta en f = -4-n, asi que el origen queda n+4 bloques mas alla
            BlockPos o = new BlockPos(outside.getX(), s - n, outside.getZ()).relative(d, n + 4);
            Burrow b = new Burrow(o, d, n);
            if (o.getY() < level.getMinBuildHeight() + 6) {
                return null;
            }
            int min = Integer.MAX_VALUE;
            boolean wet = false;
            for (int f = 0; f <= 12; f += 2) {
                for (int r = -7; r <= 7; r += 2) {
                    BlockPos c = b.at(f, r, 0);
                    int h = surface(level, c.getX(), c.getZ());
                    min = Math.min(min, h);
                    wet |= !level.getFluidState(new BlockPos(c.getX(), h - 1, c.getZ())).isEmpty();
                }
            }
            if (wet) {
                return null;
            }
            if (min - o.getY() >= 8) {
                return b;
            }
        }
        return null;
    }

    public static void build(ServerLevel level, Burrow b) {
        BurrowBuilder w = new BurrowBuilder(level, b);
        w.hall();
        w.mound();
        w.tunnel();
        w.entrance();
        w.furnish();
    }

    // ------------------------------------------------------------------ utilidades

    private void set(int f, int r, int y, BlockState s) {
        level.setBlock(b.at(f, r, y), s, FLAGS);
    }

    private void set(int f, int r, int y, Block block) {
        set(f, r, y, block.defaultBlockState());
    }

    private Direction.Axis rAxis() {
        return b.right().getAxis();
    }

    private BlockState log(Block block, Direction.Axis axis) {
        return block.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
    }

    private BlockState facing(Block block, Direction d) {
        return block.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, d);
    }

    private static int hash(int a, int b2, int c) {
        int h = a * 73856093 ^ b2 * 19349663 ^ c * 83492791;
        return (h ^ (h >>> 13)) & 0x7fffffff;
    }

    private BlockState earth(int f, int r, int y) {
        return switch (hash(f, r, y) % 5) {
            case 0 -> Blocks.ROOTED_DIRT.defaultBlockState();
            case 1 -> Blocks.COARSE_DIRT.defaultBlockState();
            default -> Blocks.PACKED_MUD.defaultBlockState();
        };
    }

    private void roundDoor(int f, int y, boolean open) {
        RoundDoorBlock.place(level, b.at(f, 0, y), b.fwd(), open, FLAGS);
    }

    private BlockState lantern(boolean hanging) {
        return Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, hanging);
    }

    private BlockState candles(Block candle, int n) {
        return candle.defaultBlockState().setValue(CandleBlock.CANDLES, n).setValue(CandleBlock.LIT, true);
    }

    // ------------------------------------------------------------------ salon

    private void hall() {
        Direction.Axis ra = rAxis();
        for (int f = 0; f <= 12; f++) {
            for (int r = -7; r <= 7; r++) {
                for (int y = -2; y <= 6; y++) {
                    boolean wall = f == 0 || f == 12 || r == -7 || r == 7;
                    BlockState s;
                    if (y == -2 || y == 6) {
                        s = earth(f, r, y);
                    } else if (y == -1) {
                        s = wall ? Blocks.PACKED_MUD.defaultBlockState()
                            : (f >= 9 && f <= 10 && Math.abs(r) <= 1) ? Blocks.BRICKS.defaultBlockState() : Blocks.SPRUCE_PLANKS.defaultBlockState();
                    } else if (y == 5) {
                        s = wall ? Blocks.PACKED_MUD.defaultBlockState()
                            : f % 3 == 0 ? log(Blocks.STRIPPED_SPRUCE_LOG, ra) : Blocks.SPRUCE_PLANKS.defaultBlockState();
                    } else if (wall) {
                        if (f == 12 && Math.abs(r) <= 2) {
                            s = Blocks.BRICKS.defaultBlockState();
                        } else if (f == 0 && (Math.abs(r) == 2 || Math.abs(r) == 6) || Math.abs(r) == 7 && f % 3 == 0 || f == 12 && Math.abs(r) == 5) {
                            s = log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Y);
                        } else {
                            s = y == 0 ? Blocks.MUD_BRICKS.defaultBlockState() : Blocks.PACKED_MUD.defaultBlockState();
                        }
                    } else {
                        s = Blocks.AIR.defaultBlockState();
                    }
                    set(f, r, y, s);
                }
            }
        }
        // dintel y puerta de abeto (abierta: las nutrias la cierran al entrar)
        for (int r = -1; r <= 1; r++) {
            set(0, r, 2, log(Blocks.STRIPPED_SPRUCE_LOG, ra));
        }
        roundDoor(0, 0, true);
        // cornisa redondeada: escaleras invertidas contra las paredes
        BlockState st = Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.HALF, Half.TOP);
        for (int f = 1; f <= 11; f++) {
            set(f, -6, 4, st.setValue(StairBlock.FACING, b.right().getOpposite()));
            set(f, 6, 4, st.setValue(StairBlock.FACING, b.right()));
        }
        for (int r = -5; r <= 5; r++) {
            set(1, r, 4, st.setValue(StairBlock.FACING, b.fwd().getOpposite()));
            set(11, r, 4, st.setValue(StairBlock.FACING, b.fwd()));
        }
    }

    // ------------------------------------------------------------------ tunel

    private void tunnel() {
        Direction.Axis ra = rAxis();
        // rellano frente a la puerta
        for (int r = -2; r <= 2; r++) {
            for (int y = -2; y <= 4; y++) {
                boolean side = Math.abs(r) == 2;
                BlockState s = y == -2 ? earth(-1, r, y) : y == -1 ? (side ? Blocks.PACKED_MUD.defaultBlockState() : Blocks.SPRUCE_PLANKS.defaultBlockState())
                    : y == 4 ? log(Blocks.STRIPPED_SPRUCE_LOG, ra) : side ? earth(-1, r, y) : Blocks.AIR.defaultBlockState();
                set(-1, r, y, s);
            }
        }
        set(-1, -1, 3, lantern(true));
        BlockState stair = Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, b.fwd().getOpposite()).setValue(StairBlock.HALF, Half.BOTTOM);
        int n = b.steps();
        for (int k = 1; k <= n; k++) {
            int f = -1 - k;
            boolean frame = k % 3 == 0;
            for (int r = -2; r <= 2; r++) {
                boolean side = Math.abs(r) == 2;
                for (int y = k - 3; y <= k + 5; y++) {
                    BlockState s;
                    if (y == k + 5 || y == k - 3) {
                        s = earth(f, r, y);
                    } else if (y == k + 4) {
                        s = frame ? log(Blocks.STRIPPED_SPRUCE_LOG, ra) : side ? earth(f, r, y) : hash(f, r, y) % 3 == 0 ? Blocks.ROOTED_DIRT.defaultBlockState() : Blocks.SPRUCE_PLANKS.defaultBlockState();
                    } else if (side) {
                        s = frame && y >= k && y <= k + 3 ? log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Y) : earth(f, r, y);
                    } else if (y == k - 2) {
                        s = Blocks.DIRT.defaultBlockState();
                    } else if (y == k - 1) {
                        s = stair;
                    } else {
                        s = Blocks.AIR.defaultBlockState();
                    }
                    set(f, r, y, s);
                }
            }
            if (k % 4 == 2) {
                set(f, k % 8 == 2 ? 1 : -1, k + 3, lantern(true));
            } else if (k % 4 == 0) {
                set(f, hash(f, 0, k) % 2 == 0 ? 1 : -1, k + 3, Blocks.HANGING_ROOTS);
            }
            // si el techo asoma por encima del terreno, lo cubrimos con cesped: un montecillo
            for (int r = -2; r <= 2; r++) {
                if (level.getBlockState(b.at(f, r, k + 6)).isAir()) {
                    set(f, r, k + 6, Blocks.GRASS_BLOCK);
                }
            }
        }
    }

    // ------------------------------------------------------------------ entrada

    private boolean soft(BlockState s) {
        return s.isAir() || s.canBeReplaced();
    }

    /** Lomita redondeada de tierra y cesped sobre la puerta: solo rellena huecos, nunca excava el terreno. */
    private void mound() {
        int n = b.steps(), fi = -2 - n;
        for (int f = fi; f <= fi + 6; f++) {
            for (int r = -4; r <= 4; r++) {
                double df = (f - (fi + 2.5)) / 3.6, dr = r / 4.3;
                double k = 1.0 - df * df - dr * dr;
                if (k <= 0) {
                    continue;
                }
                int top = n + 1 + (int) Math.round(2.4 * k);
                for (int y = n - 1; y <= top; y++) {
                    BlockPos p = b.at(f, r, y);
                    if (soft(level.getBlockState(p))) {
                        level.setBlock(p, (y == top ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState(), FLAGS);
                    }
                }
                BlockPos above = b.at(f, r, top + 1);
                if (level.getBlockState(above).isAir() && hash(f, r, top) % 5 == 0) {
                    BlockState plant = switch (hash(r, f, 3) % 4) {
                        case 0 -> Blocks.FERN.defaultBlockState();
                        case 1 -> Blocks.DANDELION.defaultBlockState();
                        case 2 -> Blocks.POPPY.defaultBlockState();
                        default -> Blocks.SHORT_GRASS.defaultBlockState();
                    };
                    level.setBlock(above, plant, FLAGS);
                }
            }
        }
    }

    /** Puertecita redonda de abeto metida en la tierra, con un farolillo en el suelo. */
    private void entrance() {
        int n = b.steps(), fi = -2 - n;
        // marco de tierra alrededor del hueco y suelo firme debajo
        for (int r = -1; r <= 1; r++) {
            for (int y = n - 1; y <= n + 2; y++) {
                if (r != 0 || y == n - 1 || y == n + 2) {
                    set(fi, r, y, y == n - 1 ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.ROOTED_DIRT.defaultBlockState());
                }
            }
        }
        roundDoor(fi, n, false);
        // delante: si es ladera, se recorta un poquito para llegar a la puerta; camino de tierra
        for (int f = fi - 2; f <= fi - 1; f++) {
            for (int r = -1; r <= 1; r++) {
                for (int y = n; y <= n + 2; y++) {
                    if (!soft(level.getBlockState(b.at(f, r, y))) || y <= n + 1) {
                        set(f, r, y, Blocks.AIR.defaultBlockState());
                    }
                }
                if (soft(level.getBlockState(b.at(f, r, n - 1))) || r == 0) {
                    set(f, r, n - 1, r == 0 ? Blocks.DIRT_PATH.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState());
                }
            }
        }
        // nada en el suelo justo delante de la puerta: una alfombra subia al jugador 1/16 y ya no cabia agachado
        set(fi - 1, 1, n, lantern(false));
    }

    // ------------------------------------------------------------------ muebles

    private void furnish() {
        Direction toDoor = b.fwd().getOpposite();
        Direction.Axis fa = b.fwd().getAxis(), ra = rAxis();
        // ---- chimenea de piedra al fondo (f = 11), con la fogata y lena dentro
        BlockState stone = Blocks.STONE_BRICKS.defaultBlockState();
        for (int r = -2; r <= 2; r++) {
            for (int y = 0; y <= 4; y++) {
                boolean jamb = Math.abs(r) == 2 && y <= 2, lintel = y == 2, breast = y >= 3 && Math.abs(r) <= 1;
                if (jamb || lintel || breast) {
                    set(11, r, y, (hash(11, r, y) % 4 == 0) ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState()
                        : r == 0 && y == 2 ? Blocks.CHISELED_STONE_BRICKS.defaultBlockState() : stone);
                }
            }
        }
        set(11, 0, 0, facing(Reg.FOGATA, toDoor));
        set(11, -1, 0, log(Blocks.SPRUCE_LOG, fa));
        set(11, 1, 0, log(Blocks.SPRUCE_LOG, fa));
        set(11, -1, 1, Blocks.AIR);
        set(11, 0, 1, Blocks.AIR);
        set(11, 1, 1, Blocks.AIR);
        // hogar de piedra delante y repisa de abeto con velas y la radio
        for (int f = 10; f <= 11; f++) {
            for (int r = f == 10 ? -3 : -1; r <= (f == 10 ? 3 : 1); r++) {
                set(f, r, -1, (hash(f, r, -1) % 3 == 0) ? Blocks.COBBLESTONE.defaultBlockState() : stone);
            }
        }
        for (int r = -2; r <= 2; r++) {
            set(10, r, 2, Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
        }
        set(10, -2, 3, candles(Blocks.CANDLE, 3));
        set(10, 2, 3, candles(Blocks.CANDLE, 2));
        set(10, -1, 3, Blocks.POTTED_FERN);
        set(10, 0, 3, facing(Reg.RADIO, toDoor));
        // lenero a la derecha de la chimenea
        set(11, 3, 0, log(Blocks.SPRUCE_LOG, ra));
        set(11, 4, 0, log(Blocks.SPRUCE_LOG, ra));
        set(11, 3, 1, log(Blocks.SPRUCE_LOG, ra));
        // ---- alfombra frente al fuego y los asientos en semicirculo, pegados al hogar
        for (int f = 6; f <= 9; f++) {
            for (int r = -3; r <= 3; r++) {
                boolean border = f == 6 || f == 9 || Math.abs(r) == 3;
                set(f, r, 0, border ? Blocks.RED_CARPET : (f == 7 || f == 8) && r == 0 ? Blocks.YELLOW_CARPET : Blocks.ORANGE_CARPET);
            }
        }
        set(9, -3, 0, facing(Reg.SILLON, b.right()));
        set(9, 3, 0, facing(Reg.SILLON, b.right().getOpposite()));
        set(7, 0, 0, facing(Reg.SILLON, b.fwd()));
        set(7, -2, 0, facing(Reg.TABURETE, b.fwd()));
        set(7, 2, 0, facing(Reg.TABURETE, b.fwd()));
        // mesita junto al sillon, con una lampara de aceite
        set(8, -4, 0, Reg.MESA);
        set(8, -4, 1, Reg.LAMPARA);
        // ---- mesa con tarta y velas, taburetes
        set(3, 4, 0, Reg.MESA);
        set(3, 5, 0, Reg.MESA);
        set(3, 4, 1, Reg.LAMPARA);
        set(3, 5, 1, Blocks.CAKE);
        set(2, 4, 0, facing(Reg.TABURETE, b.fwd()));
        set(2, 5, 0, facing(Reg.TABURETE, b.fwd()));
        set(4, 4, 0, facing(Reg.TABURETE, toDoor));
        set(4, 5, 0, facing(Reg.TABURETE, toDoor));
        // cocina: olla (caldero con agua), ahumador apagado, barriles
        set(1, 6, 0, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        set(1, 5, 0, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
        set(1, 4, 0, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
        set(1, 4, 1, Blocks.POTTED_FERN);
        set(2, 6, 0, facing(Blocks.SMOKER, b.right().getOpposite()));
        // pared izquierda: librerias (el mapa de las madrigueras) con macetas y una vela
        for (int f = 2; f <= 5; f++) {
            set(f, -6, 0, Blocks.BOOKSHELF);
            set(f, -6, 1, Blocks.BOOKSHELF);
        }
        set(2, -6, 2, Blocks.POTTED_FERN);
        set(3, -6, 2, Reg.LAMPARA);
        set(4, -6, 2, Blocks.POTTED_AZALEA);
        set(5, -6, 2, Blocks.POTTED_RED_MUSHROOM);
        set(1, -6, 0, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
        set(1, -6, 1, Reg.LAMPARA); // un punto de luz junto a la puerta del salon
        set(1, -5, 0, Blocks.MOSS_CARPET);
        // camas de heno al fondo a la izquierda
        set(11, -6, 0, Blocks.HAY_BLOCK);
        set(11, -5, 0, Blocks.HAY_BLOCK);
        set(10, -6, 0, Blocks.HAY_BLOCK);
        set(11, -6, 1, Blocks.WHITE_CARPET);
        set(11, -5, 1, Blocks.LIGHT_BLUE_CARPET);
        set(10, -6, 1, Blocks.LIME_CARPET);
        // pared derecha: cofre, telar de mama, vasija, barriles
        set(6, 6, 0, facing(Blocks.CHEST, b.right().getOpposite()));
        set(7, 6, 0, Blocks.DECORATED_POT);
        set(9, 6, 0, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
        set(9, 6, 1, candles(Blocks.ORANGE_CANDLE, 2));
        set(10, 6, 0, facing(Blocks.LOOM, b.right().getOpposite()));
        set(11, 6, 0, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
        set(11, 5, 0, Blocks.POTTED_DEAD_BUSH);
        // sin farolillos colgando: la luz es la del fuego, cuatro lamparas de aceite y las velas (rincones en penumbra a proposito)
        set(4, -5, 4, Blocks.HANGING_ROOTS);
        set(7, 5, 4, Blocks.HANGING_ROOTS);
        set(10, -3, 4, Blocks.HANGING_ROOTS);
        set(2, 2, 4, Blocks.HANGING_ROOTS);
        set(5, -2, 4, Blocks.HANGING_ROOTS);
    }
}
