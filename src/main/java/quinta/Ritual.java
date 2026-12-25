package quinta;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.animal.horse.SkeletonHorse;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * What can be done at a Magic Circle. Each of these takes five offerings, souls, Quint, some blood of whoever does it,
 * and candles that burn around the circle. The order here is the order in the menu.
 */
public enum Ritual {
    DARK_CORE(10, 10_000, 3, 4, Quinta.CORE, () -> Items.OBSIDIAN, () -> Items.BONE, () -> Items.ROTTEN_FLESH, () -> Items.SPIDER_EYE) {
        @Override
        void perform(ServerLevel level, BlockPos pos, ServerPlayer player, List<ItemStack> offerings) {
            hang(level, pos, new ItemStack(Quinta.DARK_CORE.get()));
        }
    },
    /** A book for an anvil, with the first level of what the Ritual Dagger can do. */
    SOUL_REAPER(15, 10_000, 3, 5, () -> Items.BOOK, () -> Items.IRON_HOE, () -> Items.AMETHYST_SHARD, () -> Items.BONE, () -> Items.LAPIS_LAZULI) {
        @Override
        void perform(ServerLevel level, BlockPos pos, ServerPlayer player, List<ItemStack> offerings) {
            hang(level, pos, SoulReaper.book(1));
        }
    },
    /** The servant takes up the sword and the helmet that were offered. */
    SERVANT(20, 20_000, 4, 6, () -> Items.IRON_SWORD, () -> Items.IRON_HELMET, () -> Items.BONE_BLOCK, () -> Items.STRING, () -> Items.LEATHER) {
        @Override
        void perform(ServerLevel level, BlockPos pos, ServerPlayer player, List<ItemStack> offerings) {
            ServantEntity servant = Quinta.SERVANT.get().create(level);
            servant.setItemSlot(EquipmentSlot.MAINHAND, offerings.get(0).copy());
            servant.setItemSlot(EquipmentSlot.HEAD, offerings.get(1).copy());
            servant.tame(player);
            appear(level, pos, player, servant);
        }
    },
    PALE_HORSE(10, 5_000, 2, 4, () -> Items.SADDLE, () -> Items.BONE_BLOCK, () -> Items.HAY_BLOCK, () -> Items.GOLDEN_CARROT, () -> Items.LEATHER) {
        @Override
        void perform(ServerLevel level, BlockPos pos, ServerPlayer player, List<ItemStack> offerings) {
            SkeletonHorse horse = EntityType.SKELETON_HORSE.create(level);
            horse.tameWithName(player);
            horse.equipSaddle(SoundSource.NEUTRAL);
            appear(level, pos, player, horse);
        }
    },
    RETURN(10, 10_000, 5, 5, () -> Items.GOLDEN_APPLE, () -> Items.BONE, () -> Items.LEAD, () -> Items.CLOCK, () -> Items.POPPY) {
        @Override
        Problem problem(ServerLevel level, Player player) {
            return Graveyard.of(level).last(player) == null ? Problem.NO_PET : Problem.NONE;
        }

        @Override
        void perform(ServerLevel level, BlockPos pos, ServerPlayer player, List<ItemStack> offerings) {
            Entity pet = Graveyard.of(level).raise(level, player);
            if (pet != null) appear(level, pos, player, pet);
        }
    },
    VAMPIRE(8, 5_000, 5, 4, () -> Items.ROTTEN_FLESH, () -> Items.POPPY, () -> Items.GLASS_BOTTLE, () -> Items.SPIDER_EYE, () -> Items.REDSTONE) {
        @Override
        void perform(ServerLevel level, BlockPos pos, ServerPlayer player, List<ItemStack> offerings) {
            player.addEffect(new MobEffectInstance(Quinta.VAMPIRE.get(), 20 * 60 * 20, 0, false, false, true));
        }
    },
    EVIL_EYE(5, 3_000, 1, 3, () -> Items.SPIDER_EYE, () -> Items.ENDER_PEARL, () -> Items.SPYGLASS, () -> Items.GOLDEN_CARROT, () -> Items.GLOW_INK_SAC) {
        @Override
        void perform(ServerLevel level, BlockPos pos, ServerPlayer player, List<ItemStack> offerings) {
            player.addEffect(new MobEffectInstance(Quinta.EVIL_EYE.get(), 20 * 60 * 10, 0, false, false, true));
        }
    },
    /** The dead know where the others lie. */
    WHISPERS(5, 3_000, 1, 3, () -> Items.COMPASS, () -> Items.PAPER, () -> Items.BONE, () -> Items.FEATHER, () -> Items.SPIDER_EYE) {
        @Override
        Problem problem(ServerLevel level, Player player) {
            return !Skies.hasSun(level) ? Problem.NO_SKY : Haunted.exist(level) ? Problem.NONE : Problem.NO_PLACES;
        }

        @Override
        void perform(ServerLevel level, BlockPos pos, ServerPlayer player, List<ItemStack> offerings) {
            ItemStack map = Haunted.map(level, pos);
            if (map.isEmpty()) player.displayClientMessage(Component.translatable("message.quinta.whispers.silent"), true);
            else hang(level, pos, map);
        }
    },
    PACT(15, 20_000, 5, 6, () -> Items.PAPER, () -> Items.FEATHER, () -> Items.INK_SAC, () -> Items.GOLD_INGOT, () -> Items.CHAIN) {
        @Override
        Problem problem(ServerLevel level, Player player) {
            return Wallet.of(player).hasPact() ? Problem.PACT_ALREADY : Problem.NONE;
        }

        @Override
        void perform(ServerLevel level, BlockPos pos, ServerPlayer player, List<ItemStack> offerings) {
            Wallet.of(player).setPact(true);
        }
    },
    RACING_SUN(5, 5_000, 2, 4, () -> Items.CLOCK, () -> Items.SUNFLOWER, () -> Items.INK_SAC, () -> Items.FEATHER, () -> Items.GLASS) {
        @Override
        Problem problem(ServerLevel level, Player player) {
            return Skies.hasSun(level) ? Problem.NONE : Problem.NO_SKY;
        }

        @Override
        void perform(ServerLevel level, BlockPos pos, ServerPlayer player, List<ItemStack> offerings) {
            Skies.race(level);
        }
    },
    STORM(5, 5_000, 2, 4, () -> Items.LIGHTNING_ROD, () -> Items.LILY_PAD, () -> Items.KELP, () -> Items.FEATHER, () -> Items.INK_SAC) {
        @Override
        Problem problem(ServerLevel level, Player player) {
            return Skies.hasSun(level) ? Problem.NONE : Problem.NO_SKY;
        }

        @Override
        void perform(ServerLevel level, BlockPos pos, ServerPlayer player, List<ItemStack> offerings) {
            int minutes = 5 + level.random.nextInt(6);
            if (level.isRaining()) {
                level.setWeatherParameters(minutes * 1200 * 2, 0, false, false);
            } else {
                level.setWeatherParameters(0, minutes * 1200, true, true);
                strike(level, pos);
            }
        }
    },
    BLOOD_MOON(30, 40_000, 7, 8, Quinta.DARK_CORE, () -> Items.GOLDEN_APPLE, () -> Items.ENDER_PEARL, () -> Items.BONE_BLOCK, () -> Items.SPIDER_EYE) {
        @Override
        Problem problem(ServerLevel level, Player player) {
            return !Skies.hasSun(level) ? Problem.NO_SKY : Skies.of(level).isCalled(level) ? Problem.MOON_ALREADY : Problem.NONE;
        }

        @Override
        void perform(ServerLevel level, BlockPos pos, ServerPlayer player, List<ItemStack> offerings) {
            Skies.of(level).callRedMoon(level);
            strike(level, pos);
        }
    };

