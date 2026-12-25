package quinta;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.ForgeEventFactory;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** What black magic does to the sky: a sun that races, and a moon that is red for one night. */
public class Skies extends SavedData {
    private static final long DAY = 24_000, NIGHTFALL = 13_000, DAWN = 23_000;
    /** How much time goes by in one tick while the sun races. */
    private static final int SPEED = 120;
    /** With so many monsters around a player there are enough. */
    private static final int ENOUGH = 55;
    /** One in so many of the monsters that a red moon sends is a Nosferatu. */
    private static final int NOSFERATU = 9;
    private static final long MIDNIGHT = 18_000, DUSK = 12_000;

    private static final UUID STRONGER = UUID.fromString("5b0c9d5e-6b7e-4e58-9d0a-b100dd000e17");

    /** On the side of the player: whether the server said that the moon is red. */
    public static boolean redHere;

    /** The number of the day that ends in a red night. Before the first one it is -1. */
    private long redDay = -1;
    /** Whether everybody has heard that it is red now. */
    private boolean told;
    /** Where the sun is racing to, or -1. */
    private long goal = -1;
    /** The last day on which it was decided whether the moon turns red by itself. */
    private long rolled = -1;
    /** Whether the hunt of this night has begun. */
    private boolean hunted;
    /** Who has been there since the moon rose, and how many monsters they killed. */
    private final Map<UUID, Integer> hunters = new HashMap<>();

    public static Skies of(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(Skies::load, Skies::new, "quinta_skies");
    }

    private static Skies load(CompoundTag tag) {
        Skies skies = new Skies();
        skies.redDay = tag.getLong("RedDay");
        skies.rolled = tag.contains("Rolled") ? tag.getLong("Rolled") : -1;
        return skies;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putLong("RedDay", redDay);
        tag.putLong("Rolled", rolled);
        return tag;
    }

    /** Only the overworld has a sun of its own that can be moved. */
    public static boolean hasSun(Level level) {
        return level.dimension() == Level.OVERWORLD;
    }

    private static boolean isNight(long time) {
        return time % DAY >= NIGHTFALL && time % DAY < DAWN;
    }

    // ---- the racing sun ----

    /** From day to nightfall, or from night to sunrise. */
    static void race(ServerLevel level) {
        long time = level.getDayTime(), today = time - time % DAY;
        of(level).goal = time % DAY < NIGHTFALL ? today + NIGHTFALL : today + DAY;
    }

    // ---- the red moon ----

    /** Red tonight. When the night is almost over that is the next one. */
    public void callRedMoon(ServerLevel level) {
        long time = level.getDayTime();
        redDay = time / DAY + (time % DAY >= DAWN - 1000 ? 1 : 0);
        setDirty();
    }

    /** Whether it is red now, or going to be. */
    boolean isCalled(ServerLevel level) {
        return redDay >= 0 && (redDay > level.getDayTime() / DAY || redDay == level.getDayTime() / DAY && level.getDayTime() % DAY < DAWN);
    }

    public static boolean isRed(Level level) {
        return level instanceof ServerLevel server && hasSun(level) && of(server).redDay == level.getDayTime() / DAY && isNight(level.getDayTime());
    }

    // ---- every tick ----

    static void tick(ServerLevel level) {
        if (hasSun(level)) of(level).move(level);
    }

