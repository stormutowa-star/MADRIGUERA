package com.madriguera.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Fogata de la madriguera (no es la de vanilla): cama de brasas, morillos de hierro, tres troncos de lena y llamas animadas.
 * El modelo lleva ademas su propio resplandor (planos translucidos que brillan) y un charco de luz en el suelo de delante.
 * FACING = hacia donde mira el fuego (hacia el salon).
 */
public class FogataBlock extends HorizontalDirectionalBlock {
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 8, 15);

    public FogataBlock(Properties props) {
        super(props);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return simpleCodec(FogataBlock::new);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return this.defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    public void animateTick(BlockState s, Level level, BlockPos pos, RandomSource r) {
        double x = pos.getX() + 0.5, y = pos.getY() + 0.45, z = pos.getZ() + 0.5;
        if (r.nextInt(6) == 0) {
            level.playLocalSound(x, y, z, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 0.5F + r.nextFloat() * 0.5F, 0.7F + r.nextFloat() * 0.5F, false);
        }
        for (int i = 0; i < 2; i++) {
            level.addParticle(ParticleTypes.SMOKE, x + r.nextGaussian() * 0.12, y + 0.5, z + r.nextGaussian() * 0.12, 0.0, 0.03, 0.0);
        }
        if (r.nextInt(3) == 0) {
            level.addParticle(ParticleTypes.FLAME, x + r.nextGaussian() * 0.15, y, z + r.nextGaussian() * 0.15, 0.0, 0.01, 0.0);
        }
        if (r.nextInt(12) == 0) {
            level.addParticle(ParticleTypes.LAVA, x, y, z, 0.0, 0.0, 0.0); // chispa que salta
        }
    }
}
