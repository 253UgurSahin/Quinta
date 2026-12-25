package quinta;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/** The buildings of the dead, which are made by data/quinta/worldgen. */
final class Haunted {
    static final TagKey<Structure> PLACES = TagKey.create(Registries.STRUCTURE, Quinta.id("haunted"));
    /** In steps of the grid that they stand on, so this is several thousands of blocks. */
    private static final int FAR = 12;

    private Haunted() {}

    /** Whether this world has them at all. */
    static boolean exist(ServerLevel level) {
        return Skies.hasSun(level) && level.getServer().getWorldData().worldGenOptions().generateStructures();
    }

    /** A map to the nearest one that nobody has been to or has a map of, or nothing at all. */
    static ItemStack map(ServerLevel level, BlockPos from) {
        BlockPos place = exist(level) ? level.findNearestMapStructure(PLACES, from, FAR, true) : null;
        if (place == null) return ItemStack.EMPTY;
        ItemStack map = MapItem.create(level, place.getX(), place.getZ(), (byte) 2, true, true);
        MapItem.renderBiomePreviewMap(level, map);
        MapItemSavedData.addTargetDecoration(map, place, "+", MapDecoration.Type.RED_X);
        map.setHoverName(Component.translatable("item.quinta.map_of_the_dead"));
        return map;
    }
}
