package com.madriguera.entity;

import com.madriguera.Reg;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Una rafaga de ki: una bola de luz que vuela recta (con algo de guiado hacia su objetivo), explota al tocar algo y no rompe
 * bloques. Las del jugador (azul blanco) solo hieren al abuelo; las del abuelo (doradas), solo a los jugadores.
 * No se guarda con el mundo: es de un instante.
 */
public class KiBlastEntity extends Projectile {
    private static final EntityDataAccessor<Boolean> PLAYER = SynchedEntityData.defineId(KiBlastEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(KiBlastEntity.class, EntityDataSerializers.FLOAT);
    private static final int LIFE = 100;
    private float damage = 4.0F, turn;
    private Entity target;
    private int life;

    public KiBlastEntity(EntityType<? extends Projectile> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
    }

    /** Lanza una rafaga desde 'from' con velocidad 'vel'; 'turn' = cuanto se tuerce cada tick hacia 'target' (0 = recta). */
    public static KiBlastEntity shoot(ServerLevel sl, LivingEntity owner, Vec3 from, Vec3 vel, float damage, float size, Entity target, float turn) {
        KiBlastEntity k = new KiBlastEntity(Reg.KI_BALL, sl);
        k.setOwner(owner);
        k.entityData.set(PLAYER, owner instanceof Player);
        k.entityData.set(SIZE, size);
        k.damage = damage;
        k.target = target;
        k.turn = turn;
        k.setPos(from.x, from.y, from.z);
        k.setDeltaMovement(vel);
        ProjectileUtil.rotateTowardsMovement(k, 1.0F);
        sl.addFreshEntity(k);
        sl.playSound(null, from.x, from.y, from.z, Reg.KI_BLAST, SoundSource.HOSTILE, 1.2F, 0.9F + sl.random.nextFloat() * 0.25F);
        return k;
    }

    public boolean fromPlayer() {
        return this.entityData.get(PLAYER);
    }

    public float size() {
        return this.entityData.get(SIZE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        b.define(PLAYER, false);
        b.define(SIZE, 0.35F);
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 v = this.getDeltaMovement();
        if (this.level().isClientSide) {
            this.level().addParticle(fromPlayer() ? ParticleTypes.END_ROD : ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY(), this.getZ(),
                -v.x * 0.05, -v.y * 0.05, -v.z * 0.05);
        } else {
            if (++this.life > LIFE) {
                this.discard();
                return;
            }
            if (this.target != null && this.target.isAlive() && this.turn > 0.0F) {
                Vec3 to = this.target.getBoundingBox().getCenter().subtract(this.position()).normalize().scale(v.length());
                v = v.lerp(to, this.turn);
                this.setDeltaMovement(v);
            }
            HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
            if (hit.getType() != HitResult.Type.MISS) {
                this.onHit(hit);
                return;
            }
        }
        this.setPos(this.getX() + v.x, this.getY() + v.y, this.getZ() + v.z);
        ProjectileUtil.rotateTowardsMovement(this, 0.5F);
    }

    @Override
    protected boolean canHitEntity(Entity e) {
        return super.canHitEntity(e) && (fromPlayer() ? e instanceof BigotesEntity : e instanceof Player && !e.isSpectator());
    }

    @Override
    protected void onHitEntity(EntityHitResult r) {
        Entity owner = this.getOwner();
        r.getEntity().hurt(this.damageSources().indirectMagic(this, owner), this.damage);
        burst();
    }

    @Override
    protected void onHitBlock(BlockHitResult r) {
        burst();
    }

    private void burst() {
        if (this.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.EXPLOSION, this.getX(), this.getY(), this.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
            sl.sendParticles(fromPlayer() ? ParticleTypes.END_ROD : ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY(), this.getZ(),
                14, 0.3, 0.3, 0.3, 0.15);
            sl.playSound(null, this.getX(), this.getY(), this.getZ(), Reg.KI_IMPACT, SoundSource.HOSTILE, 0.8F, 1.1F + sl.random.nextFloat() * 0.3F);
        }
        this.discard();
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double d2) {
        return d2 < 160 * 160;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }
}
