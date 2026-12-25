package quinta;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.network.NetworkHooks;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Walks through the night with a lantern and sells what is hard to find. Whoever hits them, or waits until sunrise, sees them no more. */
public class NightTraderEntity extends PathfinderMob implements Shop {
    /** On a player: the last night in which it was decided whether the trader comes. */
    private static final String LAST_NIGHT = "QuintaTraderNight";
    private static final int EVENING = 14_000, LATE = 21_000, DAWN = 23_200, DAY = 24_000;

    /** An item that may be in the bag, in a stack of this size. It costs this much, or twice what it is worth when that is more. */
    private record Offer(Item item, int count, long price) {}

    private static final List<Offer> COMMON = List.of(new Offer(Items.ENDER_PEARL, 4, 1500), new Offer(Items.BLAZE_ROD, 4, 2000),
            new Offer(Items.NETHER_WART, 8, 400), new Offer(Items.GHAST_TEAR, 2, 4000), new Offer(Items.PHANTOM_MEMBRANE, 4, 1200),
            new Offer(Items.NAME_TAG, 2, 2500), new Offer(Items.SADDLE, 1, 3000), new Offer(Items.EXPERIENCE_BOTTLE, 16, 600),
            new Offer(Items.GOLDEN_CARROT, 16, 300), new Offer(Items.CRYING_OBSIDIAN, 8, 800), new Offer(Items.SCULK_SENSOR, 2, 3000));
    private static final List<Offer> RARE = List.of(new Offer(Items.TOTEM_OF_UNDYING, 1, 60_000), new Offer(Items.ENCHANTED_GOLDEN_APPLE, 1, 80_000),
            new Offer(Items.WITHER_SKELETON_SKULL, 1, 50_000), new Offer(Items.HEART_OF_THE_SEA, 1, 40_000), new Offer(Items.SHULKER_SHELL, 2, 25_000),
            new Offer(Items.MUSIC_DISC_13, 1, 15_000), new Offer(Items.MUSIC_DISC_OTHERSIDE, 1, 15_000), new Offer(Items.ECHO_SHARD, 4, 8_000));
    private static final long SOUL_PRICE = 700, BOOK_PRICE = 40_000, CORE_PRICE = 45_000, MAP_PRICE = 4_000;

    private final ItemStackHandler goods = new ItemStackHandler(StallBlockEntity.SLOTS);
    private final long[] prices = new long[StallBlockEntity.SLOTS];

