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
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.player.PlayerSleepInBedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Where souls, pets, pacts, vampires and the red moon meet the rest of the game. */
@Mod.EventBusSubscriber(modid = Quinta.ID)
public final class BlackMagic {
    private BlackMagic() {}

    /** A monster that dies by the dagger leaves its soul. Under a red moon that is two. */
    @SubscribeEvent
    public static void dropSouls(LivingDropsEvent event) {
        LivingEntity dead = event.getEntity();
        if (!(dead.level() instanceof ServerLevel level) || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)) return;
        int souls = RitualDaggerItem.souls(dead, event.getSource(), event.getLootingLevel(), dead.getRandom());
        if (souls == 0) return;
        if (Skies.isRed(level)) souls *= 2;
        event.getDrops().add(new ItemEntity(level, dead.getX(), dead.getY() + 0.5, dead.getZ(), new ItemStack(Quinta.SOUL.get(), souls)));
        level.sendParticles(ParticleTypes.SOUL, dead.getX(), dead.getY(0.6), dead.getZ(), 6, 0.2, 0.3, 0.2, 0.03);
        dead.playSound(SoundEvents.SOUL_ESCAPE, 1.5f, 1);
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
        } else if (event.getEntity().level() instanceof ServerLevel level) {
            Graveyard.of(level).bury(event.getEntity());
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
        if (event.phase == TickEvent.Phase.END && event.level instanceof ServerLevel level) Skies.tick(level);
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
        }
    }
}
