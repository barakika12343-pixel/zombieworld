package zombieworld;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.world.Difficulty;
import net.minecraft.world.PersistentState;

public class Health {
    private static final String[] PARTS = {"Голова", "Торс", "Левая рука", "Правая рука", "Левая нога", "Правая нога"};
    private static final String[] WOUNDS = {"", "царапина", "рваная рана", "укус"};
    private static final int INFECTION_TIME = 1200; // секунд до превращения

    public static class Data extends PersistentState {
        NbtCompound players = new NbtCompound();
        static Data read(NbtCompound nbt) {
            Data d = new Data();
            d.players = nbt.getCompound("players");
            return d;
        }
        @Override
        public NbtCompound writeNbt(NbtCompound nbt) {
            nbt.put("players", players);
            return nbt;
        }
    }

    private static Data data(MinecraftServer server) {
        return server.getOverworld().getPersistentStateManager().getOrCreate(Data::read, Data::new, "zombie_health");
    }

    private static NbtCompound of(ServerPlayerEntity p) {
        Data d = data(p.getServer());
        String id = p.getUuidAsString();
        if (!d.players.contains(id)) d.players.put(id, new NbtCompound());
        d.markDirty();
        return d.players.getCompound(id);
    }

    public static void register() {
        for (String kind : new String[]{"bandage", "disinfectant", "painkillers", "splint"}) {
            Item item = Registry.register(Registries.ITEM, new Identifier("zombieworld", kind), new MedItem(kind));
            ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(g -> g.add(item));
        }
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (entity instanceof ServerPlayerEntity p && !p.isCreative() && !p.isSpectator() && !p.isBlocking())
                injure(p, source, amount);
            return true;
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            if (!alive) data(newPlayer.getServer()).players.remove(newPlayer.getUuidAsString());
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTicks() % 20 == 0) server.getPlayerManager().getPlayerList().forEach(Health::tick);
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, access, env) ->
            dispatcher.register(CommandManager.literal("health").executes(c -> {
                show(c.getSource().getPlayerOrThrow());
                return 1;
            })));
    }

    private static void injure(ServerPlayerEntity p, DamageSource source, float amount) {
        var random = p.getRandom();
        if (source.isIn(DamageTypeTags.IS_FALL)) {
            if (amount >= 4) {
                int leg = 4 + random.nextInt(2);
                of(p).putInt("f" + leg, 600);
                of(p).putBoolean("s" + leg, false);
                p.sendMessage(Text.literal("Перелом: " + PARTS[leg]), true);
            }
            return;
        }
        if (!(source.getAttacker() instanceof ZombieEntity)) return;
        // Броня снижает шанс получить рану
        if (random.nextFloat() > 0.4f - p.getArmor() * 0.015f) return;

        int part = random.nextInt(6);
        float roll = random.nextFloat();
        int wound = roll < 0.6f ? 1 : roll < 0.88f ? 2 : 3;
        NbtCompound n = of(p);
        if (wound >= n.getInt("w" + part)) {
            n.putInt("w" + part, wound);
            n.putInt("h" + part, wound * 200);
            n.putBoolean("b" + part, false);
            n.putBoolean("d" + part, false);
        }
        float chance = wound == 1 ? 0.07f : wound == 2 ? 0.25f : 1f;
        if (!n.contains("infection") && random.nextFloat() < chance) n.putInt("infection", 0);
        p.sendMessage(Text.literal(PARTS[part] + ": " + WOUNDS[wound] + "!"), true);
    }

    public static boolean treat(ServerPlayerEntity p, String kind) {
        NbtCompound n = of(p);
        if (kind.equals("painkillers")) {
            n.putInt("painkiller", 300);
            p.sendMessage(Text.literal("Боль отступает"), true);
            return true;
        }
        int best = -1;
        for (int i = 0; i < 6; i++) {
            int w = n.getInt("w" + i);
            boolean fits = switch (kind) {
                case "bandage" -> w > 0 && !n.getBoolean("b" + i);
                case "disinfectant" -> w > 0 && !n.getBoolean("d" + i);
                default -> n.getInt("f" + i) > 0 && !n.getBoolean("s" + i);
            };
            if (fits && (best < 0 || w > n.getInt("w" + best))) best = i;
        }
        if (best < 0) {
            p.sendMessage(Text.literal("Сейчас это не нужно"), true);
            return false;
        }
        String key = kind.equals("bandage") ? "b" : kind.equals("disinfectant") ? "d" : "s";
        n.putBoolean(key + best, true);
        p.sendMessage(Text.literal("Обработано: " + PARTS[best]), true);
        return true;
    }

    private static void effect(ServerPlayerEntity p, StatusEffect e, int level) {
        p.addStatusEffect(new StatusEffectInstance(e, 60, level, false, false, true));
    }

    private static void tick(ServerPlayerEntity p) {
        if (!p.isAlive() || p.isCreative() || p.isSpectator()) return;
        NbtCompound n = of(p);
        if (p.getWorld().getDifficulty() == Difficulty.PEACEFUL) return;

        int painkiller = Math.max(0, n.getInt("painkiller") - 1);
        n.putInt("painkiller", painkiller);
        int bleeding = 0;
        boolean arm = false, leg = false;

        for (int i = 0; i < 6; i++) {
            int w = n.getInt("w" + i), f = n.getInt("f" + i);
            if (w > 0) {
                if (!n.getBoolean("b" + i)) bleeding += w;
                else { // заживает только под повязкой
                    int left = n.getInt("h" + i) - (n.getBoolean("d" + i) ? 2 : 1);
                    n.putInt("h" + i, left);
                    if (left <= 0) n.putInt("w" + i, 0);
                }
            }
            if (f > 0) n.putInt("f" + i, Math.max(0, f - (n.getBoolean("s" + i) ? 2 : 0)));
            if (w > 1 || f > 0) {
                if (i == 2 || i == 3) arm = true;
                if (i >= 4) leg = true;
            }
        }

        if (leg && painkiller == 0) effect(p, StatusEffects.SLOWNESS, 1);
        if (arm && painkiller == 0) {
            effect(p, StatusEffects.WEAKNESS, 0);
            effect(p, StatusEffects.MINING_FATIGUE, 0);
        }
        if (bleeding > 0 && p.getServer().getTicks() % (20 * Math.max(2, 12 - bleeding * 2)) == 0) {
            p.damage(p.getDamageSources().magic(), 1);
            p.sendMessage(Text.literal("Кровотечение! Нужен бинт"), true);
        }

        if (!n.contains("infection")) return;
        int time = n.getInt("infection") + 1;
        n.putInt("infection", time);
        if (time > INFECTION_TIME * 4 / 10) effect(p, StatusEffects.HUNGER, 0);
        if (time > INFECTION_TIME * 7 / 10) {
            effect(p, StatusEffects.WEAKNESS, 1);
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.NAUSEA, 200, 0, false, false, true));
        }
        if (time >= INFECTION_TIME) {
            ServerWorld world = (ServerWorld) p.getWorld();
            ZombieEntity z = EntityType.ZOMBIE.spawn(world, p.getBlockPos(), SpawnReason.EVENT);
            if (z != null) {
                z.setCustomName(p.getName());
                z.setPersistent();
            }
            p.damage(p.getDamageSources().magic(), Float.MAX_VALUE);
        }
    }

    private static void show(ServerPlayerEntity p) {
        NbtCompound n = of(p);
        p.sendMessage(Text.literal("=== Состояние ==="));
        boolean healthy = true;
        for (int i = 0; i < 6; i++) {
            String s = "";
            int w = n.getInt("w" + i);
            if (w > 0) s += WOUNDS[w] + (n.getBoolean("b" + i) ? " (перевязано)" : " (кровоточит)")
                    + (n.getBoolean("d" + i) ? " (обработано)" : "");
            if (n.getInt("f" + i) > 0) s += " перелом" + (n.getBoolean("s" + i) ? " (шина)" : "");
            if (s.isEmpty()) continue;
            healthy = false;
            p.sendMessage(Text.literal(PARTS[i] + ": " + s.trim()));
        }
        if (healthy) p.sendMessage(Text.literal("Травм нет"));
        if (n.getInt("infection") > INFECTION_TIME * 4 / 10) p.sendMessage(Text.literal("Вас лихорадит..."));
    }
}
