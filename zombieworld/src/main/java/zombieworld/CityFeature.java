package zombieworld;

import com.mojang.serialization.Codec;
import net.minecraft.block.*;
import net.minecraft.block.entity.LootableContainerBlockEntity;
import net.minecraft.loot.LootTables;
import net.minecraft.util.math.*;
import net.minecraft.world.Heightmap;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;

import java.util.Random;

public class CityFeature extends Feature<DefaultFeatureConfig> {
    // Материалы стен для четырёх типов стран
    private static final Block[][] WALLS = {
        {Blocks.BRICKS, Blocks.STONE_BRICKS},
        {Blocks.SMOOTH_SANDSTONE, Blocks.TERRACOTTA},
        {Blocks.SPRUCE_PLANKS, Blocks.COBBLESTONE},
        {Blocks.WHITE_CONCRETE, Blocks.LIGHT_GRAY_CONCRETE}
    };

    public CityFeature(Codec<DefaultFeatureConfig> codec) { super(codec); }

    @Override
    public boolean generate(FeatureContext<DefaultFeatureConfig> ctx) {
        StructureWorldAccess w = ctx.getWorld();
        ChunkPos chunk = new ChunkPos(ctx.getOrigin());
        long seed = w.getSeed();
        int sx = chunk.getStartX(), sz = chunk.getStartZ();
        World.City city = World.cityAt(seed, sx + 8, sz + 8);
        if (city == null) return false;

        int height = ctx.getGenerator().getHeight(city.x(), city.z(), Heightmap.Type.WORLD_SURFACE_WG,
                w, w.toServerWorld().getChunkManager().getNoiseConfig());
        if (height <= w.getSeaLevel()) return false; // не строим в океане
        int y = height - 1;

        Random r = World.random(seed, chunk.x, chunk.z, 4);
        BlockPos.Mutable p = new BlockPos.Mutable();

        // Выравниваем участок и кладём дороги
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
            for (int dy = 1; dy <= 32; dy++) set(w, p.set(sx + x, y + dy, sz + z), Blocks.AIR);
            for (int dy = 1; dy <= 24; dy++) {
                p.set(sx + x, y - dy, sz + z);
                if (w.getBlockState(p).isOpaque()) break;
                set(w, p, Blocks.STONE);
            }
            boolean road = x < 3 || z < 3;
            Block ground = road ? (r.nextInt(8) == 0 ? Blocks.GRAVEL : Blocks.GRAY_CONCRETE)
                    : (r.nextInt(5) == 0 ? Blocks.COARSE_DIRT : Blocks.STONE);
            set(w, p.set(sx + x, y, sz + z), ground);
        }

        if (r.nextInt(6) == 0) return true; // пустырь

        Block wall = WALLS[World.style(seed, sx, sz)][r.nextInt(2)];
        int top = (1 + r.nextInt(5)) * 4;

        for (int x = 4; x <= 14; x++) for (int z = 4; z <= 14; z++) {
            boolean edge = x == 4 || x == 14 || z == 4 || z == 14;
            for (int h = 1; h <= top; h++) {
                p.set(sx + x, y + h, sz + z);
                boolean floor = h % 4 == 0;
                boolean support = x == 5 && z == 14; // стена за лестницей
                if (edge) {
                    boolean door = z == 4 && x == 9 && h <= 2;
                    boolean window = h % 4 == 2 && (x + z) % 3 == 0;
                    boolean hole = h > 4 && r.nextInt(14) == 0;
                    if (support) set(w, p, wall);
                    else if (!door && !hole) set(w, p, window ? (r.nextBoolean() ? Blocks.GLASS : Blocks.AIR) : wall);
                } else if (floor) {
                    if (!(x == 5 && z == 13) && r.nextInt(12) != 0) set(w, p, Blocks.SMOOTH_STONE);
                } else if (r.nextInt(70) == 0) {
                    set(w, p, Blocks.COBWEB);
                }
            }
        }

        BlockState ladder = Blocks.LADDER.getDefaultState().with(LadderBlock.FACING, Direction.NORTH);
        for (int h = 1; h <= top; h++) w.setBlockState(p.set(sx + 5, y + h, sz + 13), ladder, 2);

        if (r.nextInt(3) != 0) {
            BlockPos chest = new BlockPos(sx + 12, y + 1 + r.nextInt(top / 4) * 4, sz + 12);
            set(w, chest.down(), Blocks.SMOOTH_STONE);
            set(w, chest, Blocks.CHEST);
            LootableContainerBlockEntity.setLootTable(w, ctx.getRandom(), chest, LootTables.SIMPLE_DUNGEON_CHEST);
        }
        return true;
    }

    private static void set(StructureWorldAccess w, BlockPos pos, Block block) {
        w.setBlockState(pos, block.getDefaultState(), 2);
    }
}
