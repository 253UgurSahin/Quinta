package quinta;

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
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.ForgeEventFactory;

/** What black magic does to the sky: a sun that races, and a moon that is red for one night. */
public class Skies extends SavedData {
    private static final long DAY = 24_000, NIGHTFALL = 13_000, DAWN = 23_000;
    /** How much time goes by in one tick while the sun races. */
    private static final int SPEED = 120;
    /** With so many monsters around a player there are enough. */
    private static final int ENOUGH = 45;

    /** On the side of the player: whether the server said that the moon is red. */
    public static boolean redHere;

    /** The number of the day that ends in a red night. Before the first one it is -1. */
    private long redDay = -1;
    /** Whether everybody has heard that it is red now. */
    private boolean told;
    /** Where the sun is racing to, or -1. */
    private long goal = -1;

    static Skies of(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(Skies::load, Skies::new, "quinta_skies");
    }

    private static Skies load(CompoundTag tag) {
        Skies skies = new Skies();
        skies.redDay = tag.getLong("RedDay");
        return skies;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putLong("RedDay", redDay);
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
    void callRedMoon(ServerLevel level) {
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
        boolean red = isRed(level);
        if (red != told) {
            told = red;
            for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) Net.toPlayer(player, new Net.RedMoon(red));
            for (ServerPlayer player : level.players()) {
                player.displayClientMessage(Component.translatable(red ? "message.quinta.red_moon.rises" : "message.quinta.red_moon.sets"), true);
                if (red) player.playNotifySound(SoundEvents.WITHER_AMBIENT, SoundSource.AMBIENT, 0.7f, 0.5f);
            }
        }
        if (red && level.getGameTime() % 30 == 0) level.players().forEach(player -> sendMonsters(level, player));
    }

    /** More monsters than on other nights, but of the same kinds, and not where a Ward Candle burns. */
    private static void sendMonsters(ServerLevel level, ServerPlayer player) {
        if (player.isSpectator() || level.getDifficulty() == Difficulty.PEACEFUL || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) return;
        AABB around = player.getBoundingBox().inflate(56, 24, 56);
        if (level.getEntitiesOfClass(Mob.class, around, mob -> mob instanceof Enemy).size() >= ENOUGH) return;
        for (int i = 0; i < 4; i++) sendMonster(level, player, level.random);
    }

    private static void sendMonster(ServerLevel level, ServerPlayer player, RandomSource random) {
        double angle = random.nextDouble() * Math.PI * 2, far = 24 + random.nextDouble() * 20;
        BlockPos pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                BlockPos.containing(player.getX() + Math.cos(angle) * far, 0, player.getZ() + Math.sin(angle) * far));
        if (!level.isPositionEntityTicking(pos) || Math.abs(pos.getY() - player.getY()) > 24) return;
        var kind = level.getBiome(pos).value().getMobSettings().getMobs(MobCategory.MONSTER).getRandom(random).orElse(null);
        if (kind == null) return;
        EntityType<?> type = kind.type;
        if (!NaturalSpawner.isSpawnPositionOk(SpawnPlacements.getPlacementType(type), level, pos, type)
                || !SpawnPlacements.checkSpawnRules(type, level, MobSpawnType.NATURAL, pos, random)
                || !level.noCollision(type.getAABB(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5))
                || !(type.create(level) instanceof Mob mob)) return;
        mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, random.nextFloat() * 360, 0);
        if (!ForgeEventFactory.checkSpawnPosition(mob, level, MobSpawnType.NATURAL)) return;
        ForgeEventFactory.onFinalizeSpawn(mob, level, level.getCurrentDifficultyAt(pos), MobSpawnType.NATURAL, null, null);
        if (!mob.isSpawnCancelled()) level.addFreshEntityWithPassengers(mob);
    }
}
