package com.madriguera.story;

import static com.madriguera.story.North.facing;
import static com.madriguera.story.North.footing;
import static com.madriguera.story.North.hash;
import static com.madriguera.story.North.set;

import com.madriguera.Reg;
import com.madriguera.block.EstufaBlock;
import com.madriguera.block.FaroLampBlock;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.Vec3;

/**
 * Capitulo 3, geometria y obras: el farol en el camino, el barco varado (la confesion) y el faro sobre el cabo,
 * con el fondo que el mar dejo al apartarse a sus pies. Todo al nordeste de la torre del norte. Se construye al acercarte, una vez (BurrowData.restY / faroY).
 */
final class Coast {
    /** Altura del fuste del faro (escalones 0..H: el ultimo, el 27, ya esta en el suelo de la galeria). */
    static final int H = 26;
    /** La escalera de caracol: 8 casillas alrededor del pilar central, un escalon mas alto en cada una. */
    static final int[][] RING = {{1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}, {0, -1}, {1, -1}};

    private Coast() {
    }

    // ------------------------------------------------------------------ donde (relativo a la boca de la madriguera; la torre esta en -12, -330)

    private static BlockPos fromMouth(Burrow b, int dx, int dz) {
        BlockPos m = b.outside(0);
        return new BlockPos(m.getX() + dx, 0, m.getZ() + dz);
    }

    static BlockPos faroXZ(Burrow b) {
        return fromMouth(b, 190, -450);
    }

    /** El barco varado, a mitad de camino entre la torre y el faro. */
    static BlockPos restXZ(Burrow b) {
        return fromMouth(b, 95, -392);
    }

    /** El farol encendido (camino del barco) y las huellas del reves (camino del faro). */
    static BlockPos sign(Burrow b, int i) {
        return i == 0 ? fromMouth(b, 33, -361) : fromMouth(b, 141, -418);
    }

    static BlockPos faro(BurrowData d) {
        return faroXZ(d.burrow).atY(d.faroY);
    }

    static BlockPos rest(BurrowData d) {
        return restXZ(d.burrow).atY(d.restY);
    }

    static double rOut(int h) {
        return 5.0 - 1.6 * h / H;
    }

    static BlockPos lamp(BlockPos c) {
        return c.above(H + 1);
    }

    /** Donde espera Anselmo, arriba en la linterna, junto a la luz. */
    static BlockPos lantern(BlockPos c) {
        return c.offset(-1, H + 1, 0);
    }

    static BlockPos door(BlockPos c) {
        return c.offset(0, 0, 5);
    }

    static BlockPos doorFront(BlockPos c) {
        return c.offset(0, 0, 7);
    }

    static BlockPos girlSpot(BlockPos c) {
        return c.offset(-1, 0, 8);
    }

    static BlockPos anselmoFront(BlockPos c) {
        return c.offset(1, 0, 7);
    }

    static BlockPos radio(BlockPos c) {
        return c.offset(11, 1, -2);
    }

    private static BlockPos ring(BlockPos c, int h) {
        int[] r = RING[Math.floorMod(h, 8)];
        return c.offset(r[0], h, r[1]);
    }

    /** Anselmo baja de la linterna: escalon a escalon por la caracola, rodea el pilar y sale por la puerta. */
    static BlockPos[] descent(BlockPos c) {
        List<BlockPos> p = new ArrayList<>();
        for (int h = H; h >= 0; h--) {
            p.add(ring(c, h).above()); // de pie sobre el escalon h
        }
        int[][] out = {{1, -1}, {2, -1}, {2, 0}, {2, 1}, {2, 2}, {1, 2}, {0, 3}, {0, 4}, {0, 5}, {0, 6}};
        for (int[] o : out) {
            p.add(c.offset(o[0], 0, o[1]));
        }
        p.add(anselmoFront(c));
        return p.toArray(new BlockPos[0]);
    }

    // ------------------------------------------------------------------ obras del camino

    /** Un poste quemado con un brazo y un farol de barco encendido colgando. */
    static void buildPole(ServerLevel sl, BlockPos g) {
        BlockState post = Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        footing(sl, g, Blocks.COARSE_DIRT.defaultBlockState(), 4);
        for (int y = 0; y < 4; y++) {
            set(sl, g.above(y), post);
        }
        set(sl, g.offset(1, 3, 0), Blocks.SPRUCE_FENCE.defaultBlockState().setValue(BlockStateProperties.WEST, true));
        set(sl, g.offset(1, 2, 0), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    /** El barco de pesca volcado en mitad de la ceniza, con la tiza en el casco. c = donde os parais. */
    static void buildRest(ServerLevel sl, BlockPos c) {
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -5; dz <= 3; dz++) {
                BlockPos col = c.offset(dx, 0, dz);
                footing(sl, col, hash(dx, dz, 3) % 3 == 0 ? Blocks.SAND.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState(), 5);
                for (int y = 0; y <= 3; y++) {
                    set(sl, col.above(y), Blocks.AIR.defaultBlockState());
                }
            }
        }
        boat(sl, c.offset(-2, 0, -2), true);
        set(sl, c, Blocks.SPRUCE_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.SOUTH));
        chalk(sl, c, "NO MIRÉIS", "ATRÁS");
        set(sl, c.offset(3, 0, -3), Blocks.BARREL.defaultBlockState());
        set(sl, c.offset(-3, 0, -4), Blocks.COBWEB.defaultBlockState()); // un jiron de red
        set(sl, c.offset(3, 0, 1), Blocks.CHAIN.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
    }

