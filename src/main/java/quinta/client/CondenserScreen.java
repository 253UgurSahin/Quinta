package quinta.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import quinta.CondenserMenu;
import quinta.Quinta;
import quinta.Settings;
import quinta.Values;

import java.util.List;

/** An alchemist's scroll. The glass tube shows how far along the next item is. */
public class CondenserScreen extends GrimoireScreen<CondenserMenu> {
    private static final int CENTER_X = 116, TUBE_X = 20, TUBE_Y = 125, TUBE_WIDTH = 192, TUBE_HEIGHT = 7;

    private long seenStored = -1;
    private int burning;

    public CondenserScreen(CondenserMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, new Sprite(276, 0, 232, 228));
        addHelp(207, 144, "condenser", Quinta.CONDENSER.get());
        addSun(7, 144, menu::collectors, () -> menu.collectors() > 0
                ? List.of(Component.translatable("gui.quinta.fed", menu.collectors()))
                : List.of(Component.translatable("gui.quinta.not_fed", Settings.collectorRange())));
    }

    /** The fire burns as long as Quint keeps moving. */
    @Override
    protected void containerTick() {
        super.containerTick();
        if (seenStored >= 0 && seenStored != menu.stored()) burning = 40;
        else if (burning > 0) burning--;
        seenStored = menu.stored();
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        super.renderBg(g, partialTick, mouseX, mouseY);
        drawFlame(g, 12, 164);
        if (burning > 0) drawFlame(g, 103, 110);
        if (isOver(menu.getSlot(CondenserMenu.TARGET), mouseX, mouseY)) {
            draw(g, HALO, CondenserMenu.TARGET_X - 5, CondenserMenu.TARGET_Y - 5);
        }
        long price = Values.of(menu.target());
        if (price > 0) {
            int filled = (int) (TUBE_WIDTH * Math.min(1.0, (double) menu.stored() / price));
            draw(g, new Sprite(0, 268, filled, TUBE_HEIGHT), TUBE_X, TUBE_Y);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        super.renderLabels(g, mouseX, mouseY);
        Component out = gothic(Component.translatable("gui.quinta.out"));
        g.drawString(font, gothic(Component.translatable("gui.quinta.in")), 18, 33, RED, false);
        g.drawString(font, out, 215 - font.width(out), 33, RED, false);
        long price = Values.of(menu.target());
        if (price > 0) {
            drawCentered(g, gothic(Component.translatable("gui.quinta.progress", Values.format(menu.stored()),
                    Values.format(price))), CENTER_X, 33, INK);
        } else {
            drawCentered(g, gothic(Component.translatable("gui.quinta.choose_target")), CENTER_X, 33, INK);
            drawCentered(g, gothic(Component.literal("?")), CENTER_X + 1, CondenserMenu.TARGET_Y + 5, RED);
        }
    }

    @Override
    protected void renderTooltip(GuiGraphics g, int mouseX, int mouseY) {
        if (menu.getCarried().isEmpty() && !menu.getSlot(CondenserMenu.TARGET).hasItem()
                && isOver(menu.getSlot(CondenserMenu.TARGET), mouseX, mouseY)) {
            explain(g, "gui.quinta.target", mouseX, mouseY);
        } else {
            super.renderTooltip(g, mouseX, mouseY);
        }
    }
}
