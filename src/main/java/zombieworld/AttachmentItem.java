package zombieworld;

import net.minecraft.item.Item;

public class AttachmentItem extends Item {
    public final String key;
    public AttachmentItem(String key) { super(new Settings().maxCount(1)); this.key = key; }
}
