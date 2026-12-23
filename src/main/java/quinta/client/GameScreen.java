package quinta.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import quinta.ClientWallet;
import quinta.GameBlockEntity;
import quinta.GameMenu;
import quinta.Quinta;
import quinta.Settings;
import quinta.Values;

import java.util.List;

/** What the screens of the games share: three coins to choose from, and a button to begin. */
abstract class GameScreen<T extends GameMenu> extends GrimoireScreen<T> {
    private static final Sprite BUTTON = Sprite.magic(80, 0, 104, 19), BRIGHT_BUTTON = Sprite.magic(80, 19, 104, 19);
    private static final int COIN_STEP = 24;

    /** The coin that the player plays with. It stays the same while Minecraft runs. */
    private static int chosen;

    private final int coinX, coinY, buttonX, buttonY;

    /** The coins lie next to each other, and this is the middle of the first one. */
    GameScreen(T menu, Inventory inventory, Component title, Sprite panel, int coinX, int coinY, int buttonX, int buttonY) {
        super(menu, inventory, title, panel);
        this.coinX = coinX;
        this.coinY = coinY;
        this.buttonX = buttonX;
        this.buttonY = buttonY;
        for (int i = 0; i < GameBlockEntity.COINS.length; i++) {
            int coin = i;
            spots.add(new Spot(coinX + i * COIN_STEP - 9, coinY - 9, 18, 18, () -> List.of(
                    Component.translatable("gui.quinta.amount", Values.format(GameBlockEntity.COINS[coin])),
                    Component.translatable("gui.quinta.game.coin").withStyle(ChatFormatting.GRAY)), () -> choose(coin)));
        }
        spots.add(new Spot(buttonX, buttonY, BUTTON.width(), BUTTON.height(), this::buttonTip, this::play));
    }

    static int chosen() {
        return chosen;
    }

    /** What the chosen coin is worth. */
    static long coin() {
        return GameBlockEntity.COINS[chosen];
    }

    void choose(int coin) {
        chosen = coin;
        clink(1.2f + 0.2f * coin);
    }

    void clink(float pitch) {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.CHAIN_PLACE, pitch + 0.4f, 0.4f));
    }

    // ---- beginning ----

    /** Why the game cannot begin now, or null when it can. */
    abstract Component problem();

    abstract void begin();

    /** What the button says, and what it does. */
    abstract Component buttonText();

    abstract Component buttonHelp();

    void play() {
        if (problem() == null) begin();
    }

    /** Why this much cannot be bet, or null when it can. */
    Component problem(long bet) {
        if (bet > Settings.highestBet()) return Component.translatable("gui.quinta.game.highest", Values.format(Settings.highestBet()));
        return bet > menu.balance() ? Component.translatable("gui.quinta.game.too_poor") : null;
    }

    private List<Component> buttonTip() {
        Component problem = problem();
        return List.of(problem == null ? buttonHelp() : problem.copy().withStyle(ChatFormatting.RED));
    }

    /** The space bar begins the game too. */
    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (key != InputConstants.KEY_SPACE) return super.keyPressed(key, scanCode, modifiers);
        play();
        return true;
    }

    // ---- drawing ----

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        super.renderBg(g, partialTick, mouseX, mouseY);
        for (int i = 0; i < GameBlockEntity.COINS.length; i++) {
            int x = coinX + i * COIN_STEP;
            if (i == chosen || isHovering(x - 9, coinY - 9, 18, 18, mouseX, mouseY)) draw(g, HALO, x - 13, coinY - 13);
            g.renderItem(new ItemStack(Quinta.COINS.get(i).get()), leftPos + x - 8, topPos + coinY - 8);
            if (problem(GameBlockEntity.COINS[i]) != null) draw(g, SHADE, x - 8, coinY - 8, 300);
        }
        boolean over = problem() == null && isHovering(buttonX, buttonY, BUTTON.width(), BUTTON.height(), mouseX, mouseY);
        draw(g, over ? BRIGHT_BUTTON : BUTTON, buttonX, buttonY);
        // What a screen gets here is not the part of a tick that has passed.
        renderGame(g, minecraft.getFrameTime(), mouseX, mouseY);
    }

    abstract void renderGame(GuiGraphics g, float partialTick, int mouseX, int mouseY);

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        super.renderLabels(g, mouseX, mouseY);
        drawCentered(g, gothic(buttonText().copy()), buttonX + BUTTON.width() / 2, buttonY + 5, problem() == null ? GOLD : DIM);
    }

    /** What the last game brought in. */
    Component result() {
        return menu.lastWin() > 0 ? Component.translatable("gui.quinta.game.win", Values.format(menu.lastWin())) : Component.translatable("gui.quinta.game.lose");
    }

    /** The balance, in full if there is room for it. */
    Component balance(int width) {
        return gothic(Component.translatable("gui.quinta.game.balance", number(menu.balance(), width)));
    }

    /** Goes up and down, for things that shine. */
    static float pulse() {
        return 0.5f + 0.5f * (float) Math.sin(net.minecraft.Util.getMillis() / 160.0);
    }
}
