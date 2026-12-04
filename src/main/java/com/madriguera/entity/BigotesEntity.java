package com.madriguera.entity;

import com.madriguera.story.Duel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

/**
 * El abuelo Bigotes en el capitulo final. No tiene IA: lo coloca y lo hace atacar story/Duel (y story/Finale en las escenas).
 * Tres formas: la nutria dorada (como en el faro), su forma real (una nutria humanoide super saiyajin, mas alta que una puerta)
 * y, vencido, la nutria vieja tumbada. Solo le hacen dano los jugadores, solo durante el combate, y nunca por debajo del suelo
 * de vida que marque Duel (el final lo decide el choque de ondas, no un golpe suelto).
 */
public class BigotesEntity extends PathfinderMob {
    public static final int OTTER = 0, TRUE = 1, DOWN = 2;
    /** Lo que esta haciendo, para la animacion: quieto, cargando, lanzando la onda, golpe, manos al cielo, rafaga, cara rota. */
    public static final int IDLE = 0, CHARGE = 1, BEAM = 2, PUNCH = 3, RAISE = 4, BLAST = 5, CRACK = 6;
    private static final EntityDataAccessor<Integer> FORM = SynchedEntityData.defineId(BigotesEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ACT = SynchedEntityData.defineId(BigotesEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TALK_UNTIL = SynchedEntityData.defineId(BigotesEntity.class, EntityDataSerializers.INT);
    private final ServerBossEvent bar = new ServerBossEvent(Component.literal("Bigotes — forma real"), BossEvent.BossBarColor.YELLOW,
        BossEvent.BossBarOverlay.NOTCHED_10);
    /** Cliente: tick en que cambio de accion (para las animaciones que empiezan con ella). */
    public int actSince;

    public BigotesEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.setNoGravity(true);
        this.noPhysics = true;
        this.bar.setVisible(false);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, Duel.BOSS_HP).add(Attributes.ARMOR, 4.0)
            .add(Attributes.KNOCKBACK_RESISTANCE, 1.0).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.FOLLOW_RANGE, 64.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(FORM, OTTER);
        b.define(ACT, IDLE);
        b.define(TALK_UNTIL, 0);
    }

    public int form() {
        return this.entityData.get(FORM);
    }

    public void setForm(int f) {
        this.entityData.set(FORM, Mth.clamp(f, OTTER, DOWN));
    }

    public int act() {
        return this.entityData.get(ACT);
    }

    public void setAct(int a) {
        if (a != act()) {
            this.entityData.set(ACT, a);
        }
    }

    public void talk(int ticks) {
        this.entityData.set(TALK_UNTIL, (int) (this.level().getGameTime() + ticks));
    }

    public boolean isTalking() {
        return this.level().getGameTime() < this.entityData.get(TALK_UNTIL);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (FORM.equals(key)) {
            this.refreshDimensions();
        } else if (ACT.equals(key)) {
            this.actSince = this.tickCount;
        }
    }

    /** Su forma real mide 3,2 bloques; de nutria, lo que una nutria. */
    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        return form() == TRUE ? EntityDimensions.scalable(0.9F, 3.2F).withEyeHeight(2.85F)
            : form() == DOWN ? EntityDimensions.scalable(0.9F, 0.4F).withEyeHeight(0.3F) : EntityDimensions.scalable(0.6F, 0.9F).withEyeHeight(0.75F);
    }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (this.level().isClientSide || !(this.level() instanceof ServerLevel sl)) {
            return false;
        }
        float allowed = Duel.allowedDamage(sl, this, src, amount);
        if (allowed <= 0.0F) {
            return false;
        }
        this.invulnerableTime = 0; // cada rafaga y cada golpe cuentan: el ritmo lo marca el combate, no el medio segundo de vanilla
        return super.hurt(src, allowed);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double dist) {
        return false;
    }

    @Override
    public boolean causeFallDamage(float dist, float mult, DamageSource src) {
        return false;
    }

    @Override
    public void startSeenByPlayer(ServerPlayer p) {
        super.startSeenByPlayer(p);
        this.bar.addPlayer(p);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer p) {
        super.stopSeenByPlayer(p);
        this.bar.removePlayer(p);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        this.bar.setVisible(Duel.barVisible((ServerLevel) this.level()) && form() == TRUE);
        this.bar.setProgress(Mth.clamp(this.getHealth() / this.getMaxHealth(), 0.0F, 1.0F));
    }

    @Override
    public void aiStep() {
        this.updateSwingTime();
        super.aiStep();
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide && form() == TRUE && this.random.nextInt(3) == 0) {
            // chispas del ki alrededor
            this.level().addParticle(ParticleTypes.ELECTRIC_SPARK, this.getRandomX(0.8), this.getRandomY(), this.getRandomZ(0.8), 0.0, 0.05, 0.0);
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Forma", form());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.setForm(tag.getInt("Forma"));
    }
}
