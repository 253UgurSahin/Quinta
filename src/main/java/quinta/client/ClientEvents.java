package quinta.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import quinta.Quinta;
import quinta.Values;

@Mod.EventBusSubscriber(modid = Quinta.ID, value = Dist.CLIENT)
public final class ClientEvents {
    private ClientEvents() {}

    @SubscribeEvent
    public static void tooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        long value = Values.sellValue(stack);
        if (value <= 0) return;
        event.getToolTip().add(line("tooltip.quinta.value", value));
        if (stack.getCount() > 1) event.getToolTip().add(line("tooltip.quinta.stack_value", value * stack.getCount()));
    }

    private static Component line(String key, long value) {
        return Component.translatable(key, Component.literal(Values.format(value)).withStyle(ChatFormatting.WHITE))
                .withStyle(ChatFormatting.YELLOW);
    }

    @Mod.EventBusSubscriber(modid = Quinta.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    static final class Setup {
        @SubscribeEvent
        public static void setup(FMLClientSetupEvent event) {
            event.enqueueWork(() -> {
                MenuScreens.register(Quinta.EXCHANGE_MENU.get(), ExchangeScreen::new);
                MenuScreens.register(Quinta.PORTABLE_EXCHANGE_MENU.get(), ExchangeScreen::new);
                MenuScreens.register(Quinta.CONDENSER_MENU.get(), CondenserScreen::new);
                MenuScreens.register(Quinta.POUCH_MENU.get(), PouchScreen::new);
                MenuScreens.register(Quinta.SMELTER_MENU.get(), SmelterScreen::new);
                MenuScreens.register(Quinta.STALL_MENU.get(), StallScreen::new);
                MenuScreens.register(Quinta.COLLECTOR_MENU.get(), CollectorScreen::new);
                MenuScreens.register(Quinta.COFFER_MENU.get(), CofferScreen::new);
                MenuScreens.register(Quinta.RITUAL_MENU.get(), RitualScreen::new);
                MenuScreens.register(Quinta.ROULETTE_MENU.get(), RouletteScreen::new);
                MenuScreens.register(Quinta.SKELETON_MENU.get(), SkeletonScreen::new);
            });
        }

        @SubscribeEvent
        public static void particles(RegisterParticleProvidersEvent event) {
            event.registerSpriteSet(Quinta.SPARK.get(), sprites -> (type, level, x, y, z, toX, toY, toZ) ->
                    new SparkParticle(level, x, y, z, toX, toY, toZ, sprites));
        }

        @SubscribeEvent
        public static void models(ModelEvent.RegisterAdditional event) {
            GameRenderers.models(event);
        }

        @SubscribeEvent
        public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerBlockEntityRenderer(Quinta.STALL_ENTITY.get(), StallRenderer::new);
            event.registerBlockEntityRenderer(Quinta.COFFER_ENTITY.get(), CofferRenderer::new);
            event.registerBlockEntityRenderer(Quinta.CIRCLE_ENTITY.get(), CircleRenderer::new);
            event.registerBlockEntityRenderer(Quinta.ROULETTE_ENTITY.get(), context -> new GameRenderers.Roulette());
            event.registerBlockEntityRenderer(Quinta.SKELETON_ENTITY.get(), context -> new GameRenderers.Skeleton());
            event.registerEntityRenderer(Quinta.SERVANT.get(), ServantRenderer::new);
            event.registerEntityRenderer(Quinta.TRADER.get(), context -> new DarkRenderer<>(context, DarkModel.TRADER, "night_trader", 1, 0.5f));
            event.registerEntityRenderer(Quinta.NOSFERATU.get(), context -> new DarkRenderer<>(context, DarkModel.NOSFERATU, "nosferatu", 1, 0.4f));
            event.registerEntityRenderer(Quinta.GRAVEKEEPER.get(), context -> new DarkRenderer<>(context, DarkModel.GRAVEKEEPER, "gravekeeper", 1.3f, 0.7f));
            event.registerEntityRenderer(Quinta.COUNTESS.get(), context -> new DarkRenderer<>(context, DarkModel.COUNTESS, "blood_countess", 1.05f, 0.5f));
        }

        @SubscribeEvent
        public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
            event.registerLayerDefinition(DarkModel.TRADER, DarkModel::trader);
            event.registerLayerDefinition(DarkModel.NOSFERATU, DarkModel::nosferatu);
            event.registerLayerDefinition(DarkModel.GRAVEKEEPER, DarkModel::gravekeeper);
            event.registerLayerDefinition(DarkModel.COUNTESS, DarkModel::countess);
        }
    }
}
