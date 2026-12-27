package zombieworld;

import net.minecraft.client.item.TooltipContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

import java.util.*;

public class GunItem extends Item {
    private final float damage, spread;
    private final int magazine, delay, pellets;

    public GunItem(float damage, int magazine, int delay, int pellets, float spread) {
        super(new Settings().maxCount(1));
        this.damage = damage; this.magazine = magazine; this.delay = delay;
        this.pellets = pellets; this.spread = spread;
    }

    private static boolean has(ItemStack gun, String key) {
        return gun.getNbt() != null && gun.getNbt().getBoolean(key);
    }

    private int capacity(ItemStack gun) { return has(gun, "magazine") ? magazine * 2 : magazine; }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack gun = user.getStackInHand(hand);
        if (world.isClient) return TypedActionResult.consume(gun);
        NbtCompound nbt = gun.getOrCreateNbt();

        // Установка обвеса из второй руки
        ItemStack off = user.getOffHandStack();
        if (hand == Hand.MAIN_HAND && off.getItem() instanceof AttachmentItem part && !has(gun, part.key)) {
            nbt.putBoolean(part.key, true);
            off.decrement(1);
            user.sendMessage(Text.literal("Обвес установлен"), true);
            return TypedActionResult.success(gun);
        }

        int ammo = nbt.getInt("Ammo");
        if (user.isSneaking() || ammo == 0) {
            reload(user, gun);
            return TypedActionResult.success(gun);
        }

        nbt.putInt("Ammo", ammo - 1);
        shoot((ServerWorld) world, user, gun);
        int cooldown = has(gun, "grip") ? Math.max(2, delay * 2 / 3) : delay;
        user.getItemCooldownManager().set(this, cooldown);
        user.sendMessage(Text.literal("Патроны: " + (ammo - 1) + "/" + capacity(gun)), true);
        return TypedActionResult.consume(gun);
    }

    private void reload(PlayerEntity user, ItemStack gun) {
        int have = gun.getOrCreateNbt().getInt("Ammo");
        int need = capacity(gun) - have, loaded = 0;
        if (user.isCreative()) loaded = need;
        else for (int i = 0; i < user.getInventory().size() && loaded < need; i++) {
            ItemStack s = user.getInventory().getStack(i);
            if (!s.isOf(Weapons.AMMO)) continue;
            int n = Math.min(s.getCount(), need - loaded);
            s.decrement(n);
            loaded += n;
        }
        gun.getOrCreateNbt().putInt("Ammo", have + loaded);
        user.getItemCooldownManager().set(this, 30);
        user.sendMessage(Text.literal(loaded == 0 && need > 0 ? "Нет патронов" : "Перезарядка"), true);
    }

    private void shoot(ServerWorld world, PlayerEntity user, ItemStack gun) {
        boolean scope = has(gun, "scope"), silent = has(gun, "silencer");
        double range = scope ? 96 : 48;
        double scatter = scope ? spread * 0.4 : spread;
        Map<Entity, Float> hits = new HashMap<>();
        Vec3d start = user.getEyePos();

        for (int i = 0; i < pellets; i++) {
            Vec3d dir = user.getRotationVec(1f).add(world.random.nextGaussian() * scatter,
                    world.random.nextGaussian() * scatter, world.random.nextGaussian() * scatter).normalize();
            Vec3d end = start.add(dir.multiply(range));
            HitResult block = world.raycast(new RaycastContext(start, end,
                    RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, user));
            if (block.getType() != HitResult.Type.MISS) end = block.getPos();
            EntityHitResult hit = ProjectileUtil.raycast(user, start, end, new Box(start, end).expand(1),
                    e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator(), range * range);
            if (hit != null) hits.merge(hit.getEntity(), damage, Float::sum);
            Vec3d smoke = start.add(dir.multiply(1.5));
            world.spawnParticles(ParticleTypes.SMOKE, smoke.x, smoke.y, smoke.z, 1, 0, 0, 0, 0);
        }
        hits.forEach((e, d) -> e.damage(world.getDamageSources().playerAttack(user), d));

        world.playSound(null, user.getX(), user.getY(), user.getZ(),
                silent ? SoundEvents.ENTITY_ARROW_SHOOT : SoundEvents.ENTITY_GENERIC_EXPLODE,
                SoundCategory.PLAYERS, silent ? 0.3f : 0.7f, silent ? 1.8f : 2.0f);
        // Громкий выстрел приманивает зомби
        if (!silent) world.getEntitiesByClass(ZombieEntity.class, user.getBoundingBox().expand(32), z -> true)
                .forEach(z -> z.setTarget(user));
    }

    @Override
    public void appendTooltip(ItemStack gun, World world, List<Text> tip, TooltipContext context) {
        tip.add(Text.literal("Патроны: " + (gun.getNbt() == null ? 0 : gun.getNbt().getInt("Ammo")) + "/" + capacity(gun)));
        String[][] parts = {{"scope", "Прицел"}, {"silencer", "Глушитель"}, {"magazine", "Большой магазин"}, {"grip", "Рукоять"}};
        for (String[] p : parts) if (has(gun, p[0])) tip.add(Text.literal("+ " + p[1]));
    }
}
