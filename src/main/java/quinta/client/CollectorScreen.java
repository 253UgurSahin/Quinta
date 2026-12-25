package quinta.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import quinta.ClientWallet;
import quinta.CollectorMenu;
import quinta.Lens;
import quinta.Settings;
import quinta.Values;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** A dial with a lamp for every level of light, and in the middle the basin with the Quint. Below lies what uses it. */
public class CollectorScreen extends GrimoireScreen<CollectorMenu> {
    private static final int DIAL_X = 62, DIAL_Y = 82, LAMPS = 15, TEXT_X = 112;
    private static final int TAKE_X = 111, TAKE_Y = 94, USER_X = 45, USER_Y = 163, LENS_X = 180, LENS_Y = 20;
    private static final double USER_STEP = 18.4;
    private static final Sprite QUINT = Sprite.magic(0, 24, 46, 46), LAMP = Sprite.magic(68, 0, 5, 5);
    private static final Sprite BUTTON = Sprite.magic(80, 0, 104, 19), BRIGHT_BUTTON = Sprite.magic(80, 19, 104, 19);

    public CollectorScreen(CollectorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, Sprite.magic(0, 72, 232, 188));
        titleLabelX = 25;
        addHelp(192, 12, "collector", menu.block());
        spots.add(new Spot(DIAL_X - 24, DIAL_Y - 24, 48, 48, this::basin, null));
        spots.add(new Spot(DIAL_X - 37, DIAL_Y - 37, 74, 74, this::light, null));
        spots.add(new Spot(LENS_X - 9, LENS_Y - 9, 18, 18, this::lens, null));
        spots.add(new Spot(TEXT_X, 73, 101, 12, this::light, null));
        spots.add(new Spot(TAKE_X, TAKE_Y, BUTTON.width(), BUTTON.height(), this::balance, this::take));
        List<Block> users = CollectorMenu.users();
        for (int i = 0; i < users.size(); i++) {
            int user = i;
            spots.add(new Spot(userX(i) - 9, USER_Y - 9, 18, 18, () -> user(users.get(user), user), null));
        }
    }

    private static int userX(int user) {
        return (int) Math.round(USER_X + user * USER_STEP);
    }

    private static Component gray(String key, Object... numbers) {
        return Component.translatable(key, numbers).withStyle(ChatFormatting.GRAY);
    }

    private List<Component> basin() {
        return List.of(Component.translatable("gui.quinta.progress", Values.format(menu.stored()), Values.format(menu.capacity())),
                gray(isFull() ? "gui.quinta.collector.full.tip" : "gui.quinta.collector.basin"));
    }

    private List<Component> lens() {
        if (menu.lens() == Lens.NONE) return List.of(Component.translatable("gui.quinta.collector.no_lens"), gray("gui.quinta.collector.no_lens.tip"));
        return List.of(menu.lens().item().getDescription(), gray("tooltip.quinta." + menu.lens().itemName()), gray("gui.quinta.collector.lens.tip"));
    }

    private int range() {
        return Settings.collectorRange() * (menu.lens() == Lens.FAR ? 2 : 1);
    }

    private List<Component> light() {
        return List.of(Component.translatable("gui.quinta.collector.light", menu.light()),
                gray("gui.quinta.weather." + weather() + ".tip"));
    }

    private List<Component> balance() {
        return List.of(Component.translatable("gui.quinta.collector.take.tip"),
                gray("gui.quinta.collector.balance", Values.format(ClientWallet.balance())));
    }

    private List<Component> user(Block block, int user) {
        List<Component> lines = new ArrayList<>();
        lines.add(block.getName());
        int count = menu.count(user);
        lines.add(count > 0 ? gray("gui.quinta.collector.near", count, range())
                : Component.translatable("gui.quinta.collector.not_near", range()).withStyle(ChatFormatting.RED));
        lines.add(gray(user < CollectorMenu.FED ? "gui.quinta.collector.feeds" : "gui.quinta.collector.pays"));
        return lines;
    }

    private String weather() {
        return menu.weather().name().toLowerCase(Locale.ROOT);
    }

    private boolean isFull() {
        return menu.capacity() > 0 && menu.stored() >= menu.capacity();
    }

    private void take() {
        if (menu.stored() == 0) return;
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, CollectorMenu.TAKE);
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOTTLE_FILL, 1f));
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        super.renderBg(g, partialTick, mouseX, mouseY);
        drawFlame(g, 12, 146);
        double filled = menu.capacity() == 0 ? 0 : Math.min(1.0, (double) menu.stored() / menu.capacity());
        int empty = menu.stored() == 0 ? QUINT.height() : Math.min(QUINT.height() - 1, (int) Math.round(QUINT.height() * (1 - filled)));
        draw(g, QUINT.below(empty), DIAL_X - 23, DIAL_Y - 23 + empty);
        for (int i = 0; i < Math.min(LAMPS, menu.light()); i++) {
            double angle = Math.toRadians(-133 + i * 19);
            draw(g, LAMP, (int) Math.floor(DIAL_X + 32.5 * Math.sin(angle)) - 2, (int) Math.floor(DIAL_Y - 32.5 * Math.cos(angle)) - 2);
        }
        if (menu.lens() != Lens.NONE) g.renderItem(new ItemStack(menu.lens().item()), leftPos + LENS_X - 8, topPos + LENS_Y - 8);
        boolean over = menu.stored() > 0 && isHovering(TAKE_X, TAKE_Y, BUTTON.width(), BUTTON.height(), mouseX, mouseY);
        draw(g, over ? BRIGHT_BUTTON : BUTTON, TAKE_X, TAKE_Y);
        List<Block> users = CollectorMenu.users();
        for (int i = 0; i < users.size(); i++) {
            int x = userX(i) - 8, count = menu.count(i);
            ItemStack stack = new ItemStack(users.get(i));
            g.renderItem(stack, leftPos + x, topPos + USER_Y - 8);
            if (count == 0) draw(g, SHADE, x, USER_Y - 8, 300);
            else if (count > 1) g.renderItemDecorations(font, stack, leftPos + x, topPos + USER_Y - 8, String.valueOf(count));
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        super.renderLabels(g, mouseX, mouseY);
        g.drawString(font, gothic(Component.translatable("gui.quinta.amount", number(menu.stored(), 62))), TEXT_X, 42, INK, false);
        g.drawString(font, gothic(Component.translatable("gui.quinta.per_second", number(menu.rate(), 40))), TEXT_X, 55, INK, false);
        boolean good = !isFull() && (menu.weather() == CollectorMenu.Weather.SUN || menu.weather() == CollectorMenu.Weather.MOONLIGHT);
        g.drawString(font, gothic(Component.translatable(isFull() ? "gui.quinta.collector.full" : "gui.quinta.weather." + weather())),
                TEXT_X, 76, good ? INK : RED, false);
        drawCentered(g, gothic(Component.translatable("gui.quinta.collector.take")), TAKE_X + BUTTON.width() / 2, TAKE_Y + 5,
                menu.stored() > 0 ? GOLD : DIM);
        g.drawString(font, gothic(Component.translatable("gui.quinta.collector.near.title")), 37, 137, DIM, false);
    }
}
