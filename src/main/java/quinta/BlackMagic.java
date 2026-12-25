package quinta;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.player.PlayerSleepInBedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Where souls, pets, pacts, vampires and the red moon meet the rest of the game. */
@Mod.EventBusSubscriber(modid = Quinta.ID)
public final class BlackMagic {
    private static final String SENT = "QuintaRedMoon";

    private BlackMagic() {}

    /** A monster that dies by the dagger, the scythe or a Soul Reaper leaves its soul. Under a red moon that is two. */
    @SubscribeEvent
    public static void dropSouls(LivingDropsEvent event) {
        LivingEntity dead = event.getEntity();
        if (!(dead.level() instanceof ServerLevel level) || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)) return;
        if (Minions.isMinion(dead)) {
            event.setCanceled(true);
            return;
        }
        int souls = SoulReaper.souls(dead, event.getSource(), event.getLootingLevel(), dead.getRandom());
        if (souls == 0) {
            SoulCollectorBlockEntity.pull(level, dead);
            return;
        }
        if (Skies.isRed(level)) souls *= 2;
        event.getDrops().add(new ItemEntity(level, dead.getX(), dead.getY() + 0.5, dead.getZ(), new ItemStack(Quinta.SOUL.get(), souls)));
        level.sendParticles(ParticleTypes.SOUL, dead.getX(), dead.getY(0.6), dead.getZ(), 6, 0.2, 0.3, 0.2, 0.03);
        dead.playSound(SoundEvents.SOUL_ESCAPE, 1.5f, 1);
    }

    @SubscribeEvent
    public static void dropExperience(LivingExperienceDropEvent event) {
        if (Minions.isMinion(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void shoot(EntityJoinLevelEvent event) {
        if (!event.loadedFromDisk() && !event.getLevel().isClientSide && event.getEntity() instanceof AbstractArrow arrow) SoulReaper.shoot(arrow);
    }

    /** All monsters that come out under a red moon, also those that the game itself sends. */
    @SubscribeEvent
    public static void strengthen(MobSpawnEvent.FinalizeSpawn event) {
        if (event.getSpawnType() == MobSpawnType.NATURAL && event.getLevel() instanceof ServerLevel level && Skies.isRed(level)) redMoonSends(event.getEntity());
    }

    /** The game still changes the monster after this event, so the strength comes when it enters the world. */
    private static void redMoonSends(Mob mob) {
        mob.getPersistentData().putBoolean(SENT, true);
    }

    @SubscribeEvent
    public static void enter(EntityJoinLevelEvent event) {
        if (!event.loadedFromDisk() && event.getEntity() instanceof Mob mob && mob.getPersistentData().getBoolean(SENT)) Skies.strengthen(mob);
    }

    @SubscribeEvent
    public static void drinkBlood(LivingDamageEvent event) {
        if (event.getSource().getDirectEntity() instanceof LivingEntity vampire && vampire != event.getEntity() && vampire.hasEffect(Quinta.VAMPIRE.get())) {
            vampire.heal(event.getAmount() * VampireEffect.DRINKS);
        }
    }

    /** Last, because something else may still save them. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void died(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            if (!player.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) Wallet.of(player).keepAll(player);
            Skies.of(player.serverLevel()).died(player);
        } else if (event.getEntity().level() instanceof ServerLevel level) {
            Graveyard.of(level).bury(event.getEntity());
            if (event.getEntity() instanceof Enemy && event.getSource().getEntity() instanceof ServerPlayer hunter && Skies.isRed(level)) Skies.of(level).killed(hunter);
        }
    }

    /** Runs after Events has carried the wallet over to the new player. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void lives(PlayerEvent.Clone event) {
        if (event.isWasDeath()) Wallet.of(event.getEntity()).giveAll(event.getEntity());
    }

    @SubscribeEvent
    public static void sleep(PlayerSleepInBedEvent event) {
        if (!Skies.isRed(event.getEntity().level())) return;
        event.setResult(Player.BedSleepingProblem.OTHER_PROBLEM);
        event.getEntity().displayClientMessage(Component.translatable("message.quinta.red_moon.awake"), true);
    }

    @SubscribeEvent
    public static void tick(TickEvent.LevelTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.level instanceof ServerLevel level) {
            Skies.tick(level);
            if (level.getGameTime() % 100 == 0) NightTraderEntity.visit(level);
        }
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        ServerPlayer player = (ServerPlayer) event.getEntity();
        Net.toPlayer(player, new Net.RedMoon(Skies.isRed(player.server.overworld())));
    }

    /** The drawing of a circle is larger than the block, so an empty hand on the floor next to it works too. */
    @SubscribeEvent
    public static void touchCircle(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        if (event.getHand() != InteractionHand.MAIN_HAND || event.getFace() != Direction.UP || !event.getItemStack().isEmpty() || player.isSecondaryUseActive()) return;
        if (event.getLevel().getBlockEntity(event.getPos()) != null) return;
        BlockPos circle = MagicCircleBlock.around(event.getLevel(), event.getPos().above());
        if (circle == null || !event.getLevel().getBlockState(event.getPos().above()).isAir()) return;
        if (player instanceof ServerPlayer server && event.getLevel().getBlockEntity(circle) instanceof MagicCircleBlockEntity entity) entity.open(server);
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }

    @Mod.EventBusSubscriber(modid = Quinta.ID, bus = Mod.EventBusSubscriber.Bus.MOD)
    static final class Setup {
        @SubscribeEvent
        public static void attributes(EntityAttributeCreationEvent event) {
            event.put(Quinta.SERVANT.get(), ServantEntity.attributes());
            event.put(Quinta.TRADER.get(), NightTraderEntity.attributes());
            event.put(Quinta.NOSFERATU.get(), NosferatuEntity.attributes());
            event.put(Quinta.GRAVEKEEPER.get(), GravekeeperEntity.attributes());
            event.put(Quinta.COUNTESS.get(), CountessEntity.attributes());
        }

        @SubscribeEvent
        public static void spawning(SpawnPlacementRegisterEvent event) {
            event.register(Quinta.NOSFERATU.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    Monster::checkMonsterSpawnRules, SpawnPlacementRegisterEvent.Operation.REPLACE);
        }
    }
}
