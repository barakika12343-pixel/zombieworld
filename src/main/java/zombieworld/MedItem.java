package zombieworld;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

public class MedItem extends Item {
    private final String kind;
    public MedItem(String kind) { super(new Settings().maxCount(16)); this.kind = kind; }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (user instanceof ServerPlayerEntity player && Health.treat(player, kind)) {
            if (!player.isCreative()) stack.decrement(1);
            player.getItemCooldownManager().set(this, 40);
        }
        return TypedActionResult.success(stack, world.isClient);
    }
}
