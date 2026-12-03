package com.madriguera.block;

import com.madriguera.Reg;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Sin datos: solo existe para que el cliente dibuje el haz. Su caja de render es grande para que el haz no desaparezca al no ver la lampara. */
public class FaroLampEntity extends BlockEntity {
    public FaroLampEntity(BlockPos pos, BlockState state) {
        super(Reg.FARO_BE, pos, state);
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(this.worldPosition).inflate(56.0, 8.0, 56.0);
    }
}
