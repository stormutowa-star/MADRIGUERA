package com.madriguera.block;

import com.madriguera.Reg;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Puerta circular de nutria. Este bloque es el centro de abajo; su modelo dibuja toda la fachada de tierra (3x2 bloques)
 * con la puerta redonda de ~1,45 bloques de diametro. Los otros cinco huecos son FachadaBlock: invisibles y solidos,
 * y el de encima tiene el techo a 1,5 bloques, asi que un jugador solo pasa agachado.
 * FACING = eje del tunel (la puerta queda perpendicular).
 */
public class RoundDoorBlock extends HorizontalDirectionalBlock {
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    private static final VoxelShape PANEL_Z = Block.box(0, 0, 6.5, 16, 16, 9.5);
    private static final VoxelShape PANEL_X = Block.box(6.5, 0, 0, 9.5, 16, 16);

    public RoundDoorBlock(Properties props) {
        super(props);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OPEN, false));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return simpleCodec(RoundDoorBlock::new);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, OPEN);
    }

    private static VoxelShape panel(BlockState s) {
        return s.getValue(FACING).getAxis() == Direction.Axis.Z ? PANEL_Z : PANEL_X;
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return panel(s);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return s.getValue(OPEN) ? Shapes.empty() : panel(s);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            setOpen(level, pos, !s.getValue(OPEN));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static void setOpen(Level level, BlockPos pos, boolean open) {
        BlockState s = level.getBlockState(pos);
        if (!(s.getBlock() instanceof RoundDoorBlock) || s.getValue(OPEN) == open) {
            return;
        }
        level.setBlock(pos, s.setValue(OPEN, open), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        level.playSound(null, pos, open ? SoundEvents.WOODEN_DOOR_OPEN : SoundEvents.WOODEN_DOOR_CLOSE, SoundSource.BLOCKS, 1.0F, 0.8F);
    }

    /** Coloca la puerta y sus cinco bloques de fachada invisibles. */
    public static void place(Level level, BlockPos pos, Direction facing, boolean open, int flags) {
        level.setBlock(pos, Reg.PUERTA.defaultBlockState().setValue(FACING, facing).setValue(OPEN, open), flags);
        Direction side = facing.getClockWise();
        level.setBlock(pos.above(), Reg.FACHADA.defaultBlockState().setValue(FachadaBlock.TECHO, true), flags);
        for (int s = -1; s <= 1; s += 2) {
            level.setBlock(pos.relative(side, s), Reg.FACHADA.defaultBlockState(), flags);
            level.setBlock(pos.relative(side, s).above(), Reg.FACHADA.defaultBlockState(), flags);
        }
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState s, Player player) {
        Direction side = s.getValue(FACING).getClockWise();
        for (BlockPos p : new BlockPos[]{pos.above(), pos.relative(side), pos.relative(side).above(), pos.relative(side, -1), pos.relative(side, -1).above()}) {
            if (level.getBlockState(p).is(Reg.FACHADA)) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
            }
        }
        return super.playerWillDestroy(level, pos, s, player);
    }
}
