package quinta;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import java.util.List;

/** What a Light Collector has caught, how fast it goes and why, and which blocks around it get the Quint. */
public class CollectorMenu extends AbstractContainerMenu {
    /** For clickMenuButton. */
    public static final int TAKE = 0;
    private static final int STORED = 0, RATE = 4, LIGHT = 8, WEATHER = 9, LENS = 10, COUNTS = 11;

    /** What decides on the light. */
    public enum Weather { SUN, RAIN, LOW, NIGHT, SHADE, LAMPS, COVERED, MOONLIGHT, MOON_DAY }

    private final CollectorBlockEntity collector;
    private final CollectorBlock block;
    private final ContainerData data;

    /** Client side: the numbers arrive from the server. */
    public CollectorMenu(int id, Inventory inventory, BlockPos pos) {
        this(id, null, inventory.player.level().getBlockState(pos).getBlock() instanceof CollectorBlock block ? block
                : (CollectorBlock) Quinta.COLLECTOR.get());
    }

    public CollectorMenu(int id, Inventory inventory, CollectorBlockEntity collector) {
        this(id, collector, (CollectorBlock) collector.getBlockState().getBlock());
    }

    private CollectorMenu(int id, CollectorBlockEntity collector, CollectorBlock block) {
        super(Quinta.COLLECTOR_MENU.get(), id);
        this.collector = collector;
        this.block = block;
        this.data = new SimpleContainerData(COUNTS + users().size());
        look();
        addDataSlots(data);
    }

    /** The blocks that run on Quint from collectors, and then the blocks where it goes to the balance of the owner. */
    public static List<Block> users() {
        return List.of(Quinta.CONDENSER.get(), Quinta.SMELTER.get(), Quinta.WARD_CANDLE.get(), Quinta.HARVEST_CANDLE.get(),
                Quinta.VESSEL.get(), Quinta.SOUL_COLLECTOR.get(), Quinta.TABLE.get(), Quinta.CIRCLE.get(), Quinta.ROULETTE.get(), Quinta.SKELETON.get());
    }

    /** How many of those run on it directly. */
    public static final int FED = 6;

    private void look() {
        if (collector == null) return;
        Level level = collector.getLevel();
        BlockPos pos = collector.getBlockPos();
        LongData.put(data, STORED, collector.stored());
        LongData.put(data, RATE, block.rate(level, pos));
        data.set(LIGHT, block.light(level, pos));
        data.set(WEATHER, weather(level, pos).ordinal());
        data.set(LENS, collector.lens().ordinal());
        int[] counts = Nearby.count(level, pos, users(), collector.lens().range());
        for (int i = 0; i < counts.length; i++) data.set(COUNTS + i, counts[i]);
    }

    private Weather weather(Level level, BlockPos pos) {
        int light = block.light(level, pos);
        if (block.isClosed(level, pos)) return light > 0 ? Weather.LAMPS : Weather.COVERED;
        int sky = level.getBrightness(LightLayer.SKY, pos.above());
        if (sky == 15 && collector.lens() == Lens.MOON) return block.isMoonUp(level) ? Weather.MOONLIGHT : Weather.MOON_DAY;
        if (light > 0 && level.getBrightness(LightLayer.BLOCK, pos.above()) == light) return Weather.LAMPS;
        if (sky < 15) return Weather.SHADE;
        if (level.getSkyDarken() == 0) return Weather.SUN;
        // While the sun is high only rain takes light away.
        float height = Mth.cos(level.getSunAngle(1));
        return height >= 0.25 ? Weather.RAIN : height > -0.25 ? Weather.LOW : Weather.NIGHT;
    }

    @Override
    public void broadcastChanges() {
        if (collector != null) {
            LongData.put(data, STORED, collector.stored());
            if (collector.getLevel().getGameTime() % 10 == 0) look();
        }
        super.broadcastChanges();
    }

    /** The collector itself, to look it up in the book. */
    public CollectorBlock block() {
        return block;
    }

    public long stored() {
        return LongData.whole(data, STORED);
    }

    public long capacity() {
        return block.capacity();
    }

    /** Quint per second at this moment. */
    public long rate() {
        return LongData.whole(data, RATE);
    }

    /** From 0 to 15. */
    public int light() {
        return data.get(LIGHT);
    }

    public Weather weather() {
        return Weather.values()[Math.min(Weather.values().length - 1, data.get(WEATHER))];
    }

    /** What lies in the basin. */
    public Lens lens() {
        return Lens.values()[Math.min(Lens.values().length - 1, data.get(LENS))];
    }

    /** How many there are nearby of one of the users(). */
    public int count(int user) {
        return data.get(COUNTS + user);
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (button != TAKE) return false;
        if (collector != null) Wallet.of(player).add(player, collector.empty());
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return collector == null || stillValid(ContainerLevelAccess.create(collector.getLevel(), collector.getBlockPos()), player, block);
    }
}
