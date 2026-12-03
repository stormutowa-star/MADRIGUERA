package com.madriguera.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Trozo invisible de la fachada de la puerta redonda (la tierra la dibuja el modelo de la puerta).
 * TECHO = el hueco encima de la puerta: solido de 1,625 a 2 bloques. De pie (1,8) no cabes; agachado (1,5) si,
 * con margen para una alfombra o un escalon de camino.
 * Hacer clic en cualquier trozo abre o cierra la puerta.
 */
public class FachadaBlock extends Block {
    public static final BooleanProperty TECHO = BooleanProperty.create("techo");
    private static final VoxelShape CEILING = Block.box(0, 10, 0, 16, 16, 16);

    public FachadaBlock(Properties props) {
        super(props);
        this.registerDefaultState(this.stateDefinition.any().setValue(TECHO, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return simpleCodec(FachadaBlock::new);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(TECHO);
    }

    @Override
    protected RenderShape getRenderShape(BlockState s) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return s.getValue(TECHO) ? CEILING : Shapes.block();
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        for (int dy = -1; dy <= 0; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos p = pos.offset(dx, dy, dz);
                    BlockState d = level.getBlockState(p);
                    if (d.getBlock() instanceof RoundDoorBlock) {
                        if (!level.isClientSide) {
                            RoundDoorBlock.setOpen(level, p, !d.getValue(RoundDoorBlock.OPEN));
                        }
                        return InteractionResult.sidedSuccess(level.isClientSide);
                    }
                }
            }
        }
        return InteractionResult.PASS;
    }
}
