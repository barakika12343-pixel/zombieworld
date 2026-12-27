package zombieworld;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.world.World;

public class MutantZombie extends ZombieEntity {
    private int ability;

    public MutantZombie(EntityType<? extends ZombieEntity> type, World world) { super(type, world); }

    @Override
    protected boolean burnsInDaylight() { return getType() == Mutants.HUNTER; }

    @Override
    protected boolean canConvertInWater() { return false; }

    @Override
    protected void mobTick() {
        super.mobTick();
        if (isBaby()) setBaby(false);
        LivingEntity target = getTarget();
        if (ability > 0) ability--;
        if (target == null || ability > 0 || !(getWorld() instanceof ServerWorld world)) return;

        if (getType() == Mutants.SCREAMER && canSee(target)) {
            // Крик созывает всех зомби вокруг
            playSound(SoundEvents.ENTITY_GHAST_SCREAM, 2f, 1.3f);
            world.getEntitiesByClass(ZombieEntity.class, getBoundingBox().expand(40), z -> z != this)
                    .forEach(z -> z.setTarget(target));
            ability = 300;
        } else if (getType() == Mutants.SPITTER && distanceTo(target) > 4 && distanceTo(target) < 16 && canSee(target)) {
            playSound(SoundEvents.ENTITY_LLAMA_SPIT, 1f, 0.6f);
            world.spawnParticles(ParticleTypes.ITEM_SLIME, target.getX(), target.getBodyY(0.5), target.getZ(), 25, 0.3, 0.4, 0.3, 0);
            target.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, 80, 0));
            ability = 80;
        }
    }
}