    /** Why a ritual cannot be done now, apart from things the player does not have. */
    public enum Problem {
        NONE, OFF, NO_PET, PACT_ALREADY, NO_SKY, MOON_ALREADY, NO_PLACES;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** A block with candles, which count when they burn. */
    static final TagKey<Block> CANDLES = BlockTags.create(Quinta.id("ritual_candles"));
    /** How far the candles can be from the circle: to the sides, and up or down. */
    static final int CANDLES_SIDE = 4, CANDLES_UP = 2;

    public final int souls, hearts, candles;
    public final long quint;
    private final List<Supplier<? extends ItemLike>> offerings;

    @SafeVarargs
    Ritual(int souls, long quint, int hearts, int candles, Supplier<? extends ItemLike>... offerings) {
        this.souls = souls;
        this.quint = quint;
        this.hearts = hearts;
        this.candles = candles;
        this.offerings = List.of(offerings);
    }

    abstract void perform(ServerLevel level, BlockPos pos, ServerPlayer player, List<ItemStack> offerings);

    Problem problem(ServerLevel level, Player player) {
        return Problem.NONE;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public Component title() {
        return Component.translatable("ritual.quinta." + id());
    }

    /** The five things that lie on the points of the star. */
    public List<Item> offerings() {
        List<Item> items = new ArrayList<>();
        for (Supplier<? extends ItemLike> offering : offerings) items.add(offering.get().asItem());
        return items;
    }

    /** The blocks around a circle in which candles burn. */
    static List<BlockPos> burning(Level level, BlockPos circle) {
        List<BlockPos> found = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(circle.offset(-CANDLES_SIDE, -CANDLES_UP, -CANDLES_SIDE), circle.offset(CANDLES_SIDE, CANDLES_UP, CANDLES_SIDE))) {
            BlockState state = level.getBlockState(pos);
            if (state.is(CANDLES) && state.hasProperty(BlockStateProperties.LIT) && state.getValue(BlockStateProperties.LIT)) found.add(pos.immutable());
        }
        return found;
    }

