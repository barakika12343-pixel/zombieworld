package zombieworld;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.registry.*;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Difficulty;
import net.minecraft.world.Heightmap;
import net.minecraft.world.gen.GenerationStep;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;

import java.util.*;

public class ZombieMod implements ModInitializer {
    private final Map<UUID, String> lastCountry = new HashMap<>();

    @Override
    public void onInitialize() {
        Weapons.register();
        Health.register();
        Mutants.register();
        Identifier id = new Identifier("zombieworld", "city");
        Registry.register(Registries.FEATURE, id, new CityFeature(DefaultFeatureConfig.CODEC));
        BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(),
                GenerationStep.Feature.TOP_LAYER_MODIFICATION, RegistryKey.of(RegistryKeys.PLACED_FEATURE, id));

        ServerTickEvents.END_WORLD_TICK.register(this::tick);

        CommandRegistrationCallback.EVENT.register((dispatcher, access, env) ->
            dispatcher.register(CommandManager.literal("city").executes(c -> {
                BlockPos me = BlockPos.ofFloored(c.getSource().getPosition());
                long seed = c.getSource().getWorld().getSeed();
                World.City best = null;
                double bestDist = Double.MAX_VALUE;
                for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
                    World.City city = World.cityInCell(seed, Math.floorDiv(me.getX(), World.CELL) + dx,
                            Math.floorDiv(me.getZ(), World.CELL) + dz);
                    if (city == null) continue;
                    double d = Math.hypot(city.x() - me.getX(), city.z() - me.getZ());
                    if (d < bestDist) { bestDist = d; best = city; }
                }
                String msg = best == null ? "Городов рядом нет"
                        : "Ближайший город: X=" + best.x() + " Z=" + best.z();
                c.getSource().sendFeedback(() -> Text.literal(msg), false);
                return 1;
            })));
    }

    private void tick(ServerWorld world) {
        if (world.getRegistryKey() != net.minecraft.world.World.OVERWORLD || world.getTime() % 100 != 0) return;
        for (ServerPlayerEntity player : world.getPlayers()) {
            if (player.isSpectator()) continue;
            int x = player.getBlockX(), z = player.getBlockZ();
            String country = World.country(world.getSeed(), x, z);
            if (!country.equals(lastCountry.put(player.getUuid(), country))) {
                player.sendMessage(Text.literal("Вы вошли в страну: " + country), true);
            }

            boolean inCity = World.cityAt(world.getSeed(), x, z) != null;
            if (world.getDifficulty() == Difficulty.PEACEFUL || (!inCity && !world.isNight())) continue;
            if (world.getEntitiesByClass(ZombieEntity.class, player.getBoundingBox().expand(48), e -> true).size() >= 20) continue;

            for (int i = 0; i < 3; i++) {
                double angle = world.random.nextDouble() * Math.PI * 2;
                int dist = 20 + world.random.nextInt(16);
                int zx = x + (int) (Math.cos(angle) * dist), zz = z + (int) (Math.sin(angle) * dist);
                if (!world.isChunkLoaded(zx >> 4, zz >> 4)) continue;
                BlockPos pos = world.getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, new BlockPos(zx, 0, zz));
                Mutants.pick(world.random, world.isNight()).spawn(world, pos, SpawnReason.EVENT);
            }
        }
    }
}
