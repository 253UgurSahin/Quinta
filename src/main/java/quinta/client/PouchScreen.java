package quinta.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import quinta.PouchMenu;
import quinta.Quinta;

/** An open pouch on the table, with its name on a label. */
public class PouchScreen extends GrimoireScreen<PouchMenu> {
    public PouchScreen(PouchMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, switch (menu.pouch()) {
            case COPPER -> new Sprite(512, 0, 232, 234);
            case IRON -> new Sprite(744, 0, 232, 234);
            case GOLDEN -> new Sprite(0, 278, 232, 234);
            case DIAMOND -> new Sprite(232, 278, 232, 234);
            case EMERALD -> new Sprite(464, 278, 232, 234);
        });
        titleLabelY = 8;
        addHelp(207, 150, "pouch", Quinta.POUCHES.get(menu.pouch()).get());
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        super.renderBg(g, partialTick, mouseX, mouseY);
        drawFlame(g, 12, 170);
    }
}
