package com.madriguera.entity;

import com.madriguera.Reg;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/** Asiento invisible: desaparece cuando nadie lo usa. */
public class SeatEntity extends Entity {
    public SeatEntity(EntityType<? extends SeatEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static SeatEntity at(Level level, double x, double y, double z, float yaw) {
        SeatEntity s = new SeatEntity(Reg.SEAT, level);
        s.setPos(x, y, z);
        s.setYRot(yaw);
        return s;
    }

    public static boolean isTaken(Level level, BlockPos pos) {
        return !level.getEntitiesOfClass(SeatEntity.class, new AABB(pos).inflate(0.2, 1.0, 0.2)).isEmpty();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide && this.getPassengers().isEmpty()) {
            this.discard();
        }
    }

    @Override
    public boolean isPickable() {
        return false;
    }
}
