package quinta.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import quinta.ClientWallet;
import quinta.Net;
import quinta.Quinta;
import quinta.StallMenu;
import quinta.Values;

import java.util.ArrayList;
import java.util.List;

/** Shelves under an awning. The owner writes the prices on the tags, and everyone else pays them. */
public class StallScreen extends GrimoireScreen<StallMenu> {
    private static final Sprite BOARD = new Sprite(32, 752, 74, 23), FIELD = new Sprite(112, 752, 44, 11);
    private static final int BOARD_X = 148, BOARD_Y = 3, STRIP_X = 59, STRIP_Y = 132;

    private EditBox field;
    /** The slot whose price is being written, or -1. */
    private int writing = -1;

    public StallScreen(StallMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, new Sprite(232, 512, 232, 234));
        titleLabelY = 8;
        if (menu.isOnTheRoad()) addHelp(207, 150, "night_trader", Quinta.SOUL.get());
        else addHelp(207, 150, "market_stall", Quinta.STALL.get());
    }

    @Override
    protected void init() {
        super.init();
        writing = -1;
        field = new EditBox(font, 0, 0, FIELD.width() - 7, 9, Component.translatable("gui.quinta.stall.write"));
        field.setBordered(false);
        field.setMaxLength(15);
        field.setFilter(text -> text.matches("[0-9.,]*"));
        field.setTextColor(0xE8D8A8);
        field.visible = false;
        addRenderableWidget(field);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        field.tick();
        // Somebody bought the last one in the meantime.
        if (writing >= 0 && !menu.getSlot(writing).hasItem()) stopWriting();
    }

    private static int tagX(Slot slot) {
        return slot.x - 14;
    }

    private static int tagY(Slot slot) {
        return slot.y + 17;
    }

    /** The slot with goods whose price tag the mouse is on, or -1. */
    private int tagUnder(double mouseX, double mouseY) {
        for (int i = 0; i < StallMenu.GOODS; i++) {
            Slot slot = menu.getSlot(i);
            if (slot.hasItem() && isHovering(tagX(slot), tagY(slot), FIELD.width(), FIELD.height(), mouseX, mouseY)) return i;
        }
        return -1;
    }

    private boolean canPay(int slot) {
        long price = menu.price(slot);
        return price > 0 && price <= ClientWallet.balance();
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        super.renderBg(g, partialTick, mouseX, mouseY);
        drawFlame(g, 12, 170);
        if (!menu.isMine() && !menu.isOnTheRoad()) draw(g, BOARD, BOARD_X, BOARD_Y);
        if (writing >= 0) draw(g, FIELD, tagX(menu.getSlot(writing)), tagY(menu.getSlot(writing)));
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        super.renderLabels(g, mouseX, mouseY);
        int hovered = menu.isMine() ? tagUnder(mouseX, mouseY) : -1;
        for (int i = 0; i < StallMenu.GOODS; i++) {
            Slot slot = menu.getSlot(i);
            if (!slot.hasItem() || i == writing) continue;
            boolean poor = !menu.isMine() && !canPay(i);
            // What this customer cannot buy lies in the dark, like in the Exchange Table.
            if (poor) g.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, 300, 0x9E1C130C);
            Component price = menu.price(i) > 0 ? number(menu.price(i), FIELD.width() - 4) : gothic(Component.literal("-"));
            drawCentered(g, price, slot.x + 8, tagY(slot) + 2, poor || i == hovered ? RED : INK);
        }
        g.drawString(font, gothic(Component.translatable(menu.isMine() ? "gui.quinta.stall.earned" : "gui.quinta.balance")),
                STRIP_X + 4, STRIP_Y + 2, DIM);
        Component amount = number(menu.isMine() ? menu.earned() : ClientWallet.balance(), 58);
        g.drawString(font, amount, STRIP_X + 110 - font.width(amount), STRIP_Y + 2, GOLD);
        if (!menu.isMine() && !menu.isOnTheRoad()) drawOwner(g);
    }

    /** A long name gets smaller letters, so that it stays on the board. */
    private void drawOwner(GuiGraphics g) {
        float scale = Math.min(1, 64f / Math.max(1, font.width(menu.ownerName())));
        g.pose().pushPose();
        g.pose().translate(BOARD_X + BOARD.width() / 2f, BOARD_Y + BOARD.height() / 2f, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, menu.ownerName(), -font.width(menu.ownerName()) / 2, -4, GOLD);
        g.pose().popPose();
    }

    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        List<Component> lines = new ArrayList<>(super.getTooltipFromContainerItem(stack));
        if (hoveredSlot != null && hoveredSlot.index < StallMenu.GOODS) addPrice(lines, hoveredSlot.index);
        return lines;
    }

    private void addPrice(List<Component> lines, int slot) {
        lines.add(menu.price(slot) > 0
                ? Component.translatable("gui.quinta.stall.price", Values.format(menu.price(slot))).withStyle(ChatFormatting.GOLD)
                : Component.translatable("gui.quinta.stall.not_for_sale").withStyle(ChatFormatting.RED));
        if (menu.isMine() || menu.price(slot) <= 0) return;
        lines.add(canPay(slot) ? Component.translatable("gui.quinta.take").withStyle(ChatFormatting.GRAY)
                : Component.translatable("gui.quinta.too_expensive").withStyle(ChatFormatting.RED));
    }

    @Override
    protected void renderTooltip(GuiGraphics g, int mouseX, int mouseY) {
        int tag = tagUnder(mouseX, mouseY);
        if (!menu.getCarried().isEmpty() || writing >= 0 && writing == tag) {
            super.renderTooltip(g, mouseX, mouseY);
        } else if (tag >= 0) {
            List<Component> lines = new ArrayList<>();
            addPrice(lines, tag);
            if (menu.isMine()) lines.add(Component.translatable("gui.quinta.stall.change").withStyle(ChatFormatting.GRAY));
            g.renderComponentTooltip(font, lines, mouseX, mouseY);
        } else if (isHovering(STRIP_X, STRIP_Y, 114, 13, mouseX, mouseY)) {
            if (menu.isMine()) explain(g, "gui.quinta.stall.earned.tip", mouseX, mouseY);
            else g.renderTooltip(font, Component.translatable("gui.quinta.amount", Values.format(ClientWallet.balance())), mouseX, mouseY);
        } else if (!menu.isMine() && !menu.isOnTheRoad() && isHovering(BOARD_X, BOARD_Y, BOARD.width(), BOARD.height(), mouseX, mouseY)) {
            g.renderTooltip(font, Component.translatable("gui.quinta.stall.owner", menu.ownerName()), mouseX, mouseY);
        } else {
            super.renderTooltip(g, mouseX, mouseY);
        }
    }

    // ---- writing a price ----

    private void write(int slot) {
        writing = slot;
        field.setPosition(leftPos + tagX(menu.getSlot(slot)) + 4, topPos + tagY(menu.getSlot(slot)) + 2);
        field.setValue(menu.price(slot) > 0 ? Long.toString(menu.price(slot)) : "");
        field.moveCursorToEnd();
        field.setHighlightPos(0);
        field.visible = true;
        setFocused(field);
    }

    private void stopWriting() {
        writing = -1;
        field.visible = false;
        setFocused(null);
    }

    private void saveWriting() {
        if (writing < 0) return;
        String digits = field.getValue().replaceAll("[^0-9]", "");
        long price = digits.isEmpty() ? 0 : Long.parseLong(digits);
        if (price != menu.price(writing)) Net.toServer(new Net.Price(writing, price));
        stopWriting();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int tag = tagUnder(mouseX, mouseY);
        if (writing >= 0) {
            if (tag == writing) return field.mouseClicked(mouseX, mouseY, button);
            saveWriting();
        }
        if (menu.isMine()) {
            if (tag < 0 || !menu.getCarried().isEmpty()) return super.mouseClicked(mouseX, mouseY, button);
            write(tag);
            return true;
        }
        int slot = tag >= 0 ? tag : hoveredSlot != null && hoveredSlot.index < StallMenu.GOODS ? hoveredSlot.index : -1;
        if (slot >= 0 && button == InputConstants.MOUSE_BUTTON_LEFT) {
            if (menu.getSlot(slot).hasItem() && canPay(slot)) {
                slotClicked(menu.getSlot(slot), slot, button, hasShiftDown() ? ClickType.QUICK_MOVE : ClickType.PICKUP);
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_STONECUTTER_SELECT_RECIPE, 1f));
            }
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** While writing, no other keys do anything: otherwise a number would put something from the hotbar in the stall. */
    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (writing < 0) return super.keyPressed(key, scanCode, modifiers);
        if (key == InputConstants.KEY_ESCAPE || key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) saveWriting();
        else field.keyPressed(key, scanCode, modifiers);
        return true;
    }
}
