package dev.veilreach;

import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

final class Allowlist {
    private static final Set<String> OMIT = Set.of(
        "area_effect_cloud","arrow","block_display","breeze_wind_charge","dragon_fireball",
        "egg","ender_pearl","evoker_fangs","experience_bottle","experience_orb","eye_of_ender",
        "falling_block","firework_rocket","fishing_bobber","item","item_display","lightning_bolt",
        "lingering_potion","llama_spit","marker","ominous_item_spawner","small_fireball",
        "snowball","spectral_arrow","splash_potion","text_display","tnt","trident","wither_skull");
    static boolean defaultEntity(EntityType<?> e) {
        var id = BuiltInRegistries.ENTITY_TYPE.getKey(e);
        return id != null && (!"minecraft".equals(id.getNamespace()) || !OMIT.contains(id.getPath()));
    }
    static boolean defaultBlock(Block b) { return Targets.interactive(b.defaultBlockState()); }
    static final class Filter {
        private final Set<Block> blocks = Collections.newSetFromMap(new IdentityHashMap<>());
        private final Set<EntityType<?>> entities = Collections.newSetFromMap(new IdentityHashMap<>());
        Filter(Preferences p) {
            BuiltInRegistries.BLOCK.forEach(b -> {
                if (p.blocks==null ? defaultBlock(b) : p.blocks.contains(BuiltInRegistries.BLOCK.getKey(b).toString())) blocks.add(b);
            });
            BuiltInRegistries.ENTITY_TYPE.forEach(e -> {
                if (p.entities==null ? defaultEntity(e) : p.entities.contains(BuiltInRegistries.ENTITY_TYPE.getKey(e).toString())) entities.add(e);
            });
        }
        boolean accepts(BlockState s) { return !s.isAir() && blocks.contains(s.getBlock()); }
        boolean accepts(EntityType<?> type) { return entities.contains(type); }
    }
}