    /** Cambia la tiza del casco (el letrero esta justo delante de c). */
    static void chalk(ServerLevel sl, BlockPos c, String l1, String l2) {
        BlockPos at = c;
        if (sl.getBlockEntity(at) instanceof SignBlockEntity s) {
            SignText t = new SignText().setMessage(1, Component.literal(l1)).setMessage(2, Component.literal(l2))
                .setColor(DyeColor.WHITE).setHasGlowingText(true);
            s.setText(t, true);
            s.setWaxed(true); // nadie lo puede borrar... salvo quien lo escribio
            s.setChanged();
            BlockState st = sl.getBlockState(at);
            sl.sendBlockUpdated(at, st, st, Block.UPDATE_CLIENTS);
        }
    }

    /** Barca de 5 de largo a lo largo de X (x 0..4, z -1..1 respecto a base). Volcada: la quilla arriba. */
    private static void boat(ServerLevel sl, BlockPos base, boolean overturned) {
        Half half = overturned ? Half.TOP : Half.BOTTOM;
        int keelY = overturned ? 1 : 0;
        for (int x = 1; x <= 3; x++) {
            set(sl, base.offset(x, keelY, 0), Blocks.SPRUCE_PLANKS.defaultBlockState());
            set(sl, base.offset(x, 0, -1), stair(Blocks.SPRUCE_STAIRS, Direction.NORTH, half));
            set(sl, base.offset(x, 0, 1), stair(Blocks.SPRUCE_STAIRS, Direction.SOUTH, half));
            if (overturned) {
                set(sl, base.offset(x, 0, 0), Blocks.AIR.defaultBlockState());
            }
        }
        set(sl, base.offset(0, keelY, 0), stair(Blocks.SPRUCE_STAIRS, Direction.WEST, half));
        set(sl, base.offset(4, keelY, 0), stair(Blocks.SPRUCE_STAIRS, Direction.EAST, half));
        if (!overturned) {
            set(sl, base.offset(2, 1, 0), Blocks.SPRUCE_FENCE.defaultBlockState()); // el mastil partido
            set(sl, base.offset(2, 2, 0), Blocks.SPRUCE_FENCE.defaultBlockState());
            set(sl, base.offset(1, 1, -1), Blocks.SPRUCE_SLAB.defaultBlockState());
        }
    }

    private static BlockState stair(Block b, Direction d, Half h) {
        return b.defaultBlockState().setValue(StairBlock.FACING, d).setValue(StairBlock.HALF, h);
    }

    // ------------------------------------------------------------------ el faro

    /**
     * El cabo de roca, el fondo del mar al descubierto al norte (arena, corales muertos, barcas varadas y un muelle que acaba en el aire),
     * el faro rayado de rojo y blanco con su escalera de caracol, galeria, linterna y cupula de cobre, y la casa del farero.
     */
    static void buildFaro(ServerLevel sl, BlockPos c) {
        headland(sl, c);
        seabed(sl, c);
        tower(sl, c);
        top(sl, c);
        cottage(sl, c);
        pier(sl, c);
    }

    private static void headland(ServerLevel sl, BlockPos c) {
        for (int dx = -17; dx <= 17; dx++) {
            for (int dz = -17; dz <= 17; dz++) {
                double edge = 13.0 + (hash(dx, dz, 1) % 100) / 40.0 - 1.2;
                double r = Math.sqrt(dx * dx + dz * dz);
                if (r > edge) {
                    continue;
                }
                BlockPos col = c.offset(dx, 0, dz);
                boolean rim = r > edge - 2.0;
                int k = hash(dx, dz, 2);
                BlockState rock = k % 4 == 0 ? Blocks.TUFF.defaultBlockState() : k % 4 == 1 ? Blocks.ANDESITE.defaultBlockState()
                    : Blocks.STONE.defaultBlockState();
                BlockState top = rim ? rock : k % 5 == 0 ? Blocks.GRAVEL.defaultBlockState() : k % 5 == 1 ? Blocks.MOSS_BLOCK.defaultBlockState()
                    : Blocks.COARSE_DIRT.defaultBlockState();
                footing(sl, col, rock, 14);
                set(sl, col.below(), top);
                for (int y = 0; y <= 8; y++) {
                    set(sl, col.above(y), Blocks.AIR.defaultBlockState());
                }
                if (rim && k % 7 == 0) { // penascos en el borde del cabo
                    set(sl, col, rock);
                    if (k % 3 == 0) {
                        set(sl, col.above(), Blocks.COBBLESTONE.defaultBlockState());
                    }
                }
            }
        }
    }

