package com.madriguera.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Estufa clasica de hierro fundido con patas, ventanilla de fuego y una tetera encima. Clic derecho: encender/apagar. */
public class EstufaBlock extends HorizontalDirectionalBlock {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    private static final VoxelShape SHAPE_NS = Shapes.or(Block.box(1, 0, 2, 15, 15, 14), Block.box(6, 15, 6, 10, 16, 10));
    private static final VoxelShape SHAPE_EW = Shapes.or(Block.box(2, 0, 1, 14, 15, 15), Block.box(6, 15, 6, 10, 16, 10));

    public EstufaBlock(Properties props) {
        super(props);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, true));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return simpleCodec(EstufaBlock::new);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, LIT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return this.defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            boolean lit = !state.getValue(LIT);
            level.setBlock(pos, state.setValue(LIT, lit), 3);
            level.playSound(null, pos, lit ? SoundEvents.FIRECHARGE_USE : SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.6F, lit ? 1.3F : 1.0F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource rnd) {
        if (!state.getValue(LIT)) {
            return;
        }
        Direction front = state.getValue(FACING);
        Direction right = front.getClockWise();
        double cx = pos.getX() + 0.5, cz = pos.getZ() + 0.5, y = pos.getY();
        if (rnd.nextInt(5) == 0) {
            level.playLocalSound(cx, y + 0.5, cz, SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 0.8F, 0.85F + rnd.nextFloat() * 0.3F, false);
        }
        // llamitas tras la ventanilla
        double side = (rnd.nextDouble() - 0.5) * 0.3;
        double fx = cx + front.getStepX() * 0.36 + right.getStepX() * side;
        double fz = cz + front.getStepZ() * 0.36 + right.getStepZ() * side;
        if (rnd.nextInt(3) == 0) {
            level.addParticle(ParticleTypes.SMALL_FLAME, fx, y + 0.4 + rnd.nextDouble() * 0.15, fz, 0, 0.004, 0);
        }
        // vapor de la tetera (en el modelo esta atras a la izquierda de la placa)
        if (rnd.nextInt(6) == 0) {
            double kx = cx - right.getStepX() * 0.25 - front.getStepX() * 0.16;
            double kz = cz - right.getStepZ() * 0.25 - front.getStepZ() * 0.16;
            level.addParticle(ParticleTypes.WHITE_SMOKE, kx, y + 1.14, kz, 0, 0.03, 0);
        }
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return state.getValue(FACING).getAxis() == Direction.Axis.Z ? SHAPE_NS : SHAPE_EW;
    }
}
