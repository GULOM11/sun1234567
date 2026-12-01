package com.mrsun.purplehand.entity;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.world.phys.AABB;

/**
 * Eye Hand - boss mob (ko'p ko'zli binafsha qo'l).
 * Hujumlar: tikanlar bilan zarba (melee), Tikan zilzilasi (slam), 4 qizil ko'z nuri (beam),
 * Sakrab hamla (charge), Halqalar girdobi (vortex). 50% HP dan pastda - G'azab fazasi.
 */
public class ViolaEntity extends Monster {
    private static final EntityDataAccessor<Boolean> ENRAGED = SynchedEntityData.defineId(ViolaEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(ViolaEntity.class, EntityDataSerializers.INT);
    public static final int ACT_ATTACK = 1, ACT_STOMP = 2, ACT_BEAM = 3, ACT_ROAR = 4, ACT_VORTEX = 5;
    private int clientAction, clientActionStart;
    private static final UUID RAGE_SPEED_ID = UUID.fromString("7c3d2e10-1234-4a5b-8c6d-b7b123456701");
    private static final UUID RAGE_DAMAGE_ID = UUID.fromString("7c3d2e10-1234-4a5b-8c6d-b7b123456702");
    private static final DustParticleOptions BLOOD = new DustParticleOptions(new Vector3f(0.55F, 0.15F, 0.75F), 2.0F);
    private static final DustParticleOptions TEAR = new DustParticleOptions(new Vector3f(0.35F, 0.10F, 0.50F), 1.2F);


    private final ServerBossEvent bossEvent = (ServerBossEvent) new ServerBossEvent(this.getDisplayName(),
            BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10).setDarkenScreen(true).setCreateWorldFog(true);

    private int stompCooldown = 80, beamCooldown = 120, chargeCooldown = 160, vortexCooldown = 260;
    private int stompTimer = -1, beamTimer = -1, chargeTimer = -1, vortexTimer = -1, meleeTimer = -1;
    private LivingEntity meleeTarget;
    private Vec3 chargeDir = Vec3.ZERO;
    private final Set<UUID> chargeHits = new HashSet<>();

    public ViolaEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 250;
        this.setMaxUpStep(1.5F);
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 400.0D)
                .add(Attributes.ATTACK_DAMAGE, 18.0D)
                .add(Attributes.ATTACK_KNOCKBACK, 2.5D)
                .add(Attributes.MOVEMENT_SPEED, 0.26D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D)
                .add(Attributes.ARMOR, 12.0D)
                .add(Attributes.ARMOR_TOUGHNESS, 6.0D)
                .add(Attributes.FOLLOW_RANGE, 48.0D);
    }

    @Override
    protected void defineSynchedData() { super.defineSynchedData(); this.entityData.define(ENRAGED, false); this.entityData.define(ACTION, 0); }
    public boolean isEnraged() { return this.entityData.get(ENRAGED); }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15D, true));
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7D));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, IronGolem.class, true));
    }

    // ===== Melee: tishlar bilan zarba (animatsiya bilan sinxron, 8 tick kechikish) =====
    @Override
    public boolean doHurtTarget(Entity target) {
        if (target instanceof LivingEntity living && meleeTimer < 0 && !isBusy()) {
            meleeTarget = living; meleeTimer = 8;
            this.playAction(ACT_ATTACK);
        }
        return true;
    }

    private void tickMelee() {
        if (meleeTimer < 0) return;
        if (--meleeTimer > 0) return;
        meleeTimer = -1;
        LivingEntity t = meleeTarget; meleeTarget = null;
        if (t == null || !t.isAlive() || this.distanceToSqr(t) > 60.0D) return;
        if (super.doHurtTarget(t)) {
            Vec3 push = t.position().subtract(this.position()).normalize().scale(1.3D);
            t.setDeltaMovement(t.getDeltaMovement().add(push.x, 0.65D, push.z));
            t.hurtMarked = true;
            t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 1));
            ServerLevel sl = (ServerLevel) this.level();
            sl.sendParticles(ParticleTypes.SWEEP_ATTACK, t.getX(), t.getY(0.5D), t.getZ(), 3, 0.4, 0.3, 0.4, 0.0);
            sl.sendParticles(BLOOD, t.getX(), t.getY(0.6D), t.getZ(), 20, 0.4, 0.4, 0.4, 0.1);
            this.playSound(SoundEvents.RAVAGER_ATTACK, 2.0F, 0.7F);
        }
    }

    private boolean isBusy() { return stompTimer >= 0 || beamTimer >= 0 || chargeTimer >= 0 || vortexTimer >= 0; }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        this.bossEvent.setProgress(this.getHealth() / this.getMaxHealth());
        if (this.tickCount % (isEnraged() ? 20 : 40) == 0) this.playSound(SoundEvents.WARDEN_HEARTBEAT, 1.6F, isEnraged() ? 0.8F : 0.6F);
        LivingEntity target = this.getTarget();
        boolean sprint = target != null && target.isAlive() && this.distanceToSqr(target) > 25.0D;
        if (sprint != this.isSprinting()) this.setSprinting(sprint);
        if (!isEnraged() && this.getHealth() <= this.getMaxHealth() * 0.5F) enterRage();

        tickMelee();
        tickStomp(); tickBeam(target); tickCharge(target); tickVortex();
        if (target == null || !target.isAlive()) return;

        int step = isEnraged() ? 2 : 1;
        stompCooldown -= step; beamCooldown -= step; chargeCooldown -= step; vortexCooldown -= step;
        if (isBusy() || meleeTimer >= 0) return;

        double dist = this.distanceToSqr(target);
        if (stompCooldown <= 0 && dist < 81.0D) startStomp();
        else if (chargeCooldown <= 0 && dist > 49.0D && dist < 400.0D && this.hasLineOfSight(target)) startCharge();
        else if (beamCooldown <= 0 && dist < 576.0D && this.hasLineOfSight(target)) startBeam();
        else if (vortexCooldown <= 0 && dist < 324.0D) startVortex();
    }

    // ===== 1) Zilzila zarbasi: yerga urib zarba to'lqini (sakrab qochish mumkin!) =====
    private void startStomp() {
        stompTimer = 0; this.playAction(ACT_STOMP);
        this.playSound(SoundEvents.RAVAGER_ROAR, 3.0F, 0.6F);
    }

    private void tickStomp() {
        if (stompTimer < 0) return;
        this.getNavigation().stop();
        if (++stompTimer == 13) shockwave(isEnraged() ? 10.0D : 8.0D, 16.0F);
        if (stompTimer >= 28) { stompTimer = -1; stompCooldown = 140; }
    }

    private void shockwave(double radius, float maxDamage) {
        ServerLevel sl = (ServerLevel) this.level();
        this.playSound(SoundEvents.GENERIC_EXPLODE, 3.0F, 0.5F);
        BlockState ground = sl.getBlockState(this.blockPosition().below());
        if (ground.isAir()) ground = Blocks.DIRT.defaultBlockState();
        BlockParticleOption debris = new BlockParticleOption(ParticleTypes.BLOCK, ground);
        sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 0.5D, getZ(), 1, 0, 0, 0, 0);
        for (double r = 1.5D; r <= radius; r += 1.0D) {
            int n = (int) (r * 7);
            for (int i = 0; i < n; i++) {
                double a = i * Mth.TWO_PI / n;
                double x = getX() + Math.cos(a) * r, z = getZ() + Math.sin(a) * r;
                sl.sendParticles(debris, x, getY() + 0.2D, z, 2, 0.15, 0.1, 0.15, 0.2);
                if (((int) r) % 3 == 0) sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, x, getY() + 0.3D, z, 1, 0.1, 0.1, 0.1, 0.01);
            }
        }
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(radius, 3.0D, radius), e -> e != this && e.isAlive())) {
            double d = e.distanceTo(this);
            if (d > radius || !e.onGround()) continue;
            e.hurt(this.damageSources().mobAttack(this), (float) (maxDamage * (1.0D - d / (radius + 2.0D)) + 4.0D));
            Vec3 dir = e.position().subtract(this.position()).normalize();
            e.setDeltaMovement(dir.x * 1.5D, 0.9D, dir.z * 1.5D); e.hurtMarked = true;
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 2));
        }
    }

    // ===== 2) Qonli ko'z nuri: quloqdagi ko'zlardan nur =====
    /** 6 ta katta ko'z: model koordinatalari {x, y, z} (old tomon = -Z). */
    private static final double[][] EYES = {
            {-0.324D, 2.176D, -0.667D},
            {1.534D, 1.404D, -0.593D},
            {0.628D, 3.991D, -0.617D},
            {-1.154D, 3.874D, -0.603D},
            {-1.828D, 1.773D, -0.550D},
            {-1.928D, 2.642D, -0.592D}
    };

    private Vec3 eyePos(int idx) {
        float yaw = this.yBodyRot * Mth.DEG_TO_RAD;
        Vec3 fwd = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
        Vec3 right = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw));
        double[] e = EYES[idx % EYES.length];
        return this.position().add(fwd.scale(-e[2])).add(right.scale(e[0])).add(0, e[1], 0);
    }

    private void startBeam() {
        beamTimer = 0; this.playAction(ACT_BEAM);
        this.playSound(SoundEvents.WARDEN_SONIC_CHARGE, 3.0F, 0.8F);
    }

    private void tickBeam(@Nullable LivingEntity target) {
        if (beamTimer < 0) return;
        this.getNavigation().stop();
        ServerLevel sl = (ServerLevel) this.level();
        if (target != null) this.getLookControl().setLookAt(target, 30.0F, 30.0F);
        beamTimer++;
        if (beamTimer < 20) {
            for (int s = 0; s < EYES.length; s++) { Vec3 e = eyePos(s); sl.sendParticles(BLOOD, e.x, e.y, e.z, 4, 0.25, 0.25, 0.25, 0.02); }
        } else if (beamTimer == 20 && target != null && target.isAlive()) {
            this.playSound(SoundEvents.WARDEN_SONIC_BOOM, 3.0F, 0.7F);
            Vec3 end = target.getEyePosition();
            for (int s = 0; s < EYES.length; s++) {
                Vec3 start = eyePos(s), delta = end.subtract(start);
                int steps = (int) (delta.length() * 3);
                for (int i = 0; i <= steps; i++) {
                    Vec3 p = start.add(delta.scale(i / (double) steps));
                    sl.sendParticles(BLOOD, p.x, p.y, p.z, 1, 0.02, 0.02, 0.02, 0);
                    if (i % 3 == 0) sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, p.x, p.y, p.z, 1, 0.03, 0.03, 0.03, 0.005);
                }
            }
            if (this.hasLineOfSight(target)) {
                target.hurt(this.damageSources().indirectMagic(this, this), isEnraged() ? 14.0F : 10.0F);
                target.addEffect(new MobEffectInstance(MobEffects.WITHER, 100, 1));
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1));
                sl.sendParticles(ParticleTypes.SONIC_BOOM, end.x, end.y, end.z, 1, 0, 0, 0, 0);
            }
        }
        if (beamTimer >= 32) { beamTimer = -1; beamCooldown = 170; }
    }

    // ===== 3) Tishlar bilan hamla: bo'kirib, o'qdek yugurib kelib uloqtiradi =====
    private void startCharge() {
        chargeTimer = 0; chargeHits.clear();
        this.playAction(ACT_ROAR);
        this.playSound(SoundEvents.RAVAGER_ROAR, 3.0F, 0.8F);
    }

    private void tickCharge(@Nullable LivingEntity target) {
        if (chargeTimer < 0) return;
        ServerLevel sl = (ServerLevel) this.level();
        this.getNavigation().stop();
        chargeTimer++;
        if (chargeTimer < 15) {
            if (target != null) this.getLookControl().setLookAt(target, 30.0F, 30.0F);
            sl.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.2D, getZ(), 3, 1.0, 0.1, 1.0, 0.02);
            return;
        }
        if (chargeTimer == 15) {
            Vec3 to = target != null ? target.position().subtract(this.position()) : this.getLookAngle();
            chargeDir = new Vec3(to.x, 0, to.z).normalize();
        }
        float yaw = (float) (Mth.atan2(chargeDir.z, chargeDir.x) * Mth.RAD_TO_DEG) - 90.0F;
        this.setYRot(yaw); this.yBodyRot = yaw; this.setYHeadRot(yaw);
        double speed = isEnraged() ? 1.4D : 1.1D;
        this.setDeltaMovement(chargeDir.x * speed, this.getDeltaMovement().y, chargeDir.z * speed);
        sl.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.2D, getZ(), 4, 1.2, 0.1, 1.2, 0.05);
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(0.8D),
                e -> e != this && e.isAlive() && !chargeHits.contains(e.getUUID()))) {
            chargeHits.add(e.getUUID());
            e.hurt(this.damageSources().mobAttack(this), isEnraged() ? 24.0F : 20.0F);
            e.setDeltaMovement(chargeDir.x * 2.2D, 1.0D, chargeDir.z * 2.2D); e.hurtMarked = true;
            sl.sendParticles(ParticleTypes.CRIT, e.getX(), e.getY(1.0D), e.getZ(), 25, 0.5, 0.5, 0.5, 0.3);
            sl.sendParticles(BLOOD, e.getX(), e.getY(0.6D), e.getZ(), 25, 0.5, 0.5, 0.5, 0.1);
            this.playSound(SoundEvents.ZOMBIE_ATTACK_IRON_DOOR, 2.0F, 0.6F);
        }
        if (this.horizontalCollision && chargeTimer > 18) { // devorga urilsa - kichik zilzila
            shockwave(4.0D, 8.0F);
            chargeTimer = 36;
        }
        if (chargeTimer >= 36) { chargeTimer = -1; chargeCooldown = 220; this.setDeltaMovement(Vec3.ZERO); }
    }

    // ===== 4) Xartum girdobi: o'yinchilarni o'ziga tortib, portlash bilan uradi =====
    private void startVortex() {
        vortexTimer = 0; this.playAction(ACT_VORTEX);
        this.playSound(SoundEvents.WARDEN_ROAR, 3.0F, 0.6F);
    }

    private void tickVortex() {
        if (vortexTimer < 0) return;
        ServerLevel sl = (ServerLevel) this.level();
        this.getNavigation().stop();
        vortexTimer++;
        double radius = 14.0D;
        if (vortexTimer < 50) {
            for (int k = 0; k < 4; k++) {
                double a = vortexTimer * 0.45D + k * Mth.HALF_PI;
                double r = radius * (1.0D - (vortexTimer % 25) / 25.0D) + 1.5D;
                double x = getX() + Math.cos(a) * r, z = getZ() + Math.sin(a) * r, y = getY() + 0.5D + k * 0.6D;
                sl.sendParticles(ParticleTypes.SCULK_SOUL, x, y, z, 1, 0, 0, 0, 0);
                sl.sendParticles(ParticleTypes.PORTAL, x, y, z, 3, 0.2, 0.2, 0.2, 0.5);
            }
            if (vortexTimer % 10 == 0) this.playSound(SoundEvents.ENDER_DRAGON_FLAP, 2.0F, 0.5F);
            for (Player p : sl.getEntitiesOfClass(Player.class, this.getBoundingBox().inflate(radius),
                    p -> p.isAlive() && !p.isCreative() && !p.isSpectator())) {
                Vec3 pull = this.position().subtract(p.position());
                double d = pull.length();
                if (d < 2.5D || d > radius) continue;
                pull = pull.normalize().scale(0.13D);
                p.setDeltaMovement(p.getDeltaMovement().add(pull.x, 0.02D, pull.z)); p.hurtMarked = true;
            }
        } else if (vortexTimer == 50) {
            this.playSound(SoundEvents.WARDEN_SONIC_BOOM, 3.0F, 0.5F);
            sl.sendParticles(ParticleTypes.SONIC_BOOM, getX(), getY() + 1.5D, getZ(), 6, 1.5, 0.5, 1.5, 0);
            for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(5.0D), e -> e != this && e.isAlive())) {
                if (e.distanceTo(this) > 6.0D) continue;
                e.hurt(this.damageSources().mobAttack(this), isEnraged() ? 16.0F : 12.0F);
                e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0));
                e.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 120, 0));
                Vec3 dir = e.position().subtract(this.position()).normalize();
                e.setDeltaMovement(dir.x * 1.8D, 0.7D, dir.z * 1.8D); e.hurtMarked = true;
            }
        }
        if (vortexTimer >= 55) { vortexTimer = -1; vortexCooldown = 300; }
    }

    // ===== G'azab fazasi (HP < 50%) =====
    private void enterRage() {
        this.entityData.set(ENRAGED, true);
        this.bossEvent.setColor(BossEvent.BossBarColor.PURPLE);
        this.playAction(ACT_ROAR);
        this.playSound(SoundEvents.ENDER_DRAGON_GROWL, 4.0F, 0.7F);
        var speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null && speed.getModifier(RAGE_SPEED_ID) == null)
            speed.addPermanentModifier(new AttributeModifier(RAGE_SPEED_ID, "Eye Hand rage speed", 0.25D, AttributeModifier.Operation.MULTIPLY_BASE));
        var dmg = this.getAttribute(Attributes.ATTACK_DAMAGE);
        if (dmg != null && dmg.getModifier(RAGE_DAMAGE_ID) == null)
            dmg.addPermanentModifier(new AttributeModifier(RAGE_DAMAGE_ID, "Eye Hand rage damage", 0.35D, AttributeModifier.Operation.MULTIPLY_BASE));
        shockwave(12.0D, 10.0F);
    }

    // ===== Cosmetic particles: almost none at idle, foot dust while moving, aura in Rage =====
    @Override
    public void aiStep() {
        super.aiStep();
        if (!this.level().isClientSide() || this.isDeadOrDying()) return;

        boolean moving = this.getDeltaMovement().horizontalDistanceSqr() > 0.0025D;
        if (isEnraged()) {
            // Rage aura: noticeable, but not a dense cloud.
            if (this.random.nextInt(2) == 0)
                this.level().addParticle(ParticleTypes.WITCH,
                        getRandomX(0.85D), getRandomY(), getRandomZ(0.85D), 0, 0.04D, 0);
            if (this.random.nextInt(10) == 0)
                this.level().addParticle(ParticleTypes.LARGE_SMOKE,
                        getRandomX(0.85D), getRandomY(), getRandomZ(0.85D), 0, 0.02D, 0);
        } else if (!moving && this.random.nextInt(100) == 0) {
            // Idle: one very rare, faint eye mote; no continuous body aura.
            Vec3 eye = eyePos(this.random.nextInt(EYES.length));
            this.level().addParticle(TEAR, eye.x, eye.y - 0.35D, eye.z, 0, -0.025D, 0);
        }

        if (moving && this.onGround()) {
            if (this.isSprinting()) {
                // Run: stronger dust trail, emitted only around the feet.
                if (this.random.nextInt(2) == 0)
                    this.level().addParticle(ParticleTypes.CLOUD,
                            getRandomX(0.65D), getY() + 0.08D, getRandomZ(0.65D), 0, 0.015D, 0);
            } else {
                // Walk: light, intermittent footstep dust.
                if (this.random.nextInt(7) == 0)
                    this.level().addParticle(ParticleTypes.CLOUD,
                            getRandomX(0.45D), getY() + 0.05D, getRandomZ(0.45D), 0, 0.008D, 0);
            }
        }
    }

    @Override
    protected void tickDeath() {
        ++this.deathTime;
        if (!this.level().isClientSide() && this.deathTime % 5 == 0)
            ((ServerLevel) this.level()).sendParticles(ParticleTypes.EXPLOSION, getRandomX(1.5D), getRandomY(), getRandomZ(1.5D), 1, 0, 0, 0, 0);
        if (this.deathTime >= 45 && !this.level().isClientSide() && !this.isRemoved()) {
            this.level().broadcastEntityEvent(this, (byte) 60);
            this.remove(Entity.RemovalReason.KILLED);
        }
    }

    // ===== Boss bar va saqlash =====
    @Override public void startSeenByPlayer(ServerPlayer player) { super.startSeenByPlayer(player); this.bossEvent.addPlayer(player); }
    @Override public void stopSeenByPlayer(ServerPlayer player) { super.stopSeenByPlayer(player); this.bossEvent.removePlayer(player); }
    @Override public void setCustomName(@Nullable Component name) { super.setCustomName(name); this.bossEvent.setName(this.getDisplayName()); }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) { super.addAdditionalSaveData(tag); tag.putBoolean("Enraged", isEnraged()); }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(ENRAGED, tag.getBoolean("Enraged"));
        if (this.hasCustomName()) this.bossEvent.setName(this.getDisplayName());
        if (isEnraged()) this.bossEvent.setColor(BossEvent.BossBarColor.PURPLE);
    }

    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean canBeAffected(MobEffectInstance effect) {
        return effect.getEffect() != MobEffects.WITHER && effect.getEffect() != MobEffects.POISON && super.canBeAffected(effect);
    }

    // ===== Ovozlar =====
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.ENDERMAN_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENDERMAN_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENDERMAN_DEATH; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { this.playSound(SoundEvents.SLIME_SQUISH, 1.2F, 0.5F); }
    @Override protected float getSoundVolume() { return 2.5F; }
    @Override public float getVoicePitch() { return 0.55F + this.random.nextFloat() * 0.1F; }

    // ===== Animatsiya sinxronizatsiyasi (server -> mijoz) =====
    private void playAction(int id) {
        int seq = (this.entityData.get(ACTION) >> 4) + 1;
        this.entityData.set(ACTION, (seq << 4) | id);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (ACTION.equals(key) && this.level().isClientSide()) {
            int v = this.entityData.get(ACTION);
            if (v != 0) { this.clientAction = v & 15; this.clientActionStart = this.tickCount; }
        }
    }

    public int getClientAction() { return this.clientAction; }
    public int getClientActionStart() { return this.clientActionStart; }

    @Override
    public AABB getBoundingBoxForCulling() { return this.getBoundingBox().inflate(3.0D, 1.0D, 3.0D); }
}
