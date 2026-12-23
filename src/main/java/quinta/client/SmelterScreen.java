package quinta.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import quinta.ClientWallet;
import quinta.Quinta;
import quinta.Settings;
import quinta.SmelterBlockEntity;
import quinta.SmelterMenu;
import quinta.Values;

import java.util.ArrayList;
import java.util.List;

/** A sheet with the furnace drawn on it. The sockets around the fire light up one by one while something smelts. */
public class SmelterScreen extends GrimoireScreen<SmelterMenu> {
    private static final int CENTER_X = 116, CENTER_Y = 80, SOCKETS = 24;
    private static final int TUBE_X = 20, TUBE_Y = 125, TUBE_WIDTH = 192, TUBE_HEIGHT = 7;

    private float seenProgress;
    private int burning;

    public SmelterScreen(SmelterMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, new Sprite(0, 512, 232, 228));
        titleLabelX = 25;
        addHelp(207, 144, "alchemists_furnace", Quinta.SMELTER.get());
        addSun(7, 144, menu::collectors, () -> menu.collectors() > 0
                ? List.of(Component.translatable("gui.quinta.fed", menu.collectors()))
                : List.of(Component.translatable("gui.quinta.not_fed", Settings.collectorRange())));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (seenProgress != menu.progress()) burning = 40;
        else if (burning > 0) burning--;
        seenProgress = menu.progress();
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        super.renderBg(g, partialTick, mouseX, mouseY);
        drawFlame(g, 12, 164);
        long room = SmelterBlockEntity.price(SmelterBlockEntity.ROOM);
        if (room > 0) {
            int filled = (int) (TUBE_WIDTH * Math.min(1.0, (double) menu.stored() / room));
            draw(g, new Sprite(0, 268, filled, TUBE_HEIGHT), TUBE_X, TUBE_Y);
        }
        if (overTube(mouseX, mouseY)) {
            g.renderOutline(leftPos + TUBE_X - 1, topPos + TUBE_Y - 2, TUBE_WIDTH + 2, TUBE_HEIGHT + 4, 0xFF000000 | GOLD);
        }
        int lit = Mth.ceil(menu.progress() * SOCKETS);
        for (int i = 0; i < lit; i++) {
            double angle = i * 2 * Math.PI / SOCKETS;
            int x = leftPos + CENTER_X + (int) Math.round(15.5 * Math.sin(angle));
            int y = topPos + CENTER_Y - (int) Math.round(15.5 * Math.cos(angle));
            g.fill(x - 1, y - 1, x + 1, y + 1, 0xFFB9F25E);
        }
        if (burning > 0) draw(g, new Sprite(flame(113).u(), 752, 7, 9), 113, 102);
        if (asksForQuint()) draw(g, BANNER, CENTER_X - 59, 119, 300);
        ItemStack next = next();
        if (!next.isEmpty()) {
            g.renderItem(next, leftPos + CENTER_X - 8, topPos + CENTER_Y - 8);
            if (burning == 0) draw(g, SHADE, CENTER_X - 8, CENTER_Y - 8, 300);
        }
    }

    /** Whether there is something to smelt but no Quint, while the player has some. */
    private boolean asksForQuint() {
        return menu.stored() < SmelterBlockEntity.price(1) && menu.collectors() == 0 && ClientWallet.balance() > 0;
    }

    /** What is in the fire, or waits for it. */
    private ItemStack next() {
        for (int slot = 0; slot < SmelterBlockEntity.INPUTS; slot++) {
            if (menu.getSlot(slot).hasItem()) return menu.getSlot(slot).getItem();
        }
        return ItemStack.EMPTY;
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        super.renderLabels(g, mouseX, mouseY);
        Component out = gothic(Component.translatable("gui.quinta.out"));
        g.drawString(font, gothic(Component.translatable("gui.quinta.in")), 22, 36, RED, false);
        g.drawString(font, out, 211 - font.width(out), 36, RED, false);
        long stored = menu.stored();
        boolean enough = stored >= SmelterBlockEntity.price(1);
        drawCentered(g, gothic(stored == 0 && !enough ? Component.translatable("gui.quinta.needs_quint")
                : Component.translatable("gui.quinta.amount", Values.format(stored))), CENTER_X, 34, enough ? INK : RED);
        if (!asksForQuint()) return;
        g.pose().pushPose();
        g.pose().translate(0, 0, 310);
        drawCentered(g, gothic(Component.translatable("gui.quinta.furnace.click")), CENTER_X, 122, RED);
        g.pose().popPose();
    }

    @Override
    protected void renderTooltip(GuiGraphics g, int mouseX, int mouseY) {
        if (!menu.getCarried().isEmpty() || !overTube(mouseX, mouseY)) {
            super.renderTooltip(g, mouseX, mouseY);
            return;
        }
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("gui.quinta.progress", Values.format(menu.stored()),
                Values.format(SmelterBlockEntity.price(SmelterBlockEntity.ROOM))));
        lines.add(ClientWallet.balance() > 0
                ? Component.translatable("gui.quinta.furnace.pour", SmelterBlockEntity.PORTION).withStyle(ChatFormatting.GRAY)
                : Component.translatable("gui.quinta.too_expensive").withStyle(ChatFormatting.RED));
        if (menu.stored() > 0) lines.add(Component.translatable("gui.quinta.furnace.empty").withStyle(ChatFormatting.GRAY));
        g.renderComponentTooltip(font, lines, mouseX, mouseY);
    }

    private boolean overTube(double mouseX, double mouseY) {
        return isHovering(TUBE_X, TUBE_Y, TUBE_WIDTH, TUBE_HEIGHT, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!overTube(mouseX, mouseY)) return super.mouseClicked(mouseX, mouseY, button);
        if (button == InputConstants.MOUSE_BUTTON_LEFT && ClientWallet.balance() > 0) {
            press(SmelterMenu.POUR, SoundEvents.BOTTLE_EMPTY);
        } else if (button == InputConstants.MOUSE_BUTTON_RIGHT && menu.stored() > 0) {
            press(SmelterMenu.EMPTY, SoundEvents.BOTTLE_FILL);
        }
        return true;
    }

    private void press(int button, SoundEvent sound) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(sound, 1f));
    }
}
