package quinta.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import quinta.Coffer;
import quinta.CofferMenu;
import quinta.Quinta;

import java.util.List;

/** An open chest, seen from above, with its name on a label, and a lock and a button to sort it on the lid. */
public class CofferScreen extends GrimoireScreen<CofferMenu> {
    private static final ResourceLocation CHESTS = Quinta.id("textures/gui/chests.png");
    private static final int BUTTON = 23, BUTTON_Y = 4;

    private final int lockX, sortX;

    public CofferScreen(CofferMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, panel(menu.kind()));
        titleLabelY = 8;
        lockX = imageWidth - 54;
        sortX = imageWidth - 79;
        addHelp(imageWidth / 2 + 91, 150, "chest", Quinta.COFFERS.get(menu.kind()).get());
        spots.add(new Spot(lockX, BUTTON_Y, BUTTON, BUTTON, this::lock, () -> {
            if (menu.isMine()) press(CofferMenu.TURN_KEY);
        }));
        spots.add(new Spot(sortX, BUTTON_Y, BUTTON, BUTTON, () -> List.of(Component.translatable("gui.quinta.chest.sort"),
                gray("gui.quinta.chest.sort.tip")), () -> press(CofferMenu.SORT)));
    }

    private static Sprite panel(Coffer kind) {
        int width = CofferMenu.width(kind);
        return switch (kind) {
            case COPPER -> new Sprite(CHESTS, 0, 0, width, 234);
            case IRON -> new Sprite(CHESTS, 232, 0, width, 234);
            case GOLDEN -> new Sprite(CHESTS, 464, 0, width, 234);
            case DIAMOND -> new Sprite(CHESTS, 696, 0, width, 234);
            case EMERALD -> new Sprite(CHESTS, 0, 234, width, 234);
        };
    }

    private List<Component> lock() {
        if (!menu.isMine()) return List.of(Component.translatable("gui.quinta.chest.open"), gray("gui.quinta.chest.owner", menu.owner()));
        return menu.isLocked() ? List.of(Component.translatable("gui.quinta.chest.locked"), gray("gui.quinta.chest.unlock"))
                : List.of(Component.translatable("gui.quinta.chest.open"), gray("gui.quinta.chest.lock"));
    }

    private static Component gray(String key, Object... parts) {
        return Component.translatable(key, parts).withStyle(ChatFormatting.GRAY);
    }

    private void press(int button) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        super.renderBg(g, partialTick, mouseX, mouseY);
        drawFlame(g, imageWidth / 2 - 104, 170);
        drawButton(g, lockX, (menu.isLocked() ? 1 : 0) + (menu.isMine() && isOver(lockX, mouseX, mouseY) ? 2 : 0));
        drawButton(g, sortX, isOver(sortX, mouseX, mouseY) ? 5 : 4);
    }

    private boolean isOver(int x, int mouseX, int mouseY) {
        return isHovering(x, BUTTON_Y, BUTTON, BUTTON, mouseX, mouseY);
    }

    private void drawButton(GuiGraphics g, int x, int look) {
        draw(g, new Sprite(CHESTS, 276 + look * BUTTON, 234 + menu.kind().ordinal() * BUTTON, BUTTON, BUTTON), x, BUTTON_Y);
    }
}