    private void move(ServerLevel level) {
        if (goal >= 0) {
            long time = level.getDayTime();
            // Somebody else may have changed the time in the meantime.
            if (time >= goal || goal - time > DAY) goal = -1;
            else {
                level.setDayTime(Math.min(goal, time + SPEED));
                level.getServer().getPlayerList().broadcastAll(new ClientboundSetTimePacket(level.getGameTime(), level.getDayTime(),
                        level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT)), level.dimension());
            }
        }
        turnRedByItself(level);
        boolean red = isRed(level);
        if (red != told) {
            told = red;
            for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) Net.toPlayer(player, new Net.RedMoon(red));
            for (ServerPlayer player : level.players()) {
                if (red) {
                    player.displayClientMessage(Component.translatable("message.quinta.red_moon.rises"), true);
                    player.playNotifySound(SoundEvents.WITHER_AMBIENT, SoundSource.AMBIENT, 0.7f, 0.5f);
                    player.playNotifySound(SoundEvents.BELL_BLOCK, SoundSource.AMBIENT, 1, 0.5f);
                } else reward(player);
            }
            hunters.clear();
            hunted = false;
            if (red) level.players().forEach(player -> hunters.put(player.getUUID(), 0));
        }
        if (!red) return;
        if (!hunted && level.getDayTime() % DAY >= MIDNIGHT) {
            hunted = true;
            level.players().forEach(player -> hunt(level, player));
        }
        if (level.getGameTime() % 30 == 0) level.players().forEach(player -> sendMonsters(level, player));
    }

    /** A full moon now and then turns red without any ritual. Not in the first week, when nobody is ready for it. */
    private void turnRedByItself(ServerLevel level) {
        long day = level.getDayTime() / DAY;
        if (day == rolled || level.getDayTime() % DAY < DUSK || level.getDayTime() % DAY > NIGHTFALL) return;
        rolled = day;
        setDirty();
        if (day < 8 || day % 8 != 0 || isCalled(level) || level.random.nextInt(100) >= Settings.redMoonPercent()) return;
        callRedMoon(level);
        for (ServerPlayer player : level.players()) {
            player.displayClientMessage(Component.translatable("message.quinta.red_moon.omen").withStyle(ChatFormatting.DARK_RED), false);
            player.playNotifySound(SoundEvents.BELL_RESONATE, SoundSource.AMBIENT, 1, 0.5f);
        }
    }

    // ---- those who live to see the morning ----

    void killed(ServerPlayer player) {
        hunters.computeIfPresent(player.getUUID(), (id, count) -> count + 1);
    }

    /** Whoever dies does not get anything. */
    void died(ServerPlayer player) {
        hunters.remove(player.getUUID());
    }

    /** Pays for every monster, and more than a hundred is no longer fighting. */
    private void reward(ServerPlayer player) {
        Integer kills = hunters.get(player.getUUID());
        // Nothing for those who hid all night, and a command that changes the time is no morning.
        if (kills == null || kills == 0 || player.isDeadOrDying() || !hunted) {
            player.displayClientMessage(Component.translatable("message.quinta.red_moon.sets"), true);
            return;
        }
        long quint = Math.min(100, kills) * (long) Settings.redMoonBounty();
        if (quint > 0) Wallet.of(player).add(player, quint);
        player.displayClientMessage(Component.translatable("message.quinta.red_moon.survived", kills, Values.format(quint)).withStyle(ChatFormatting.GOLD), false);
        player.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.AMBIENT, 0.6f, 1);
        Feat.SURVIVE.done(player, ItemStack.EMPTY, kills);
    }

    /** At midnight three Nosferatu come for everybody who is outside. */
    private static void hunt(ServerLevel level, ServerPlayer player) {
        if (!canSend(level, player)) return;
        player.displayClientMessage(Component.translatable("message.quinta.red_moon.midnight").withStyle(ChatFormatting.DARK_RED), true);
        player.playNotifySound(SoundEvents.WARDEN_NEARBY_CLOSER, SoundSource.AMBIENT, 1.5f, 0.7f);
        for (int tries = 0, sent = 0; tries < 60 && sent < 3; tries++) if (sendMonster(level, player, level.random, Quinta.NOSFERATU.get())) sent++;
    }

    /** Under a red moon monsters are tougher, faster and hit harder than otherwise. */
    static void strengthen(Mob mob) {
        double more = Settings.redMoonStrength() / 100.0;
        if (more <= 0 || !(mob instanceof Enemy)) return;
        raise(mob, Attributes.MAX_HEALTH, more);
        raise(mob, Attributes.ATTACK_DAMAGE, more);
        raise(mob, Attributes.MOVEMENT_SPEED, Math.min(0.25, more / 2));
        raise(mob, Attributes.FOLLOW_RANGE, more);
        mob.setHealth(mob.getMaxHealth());
    }

    private static void raise(Mob mob, Attribute attribute, double more) {
        AttributeInstance value = mob.getAttribute(attribute);
        if (value != null && value.getModifier(STRONGER) == null) {
            value.addPermanentModifier(new AttributeModifier(STRONGER, "Blood Moon", more, AttributeModifier.Operation.MULTIPLY_BASE));
        }
    }

    private static boolean canSend(ServerLevel level, ServerPlayer player) {
        return !player.isSpectator() && level.getDifficulty() != Difficulty.PEACEFUL && level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING);
    }

    /** More monsters than on other nights, some of which nobody ever sees otherwise, and not where a Ward Candle burns. */
    private static void sendMonsters(ServerLevel level, ServerPlayer player) {
        if (!canSend(level, player)) return;
        AABB around = player.getBoundingBox().inflate(56, 24, 56);
        if (level.getEntitiesOfClass(Mob.class, around, mob -> mob instanceof Enemy).size() >= ENOUGH) return;
        for (int i = 0; i < 5; i++) sendMonster(level, player, level.random, null);
    }

    /** This one, or if that is null one that belongs here. */
    private static boolean sendMonster(ServerLevel level, ServerPlayer player, RandomSource random, EntityType<?> wanted) {
        double angle = random.nextDouble() * Math.PI * 2, far = 24 + random.nextDouble() * 20;
        BlockPos pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                BlockPos.containing(player.getX() + Math.cos(angle) * far, 0, player.getZ() + Math.sin(angle) * far));
        if (!level.isPositionEntityTicking(pos) || Math.abs(pos.getY() - player.getY()) > 24) return false;
        var kind = level.getBiome(pos).value().getMobSettings().getMobs(MobCategory.MONSTER).getRandom(random).orElse(null);
        // Where no monsters live at all, like on a mushroom island, there are none now either.
        if (kind == null) return false;
        EntityType<?> type = wanted != null ? wanted : random.nextInt(NOSFERATU) == 0 ? Quinta.NOSFERATU.get() : kind.type;
        if (!NaturalSpawner.isSpawnPositionOk(SpawnPlacements.getPlacementType(type), level, pos, type)
                || !SpawnPlacements.checkSpawnRules(type, level, MobSpawnType.NATURAL, pos, random)
                || !level.noCollision(type.getAABB(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5))
                || !(type.create(level) instanceof Mob mob)) return false;
        mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, random.nextFloat() * 360, 0);
        if (!ForgeEventFactory.checkSpawnPosition(mob, level, MobSpawnType.NATURAL)) return false;
        ForgeEventFactory.onFinalizeSpawn(mob, level, level.getCurrentDifficultyAt(pos), MobSpawnType.NATURAL, null, null);
        if (mob.isSpawnCancelled()) return false;
        level.addFreshEntityWithPassengers(mob);
        return true;
    }
}
