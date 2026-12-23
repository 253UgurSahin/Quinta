package quinta.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import quinta.Quinta;
import quinta.Reels;
import quinta.SkeletonBlockEntity;
import quinta.SkeletonMenu;
import quinta.Values;

import java.util.List;
import java.util.Locale;

/** The One-Armed Skeleton: what the pictures are worth on the left, and three reels under a skull. Its arm starts them. */
public class SkeletonScreen extends GameScreen<SkeletonMenu> {
    private static final ResourceLocation REEL = Quinta.id("textures/gui/reel.png");
    private static final int[] WINDOWS = {83, 111, 139};
    private static final int WINDOW_Y = 84, WINDOW_WIDTH = 24, WINDOW_HEIGHT = 52, STEP = 20;
    private static final int LIST_X = 13, LIST_Y = 52, ROW = 16, ARM_X = 173, ARM_Y = 35, ARMS = 5;
    private static final Sprite SHADOW = Sprite.magic(468, 310, WINDOW_WIDTH, WINDOW_HEIGHT), SKULL = Sprite.magic(232, 668, 34, 33);

    public SkeletonScreen(SkeletonMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, Sprite.magic(0, 550, 232, 218), 20, 201, 118, 192);
        titleLabelX = 16;
        titleLabelY = 11;
        addHelp(203, 9, "one_armed_skeleton", Quinta.SKELETON.get());
        for (Reels.Picture picture : Reels.Picture.values()) {
            spots.add(new Spot(LIST_X, LIST_Y + picture.ordinal() * ROW, 56, ROW - 1, () -> describe(picture), null));
        }
        spots.add(new Spot(ARM_X + 6, ARM_Y + 4, 44, 108, () -> List.of(problem() == null ? buttonHelp()
                : problem().copy().withStyle(ChatFormatting.RED)), this::play));
    }

    private static String id(Reels.Picture picture) {
        return "gui.quinta.skeleton." + picture.name().toLowerCase(Locale.ROOT);
    }

    /** What this picture brings in with the chosen coin. */
    private static List<Component> describe(Reels.Picture picture) {
        Component three = Component.translatable("gui.quinta.skeleton.three", Values.format(picture.three * coin())).withStyle(ChatFormatting.GRAY);
        return picture.two == 0 ? List.of(Component.translatable(id(picture)), three) : List.of(Component.translatable(id(picture)),
                Component.translatable("gui.quinta.skeleton.two", Values.format(picture.two * coin())).withStyle(ChatFormatting.GRAY), three);
    }

    @Override
    Component problem() {
        return menu.isMoving() ? Component.translatable("gui.quinta.game.busy") : problem(coin());
    }

    @Override
    void begin() {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, chosen());
    }

    @Override
    Component buttonText() {
        return Component.translatable("gui.quinta.skeleton.pull");
    }

    @Override
    Component buttonHelp() {
        return Component.translatable("gui.quinta.skeleton.pull.tip", Values.format(coin()));
    }

    // ---- drawing ----

    @Override
    void renderGame(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        drawFlame(g, 215, 113);
        SkeletonBlockEntity skeleton = menu.skeleton();
        if (skeleton == null) return;
        boolean won = !menu.isMoving() && menu.hasPlayed() && menu.lastWin() > 0;
        if (skeleton.isMoving() || won) draw(g, SKULL, 107, 43);
        Reels.Picture best = won ? twice(skeleton) : null;
        for (int i = 0; i < WINDOWS.length; i++) drawReel(g, WINDOWS[i], skeleton.position(i, partialTick), skeleton.picture(i) == best);
        for (Reels.Picture picture : Reels.Picture.values()) {
            int y = LIST_Y + picture.ordinal() * ROW;
            if (picture == best) g.fill(leftPos + LIST_X, topPos + y - 1, leftPos + LIST_X + 57, topPos + y + ROW - 2, (int) (60 + 90 * pulse()) << 24 | 0xFFF3C0);
            draw(g, Sprite.magic(266 + picture.ordinal() * 16, 668, 16, 16), LIST_X, y);
        }
        draw(g, Sprite.magic(232 + Math.round(skeleton.arm(partialTick) * (ARMS - 1)) * 56, 550, 56, 116), ARM_X, ARM_Y);
    }

    /** The picture that is there more than once. */
    private static Reels.Picture twice(SkeletonBlockEntity skeleton) {
        Reels.Picture middle = skeleton.picture(1);
        return middle == skeleton.picture(2) ? middle : skeleton.picture(0);
    }

    private void drawReel(GuiGraphics g, int x, float position, boolean shines) {
        PoseStack pose = g.pose();
        int middle = topPos + WINDOW_Y + WINDOW_HEIGHT / 2, first = Mth.floor(position) - 1;
        g.enableScissor(leftPos + x, topPos + WINDOW_Y, leftPos + x + WINDOW_WIDTH, topPos + WINDOW_Y + WINDOW_HEIGHT);
        for (int i = first; i < first + 4; i++) {
            pose.pushPose();
            pose.translate(0, (i - position - 0.5f) * STEP, 0);
            g.blit(REEL, leftPos + x, middle, 0, Math.floorMod(i, Reels.STOPS) * STEP, WINDOW_WIDTH, STEP, WINDOW_WIDTH, STEP * Reels.STOPS);
            pose.popPose();
        }
        if (shines) g.fill(leftPos + x, middle - STEP / 2, leftPos + x + WINDOW_WIDTH, middle + STEP / 2, (int) (30 + 90 * pulse()) << 24 | 0xFFE070);
        g.disableScissor();
        draw(g, SHADOW, x, WINDOW_Y);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        super.renderLabels(g, mouseX, mouseY);
        for (Reels.Picture picture : Reels.Picture.values()) {
            int y = LIST_Y + 4 + picture.ordinal() * ROW;
            times(g, picture.two, 43, y);
            times(g, picture.three, 70, y);
        }
        Component line = Component.translatable(menu.isMoving() ? "gui.quinta.skeleton.turning" : "gui.quinta.skeleton.start");
        boolean over = !menu.isMoving() && menu.hasPlayed();
        g.drawString(font, gothic((over ? result() : line).copy()), LIST_X + 3, 161, over ? RED : INK, false);
        g.drawString(font, balance(90), LIST_X + 3, 172, INK, false);
    }

    private void times(GuiGraphics g, int times, int right, int y) {
        String text = times == 0 ? "-" : "x" + times;
        g.drawString(font, text, right - font.width(text), y, INK, false);
    }
}
