package zombieworld;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.render.entity.ZombieEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.util.Identifier;

public class ZombieClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Mutants.ALL.forEach((name, type) -> {
            Identifier texture = new Identifier("zombieworld", "textures/entity/" + name + ".png");
            float size = name.equals("brute") ? 1.4f : name.equals("hunter") ? 1.1f : 1f;
            EntityRendererRegistry.register(type, context -> new ZombieEntityRenderer(context) {
                @Override
                public Identifier getTexture(ZombieEntity entity) { return texture; }

                @Override
                protected void scale(ZombieEntity entity, MatrixStack matrices, float amount) {
                    matrices.scale(size, size, size);
                }
            });
        });
    }
}