    // ---- what several rituals do ----

    /** Something that hangs above the circle until somebody takes it. */
    private static void hang(ServerLevel level, BlockPos pos, ItemStack stack) {
        ItemEntity item = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, stack, 0, 0, 0);
        item.setNoGravity(true);
        item.setUnlimitedLifetime();
        item.setGlowingTag(true);
        level.addFreshEntity(item);
    }

    /** Puts somebody on the circle, with their face to the player. */
    private static void appear(ServerLevel level, BlockPos pos, Player player, Entity somebody) {
        float yaw = (float) Math.toDegrees(Math.atan2(player.getZ() - pos.getZ() - 0.5, player.getX() - pos.getX() - 0.5)) - 90;
        somebody.moveTo(pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() + 0.5, yaw, 0);
        somebody.setYHeadRot(yaw);
        somebody.setYBodyRot(yaw);
        level.addFreshEntityWithPassengers(somebody);
    }

    /** Lightning that hurts nobody and burns nothing. */
    private static void strike(ServerLevel level, BlockPos pos) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        bolt.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        bolt.setVisualOnly(true);
        level.addFreshEntity(bolt);
    }

    /** What a pet leaves behind when it dies stays there, so it does not come back with it. */
    static void strip(CompoundTag pet) {
        for (String key : new String[]{"Pos", "Motion", "Rotation", "UUID", "Health", "DeathTime", "HurtTime", "HurtByTimestamp", "Fire", "FallDistance",
                "Air", "TicksFrozen", "HasVisualFire", "OnGround", "PortalCooldown", "Passengers", "Leash", "ActiveEffects", "AngerTime", "AngryAt",
                "ArmorItems", "HandItems", "SaddleItem", "ArmorItem", "DecorItem", "Items", "ChestedHorse", "InLove", "LoveCause", "Sitting", "SleepingX",
                "SleepingY", "SleepingZ"}) pet.remove(key);
        removeItems(pet);
    }

    /** Animals of other mods keep their things in places of their own, so every item goes, wherever it is. */
    private static void removeItems(Tag tag) {
        if (tag instanceof CompoundTag all) {
            all.getAllKeys().removeIf(key -> isItem(all.get(key)));
            all.getAllKeys().forEach(key -> removeItems(all.get(key)));
        } else if (tag instanceof ListTag list) {
            list.removeIf(Ritual::isItem);
            list.forEach(Ritual::removeItems);
        }
    }

    private static boolean isItem(Tag tag) {
        return tag instanceof CompoundTag item && item.contains("id", Tag.TAG_STRING) && item.contains("Count", Tag.TAG_ANY_NUMERIC);
    }
}