    /** El anillo de fondo que el mar dejo al apartarse del cabo (al norte; mas alla sigue el agua): arena gris y barro, corales muertos, conchas, y dos barcas tumbadas. */
    private static void seabed(ServerLevel sl, BlockPos c) {
        for (int dx = -30; dx <= 30; dx++) {
            for (int dz = -36; dz <= -6; dz++) {
                double r = Math.sqrt(dx * dx + dz * dz);
                if (r < 14.5 || r > 36) {
                    continue;
                }
                BlockPos xz = c.offset(dx, 0, dz);
                int y = North.surfaceY(sl, xz);
                BlockPos g = xz.atY(y);
                int k = hash(dx, dz, 5);
                set(sl, g.below(), k % 6 == 0 ? Blocks.GRAVEL.defaultBlockState() : k % 6 == 1 ? Blocks.MUD.defaultBlockState()
                    : k % 6 == 2 ? Blocks.CLAY.defaultBlockState() : Blocks.SAND.defaultBlockState());
                for (int up = 0; up <= 4; up++) {
                    set(sl, g.above(up), Blocks.AIR.defaultBlockState());
                }
                int deco = k % 23;
                BlockState d = deco == 0 ? Blocks.DEAD_BRAIN_CORAL_BLOCK.defaultBlockState()
                    : deco == 1 ? Blocks.DEAD_TUBE_CORAL_BLOCK.defaultBlockState()
                    : deco == 2 ? dry(Blocks.DEAD_FIRE_CORAL_FAN) : deco == 3 ? dry(Blocks.DEAD_HORN_CORAL)
                    : deco == 4 ? dry(Blocks.DEAD_BUBBLE_CORAL_FAN) : deco == 5 ? Blocks.DEAD_BUSH.defaultBlockState() : null;
                if (d != null) {
                    set(sl, g, d);
                }
            }
        }
        for (int[] w : new int[][]{{-11, -22}, {7, -29}}) {
            BlockPos xz = c.offset(w[0], 0, w[1]);
            boat(sl, xz.atY(North.surfaceY(sl, xz)), false);
        }
    }

