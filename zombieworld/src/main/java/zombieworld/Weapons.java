package zombieworld;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.item.*;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

import java.util.*;

public class Weapons {
    private static final List<Item> ALL = new ArrayList<>();
    public static final Item AMMO = add("ammo", new Item(new Item.Settings()));

    private static Item add(String name, Item item) {
        ALL.add(item);
        return Registry.register(Registries.ITEM, new Identifier("zombieworld", name), item);
    }

    private static Item melee(String name, ToolMaterial m, int damage, float speed) {
        return add(name, new SwordItem(m, damage, speed, new Item.Settings()));
    }

    public static void register() {
        add("pistol", new GunItem(6, 12, 8, 1, 0.015f));
        add("rifle", new GunItem(5, 30, 3, 1, 0.025f));
        add("shotgun", new GunItem(3, 6, 20, 8, 0.08f));
        for (String key : new String[]{"scope", "silencer", "magazine", "grip"}) add(key, new AttachmentItem(key));
        melee("machete", ToolMaterials.IRON, 4, -2.2f);
        melee("bat", ToolMaterials.WOOD, 5, -2.6f);
        melee("crowbar", ToolMaterials.IRON, 5, -2.8f);
        melee("katana", ToolMaterials.DIAMOND, 4, -1.8f);
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT).register(g -> ALL.forEach(g::add));
    }
}
