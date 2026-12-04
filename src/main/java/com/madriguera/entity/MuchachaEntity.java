package com.madriguera.entity;

import com.madriguera.Reg;
import com.madriguera.story.Story;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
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
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.Mth;

/** Nerea, la muchacha que llega de la costa en mitad de la Marea. Como las nutrias, la mueve la historia (StoryEcs). */
public class MuchachaEntity extends PathfinderMob {
    private static final EntityDataAccessor<Integer> TALK_UNTIL = SynchedEntityData.defineId(MuchachaEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> KISS_UNTIL = SynchedEntityData.defineId(MuchachaEntity.class, EntityDataSerializers.INT);
    /** Capitulo final: ha caido (tendida en el suelo, ojos cerrados) hasta que el deseo la devuelve. */
    private static final EntityDataAccessor<Boolean> FALLEN = SynchedEntityData.defineId(MuchachaEntity.class, EntityDataSerializers.BOOLEAN);
    /** Animacion de cliente: 1 = sentada en el suelo (quieta), 0 = de pie/andando. */
    public float sit, sitO;
    /** Animacion de cliente: 1 = agachada (pasando bajo la puerta redonda). */
    public float crouch, crouchO;
    private int chatCd;
    /** Servidor: haciendo una tarea de la historia. */
    public boolean busy;
    private Entity focus;
    private long focusUntil;

    public MuchachaEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.setInvulnerable(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20.0).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.FOLLOW_RANGE, 64.0);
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
                return !busy && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !busy && super.canContinueToUse();
            }
        });
    }

    private LookAtPlayerGoal look(Class<? extends LivingEntity> who, float chance) {
        return new LookAtPlayerGoal(this, who, 8.0F, chance) {
            @Override
            public boolean canUse() {
                return !busy && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !busy && focusUntil <= level().getGameTime() && super.canContinueToUse();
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
        if (this.focus != null && !busy && this.level().getGameTime() < this.focusUntil && this.focus.isAlive()) {
            this.getLookControl().setLookAt(this.focus, 30.0F, 30.0F);
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(TALK_UNTIL, 0);
        b.define(KISS_UNTIL, 0);
        b.define(FALLEN, false);
    }

    public boolean isFallen() {
        return this.entityData.get(FALLEN);
    }

    public void setFallen(boolean f) {
        this.entityData.set(FALLEN, f);
        this.busy = f;
    }

    @Override
    public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Caida", isFallen());
    }

    @Override
    public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setFallen(tag.getBoolean("Caida"));
    }

    /** El beso (capitulo 3): ojos cerrados, brazos al cuello, cabeza ladeada. */
    public void kiss(int ticks) {
        this.entityData.set(KISS_UNTIL, (int) (this.level().getGameTime() + ticks));
    }

    public boolean isKissing() {
        return this.level().getGameTime() < this.entityData.get(KISS_UNTIL);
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
        if (isFallen()) {
            this.setDeltaMovement(0.0, this.getDeltaMovement().y, 0.0);
            this.setZza(0.0F);
        }
        super.aiStep();
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            this.sitO = this.sit;
            double dx = this.getX() - this.xo, dz = this.getZ() - this.zo;
            // solo se sienta si lleva un rato quieta y bajo techo (fuera, en la ceniza, se queda de pie)
            boolean still = dx * dx + dz * dz < 0.0009 && !this.level().canSeeSky(this.blockPosition().above());
            this.sit += ((still ? 1.0F : 0.0F) - this.sit) * (still ? 0.05F : 0.25F);
            this.crouchO = this.crouch;
            boolean low = this.level().getBlockState(this.blockPosition().above()).is(Reg.FACHADA)
                || this.level().getBlockState(this.blockPosition().above().relative(this.getDirection())).is(Reg.FACHADA);
            this.crouch += ((low ? 1.0F : 0.0F) - this.crouch) * 0.3F;
        } else if (this.chatCd > 0) {
            this.chatCd--;
        }
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (!this.level().isClientSide && this.chatCd == 0 && player instanceof ServerPlayer sp) {
            this.chatCd = 60;
            Story.chatterGirl((ServerLevel) this.level(), this, sp);
        }
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    /** Lo que se le sube encima (Pipo dormido) va en su regazo: sobre los muslos, un poco por delante de la cadera. */
    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dims, float scale) {
        return new Vec3(0.0, 0.14, 0.3).yRot(-this.yBodyRot * Mth.DEG_TO_RAD);
    }

    /** ...y atravesado sobre las piernas, no mirando al frente. */
    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        super.positionRider(passenger, move);
        if (passenger instanceof LivingEntity l) {
            l.setYBodyRot(this.yBodyRot + 90.0F);
            l.setYHeadRot(this.yBodyRot + 90.0F);
        }
    }

    /** Quien se le sube encima no la conduce (por defecto un Mob jinete manda sobre su montura). */
    @Override
    public LivingEntity getControllingPassenger() {
        return null;
    }

    @Override
    public boolean removeWhenFarAway(double dist) {
        return false;
    }
}
