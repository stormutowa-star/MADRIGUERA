package com.madriguera.entity;

import com.madriguera.story.Story;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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

/** Anselmo, el farero (capitulo 3). Viejo, despacio, con su farol. Como los demas actores, lo mueve la historia. */
public class AnselmoEntity extends PathfinderMob {
    private static final EntityDataAccessor<Integer> TALK_UNTIL = SynchedEntityData.defineId(AnselmoEntity.class, EntityDataSerializers.INT);
    /** Servidor: haciendo una tarea de la historia. */
    public boolean busy;
    private Entity focus;
    private long focusUntil;
    private int chatCd;

    public AnselmoEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.setInvulnerable(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20.0).add(Attributes.MOVEMENT_SPEED, 0.22).add(Attributes.FOLLOW_RANGE, 64.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, look(MuchachaEntity.class, 0.4F));
        this.goalSelector.addGoal(2, look(Player.class, 0.3F));
        this.goalSelector.addGoal(3, new RandomLookAroundGoal(this) {
            @Override
            public boolean canUse() {
                return !busy && super.canUse();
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
    }

    public void talk(int ticks) {
        this.entityData.set(TALK_UNTIL, (int) (this.level().getGameTime() + ticks));
    }

    public boolean isTalking() {
        return this.level().getGameTime() < this.entityData.get(TALK_UNTIL);
    }

    @Override
    public void aiStep() {
        this.updateSwingTime(); // vanilla solo lo hace en Monster
        super.aiStep();
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide && this.chatCd > 0) {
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
            Story.chatterAnselmo((ServerLevel) this.level(), this, sp);
        }
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    @Override
    public boolean removeWhenFarAway(double dist) {
        return false;
    }
}
