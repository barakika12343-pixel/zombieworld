package zombieworld;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

import java.util.*;

public class Mutants {
    public static final Map<String, EntityType<MutantZombie>> ALL = new LinkedHashMap<>();
    public static final EntityType<MutantZombie> BITER = add("biter", 0.6f, 1.95f, 20, 0.23, 3);
    public static final EntityType<MutantZombie> RUNNER = add("runner", 0.6f, 1.95f, 14, 0.34, 3);
    public static final EntityType<MutantZombie> BRUTE = add("brute", 0.9f, 2.75f, 80, 0.19, 9);
    public static final EntityType<MutantZombie> SCREAMER = add("screamer", 0.6f, 1.95f, 16, 0.25, 2);
    public static final EntityType<MutantZombie> SPITTER = add("spitter", 0.6f, 1.95f, 22, 0.22, 2);
    public static final EntityType<MutantZombie> HUNTER = add("hunter", 0.7f, 2.15f, 45, 0.36, 7);

    private static EntityType<MutantZombie> add(String name, float width, float height, double hp, double speed, double attack) {
        EntityType<MutantZombie> type = Registry.register(Registries.ENTITY_TYPE, new Identifier("zombieworld", name),
                FabricEntityTypeBuilder.create(SpawnGroup.MONSTER, MutantZombie::new)
                        .dimensions(EntityDimensions.fixed(width, height)).build());
        FabricDefaultAttributeRegistry.register(type, MutantZombie.createZombieAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, hp)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, speed)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, attack));
        ALL.put(name, type);
        return type;
    }

    public static EntityType<MutantZombie> pick(net.minecraft.util.math.random.Random random, boolean night) {
        int roll = random.nextInt(100);
        if (night && roll < 8) return HUNTER;
        if (roll < 13) return BRUTE;
        if (roll < 20) return SCREAMER;
        if (roll < 28) return SPITTER;
        if (roll < 48) return RUNNER;
        return BITER;
    }

    public static void register() {
        ALL.forEach((name, type) -> {
            Item egg = Registry.register(Registries.ITEM, new Identifier("zombieworld", name + "_spawn_egg"),
                    new SpawnEggItem(type, 0x3b4a32, 0x8a1f1f, new Item.Settings()));
            ItemGroupEvents.modifyEntriesEvent(ItemGroups.SPAWN_EGGS).register(g -> g.add(egg));
        });
    }
}
