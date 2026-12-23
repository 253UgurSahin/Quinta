package quinta.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import quinta.ClientWallet;
import quinta.ExchangeMenu;
import quinta.Net;
import quinta.Quinta;
import quinta.Settings;
import quinta.Values;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** An open book: selling on the left page, and on the right a circle with everything the player has learned. */
public class ExchangeScreen extends GrimoireScreen<ExchangeMenu> {
    private static final int CENTER_X = 203, CENTER_Y = 70;
    private static final int[][] PLACES = places();
    private static final Sprite BIG_HALO = new Sprite(112, 232, 34, 34);
    private static final Sprite SCALES = new Sprite(68, 232, 13, 11);

    /** What the circle shows. The name is kept because sorting and searching ask for it very often. */
    private record Offer(Item item, long value, String name) {}

    private EditBox search;
    private PageButton previous, next;
    private List<Offer> offers = List.of();
    private Item filter;
    private int page;
    private int seenRevision = -1;
    private long seenBalance;
    private Map<Item, Long> seenValues;

    public ExchangeScreen(ExchangeMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, new Sprite(0, 0, 276, 228));
        addHelp(254, 145, "exchange_table", Quinta.TABLE.get());
        addSun(29, 143, menu::collectors, () -> menu.collectors() > 0
                ? List.of(Component.translatable("gui.quinta.income", menu.collectors()),
                        Component.translatable("gui.quinta.per_second", Values.format(menu.income())).withStyle(ChatFormatting.GRAY))
                : List.of(Component.translatable("gui.quinta.no_income", Settings.collectorRange())));
    }

    /** The middle of every hollow: twelve on the outer ring and eight on the inner one, clockwise from the top. */
    private static int[][] places() {
        int[][] places = new int[20][];
        for (int i = 0; i < places.length; i++) {
            boolean outer = i < 12;
            double angle = Math.toRadians(outer ? i * 30 : (i - 12) * 45);
            int radius = outer ? 50 : 26;
            places[i] = new int[]{CENTER_X + (int) Math.round(radius * Math.sin(angle)),
                    CENTER_Y - (int) Math.round(radius * Math.cos(angle))};
        }
        return places;
    }

    @Override
    protected void init() {
        super.init();
        String text = search == null ? "" : search.getValue();
        search = new EditBox(font, leftPos + 21, topPos + 37, 106, 9, Component.translatable("gui.quinta.search"));
        search.setBordered(false);
        search.setMaxLength(50);
        search.setTextColor(0xE8D8A8);
        search.setHint(Component.translatable("gui.quinta.search").withStyle(s -> s.withColor(0x967E58)));
        search.setValue(text);
        search.setResponder(value -> restart());
        addRenderableWidget(search);
        previous = addRenderableWidget(new PageButton(leftPos + 142, topPos + 119, false, () -> turnPage(-1)));
        next = addRenderableWidget(new PageButton(leftPos + 247, topPos + 119, true, () -> turnPage(1)));
        refresh();
    }

    /** Affordable items first, the most valuable at the top. After those come the others, the cheapest first. */
    private void refresh() {
        seenRevision = ClientWallet.revision();
        seenBalance = ClientWallet.balance();
        seenValues = Values.all();
        long limit = filter == null ? Long.MAX_VALUE : Values.of(filter);
        String wanted = search.getValue().toLowerCase(Locale.ROOT).trim();
        List<Offer> found = new ArrayList<>();
        for (Item item : ClientWallet.learned()) {
            long value = Values.of(item);
            if (value <= 0 || value > limit) continue;
            String name = new ItemStack(item).getHoverName().getString().toLowerCase(Locale.ROOT);
            // The id makes English names work too, whatever language the game is in.
            String english = BuiltInRegistries.ITEM.getKey(item).getPath().replace('_', ' ');
            if (name.contains(wanted) || english.contains(wanted)) found.add(new Offer(item, value, name));
        }
        found.sort(Comparator.comparing((Offer offer) -> offer.value > seenBalance)
                .thenComparingLong(offer -> offer.value > seenBalance ? offer.value : -offer.value)
                .thenComparing(Offer::name));
        offers = found;
        turnPage(0);
    }

    private void restart() {
        page = 0;
        refresh();
    }

    private int pages() {
        return Math.max(1, Mth.positiveCeilDiv(offers.size(), PLACES.length));
    }

    private void turnPage(int step) {
        page = Mth.clamp(page + step, 0, pages() - 1);
        previous.visible = page > 0;
        next.visible = page < pages() - 1;
    }

    /** Buying does not sort again, so items stay put while the player keeps clicking. */
    @Override
    protected void containerTick() {
        super.containerTick();
        search.tick();
        // The prices are another map as soon as the owner of the server changes something.
        if (seenRevision != ClientWallet.revision() || ClientWallet.balance() > seenBalance || seenValues != Values.all()) refresh();
        seenBalance = ClientWallet.balance();
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        super.renderBg(g, partialTick, mouseX, mouseY);
        drawFlame(g, 13, 158);
        drawFlame(g, 33, 176);
        drawFlame(g, 240, 164);
        if (isOver(menu.getSlot(ExchangeMenu.SELL), mouseX, mouseY)) {
            draw(g, BIG_HALO, ExchangeMenu.SELL_X - 9, ExchangeMenu.SELL_Y - 9);
        }
        if (isOver(menu.getSlot(ExchangeMenu.FORGET), mouseX, mouseY)) {
            draw(g, HALO, ExchangeMenu.FORGET_X - 5, ExchangeMenu.FORGET_Y - 5);
        }
        if (overFilter(mouseX, mouseY)) draw(g, HALO, CENTER_X - 13, CENTER_Y - 13);
        int hovered = placeUnder(mouseX, mouseY);
        if (hovered >= 0) draw(g, HALO, PLACES[hovered][0] - 13, PLACES[hovered][1] - 13);

        if (filter == null) draw(g, SCALES, CENTER_X - 6, CENTER_Y - 5);
        else drawItem(g, filter, CENTER_X, CENTER_Y);
        for (int place = 0; place < PLACES.length; place++) {
            Offer offer = offerAt(place);
            if (offer == null) break;
            int x = PLACES[place][0], y = PLACES[place][1];
            drawItem(g, offer.item, x, y);
            // Items the player cannot pay for right now lie in the dark.
            if (offer.value > ClientWallet.balance()) draw(g, SHADE, x - 8, y - 8, 300);
        }
        if (offers.isEmpty()) draw(g, BANNER, CENTER_X - 59, CENTER_Y + 17);
    }

    private void drawItem(GuiGraphics g, Item item, int centerX, int centerY) {
        g.renderItem(new ItemStack(item), leftPos + centerX - 8, topPos + centerY - 8);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        super.renderLabels(g, mouseX, mouseY);
        g.drawString(font, gothic(Component.translatable("gui.quinta.sell")), 79, 53, RED, false);
        g.drawString(font, gothic(Component.translatable("gui.quinta.forget")), 93, 93, RED, false);
        g.drawString(font, gothic(Component.translatable("gui.quinta.balance")), 21, 115, DIM);
        Component balance = number(ClientWallet.balance(), 58);
        g.drawString(font, balance, 127 - font.width(balance), 115, GOLD);
        if (offers.isEmpty()) {
            drawCentered(g, gothic(Component.translatable(ClientWallet.learned().isEmpty() ? "gui.quinta.empty"
                    : "gui.quinta.no_match")), CENTER_X, CENTER_Y + 20, RED);
        } else if (pages() > 1) {
            Component number = gothic(Component.literal(page + 1 + "/" + pages()));
            g.drawString(font, number, 260 - font.width(number), 13, 0x543A20, false);
        }
    }

    @Override
    protected void renderTooltip(GuiGraphics g, int mouseX, int mouseY) {
        if (!menu.getCarried().isEmpty()) return;
        int place = placeUnder(mouseX, mouseY);
        Offer offer = place < 0 ? null : offerAt(place);
        if (offer != null) {
            ItemStack stack = new ItemStack(offer.item);
            List<Component> lines = new ArrayList<>(getTooltipFromItem(minecraft, stack));
            lines.add(offer.value > ClientWallet.balance()
                    ? Component.translatable("gui.quinta.too_expensive").withStyle(ChatFormatting.RED)
                    : Component.translatable("gui.quinta.take").withStyle(ChatFormatting.GRAY));
            g.renderTooltip(font, lines, stack.getTooltipImage(), stack, mouseX, mouseY);
        } else if (overFilter(mouseX, mouseY)) {
            explain(g, "gui.quinta.filter.tip", mouseX, mouseY);
        } else if (isOver(menu.getSlot(ExchangeMenu.SELL), mouseX, mouseY)) {
            explain(g, "gui.quinta.sell.tip", mouseX, mouseY);
        } else if (isOver(menu.getSlot(ExchangeMenu.FORGET), mouseX, mouseY)) {
            explain(g, "gui.quinta.forget.tip", mouseX, mouseY);
        } else if (isHovering(17, 113, 114, 13, mouseX, mouseY)) {
            g.renderTooltip(font, Component.translatable("gui.quinta.amount", Values.format(ClientWallet.balance())),
                    mouseX, mouseY);
        } else {
            super.renderTooltip(g, mouseX, mouseY);
        }
    }

    private Offer offerAt(int place) {
        int index = page * PLACES.length + place;
        return index < offers.size() ? offers.get(index) : null;
    }

    private int placeUnder(double mouseX, double mouseY) {
        for (int place = 0; place < PLACES.length; place++) {
            if (isHovering(PLACES[place][0] - 8, PLACES[place][1] - 8, 16, 16, mouseX, mouseY)) return place;
        }
        return -1;
    }

    private boolean overFilter(double mouseX, double mouseY) {
        return isHovering(CENTER_X - 8, CENTER_Y - 8, 16, 16, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!search.isMouseOver(mouseX, mouseY)) setFocused(null);
        if (overFilter(mouseX, mouseY)) {
            // Only remembers which item it was: the item itself stays in the player's hand.
            Item held = menu.getCarried().getItem();
            filter = Values.of(held) > 0 ? held : null;
            restart();
            return true;
        }
        int place = placeUnder(mouseX, mouseY);
        Offer offer = place < 0 ? null : offerAt(place);
        if (offer != null && button == InputConstants.MOUSE_BUTTON_LEFT) {
            if (offer.value <= ClientWallet.balance()) {
                Net.toServer(new Net.Take(offer.item, hasShiftDown()));
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_STONECUTTER_SELECT_RECIPE, 1f));
            }
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        turnPage(delta > 0 ? -1 : 1);
        return true;
    }

    /** While typing, letters go to the search box: otherwise "e" would close the screen. */
    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (key != InputConstants.KEY_ESCAPE && search.isFocused()) {
            return search.keyPressed(key, scanCode, modifiers) || search.canConsumeInput();
        }
        return super.keyPressed(key, scanCode, modifiers);
    }
}
