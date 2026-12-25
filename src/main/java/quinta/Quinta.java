package quinta;

import com.mojang.logging.LogUtils;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.slf4j.Logger;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

@Mod(Quinta.ID)
public class Quinta {
    public static final String ID = "quinta";
    public static final Logger LOG = LogUtils.getLogger();

    /** Blocks a machine puts its finished items in. */
    public static final TagKey<Block> FILLED_BY_CONDENSER = BlockTags.create(id("filled_by_condenser"));
    /** Plants that grow faster near a Harvest Candle, if bone meal works on them. */
    public static final TagKey<Block> HELPED_BY_HARVEST_CANDLE = BlockTags.create(id("helped_by_harvest_candle"));

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, ID);
    private static final DeferredRegister<Enchantment> ENCHANTMENTS = DeferredRegister.create(ForgeRegistries.ENCHANTMENTS, ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, ID);
    private static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);
    private static final DeferredRegister<StructureType<?>> STRUCTURES = DeferredRegister.create(Registries.STRUCTURE_TYPE, ID);

    static final RegistryObject<StructureType<HauntedPlace>> HAUNTED_PLACE = STRUCTURES.register("haunted_place", () -> () -> HauntedPlace.CODEC);

    /** Flies from a Light Collector to what it feeds. */
    public static final RegistryObject<SimpleParticleType> SPARK = PARTICLES.register("spark", () -> new SimpleParticleType(false));

    // The order here is also the order in the creative tab.
    public static final RegistryObject<Item> BOOK = ITEMS.register("book_of_quint",
            () -> new BookItem(new Item.Properties().stacksTo(1)));

    // Quintium: an alloy of what five vanilla ores give. The mod has no ores of its own.
    public static final RegistryObject<Item> INGOT = item("quintium_ingot");
    public static final RegistryObject<Block> QUINTIUM_BLOCK = block("quintium_block",
            () -> new Block(BlockBehaviour.Properties.copy(Blocks.IRON_BLOCK).mapColor(MapColor.COLOR_GREEN)));
    public static final RegistryObject<Item> CORE = item("quint_core");
    // These come from black magic, and nobody can make them on a crafting table.
    public static final RegistryObject<Item> SOUL = ITEMS.register("soul", () -> new TaleItem(new Item.Properties()));
    public static final RegistryObject<Item> DARK_CORE = ITEMS.register("dark_core",
            () -> new TaleItem(new Item.Properties().rarity(Rarity.RARE).fireResistant()));

    public static final RegistryObject<Item> STONE = ITEMS.register("shifting_stone",
            () -> new ShiftingStoneItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> DAGGER = ITEMS.register("ritual_dagger", () -> new RitualDaggerItem(new Item.Properties()));
    // What the two who sleep in the coffins carry with them.
    public static final RegistryObject<Item> SCYTHE = ITEMS.register("reapers_scythe",
            () -> new ScytheItem(new Item.Properties().rarity(Rarity.EPIC).fireResistant()));
    public static final RegistryObject<Item> CHALICE = ITEMS.register("blood_chalice",
            () -> new ChaliceItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
    public static final RegistryObject<Item> CHARM = ITEMS.register("mending_charm",
            () -> new MendingCharmItem(new Item.Properties().stacksTo(1)));
    public static final Map<Pouch, RegistryObject<Item>> POUCHES = new EnumMap<>(Pouch.class);

    static {
        for (Pouch pouch : Pouch.values()) {
            POUCHES.put(pouch, ITEMS.register(pouch.id() + "_pouch", () -> new PouchItem(pouch)));
        }
    }

    public static final Map<Coffer, RegistryObject<Block>> COFFERS = new EnumMap<>(Coffer.class);

    static {
        for (Coffer coffer : Coffer.values()) {
            COFFERS.put(coffer, block(coffer.id() + "_chest", () -> new CofferBlock(
                    BlockBehaviour.Properties.copy(Blocks.CHEST).strength(3, 6).noOcclusion(), coffer)));
        }
    }

    public static final RegistryObject<Block> TABLE = block("exchange_table",
            () -> new ExchangeTableBlock(BlockBehaviour.Properties.copy(Blocks.CRAFTING_TABLE).noOcclusion()
                    .lightLevel(state -> 9)));
    public static final RegistryObject<Item> PORTABLE_TABLE = ITEMS.register("portable_exchange_table",
            () -> new PortableTableItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> COPPER_COIN = coin("copper_quint_coin");
    public static final RegistryObject<Item> IRON_COIN = coin("iron_quint_coin");
    public static final RegistryObject<Item> GOLDEN_COIN = coin("golden_quint_coin");
    public static final List<RegistryObject<Item>> COINS = List.of(COPPER_COIN, IRON_COIN, GOLDEN_COIN);
    /** Others cannot break it or blow it up. */
    public static final RegistryObject<Block> STALL = block("market_stall",
            () -> new StallBlock(BlockBehaviour.Properties.copy(Blocks.CRAFTING_TABLE).strength(2.5f, 3_600_000).noOcclusion()
                    .pushReaction(PushReaction.BLOCK)
                    .lightLevel(state -> state.getValue(StallBlock.HALF) == DoubleBlockHalf.LOWER ? 9 : 0)));
    public static final RegistryObject<Block> CONDENSER = block("condenser",
            () -> new CondenserBlock(BlockBehaviour.Properties.copy(Blocks.BLAST_FURNACE)));
    public static final RegistryObject<Block> COLLECTOR = collector("collector", 0);
    public static final RegistryObject<Block> COLLECTOR_2 = collector("collector_2", 1);
    public static final RegistryObject<Block> COLLECTOR_3 = collector("collector_3", 2);
    public static final RegistryObject<Block> COLLECTOR_4 = collector("collector_4", 3);
    public static final RegistryObject<Block> COLLECTOR_5 = collector("collector_5", 4);
    public static final List<RegistryObject<Block>> COLLECTORS =
            List.of(COLLECTOR, COLLECTOR_2, COLLECTOR_3, COLLECTOR_4, COLLECTOR_5);
    public static final Map<Lens, RegistryObject<Item>> LENSES = new EnumMap<>(Lens.class);

    static {
        for (Lens lens : Lens.values()) {
            if (lens != Lens.NONE) LENSES.put(lens, ITEMS.register(lens.itemName(), () -> new LensItem(lens, new Item.Properties().stacksTo(16))));
        }
    }

    public static final RegistryObject<Block> VESSEL = block("quint_vessel", () -> new VesselBlock(
            BlockBehaviour.Properties.copy(Blocks.GLASS).strength(1.5f, 6).sound(SoundType.GLASS).noOcclusion()
                    .lightLevel(state -> state.getValue(VesselBlock.FILLED) * 2)));
    public static final RegistryObject<Block> SOUL_COLLECTOR = block("soul_collector", () -> new SoulCollectorBlock(
            BlockBehaviour.Properties.copy(Blocks.LANTERN).strength(3.5f).noOcclusion().pushReaction(PushReaction.BLOCK)
                    .lightLevel(state -> state.getValue(SoulCollectorBlock.LIT) ? 7 : 0)));

    // These burn Quint.
    public static final RegistryObject<Block> SMELTER = block("alchemists_furnace",
            () -> new SmelterBlock(BlockBehaviour.Properties.copy(Blocks.BLAST_FURNACE)));
    /** Its light is dim on purpose: it is there for places that should stay dark. */
    public static final RegistryObject<Block> WARD_CANDLE = block("ward_candle", () -> new MagicCandleBlock(
            wax(MapColor.COLOR_BLACK, MagicCandleBlock.LIT, 5), () -> Quinta.WARD_CANDLE_ENTITY.get()));
    public static final RegistryObject<Block> HARVEST_CANDLE = block("harvest_candle", () -> new MagicCandleBlock(
            wax(MapColor.COLOR_YELLOW, MagicCandleBlock.LIT, 14), () -> Quinta.HARVEST_CANDLE_ENTITY.get()));

    // Decoration, after the pictures in the menus.
    public static final RegistryObject<Block> GILDED_PLANKS = block("gilded_planks",
            () -> new Block(BlockBehaviour.Properties.copy(Blocks.DARK_OAK_PLANKS)));
    public static final RegistryObject<Block> GILDED_STAIRS = block("gilded_stairs", () -> new StairBlock(
            () -> GILDED_PLANKS.get().defaultBlockState(), BlockBehaviour.Properties.copy(Blocks.DARK_OAK_STAIRS)));
    public static final RegistryObject<Block> GILDED_SLAB = block("gilded_slab",
            () -> new SlabBlock(BlockBehaviour.Properties.copy(Blocks.DARK_OAK_SLAB)));
    public static final RegistryObject<Block> PARCHMENT = block("parchment_block",
            () -> new Block(BlockBehaviour.Properties.copy(Blocks.WHITE_WOOL).mapColor(MapColor.SAND)));
    public static final RegistryObject<Block> DAMASK = block("red_damask",
            () -> new Block(BlockBehaviour.Properties.copy(Blocks.RED_WOOL)));
    public static final RegistryObject<Block> CANDLES = block("dripping_candles", () -> new OrnamentBlock(
            wax(MapColor.SAND, OrnamentBlock.LIT, 12), new double[][]{{2, 0, 4, 14, 1, 12}, {3, 1, 6, 7, 12, 10}, {9, 1, 6, 13, 7, 10}},
            new double[]{5, 16, 8}, new double[]{11, 11, 8}));
    public static final RegistryObject<Block> SKULL_CANDLE = block("skull_candle", () -> new OrnamentBlock(
            wax(MapColor.SAND, OrnamentBlock.LIT, 12).sound(SoundType.BONE_BLOCK),
            new double[][]{{4, 0, 4, 12, 7, 12}, {6, 7, 6, 10, 12, 10}}, new double[]{8, 16, 8}));
    public static final RegistryObject<Block> CANDELABRA = block("candelabra", () -> new OrnamentBlock(
            wax(MapColor.GOLD, OrnamentBlock.LIT, 14).sound(SoundType.LANTERN),
            new double[][]{{5, 0, 5, 11, 2, 11}, {7, 2, 7, 9, 8, 9}, {1, 6, 6.5, 15, 14, 9.5}},
            new double[]{2.5, 17, 8}, new double[]{8, 19, 8}, new double[]{13.5, 17, 8}));
    public static final RegistryObject<Block> BOTTLE = block("smoking_bottle", () -> new OrnamentBlock.Bottle(
            BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).strength(0.3f).sound(SoundType.GLASS).noOcclusion()
                    .forceSolidOn().lightLevel(state -> 3),
            new double[][]{{5, 0, 5, 11, 7, 11}, {7, 7, 7, 9, 11, 9}}, new double[]{8, 12, 8}));
    public static final RegistryObject<Block> CIRCLE = block("magic_circle", () -> new MagicCircleBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.NONE).instabreak().noCollission().noOcclusion()
                    .sound(SoundType.CALCITE).lightLevel(state -> state.getValue(MagicCircleBlock.LIT) ? 10 : 3).pushReaction(PushReaction.DESTROY)));

    /** Nobody can carry this away, so there is no item for it. */
    public static final RegistryObject<Block> COFFIN = BLOCKS.register("ancient_coffin", () -> new CoffinBlock(
            BlockBehaviour.Properties.copy(Blocks.DEEPSLATE_BRICKS).strength(5, 3_600_000).noOcclusion().noLootTable().randomTicks()
                    .pushReaction(PushReaction.BLOCK)));

    // Games of chance, only for Quint.
    public static final RegistryObject<Block> ROULETTE = block("roulette_table", () -> new GameBlock.Table(game()));
    public static final RegistryObject<Block> SKELETON = block("one_armed_skeleton",
            () -> new GameBlock.Machine(game().lightLevel(state -> state.getValue(GameBlock.MAIN) ? 0 : 7)));

    public static final RegistryObject<BlockEntityType<CollectorBlockEntity>> COLLECTOR_ENTITY = BLOCK_ENTITIES.register(
            "collector", () -> BlockEntityType.Builder.of(CollectorBlockEntity::new,
                    COLLECTORS.stream().map(RegistryObject::get).toArray(Block[]::new)).build(null));
    public static final RegistryObject<BlockEntityType<VesselBlockEntity>> VESSEL_ENTITY = BLOCK_ENTITIES.register(
            "quint_vessel", () -> BlockEntityType.Builder.of(VesselBlockEntity::new, VESSEL.get()).build(null));
    public static final RegistryObject<BlockEntityType<SoulCollectorBlockEntity>> SOUL_COLLECTOR_ENTITY = BLOCK_ENTITIES.register(
            "soul_collector", () -> BlockEntityType.Builder.of(SoulCollectorBlockEntity::new, SOUL_COLLECTOR.get()).build(null));
    public static final RegistryObject<BlockEntityType<CondenserBlockEntity>> CONDENSER_ENTITY = BLOCK_ENTITIES.register(
            "condenser", () -> BlockEntityType.Builder.of(CondenserBlockEntity::new, CONDENSER.get()).build(null));
    public static final RegistryObject<BlockEntityType<SmelterBlockEntity>> SMELTER_ENTITY = BLOCK_ENTITIES.register(
            "alchemists_furnace", () -> BlockEntityType.Builder.of(SmelterBlockEntity::new, SMELTER.get()).build(null));
    public static final RegistryObject<BlockEntityType<WardCandleBlockEntity>> WARD_CANDLE_ENTITY = BLOCK_ENTITIES.register(
            "ward_candle", () -> BlockEntityType.Builder.of(WardCandleBlockEntity::new, WARD_CANDLE.get()).build(null));
    public static final RegistryObject<BlockEntityType<HarvestCandleBlockEntity>> HARVEST_CANDLE_ENTITY = BLOCK_ENTITIES.register(
            "harvest_candle", () -> BlockEntityType.Builder.of(HarvestCandleBlockEntity::new, HARVEST_CANDLE.get()).build(null));
    public static final RegistryObject<BlockEntityType<StallBlockEntity>> STALL_ENTITY = BLOCK_ENTITIES.register(
            "market_stall", () -> BlockEntityType.Builder.of(StallBlockEntity::new, STALL.get()).build(null));
    public static final RegistryObject<BlockEntityType<CofferBlockEntity>> COFFER_ENTITY = BLOCK_ENTITIES.register(
            "chest", () -> BlockEntityType.Builder.of(CofferBlockEntity::new,
                    COFFERS.values().stream().map(RegistryObject::get).toArray(Block[]::new)).build(null));
    public static final RegistryObject<BlockEntityType<MagicCircleBlockEntity>> CIRCLE_ENTITY = BLOCK_ENTITIES.register(
            "magic_circle", () -> BlockEntityType.Builder.of(MagicCircleBlockEntity::new, CIRCLE.get()).build(null));

    public static final RegistryObject<BlockEntityType<RouletteBlockEntity>> ROULETTE_ENTITY = BLOCK_ENTITIES.register(
            "roulette_table", () -> BlockEntityType.Builder.of(RouletteBlockEntity::new, ROULETTE.get()).build(null));
    public static final RegistryObject<BlockEntityType<SkeletonBlockEntity>> SKELETON_ENTITY = BLOCK_ENTITIES.register(
            "one_armed_skeleton", () -> BlockEntityType.Builder.of(SkeletonBlockEntity::new, SKELETON.get()).build(null));

    public static final RegistryObject<EntityType<ServantEntity>> SERVANT = ENTITIES.register("servant_of_bone",
            () -> EntityType.Builder.of(ServantEntity::new, MobCategory.CREATURE).sized(0.6f, 1.99f).clientTrackingRange(10)
                    .build("quinta:servant_of_bone"));
    public static final RegistryObject<EntityType<NightTraderEntity>> TRADER = ENTITIES.register("night_trader",
            () -> EntityType.Builder.of(NightTraderEntity::new, MobCategory.MISC).sized(0.6f, 1.95f).clientTrackingRange(10)
                    .build("quinta:night_trader"));
    public static final RegistryObject<EntityType<NosferatuEntity>> NOSFERATU = ENTITIES.register("nosferatu",
            () -> EntityType.Builder.of(NosferatuEntity::new, MobCategory.MONSTER).sized(0.6f, 1.95f).clientTrackingRange(8)
                    .build("quinta:nosferatu"));
    public static final RegistryObject<EntityType<GravekeeperEntity>> GRAVEKEEPER = ENTITIES.register("gravekeeper",
            () -> EntityType.Builder.of(GravekeeperEntity::new, MobCategory.MONSTER).sized(0.9f, 2.6f).clientTrackingRange(10).fireImmune()
                    .build("quinta:gravekeeper"));
    public static final RegistryObject<EntityType<CountessEntity>> COUNTESS = ENTITIES.register("blood_countess",
            () -> EntityType.Builder.of(CountessEntity::new, MobCategory.MONSTER).sized(0.6f, 2).clientTrackingRange(10).fireImmune()
                    .build("quinta:blood_countess"));
    public static final RegistryObject<Enchantment> SOUL_REAPER = ENCHANTMENTS.register("soul_reaper", SoulReaper::new);
    public static final RegistryObject<MobEffect> VAMPIRE = EFFECTS.register("vampire", VampireEffect::new);
    public static final RegistryObject<MobEffect> EVIL_EYE = EFFECTS.register("evil_eye", EvilEyeEffect::new);

    public static final RegistryObject<MenuType<ExchangeMenu>> EXCHANGE_MENU = MENUS.register("exchange",
            () -> IForgeMenuType.create((id, inv, buf) -> new ExchangeMenu(id, inv)));
    public static final RegistryObject<MenuType<PortableTableItem.Menu>> PORTABLE_EXCHANGE_MENU = MENUS.register("portable_exchange",
            () -> IForgeMenuType.create((id, inv, buf) -> new PortableTableItem.Menu(id, inv)));
    public static final RegistryObject<MenuType<CondenserMenu>> CONDENSER_MENU = MENUS.register("condenser",
            () -> IForgeMenuType.create((id, inv, buf) -> new CondenserMenu(id, inv)));
    public static final RegistryObject<MenuType<PouchMenu>> POUCH_MENU = MENUS.register("pouch",
            () -> IForgeMenuType.create((id, inv, buf) -> new PouchMenu(id, inv, buf.readEnum(Pouch.class))));
    public static final RegistryObject<MenuType<CofferMenu>> COFFER_MENU = MENUS.register("chest",
            () -> IForgeMenuType.create((id, inv, buf) -> new CofferMenu(id, inv, buf.readEnum(Coffer.class), buf.readBoolean(), buf.readUtf())));
    public static final RegistryObject<MenuType<SmelterMenu>> SMELTER_MENU = MENUS.register("alchemists_furnace",
            () -> IForgeMenuType.create((id, inv, buf) -> new SmelterMenu(id, inv)));
    public static final RegistryObject<MenuType<CollectorMenu>> COLLECTOR_MENU = MENUS.register("collector",
            () -> IForgeMenuType.create((id, inv, buf) -> new CollectorMenu(id, inv, buf.readBlockPos())));
    public static final RegistryObject<MenuType<StallMenu>> STALL_MENU = MENUS.register("market_stall",
            () -> IForgeMenuType.create((id, inv, buf) -> new StallMenu(id, inv, buf.readBoolean(), buf.readUtf())));
    public static final RegistryObject<MenuType<RouletteMenu>> ROULETTE_MENU = MENUS.register("roulette_table",
            () -> IForgeMenuType.create((id, inv, buf) -> new RouletteMenu(id, inv, buf.readBlockPos())));
    public static final RegistryObject<MenuType<SkeletonMenu>> SKELETON_MENU = MENUS.register("one_armed_skeleton",
            () -> IForgeMenuType.create((id, inv, buf) -> new SkeletonMenu(id, inv, buf.readBlockPos())));
    public static final RegistryObject<MenuType<RitualMenu>> RITUAL_MENU = MENUS.register("ritual",
            () -> IForgeMenuType.create((id, inv, buf) -> new RitualMenu(id, inv, buf.readBlockPos(), buf.readComponent())));

    static {
        TABS.register("main", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.quinta"))
                .icon(() -> TABLE.get().asItem().getDefaultInstance())
                .displayItems((params, out) -> {
                    for (RegistryObject<Item> item : ITEMS.getEntries()) {
                        out.accept(item.get());
                        if (item == DAGGER) for (int level = 1; level <= 3; level++) out.accept(SoulReaper.book(level));
                    }
                })
                .build());
    }

    private static RegistryObject<Item> item(String name) {
        return ITEMS.register(name, () -> new Item(new Item.Properties()));
    }

    private static RegistryObject<Block> block(String name, Supplier<Block> factory) {
        RegistryObject<Block> block = BLOCKS.register(name, factory);
        ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
        return block;
    }

    private static RegistryObject<Block> collector(String name, int level) {
        return block(name, () -> new CollectorBlock(
                BlockBehaviour.Properties.copy(Blocks.BLAST_FURNACE).lightLevel(state -> 0), level));
    }

    private static RegistryObject<Item> coin(String name) {
        return ITEMS.register(name, () -> new CoinItem(new Item.Properties()));
    }

    /** Wood that needs two blocks of room. Nothing pushes one half of it away. */
    private static BlockBehaviour.Properties game() {
        return BlockBehaviour.Properties.copy(Blocks.CRAFTING_TABLE).noOcclusion().pushReaction(PushReaction.BLOCK);
    }

    /** For everything with a flame that can be lit and put out. */
    private static BlockBehaviour.Properties wax(MapColor color, BooleanProperty lit, int light) {
        return BlockBehaviour.Properties.of().mapColor(color).strength(0.5f).sound(SoundType.CANDLE).noOcclusion()
                .forceSolidOn().lightLevel(state -> state.getValue(lit) ? light : 0);
    }

    // The no-argument constructor keeps the mod working on older 47.x builds of Forge too.
    @SuppressWarnings("removal")
    public Quinta() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        ENTITIES.register(bus);
        EFFECTS.register(bus);
        ENCHANTMENTS.register(bus);
        MENUS.register(bus);
        PARTICLES.register(bus);
        TABS.register(bus);
        STRUCTURES.register(bus);
        Net.register();
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, Settings.SPEC);
    }

    @SuppressWarnings("removal")
    public static ResourceLocation id(String path) {
        return new ResourceLocation(ID, path);
    }
}
