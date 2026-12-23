package quinta.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import quinta.ClientWallet;
import quinta.Quinta;
import quinta.Ritual;
import quinta.RitualMenu;
import quinta.Values;

import java.util.ArrayList;
import java.util.List;

/** An open grimoire: on the left the rituals and what the chosen one takes, on the right the star with its five offerings. */
public class RitualScreen extends GrimoireScreen<RitualMenu> {
    private static final int STAR_X = 202, STAR_Y = 64, TEXT_X = 17, TEXT_Y = 80, NEEDS_Y = 120;
    private static final double POINT = 42.5;
    private static final int BUTTON_X = 150, BUTTON_Y = 121;
    private static final Sprite BUTTON = Sprite.magic(80, 0, 104, 19), BRIGHT_BUTTON = Sprite.magic(80, 19, 104, 19);
    private static final Sprite SOUL = need(0), QUINT = need(1), CANDLE = need(2), BLOOD = need(3);

    /** Stays open at the same page while the game runs. */
    private static Ritual chosen = Ritual.DARK_CORE;

    public RitualScreen(RitualMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, Sprite.magic(240, 72, 276, 238));
        titleLabelX = 18;
        titleLabelY = 13;
        addHelp(36, 152, "ritual", Quinta.CIRCLE.get());
        for (Ritual ritual : Ritual.values()) {
            spots.add(new Spot(iconX(ritual) - 9, iconY(ritual) - 9, 18, 18, () -> List.of(ritual.title()), () -> choose(ritual)));
        }
        for (int i = 0; i < 5; i++) {
            int point = i;
            spots.add(new Spot(pointX(i) - 9, pointY(i) - 9, 18, 18, () -> offering(chosen.offerings().get(point)), null));
        }
        spots.add(new Spot(TEXT_X, NEEDS_Y, 46, 10, () -> List.of(Component.translatable("gui.quinta.ritual.souls", chosen.souls),
                gray("gui.quinta.ritual.souls.tip", player().getInventory().countItem(Quinta.SOUL.get()))), null));
        spots.add(new Spot(TEXT_X + 50, NEEDS_Y, 66, 10, () -> List.of(Component.translatable("gui.quinta.amount", Values.format(chosen.quint)),
                gray("gui.quinta.ritual.quint.tip", Values.format(ClientWallet.balance()))), null));
        spots.add(new Spot(TEXT_X, NEEDS_Y + 11, 46, 10, () -> List.of(Component.translatable("gui.quinta.ritual.candles", chosen.candles),
                gray("gui.quinta.ritual.candles.tip", menu.candles())), null));
        spots.add(new Spot(TEXT_X + 50, NEEDS_Y + 11, 66, 10, () -> List.of(Component.translatable("gui.quinta.ritual.blood", chosen.hearts),
                gray("gui.quinta.ritual.blood.tip")), null));
        spots.add(new Spot(BUTTON_X, BUTTON_Y, BUTTON.width(), BUTTON.height(), this::whatIsMissing, this::begin));
    }

    private static Sprite need(int index) {
        return Sprite.magic(164 + index * 10, 264, 9, 9);
    }

    private static Sprite icon(Ritual ritual) {
        return Sprite.magic(ritual.ordinal() * 16, 264, 16, 16);
    }

    private static int iconX(Ritual ritual) {
        return 28 + ritual.ordinal() % 5 * 23;
    }

    private static int iconY(Ritual ritual) {
        return 42 + ritual.ordinal() / 5 * 21;
    }

    private static int pointX(int point) {
        return STAR_X + (int) Math.round(POINT * Math.sin(point * Math.PI * 0.4));
    }

    private static int pointY(int point) {
        return STAR_Y - (int) Math.round(POINT * Math.cos(point * Math.PI * 0.4));
    }

    private static Component gray(String key, Object... numbers) {
        return Component.translatable(key, numbers).withStyle(ChatFormatting.GRAY);
    }

    private static Component red(String key, Object... numbers) {
        return Component.translatable(key, numbers).withStyle(ChatFormatting.RED);
    }

    private Player player() {
        return minecraft.player;
    }

    private void choose(Ritual ritual) {
        chosen = ritual;
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 0.8f));
    }

    private void begin() {
        if (!menu.canBegin(chosen, ClientWallet.balance())) return;
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, chosen.ordinal());
    }

    // ---- what the player has ----

    private boolean isFree() {
        return player().getAbilities().instabuild;
    }

    private boolean has(Item offering) {
        return isFree() || player().getInventory().countItem(offering) > 0;
    }

    private boolean hasSouls() {
        return isFree() || player().getInventory().countItem(Quinta.SOUL.get()) >= chosen.souls;
    }

    private boolean hasQuint() {
        return isFree() || ClientWallet.balance() >= chosen.quint;
    }

    private boolean hasBlood() {
        return isFree() || player().getHealth() > chosen.hearts * 2;
    }

    private boolean hasCandles() {
        return menu.candles() >= chosen.candles;
    }

    private List<Component> offering(Item item) {
        return List.of(item.getDescription(), has(item) ? gray("gui.quinta.ritual.offering") : red("gui.quinta.ritual.no_offering"));
    }

    private List<Component> whatIsMissing() {
        List<Component> lines = new ArrayList<>();
        if (menu.problem(chosen) != Ritual.Problem.NONE) lines.add(red("message.quinta.ritual.problem." + menu.problem(chosen).id()));
        if (!chosen.offerings().stream().allMatch(this::has)) lines.add(red("gui.quinta.ritual.missing.offering"));
        if (!hasSouls()) lines.add(red("gui.quinta.ritual.missing.souls"));
        if (!hasQuint()) lines.add(red("gui.quinta.ritual.missing.quint"));
        if (!hasCandles()) lines.add(red("gui.quinta.ritual.missing.candles", chosen.candles - menu.candles()));
        if (!hasBlood()) lines.add(red("gui.quinta.ritual.missing.blood"));
        if (lines.isEmpty()) lines.add(Component.translatable("gui.quinta.ritual.begin.tip"));
        return lines;
    }

    // ---- drawing ----

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        super.renderBg(g, partialTick, mouseX, mouseY);
        drawFlame(g, 13, 169);
        drawFlame(g, 33, 187);
        drawFlame(g, 243, 172);
        for (Ritual ritual : Ritual.values()) {
            int x = iconX(ritual), y = iconY(ritual);
            if (ritual == chosen || isHovering(x - 9, y - 9, 18, 18, mouseX, mouseY)) draw(g, HALO, x - 13, y - 13);
            draw(g, icon(ritual), x - 8, y - 8);
        }
        draw(g, icon(chosen), STAR_X - 8, STAR_Y - 8);
        List<Item> offerings = chosen.offerings();
        for (int i = 0; i < offerings.size(); i++) {
            g.renderItem(new ItemStack(offerings.get(i)), leftPos + pointX(i) - 8, topPos + pointY(i) - 8);
            if (!has(offerings.get(i))) draw(g, SHADE, pointX(i) - 8, pointY(i) - 8, 300);
        }
        draw(g, SOUL, TEXT_X, NEEDS_Y);
        draw(g, QUINT, TEXT_X + 50, NEEDS_Y);
        draw(g, CANDLE, TEXT_X, NEEDS_Y + 11);
        draw(g, BLOOD, TEXT_X + 50, NEEDS_Y + 11);
        boolean over = menu.canBegin(chosen, ClientWallet.balance()) && isHovering(BUTTON_X, BUTTON_Y, BUTTON.width(), BUTTON.height(), mouseX, mouseY);
        draw(g, over ? BRIGHT_BUTTON : BUTTON, BUTTON_X, BUTTON_Y);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        drawTitle(g, font, chosen.title(), titleLabelX, titleLabelY);
        boolean named = chosen == Ritual.RETURN && !menu.pet().getString().isEmpty();
        g.drawWordWrap(font, named ? Component.translatable("ritual.quinta.return.text.pet", menu.pet())
                : Component.translatable("ritual.quinta." + chosen.id() + ".text"), TEXT_X, TEXT_Y, 116, INK);
        need(g, 12, 1, String.valueOf(chosen.souls), hasSouls());
        need(g, 62, 1, Values.format(chosen.quint), hasQuint());
        need(g, 12, 12, menu.candles() + " / " + chosen.candles, hasCandles());
        need(g, 62, 12, String.valueOf(chosen.hearts), hasBlood());
        drawCentered(g, gothic(Component.translatable("gui.quinta.ritual.begin")), BUTTON_X + BUTTON.width() / 2, BUTTON_Y + 5,
                menu.canBegin(chosen, ClientWallet.balance()) ? GOLD : DIM);
    }

    private void need(GuiGraphics g, int x, int y, String text, boolean enough) {
        g.drawString(font, text, TEXT_X + x, NEEDS_Y + y, enough ? INK : 0xB3221A, false);
    }
}