    private static BlockState dry(Block coral) {
        return coral.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, false);
    }

    private static void tower(ServerLevel sl, BlockPos c) {
        // zocalo de piedra con un faldon de escalones alrededor
        for (int dx = -7; dx <= 7; dx++) {
            for (int dz = -7; dz <= 7; dz++) {
                double r = Math.sqrt(dx * dx + dz * dz);
                BlockPos col = c.offset(dx, 0, dz);
                if (r <= 5.0) {
                    footing(sl, col, Blocks.STONE_BRICKS.defaultBlockState(), 16);
                    set(sl, col.below(), r <= 3.8 ? Blocks.SMOOTH_STONE.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState());
                } else if (r <= 6.2 && !(dx == 0 && dz > 0)) {
                    footing(sl, col, Blocks.STONE_BRICKS.defaultBlockState(), 8);
                    set(sl, col, stair(Blocks.STONE_BRICK_STAIRS, Direction.getNearest(-dx, 0, -dz), Half.BOTTOM));
                }
            }
        }
        // el fuste: troncocono hueco, bandas rojas y blancas (pintura vieja: algo de calcita y terracota)
        for (int h = 0; h <= H - 1; h++) {
            double ro = rOut(h), ri = ro - 1.2;
            boolean red = h >= 3 && (h - 3) / 4 % 2 == 0;
            for (int dx = -5; dx <= 5; dx++) {
                for (int dz = -5; dz <= 5; dz++) {
                    double r = Math.sqrt(dx * dx + dz * dz);
                    if (r > ro) {
                        continue;
                    }
                    BlockPos p = c.offset(dx, h, dz);
                    if (r <= ri) {
                        set(sl, p, Blocks.AIR.defaultBlockState());
                        continue;
                    }
                    int k = hash(dx, dz, h) % 9;
                    BlockState s = h < 3 ? (k == 0 ? Blocks.MOSSY_STONE_BRICKS : k == 1 ? Blocks.CRACKED_STONE_BRICKS : Blocks.STONE_BRICKS).defaultBlockState()
                        : red ? (k == 0 ? Blocks.RED_TERRACOTTA : Blocks.RED_CONCRETE).defaultBlockState()
                        : (k == 0 ? Blocks.CALCITE : Blocks.WHITE_CONCRETE).defaultBlockState();
                    set(sl, p, s);
                }
            }
        }
        // ventanucos en espiral (dos de alto), siguiendo la escalera
        for (int h : new int[]{6, 12, 18}) {
            double a = h * 0.9;
            int wx = (int) Math.round(Math.cos(a) * (rOut(h) - 0.4)), wz = (int) Math.round(Math.sin(a) * (rOut(h) - 0.4));
            if (wz > 0 && Math.abs(wx) < 2) {
                wz = -wz; // nunca encima de la puerta
            }
            set(sl, c.offset(wx, h, wz), Blocks.GLASS_PANE.defaultBlockState());
            set(sl, c.offset(wx, h + 1, wz), Blocks.GLASS_PANE.defaultBlockState());
        }
        // puerta (entreabierta) por un vano de dos de fondo, y el camino de tierra hasta ella
        set(sl, c.offset(0, 0, 4), Blocks.AIR.defaultBlockState());
        set(sl, c.offset(0, 1, 4), Blocks.AIR.defaultBlockState());
        BlockState door = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH).setValue(DoorBlock.OPEN, true);
        set(sl, door(c), door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        set(sl, door(c).above(), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        for (int dz = 6; dz <= 10; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                set(sl, c.offset(dx, -1, dz), dx == 0 ? Blocks.DIRT_PATH.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState());
                set(sl, c.offset(dx, 0, dz), Blocks.AIR.defaultBlockState());
            }
        }
        // pilar central y escalera de caracol (27 escalones; el ultimo asoma al suelo de la galeria)
        for (int h = 0; h <= H; h++) {
            set(sl, c.above(h), Blocks.POLISHED_ANDESITE.defaultBlockState());
            int[] r = RING[h % 8], prev = RING[(h + 7) % 8];
            Direction up = Direction.fromDelta(r[0] - prev[0], 0, r[1] - prev[1]);
            set(sl, ring(c, h), stair(Blocks.SPRUCE_STAIRS, up == null ? Direction.NORTH : up, Half.BOTTOM));
        }
        // poca luz dentro: la justa para no matarse en la escalera
        for (int h : new int[]{3, 11, 19}) {
            set(sl, c.offset(2, h, 0), Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 7));
        }
    }

    private static void top(ServerLevel sl, BlockPos c) {
        double rg = rOut(H) + 1.6;
        BlockState floor = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
        for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -6; dz <= 6; dz++) {
                double r = Math.sqrt(dx * dx + dz * dz);
                // mensulas bajo la galeria
                if (r > rOut(H - 1) && r <= rg) {
                    set(sl, c.offset(dx, H - 1, dz), stair(Blocks.POLISHED_DEEPSLATE_STAIRS, Direction.getNearest(-dx, 0, -dz), Half.TOP));
                }
                if (r <= rg) {
                    set(sl, c.offset(dx, H, dz), floor);
                }
                // barandilla
                if (r > rg - 0.8 && r <= rg) {
                    set(sl, c.offset(dx, H + 1, dz), Blocks.IRON_BARS.defaultBlockState());
                }
                // la linterna: doce cristales en octogono y cuatro montantes; luego la cupula verde de cobre viejo
                for (int y = 1; y <= 3; y++) {
                    BlockPos p = c.offset(dx, H + y, dz);
                    if (Math.abs(dx) == 2 && Math.abs(dz) == 2) {
                        set(sl, p, Blocks.POLISHED_DEEPSLATE_WALL.defaultBlockState());
                    } else if (r > 1.5 && r <= 2.5) {
                        set(sl, p, Blocks.GLASS.defaultBlockState());
                    } else if (r <= 1.5) {
                        set(sl, p, Blocks.AIR.defaultBlockState());
                    }
                }
                if (r <= 2.9) {
                    set(sl, c.offset(dx, H + 4, dz), r <= 1.5 ? Blocks.WAXED_OXIDIZED_CUT_COPPER.defaultBlockState()
                        : stair(Blocks.WAXED_OXIDIZED_CUT_COPPER_STAIRS, Direction.getNearest(-dx, 0, -dz), Half.BOTTOM));
                }
                if (r <= 1.5 && r > 0) {
                    set(sl, c.offset(dx, H + 5, dz), stair(Blocks.WAXED_OXIDIZED_CUT_COPPER_STAIRS, Direction.getNearest(-dx, 0, -dz), Half.BOTTOM));
                }
            }
        }
        set(sl, c.above(H + 5), Blocks.WAXED_OXIDIZED_CUT_COPPER.defaultBlockState());
        set(sl, c.above(H + 6), Blocks.WAXED_OXIDIZED_COPPER.defaultBlockState());
        set(sl, c.above(H + 7), Blocks.LIGHTNING_ROD.defaultBlockState());
        // hueco de la escalera en el suelo de la galeria (el escalon H ya esta puesto) y salida a la galeria
        for (int h = H - 3; h < H; h++) {
            set(sl, ring(c, h).atY(c.getY() + H), Blocks.AIR.defaultBlockState());
        }
        set(sl, ring(c, H), stair(Blocks.SPRUCE_STAIRS, Direction.WEST, Half.BOTTOM));
        set(sl, c.offset(0, H + 1, 2), Blocks.AIR.defaultBlockState());
        set(sl, c.offset(0, H + 2, 2), Blocks.AIR.defaultBlockState());
        // la luz
        set(sl, lamp(c), Reg.FARO_LAMP.defaultBlockState().setValue(FaroLampBlock.LIT, true));
    }

    /** Casa del farero al este: muros encalados, tejado de pizarra a dos aguas, estufa, mesa puesta para tres, radio y cuaderno. */
    private static void cottage(ServerLevel sl, BlockPos c) {
        int x0 = 6, x1 = 12, z0 = -3, z1 = 3;
        for (int x = x0 - 1; x <= x1 + 1; x++) {
            for (int z = z0 - 1; z <= z1 + 1; z++) {
                BlockPos col = c.offset(x, 0, z);
                boolean in = x >= x0 && x <= x1 && z >= z0 && z <= z1;
                if (in) {
                    footing(sl, col, Blocks.STONE_BRICKS.defaultBlockState(), 12);
                }
                for (int y = 0; y <= 8; y++) {
                    if (!(x <= 5 && Math.sqrt(x * x + z * z) <= rOut(y) + 0.01)) { // no tocar el faro
                        set(sl, col.above(y), Blocks.AIR.defaultBlockState());
                    }
                }
                if (!in) {
                    continue;
                }
                boolean wall = x == x0 || x == x1 || z == z0 || z == z1;
                boolean corner = (x == x0 || x == x1) && (z == z0 || z == z1);
                set(sl, col.below(), wall ? Blocks.STONE_BRICKS.defaultBlockState() : Blocks.SPRUCE_PLANKS.defaultBlockState());
                if (!wall) {
                    continue;
                }
                for (int y = 0; y <= 3; y++) {
                    BlockState s = corner ? Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState()
                        : y == 0 ? Blocks.STONE_BRICKS.defaultBlockState() : Blocks.WHITE_TERRACOTTA.defaultBlockState();
                    set(sl, col.above(y), s);
                }
                // hastiales de madera
                if (x == x0 || x == x1) {
                    for (int y = 4; y <= 6; y++) {
                        if (Math.abs(z) < 3 - (y - 4)) {
                            set(sl, col.above(y), Blocks.SPRUCE_PLANKS.defaultBlockState());
                        }
                    }
                }
            }
        }
        // tejado a dos aguas (cumbrera a lo largo de X), con alero
        for (int x = x0 - 1; x <= x1 + 1; x++) {
            set(sl, c.offset(x, 3, z0 - 1), stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.SOUTH, Half.BOTTOM));
            set(sl, c.offset(x, 3, z1 + 1), stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.NORTH, Half.BOTTOM));
            for (int k = 0; k <= 2; k++) {
                set(sl, c.offset(x, 4 + k, z0 + k), stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.SOUTH, Half.BOTTOM));
                set(sl, c.offset(x, 4 + k, z1 - k), stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.NORTH, Half.BOTTOM));
            }
            set(sl, c.offset(x, 6, 0), Blocks.DEEPSLATE_TILES.defaultBlockState());
            set(sl, c.offset(x, 7, 0), Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState());
        }
        // puerta, ventanas
        BlockState door = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH);
        set(sl, c.offset(9, 0, z1), door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        set(sl, c.offset(9, 1, z1), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        for (int[] w : new int[][]{{7, z1}, {11, z1}, {9, z0}, {x1, 0}}) {
            set(sl, c.offset(w[0], 1, w[1]), Blocks.GLASS_PANE.defaultBlockState());
            set(sl, c.offset(w[0], 2, w[1]), Blocks.GLASS_PANE.defaultBlockState());
        }
        set(sl, c.offset(9, 0, z1 + 1), Blocks.AIR.defaultBlockState());
        set(sl, c.offset(9, -1, z1 + 1), Blocks.DIRT_PATH.defaultBlockState());
        // dentro: estufa con su tubo saliendo por el tejado
        set(sl, c.offset(7, 0, -2), facing(Reg.ESTUFA, Direction.SOUTH).setValue(EstufaBlock.LIT, true));
        for (int y = 1; y <= 7; y++) {
            set(sl, c.offset(7, y, -2), Reg.TUBO.defaultBlockState());
        }
        // la mesa puesta para tres: tres taburetes y tres velas encendidas
        set(sl, c.offset(9, 0, 0), Reg.MESA.defaultBlockState());
        set(sl, c.offset(10, 0, 0), Reg.MESA.defaultBlockState());
        set(sl, c.offset(8, 0, 0), facing(Reg.TABURETE, Direction.EAST));
        set(sl, c.offset(11, 0, 0), facing(Reg.TABURETE, Direction.WEST));
        set(sl, c.offset(9, 0, 1), facing(Reg.TABURETE, Direction.NORTH));
        set(sl, c.offset(9, 1, 0), Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 3).setValue(CandleBlock.LIT, true));
        // la radio (con el cable cortado), lampara, cama de heno y el cuaderno del faro en el atril
        set(sl, c.offset(11, 0, -2), Blocks.BARREL.defaultBlockState());
        set(sl, radio(c), facing(Reg.RADIO, Direction.WEST));
        set(sl, c.offset(10, 0, -2), Blocks.BARREL.defaultBlockState());
        set(sl, c.offset(10, 1, -2), Reg.LAMPARA.defaultBlockState());
        set(sl, c.offset(7, 0, 1), Blocks.HAY_BLOCK.defaultBlockState());
        set(sl, c.offset(7, 0, 2), Blocks.HAY_BLOCK.defaultBlockState());
        set(sl, c.offset(7, 1, 1), Blocks.BLUE_CARPET.defaultBlockState());
        set(sl, c.offset(7, 1, 2), Blocks.BLUE_CARPET.defaultBlockState());
        BlockPos lec = c.offset(11, 0, 2);
        BlockState lectern = Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, Direction.WEST);
        set(sl, lec, lectern);
        LecternBlock.tryPlaceBook(null, sl, lec, lectern, logbook());
    }

    /** El cuaderno de Anselmo. La ultima entrada es de manana. */
    private static ItemStack logbook() {
        String[] pages = {
            "Día 1 de la Marea.\n\nLuz encendida a las 19:40. Cielo violeta. Radio en marcha: aviso a todas las madrigueras y a la torre del norte.",
            "Día 2.\n\nEl mar se ha apartado del cabo esta noche. Treinta brazas, sin ruido. Las barcas se han quedado de lado, como peces muertos. Ahí fuera sigue, quieto. No rompe.",
            "Día 3.\n\nHe cortado el cable del micrófono. La radio sigue hablando. Con mi voz. Dice nombres. Algunos los conozco.",
            "Día 4.\n\nAlgo sube la escalera de noche. Cuenta los escalones en voz alta y se para en el veintisiete. Nunca llega al veintiocho.",
            "Día 5.\n\nHoy vendrán la chica de los Arrieta y el de la madriguera. Pondré la mesa para tres.",
            "Día 6.\n\nLa luz se apagará sola a mediodía.\n\nCuando lo haga, no miréis atrás."
        };
        List<Filterable<Component>> list = new ArrayList<>();
        for (String p : pages) {
            list.add(Filterable.passThrough(Component.literal(p)));
        }
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Cuaderno del faro"), "Anselmo", 0, list, true));
        return book;
    }

    // ------------------------------------------------------------------ capitulo 4: la cena, la sima y el techo

    /** Taburetes de la mesa (Nerea al oeste, Anselmo al este). */
    static BlockPos girlStool(BlockPos c) {
        return c.offset(8, 0, 0);
    }

    static BlockPos anselmoStool(BlockPos c) {
        return c.offset(11, 0, 0);
    }

    /** De la puerta del faro a la mesa: rodea la torre, entra por la puerta de la casa y llega junto a su taburete. */
    static BlockPos[] toTable(BlockPos c, boolean girl) {
        BlockPos side = girl ? c.offset(8, 0, 1) : c.offset(11, 0, 1);
        return new BlockPos[]{c.offset(9, 0, 6), c.offset(9, 0, 4), c.offset(9, 0, 3), c.offset(9, 0, 2), side};
    }

    static BlockPos cottageDoor(BlockPos c) {
        return c.offset(9, 0, 3);
    }

    /** Dentro de la casa del farero (las paredes van de x 6 a 12 y de z -3 a 3). */
    static boolean inCottage(BlockPos c, BlockPos p) {
        int x = p.getX() - c.getX(), z = p.getZ() - c.getZ(), y = p.getY() - c.getY();
        return x > 6 && x < 12 && z > -3 && z < 3 && y >= -1 && y <= 3;
    }

    /** Un sitio del cabo (Cine.PLAYER/NEREA/ANSELMO) en coordenadas del mundo, de pie sobre el suelo. */
    static Vec3 cape(ServerLevel sl, BlockPos c, double[] off) {
        double x = c.getX() + 0.5 + off[0], z = c.getZ() + 0.5 + off[1];
        int y = North.surfaceY(sl, BlockPos.containing(x, c.getY(), z));
        return new Vec3(x, y, z);
    }

    static BlockPos simaXZ(BlockPos c) {
        return c.offset(Cine.SIMA_X, 0, Cine.SIMA_Z);
    }

    /**
     * La sima: el fondo al descubierto se hunde en un pozo redondo de bordes rotos, con paredes de roca negra y agua quieta y oscura
     * tres bloques por debajo del borde. Alrededor, el suelo se allana y se agrieta (barro, grava, sculk, cristales de la Marea).
     * Devuelve la altura del borde (donde pisa el Ahogado al salir).
     */
    static int buildSima(ServerLevel sl, BlockPos c) {
        BlockPos s = simaXZ(c);
        int ys = North.surfaceY(sl, s);
        int r0 = Cine.SIMA_R, deep = Cine.SIMA_DEPTH, flat = r0 + 5;
        for (int dx = -flat; dx <= flat; dx++) {
            for (int dz = -flat; dz <= flat; dz++) {
                double r = Math.sqrt(dx * dx + dz * dz);
                if (r > flat) {
                    continue;
                }
                int k = hash(dx, dz, 41);
                double edge = r0 + (k % 100) / 70.0 - 0.6; // borde irregular
                BlockPos col = s.offset(dx, 0, dz).atY(ys);
                for (int up = 0; up <= 9; up++) {
                    set(sl, col.above(up), Blocks.AIR.defaultBlockState());
                }
                if (r <= edge) {
                    // el pozo: aire arriba, agua abajo, fondo de pizarra abisal
                    for (int y = 1; y <= deep; y++) {
                        set(sl, col.below(y), y <= Cine.SIMA_WATER ? Blocks.AIR.defaultBlockState() : Blocks.WATER.defaultBlockState());
                    }
                    set(sl, col.below(deep + 1), Blocks.DEEPSLATE.defaultBlockState());
                    continue;
                }
                // paredes que sellan el pozo (nada de agua escapandose a cuevas) y el suelo agrietado alrededor
                if (r <= edge + 1.8) {
                    for (int y = 1; y <= deep + 1; y++) {
                        int h2 = hash(dx, dz, y) % 5;
                        set(sl, col.below(y), (h2 == 0 ? Blocks.TUFF : h2 == 1 ? Blocks.COBBLED_DEEPSLATE : Blocks.DEEPSLATE).defaultBlockState());
                    }
                }
                footing(sl, col, Blocks.SAND.defaultBlockState(), 6);
                boolean rim = r <= edge + 2.5;
                BlockState top = rim ? (k % 4 == 0 ? Blocks.GRAVEL : k % 4 == 1 ? Blocks.MUD : k % 4 == 2 ? Blocks.SCULK : Blocks.CLAY).defaultBlockState()
                    : (k % 5 == 0 ? Blocks.GRAVEL : k % 5 == 1 ? Blocks.MUD : Blocks.SAND).defaultBlockState();
                set(sl, col.below(), top);
                if (rim && k % 9 == 0) {
                    set(sl, col, Blocks.AMETHYST_CLUSTER.defaultBlockState()); // la Marea echa raices hasta aqui
                } else if (!rim && k % 31 == 0) {
                    set(sl, col, dry(Blocks.DEAD_BRAIN_CORAL_FAN));
                }
            }
        }
        return ys;
    }

    // ------------------------------------------------------------------ capitulo 5: la capsula que escupe la sima

    /**
     * Donde queda la capsula: al sur-sureste de la sima, en la arena entre el pozo y el cabo, lejos del muelle (x -1..1) y
     * fuera del borde del cabo. Desde donde mirabais la cinematica queda a unos 16 bloques. La escotilla da al este, al cabo.
     */
    static BlockPos podXZ(BlockPos c) {
        return simaXZ(c).offset(5, 0, 10);
    }

    static BlockPos pod(BurrowData d) {
        return podXZ(faro(d)).atY(d.podY);
    }

    /** El panel del fondo (enfrente de la escotilla) y donde se ponen Nerea y Anselmo, fuera, a los lados de la escotilla. */
    static BlockPos podPanel(BlockPos p) {
        return p.offset(-1, 0, 0);
    }

    static BlockPos podGirl(BlockPos p) {
        return p.offset(4, 0, -2);
    }

    static BlockPos podAnselmo(BlockPos p) {
        return p.offset(4, 0, 2);
    }

    /**
     * La capsula de Lutra: una esfera de metal blanco de radio 2,6, medio enterrada (el centro a ras de suelo), chamuscada
     * por el lado de la sima, con la escotilla arrancada (hueco al este) tirada en la arena. Dentro: suelo de obsidiana
     * que llora (luz violeta), un asiento de nutria gastado y el panel, apagado. p = centro, a la altura del suelo;
     * c = base del faro. No toca nada del pozo de la sima ni de sus paredes, ni del cabo.
     */
    static void buildPod(ServerLevel sl, BlockPos p, BlockPos c) {
        BlockPos sima = simaXZ(c);
        double sx = sima.getX() - p.getX(), sz = sima.getZ() - p.getZ(), sl2 = Math.sqrt(sx * sx + sz * sz);
        sx /= sl2;
        sz /= sl2;
        // la arena removida alrededor y, hacia la sima, el barro que arrastro al rodar fuera del pozo
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                double r = Math.sqrt(dx * dx + dz * dz);
                int wx = p.getX() + dx - sima.getX(), wz = p.getZ() + dz - sima.getZ();
                int fx = p.getX() + dx - c.getX(), fz = p.getZ() + dz - c.getZ();
                if (r > 5.1 || Math.sqrt(wx * wx + wz * wz) <= Cine.SIMA_R + 2.0 || Math.sqrt(fx * fx + fz * fz) < 14.5) {
                    continue;
                }
                BlockPos col = p.offset(dx, 0, dz);
                int k = hash(dx, dz, 51);
                boolean drag = r >= 2.4 && (dx * sx + dz * sz) / r > 0.55;
                footing(sl, col, Blocks.SAND.defaultBlockState(), 4);
                set(sl, col.below(), (drag ? (k % 2 == 0 ? Blocks.MUD : Blocks.SOUL_SOIL)
                    : k % 4 == 0 ? Blocks.GRAVEL : k % 4 == 1 ? Blocks.MUD : Blocks.SAND).defaultBlockState());
                for (int y = 0; y <= 4; y++) {
                    set(sl, col.above(y), Blocks.AIR.defaultBlockState());
                }
            }
        }
        for (int dx = -3; dx <= 3; dx++) {
            for (int dy = -3; dy <= 3; dy++) {
                for (int dz = -3; dz <= 3; dz++) {
                    double r = Math.sqrt(dx * dx + dy * dy + dz * dz);
                    if (r > 2.6) {
                        continue;
                    }
                    BlockPos q = p.offset(dx, dy, dz);
                    if (r <= 1.45) {
                        // por dentro: hueca, con el suelo a ras del de fuera (se entra andando por la escotilla)
                        set(sl, q, dy == -1 ? Blocks.CRYING_OBSIDIAN.defaultBlockState()
                            : dy < -1 ? Blocks.WHITE_CONCRETE.defaultBlockState() : Blocks.AIR.defaultBlockState());
                        continue;
                    }
                    double nx = dx / r, toSima = (dx * sx + dz * sz) / r;
                    if (nx > 0.6 && dy >= 0 && dy <= 1) {
                        set(sl, q, Blocks.AIR.defaultBlockState()); // el hueco de la escotilla
                        continue;
                    }
                    int k = hash(dx, dz, dy + 60);
                    BlockState shell = toSima > 0.35 && k % 3 != 0 // chamuscada por el lado que salio del pozo
                        ? (k % 3 == 1 ? Blocks.GRAY_CONCRETE : Blocks.BLACK_CONCRETE).defaultBlockState()
                        : (k % 6 == 0 ? Blocks.SMOOTH_QUARTZ : k % 6 == 1 ? Blocks.CALCITE : Blocks.WHITE_CONCRETE).defaultBlockState();
                    // ojos de buey violetas alrededor del ecuador
                    set(sl, q, dy == 0 && Math.abs(nx) < 0.5 && k % 2 == 0 ? Blocks.PURPLE_STAINED_GLASS.defaultBlockState() : shell);
                }
            }
        }
        // el asiento gastado mirando a la escotilla, y el panel del fondo (apagado)
        set(sl, p, facing(Reg.TABURETE, Direction.EAST));
        podPanel(sl, p, false);
        // la escotilla arrancada, tirada en la arena a un par de pasos (al nordeste): chapa blanca con su ventanilla violeta
        for (int[] h : new int[][]{{2, -4}, {3, -4}, {3, -3}}) {
            set(sl, p.offset(h[0], 0, h[1]), Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState());
        }
        set(sl, p.offset(2, 0, -3), Blocks.PURPLE_STAINED_GLASS.defaultBlockState());
        set(sl, p.offset(-2, 0, 3), Blocks.AMETHYST_CLUSTER.defaultBlockState()); // la Marea tambien echa raices aqui
    }

    /** El panel de la capsula: violeta y con luz (se enciende cuando te asomas) o cristal oscuro (apagado). */
    static void podPanel(ServerLevel sl, BlockPos p, boolean on) {
        set(sl, podPanel(p), on ? Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState() : Blocks.TINTED_GLASS.defaultBlockState());
        set(sl, podPanel(p).above(), on ? Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 12) : Blocks.AIR.defaultBlockState());
    }

    static boolean podLit(ServerLevel sl, BlockPos p) {
        return sl.getBlockState(podPanel(p)).is(Blocks.PEARLESCENT_FROGLIGHT);
    }

    /**
     * Lo que se viene abajo cuando el abuelo despega: {retardo en ticks, x, y, z (relativos a c), tipo}.
     * Tipos: 0 = la cupula y el pararrayos salen despedidos hacia arriba; 1 = cristal y luz que estallan;
     * 2 = montantes y barandilla que se tuercen y caen hacia fuera; 3 = trozos del suelo de la galeria que ceden.
     * Primero lo de arriba y luego, en cascada, lo de abajo: asi se derrumba algo de verdad.
     */
    static List<int[]> roofPlan() {
        List<int[]> plan = new ArrayList<>();
        double rg = rOut(H) + 1.6;
        for (int y = H + 7; y >= H; y--) {
            for (int dx = -6; dx <= 6; dx++) {
                for (int dz = -6; dz <= 6; dz++) {
                    double r = Math.sqrt(dx * dx + dz * dz);
                    int k = hash(dx, dz, y + 7);
                    if (y >= H + 4 && r <= 2.9) {
                        plan.add(new int[]{(H + 7 - y) + k % 2, dx, y, dz, 0});
                    } else if (y >= H + 1 && y <= H + 3 && r <= 2.9) {
                        if (Math.abs(dx) == 2 && Math.abs(dz) == 2) {
                            plan.add(new int[]{5 + k % 7, dx, y, dz, 2});
                        } else if (r > 1.5 || (dx == 0 && dz == 0)) {
                            plan.add(new int[]{1 + (H + 3 - y) + k % 3, dx, y, dz, 1});
                        }
                    } else if (y == H + 1 && r > rg - 0.8 && r <= rg && k % 20 < 9) {
                        plan.add(new int[]{8 + k % 14, dx, y, dz, 2});
                    } else if (y == H && r > 2.6 && r <= rg - 0.6 && k % 10 < 3) {
                        plan.add(new int[]{14 + k % 18, dx, y, dz, 3});
                    }
                }
            }
        }
        return plan;
    }

    /** El muelle: sale del cabo hacia el norte sobre el fondo al descubierto y se acaba de golpe, con una cadena colgando en el aire. */
    private static void pier(ServerLevel sl, BlockPos c) {
        int end = -27;
        for (int dz = -10; dz >= end; dz--) {
            for (int dx = -1; dx <= 1; dx++) {
                BlockPos p = c.offset(dx, -1, dz);
                if (dz <= end + 2 && hash(dx, dz, 9) % 2 == 0) {
                    continue; // tablas que faltan al final
                }
                set(sl, p, Blocks.SPRUCE_PLANKS.defaultBlockState());
                for (int y = 0; y <= 2; y++) {
                    set(sl, p.above(1 + y), Blocks.AIR.defaultBlockState());
                }
                if (dx != 0 && dz % 4 == 0) {
                    footing(sl, p, Blocks.SPRUCE_FENCE.defaultBlockState(), 12); // pilotes
                    set(sl, p.above(), Blocks.SPRUCE_FENCE.defaultBlockState());
                }
            }
        }
        set(sl, c.offset(0, 0, end), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState()); // noray
        for (int y = 1; y <= 4; y++) {
            set(sl, c.offset(0, -1 - y, end), Blocks.CHAIN.defaultBlockState());
        }
    }
}