    public NightTraderEntity(EntityType<? extends NightTraderEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.SOUL_LANTERN));
        setDropChance(EquipmentSlot.MAINHAND, 0);
    }

    static AttributeSupplier attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.MOVEMENT_SPEED, 0.25).build();
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new FloatGoal(this));
        goalSelector.addGoal(2, new LookAtPlayerGoal(this, Player.class, 10, 0.2f));
        goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, 0.7));
        goalSelector.addGoal(4, new RandomLookAroundGoal(this));
    }

    // ---- coming and going ----

    /** Decides once a night for every player whether they get a visit. */
    static void visit(ServerLevel level) {
        long time = level.getDayTime() % DAY, night = level.getDayTime() / DAY;
        if (time < EVENING || time > LATE || !Skies.hasSun(level) || Skies.isRed(level) || !level.getGameRules().getBoolean(GameRules.RULE_DO_TRADER_SPAWNING)) return;
        for (ServerPlayer player : level.players()) {
            CompoundTag memory = player.getPersistentData();
            if (player.isSpectator() || memory.contains(LAST_NIGHT) && memory.getLong(LAST_NIGHT) == night) continue;
            memory.putLong(LAST_NIGHT, night);
            if (level.random.nextInt(100) < Settings.traderPercent()) come(level, player);
        }
    }

    /** Comes to the surface near this player. Returns null when there is no place to stand, or another trader already. */
    static NightTraderEntity come(ServerLevel level, ServerPlayer player) {
        if (!level.getEntitiesOfClass(NightTraderEntity.class, player.getBoundingBox().inflate(96)).isEmpty()) return null;
        for (int i = 0; i < 30; i++) {
            double angle = level.random.nextDouble() * Math.PI * 2, far = 10 + level.random.nextDouble() * 14;
            BlockPos pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    BlockPos.containing(player.getX() + Math.cos(angle) * far, 0, player.getZ() + Math.sin(angle) * far));
            AABB room = Quinta.TRADER.get().getAABB(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            if (!level.isPositionEntityTicking(pos) || !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                    || !level.getFluidState(pos).isEmpty() || !level.noCollision(room)) continue;
            NightTraderEntity trader = Quinta.TRADER.get().create(level);
            trader.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.random.nextFloat() * 360, 0);
            trader.pack(level);
            level.addFreshEntity(trader);
            player.displayClientMessage(Component.translatable("message.quinta.trader.comes").withStyle(ChatFormatting.LIGHT_PURPLE), true);
            level.playSound(null, player.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.NEUTRAL, 0.5f, 0.6f);
            return trader;
        }
        return null;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        long time = level().getDayTime() % DAY;
        if (tickCount % 20 == 0 && Skies.hasSun(level()) && (time >= DAWN || time < EVENING - 2000)) vanish();
    }

    /** Leaves nothing but smoke. */
    private void vanish() {
        if (level() instanceof ServerLevel level) level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY(0.5), getZ(), 30, 0.3, 0.6, 0.3, 0.02);
        playSound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 1, 0.8f);
        discard();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || isRemoved()) return false;
        // This is how a command gets rid of anybody.
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, amount);
        if (source.getEntity() instanceof Player player) {
            player.displayClientMessage(Component.translatable("message.quinta.trader.gone"), true);
            vanish();
        }
        return false;
    }

    /** Nobody comes with an empty bag, also not when a command calls them. */
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType why, SpawnGroupData group, CompoundTag tag) {
        pack(level.getLevel());
        return super.finalizeSpawn(level, difficulty, why, group, tag);
    }

    // ---- the bag ----

    private static long price(Offer offer) {
        return Math.max(offer.price, Values.saturatedMultiply(Values.of(offer.item), 2));
    }

    private int put(int slot, ItemStack stack, long price) {
        if (stack.isEmpty() || slot >= prices.length) return slot;
        goods.setStackInSlot(slot, stack);
        prices[slot] = price;
        return slot + 1;
    }

    private int put(int slot, List<Offer> offers, int count, RandomSource random) {
        List<Offer> left = new ArrayList<>(offers);
        for (int i = 0; i < count; i++) {
            Offer offer = left.remove(random.nextInt(left.size()));
            slot = put(slot, new ItemStack(offer.item, offer.count), price(offer));
        }
        return slot;
    }

    /** Things from far away, and always a map to one of the buildings of the dead. */
    public void pack(ServerLevel level) {
        int slot = put(0, Haunted.map(level, blockPosition()), MAP_PRICE);
        slot = put(slot, new ItemStack(Quinta.SOUL.get(), 6 + random.nextInt(7)), SOUL_PRICE);
        if (random.nextInt(2) == 0) slot = put(slot, SoulReaper.book(1), BOOK_PRICE);
        else slot = put(slot, new ItemStack(Quinta.DARK_CORE.get()), CORE_PRICE);
        slot = put(slot, COMMON, 4, random);
        put(slot, RARE, 2, random);
    }

    @Override
    public ItemStackHandler goods() {
        return goods;
    }

    @Override
    public long price(int slot) {
        return goods.getStackInSlot(slot).isEmpty() ? 0 : prices[slot];
    }

    @Override
    public int revision() {
        return 0;
    }

    @Override
    public boolean isOpenTo(Player player) {
        return isAlive() && distanceToSqr(player) < 64;
    }

    @Override
    public void sell(StallMenu menu, ServerPlayer buyer, int slot, boolean wholeStack) {
        ItemStack stack = goods.getStackInSlot(slot);
        int sold = Shop.buy(menu, buyer, stack, prices[slot], wholeStack);
        if (sold == 0) return;
        ItemStack bought = stack.copyWithCount(sold);
        goods.extractItem(slot, sold, false);
        Feat.DEAL.done(buyer, bought, sold);
        playSound(SoundEvents.WANDERING_TRADER_YES, 1, getVoicePitch());
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !isAlive()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer server) {
            getNavigation().stop();
            NetworkHooks.openScreen(server, new SimpleMenuProvider((id, inventory, p) -> new StallMenu(id, inventory, this, false), getDisplayName()), buf -> {
                buf.writeBoolean(false);
                buf.writeUtf("");
            });
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.put("Goods", goods.serializeNBT());
        tag.putLongArray("Prices", prices);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (!tag.contains("Goods")) return;
        ItemStackHandler saved = new ItemStackHandler(StallBlockEntity.SLOTS);
        saved.deserializeNBT(tag.getCompound("Goods"));
        for (int i = 0; i < Math.min(saved.getSlots(), prices.length); i++) goods.setStackInSlot(i, saved.getStackInSlot(i));
        long[] old = tag.getLongArray("Prices");
        Arrays.setAll(prices, i -> i < old.length ? Math.max(0, old[i]) : 0);
    }

    // ---- not like others ----

    @Override
    public boolean canBeLeashed(Player player) {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean canChangeDimensions() {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.WANDERING_TRADER_AMBIENT;
    }

    @Override
    public float getVoicePitch() {
        return 0.6f;
    }
}
