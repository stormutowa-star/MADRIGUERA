package com.madriguera.entity;

import com.madriguera.story.Story;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * Nutria que habla. No decide nada por si misma: la historia (StoryEcs) le dice adonde ir y cuando hablar.
 * Rol 0 = abuelo Bigotes, 1 = mama Ruma, 2 = Pipo (la cria), 9 = Lia Pardo (la nutria del valle, capitulo 5).
 */
public class NutriaEntity extends PathfinderMob {
    private static final EntityDataAccessor<Integer> ROLE = SynchedEntityData.defineId(NutriaEntity.class, EntityDataSerializers.INT);
    /** El rol de Lia (igual que Burrow.PARDO). */
    public static final int PARDO = 9;
    private static final EntityDataAccessor<Integer> TALK_UNTIL = SynchedEntityData.defineId(NutriaEntity.class, EntityDataSerializers.INT);
    /** 0 = despierta, 1 = acurrucada (escondida, ojos abiertos), 2 = dormida (ojos cerrados). La pone la historia. */
    private static final EntityDataAccessor<Integer> LIE = SynchedEntityData.defineId(NutriaEntity.class, EntityDataSerializers.INT);
    /** Animacion de cliente: 0 = a cuatro patas, 1 = sentada sobre las patas traseras. */
    public float upright = 1.0F, uprightO = 1.0F;
    /** Animacion de cliente: 0 = de pie/sentada, 1 = tumbada hecha un ovillo. */
    public float lie, lieO;
    private int chatCd;
    /** Servidor: haciendo una tarea de la historia (mira a lo que hace, no al jugador). */
    public boolean busy;
    private Entity focus;
    private long focusUntil;

    public NutriaEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.setInvulnerable(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20.0).add(Attributes.MOVEMENT_SPEED, 0.27).add(Attributes.FOLLOW_RANGE, 64.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        // se miran entre ellos casi siempre; al jugador solo de vez en cuando (no es el centro de todo)
        this.goalSelector.addGoal(2, look(NutriaEntity.class, 0.5F));
        this.goalSelector.addGoal(2, look(MuchachaEntity.class, 0.5F));
        this.goalSelector.addGoal(2, look(Player.class, 0.12F));
        this.goalSelector.addGoal(3, new RandomLookAroundGoal(this) {
            @Override
            public boolean canUse() {
                return lying() == 0 && !busy && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return lying() == 0 && !busy && super.canContinueToUse();
            }
        });
    }

    private LookAtPlayerGoal look(Class<? extends LivingEntity> who, float chance) {
        return new LookAtPlayerGoal(this, who, 8.0F, chance) {
            @Override
            public boolean canUse() {
                return lying() == 0 && !busy && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return lying() == 0 && !busy && focusUntil <= level().getGameTime() && super.canContinueToUse();
            }
        };
    }

    /** Servidor: mirar a quien habla (o a quien se le habla) un rato; va despues de los goals y antes del LookControl. */
    public void focus(Entity at, int ticks) {
        this.focus = at;
        this.focusUntil = this.level().getGameTime() + ticks;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (this.focus != null && lying() == 0 && !busy && this.level().getGameTime() < this.focusUntil && this.focus.isAlive()) {
            this.getLookControl().setLookAt(this.focus, 30.0F, 30.0F);
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(ROLE, 0);
        b.define(TALK_UNTIL, 0);
        b.define(LIE, 0);
    }

    public int role() {
        return this.entityData.get(ROLE);
    }

    public void setRole(int r) {
        this.entityData.set(ROLE, r == PARDO ? PARDO : Mth.clamp(r, 0, 2));
    }

    public int lying() {
        return this.entityData.get(LIE);
    }

    public void setLying(int v) {
        this.entityData.set(LIE, Mth.clamp(v, 0, 2));
    }

    public boolean isAsleep() {
        return lying() == 2;
    }

    public void talk(int ticks) {
        this.entityData.set(TALK_UNTIL, (int) (this.level().getGameTime() + ticks));
    }

    public boolean isTalking() {
        return this.level().getGameTime() < this.entityData.get(TALK_UNTIL);
    }

    @Override
    public void aiStep() {
        this.updateSwingTime(); // vanilla solo lo hace en Monster: sin esto no se ve el gesto del brazo (swing)
        super.aiStep();
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            this.uprightO = this.upright;
            double dx = this.getX() - this.xo, dz = this.getZ() - this.zo;
            boolean still = dx * dx + dz * dz < 0.0009;
            float target = still ? 1.0F : 0.0F;
            this.upright += (target - this.upright) * 0.18F;
            this.lieO = this.lie;
            this.lie += ((lying() > 0 ? 1.0F : 0.0F) - this.lie) * 0.06F;
        } else {
            if (this.chatCd > 0) {
                this.chatCd--;
            }
            if (lying() > 0) {
                // hecha un ovillo no se mueve ni un pelo
                this.setDeltaMovement(0.0, this.getDeltaMovement().y, 0.0);
                this.setZza(0.0F);
            }
        }
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (!this.level().isClientSide && this.chatCd == 0 && player instanceof ServerPlayer sp) {
            this.chatCd = 60;
            Story.chatter((ServerLevel) this.level(), this, sp);
        }
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Rol", this.role());
        tag.putInt("Tumbada", this.lying());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.setRole(tag.getInt("Rol"));
        this.setLying(tag.getInt("Tumbada"));
    }

    @Override
    public boolean removeWhenFarAway(double dist) {
        return false;
    }
}
