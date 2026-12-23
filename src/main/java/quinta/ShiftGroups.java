package quinta;

import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Which blocks the shifting stone can turn into each other. */
public final class ShiftGroups {
    private static final String[] WOODS = {"oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry"};
    private static Map<Block, List<Block>> groups;

    private ShiftGroups() {}

    /** The next (or previous) block in the group, or null when this block cannot be shifted. */
    public static Block next(Block block, boolean back) {
        if (groups == null) groups = build();
        List<Block> group = groups.get(block);
        if (group == null) return null;
        return group.get(Math.floorMod(group.indexOf(block) + (back ? -1 : 1), group.size()));
    }

    public static Iterable<List<Block>> all() {
        if (groups == null) groups = build();
        return groups.values();
    }

    private static Map<Block, List<Block>> build() {
        Map<Block, List<Block>> map = new HashMap<>();
        add(map, List.of(Blocks.STONE, Blocks.COBBLESTONE, Blocks.ANDESITE, Blocks.DIORITE, Blocks.GRANITE, Blocks.TUFF));
        add(map, List.of(Blocks.DEEPSLATE, Blocks.COBBLED_DEEPSLATE, Blocks.BLACKSTONE, Blocks.BASALT));
        add(map, List.of(Blocks.DIRT, Blocks.GRASS_BLOCK, Blocks.COARSE_DIRT, Blocks.PODZOL, Blocks.MYCELIUM));
        add(map, List.of(Blocks.SAND, Blocks.RED_SAND, Blocks.GRAVEL, Blocks.CLAY));
        add(map, List.of(Blocks.NETHERRACK, Blocks.CRIMSON_NYLIUM, Blocks.WARPED_NYLIUM));
        add(map, List.of(Blocks.SOUL_SAND, Blocks.SOUL_SOIL));
        add(map, List.of(Blocks.PUMPKIN, Blocks.MELON));
        add(map, List.of(Blocks.DANDELION, Blocks.POPPY, Blocks.BLUE_ORCHID, Blocks.ALLIUM, Blocks.AZURE_BLUET,
                Blocks.RED_TULIP, Blocks.ORANGE_TULIP, Blocks.WHITE_TULIP, Blocks.PINK_TULIP, Blocks.OXEYE_DAISY,
                Blocks.CORNFLOWER, Blocks.LILY_OF_THE_VALLEY));
        for (String suffix : new String[]{"%s_log", "stripped_%s_log", "%s_planks", "%s_leaves"}) {
            add(map, named(suffix, WOODS));
        }
        // Mangrove grows from a propagule, which does not behave like a sapling.
        add(map, named("%s_sapling", "oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "cherry"));
        String[] colors = new String[DyeColor.values().length];
        for (DyeColor color : DyeColor.values()) colors[color.ordinal()] = color.getName();
        for (String suffix : new String[]{"%s_wool", "%s_carpet", "%s_concrete", "%s_terracotta", "%s_stained_glass"}) {
            add(map, named(suffix, colors));
        }
        return map;
    }

    private static List<Block> named(String pattern, String... names) {
        List<Block> blocks = new ArrayList<>();
        for (String name : names) {
            ResourceLocation id = ResourceLocation.tryParse("minecraft:" + String.format(pattern, name));
            blocks.add(BuiltInRegistries.BLOCK.getOptional(id)
                    .orElseThrow(() -> new IllegalStateException("Unknown block " + id)));
        }
        return blocks;
    }

    private static void add(Map<Block, List<Block>> map, List<Block> group) {
        for (Block block : group) map.put(block, group);
    }
}
