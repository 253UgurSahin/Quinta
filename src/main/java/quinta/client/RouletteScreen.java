package quinta.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import quinta.Net;
import quinta.Quinta;
import quinta.Roulette;
import quinta.RouletteBlockEntity;
import quinta.RouletteMenu;
import quinta.Values;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** The roulette table: the wheel on the left, what is going on next to it, and below them the cloth to put coins on. */
public class RouletteScreen extends GameScreen<RouletteMenu> {
    private static final int WHEEL_X = 64, WHEEL_Y = 64, CLOTH_X = 14, CLOTH_Y = 128, TEXT_X = 136, TEXT_WIDTH = 124;
    private static final int NUMBERS_Y = 38, CROSS_X = 96, CROSS_Y = 219;
    /** How far the ball is from the middle when it lies in a pocket and when it runs around the edge. */
    private static final float POCKET = 37, EDGE = 52;
    private static final Sprite WHEEL = Sprite.magic(276, 310, 96, 96), SHINE = Sprite.magic(372, 310, 96, 96), HUB = Sprite.magic(331, 406, 27, 27);
    private static final Sprite BALL = Sprite.magic(276, 406, 5, 5), CROSS = Sprite.magic(309, 406, 11, 11), DIM_CROSS = Sprite.magic(320, 406, 11, 11);
    private static final Sprite[] CHIPS = {Sprite.magic(282, 406, 9, 9), Sprite.magic(291, 406, 9, 9), Sprite.magic(300, 406, 9, 9)};
    private static final int WHITE = 0xF1E4BE;

    /** A place on the cloth. */
    private record Cell(int x, int y, int width, int height) {
        static Cell of(int place) {
            if (place == 0) return new Cell(CLOTH_X, CLOTH_Y, 16, 42);
            if (place < Roulette.DOZENS) return new Cell(CLOTH_X + 16 + (place - 1) / 3 * 18, CLOTH_Y + (2 - (place - 1) % 3) * 14, 18, 14);
            if (place < Roulette.COLUMNS) return new Cell(CLOTH_X + 16 + (place - Roulette.DOZENS) * 72, CLOTH_Y + 42, 72, 13);
            if (place < Roulette.LOW) return new Cell(CLOTH_X + 232, CLOTH_Y + (2 - (place - Roulette.COLUMNS)) * 14, 16, 14);
            return new Cell(CLOTH_X + 16 + (place - Roulette.LOW) * 36, CLOTH_Y + 55, 36, 13);
        }
    }

    private static final Cell[] CELLS = new Cell[Roulette.PLACES];

    static {
        for (int place = 0; place < CELLS.length; place++) CELLS[place] = Cell.of(place);
    }

    /** The coins of the player on the cloth. They stay there for the next game. */
    private final Map<Integer, Long> bets = new TreeMap<>();
    /** Why the last coin did not go on the table, for a moment. */
    private Component note;
    private long noteUntil;

    public RouletteScreen(RouletteMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, Sprite.magic(0, 310, 276, 238), 22, CROSS_Y, 160, 210);
        titleLabelX = 139;
        titleLabelY = 15;
        addHelp(247, 11, "roulette_table", Quinta.ROULETTE.get());
        for (int i = 0; i < Roulette.PLACES; i++) {
            int place = i;
            Cell cell = CELLS[i];
            spots.add(new Spot(cell.x + 1, cell.y + 1, cell.width - 2, cell.height - 2, () -> describe(place), () -> put(place)));
        }
        spots.add(new Spot(CROSS_X - 8, CROSS_Y - 8, 16, 16, () -> List.of(Component.translatable("gui.quinta.roulette.clear")), this::clear));
    }

    private RouletteBlockEntity table() {
        return menu.table();
    }

    // ---- putting coins on the cloth ----

    private long total() {
        return Roulette.total(bets);
    }

    /** Coins cannot be moved any more once they are in the game. */
    private boolean canChange() {
        return !menu.isMoving() && !menu.hasBet();
    }

    private void put(int place) {
        if (!canChange()) return;
        Component problem = problem(total() + coin());
        if (problem != null) {
            note = problem;
            noteUntil = Util.getMillis() + 2500;
            return;
        }
        bets.merge(place, coin(), Long::sum);
        clink(1.2f);
    }

    private void takeBack(int place) {
        if (!canChange() || !bets.containsKey(place)) return;
        long left = bets.get(place) - coin();
        if (left > 0) bets.put(place, left);
        else bets.remove(place);
        clink(0.8f);
    }

    private void clear() {
        if (!canChange() || bets.isEmpty()) return;
        bets.clear();
        clink(0.7f);
    }

    private int placeAt(double mouseX, double mouseY) {
        for (int place = 0; place < CELLS.length; place++) {
            Cell cell = CELLS[place];
            if (isHovering(cell.x + 1, cell.y + 1, cell.width - 2, cell.height - 2, mouseX, mouseY)) return place;
        }
        return -1;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int place = button == InputConstants.MOUSE_BUTTON_RIGHT ? placeAt(mouseX, mouseY) : -1;
        if (place < 0) return super.mouseClicked(mouseX, mouseY, button);
        takeBack(place);
        return true;
    }

    @Override
    Component problem() {
        if (menu.isMoving()) return Component.translatable("gui.quinta.game.busy");
        if (menu.hasBet()) return Component.translatable("gui.quinta.roulette.waiting");
        return bets.isEmpty() ? Component.translatable("gui.quinta.roulette.no_bets") : problem(total());
    }

    @Override
    void begin() {
        Net.toServer(new Net.Bets(Map.copyOf(bets)));
    }

    @Override
    Component buttonText() {
        return Component.translatable("gui.quinta.roulette.spin");
    }

    @Override
    Component buttonHelp() {
        return Component.translatable("gui.quinta.roulette.spin.tip", Values.format(total()));
    }

    // ---- words ----

    private static Component name(int place) {
        if (place < Roulette.NUMBERS) return RouletteBlockEntity.name(place);
        if (place < Roulette.COLUMNS) {
            int first = (place - Roulette.DOZENS) * 12 + 1;
            return Component.translatable("gui.quinta.roulette.from_to", first, first + 11);
        }
        if (place < Roulette.LOW) return Component.translatable("gui.quinta.roulette.column");
        return switch (place) {
            case Roulette.LOW -> Component.translatable("gui.quinta.roulette.from_to", 1, 18);
            case Roulette.EVEN -> Component.translatable("gui.quinta.roulette.even.numbers");
            case Roulette.RED -> Component.translatable("gui.quinta.roulette.red.numbers");
            case Roulette.BLACK -> Component.translatable("gui.quinta.roulette.black.numbers");
            case Roulette.ODD -> Component.translatable("gui.quinta.roulette.odd.numbers");
            default -> Component.translatable("gui.quinta.roulette.from_to", 19, 36);
        };
    }

    private List<Component> describe(int place) {
        List<Component> lines = new ArrayList<>();
        lines.add(name(place));
        lines.add(Component.translatable("gui.quinta.roulette.pays", Roulette.pays(place)).withStyle(ChatFormatting.GRAY));
        long bet = bets.getOrDefault(place, 0L);
        if (bet > 0) lines.add(Component.translatable("gui.quinta.roulette.bet", Values.format(bet)).withStyle(ChatFormatting.GOLD));
        if (canChange()) {
            lines.add(Component.translatable("gui.quinta.roulette.put", Values.format(coin())).withStyle(ChatFormatting.DARK_GRAY));
            if (bet > 0) lines.add(Component.translatable("gui.quinta.roulette.take").withStyle(ChatFormatting.DARK_GRAY));
        }
        return lines;
    }

    /** What is written on the cloth. Red and black have a painted sign. */
    private static Component label(int place) {
        if (place < Roulette.NUMBERS) return Component.literal(String.valueOf(place));
        if (place < Roulette.COLUMNS) return Component.literal((place - Roulette.DOZENS) * 12 + 1 + " - " + (place - Roulette.DOZENS + 1) * 12);
        if (place < Roulette.LOW) return Component.literal("2:1");
        return switch (place) {
            case Roulette.LOW -> Component.literal("1-18");
            case Roulette.EVEN -> Component.translatable("gui.quinta.roulette.even");
            case Roulette.ODD -> Component.translatable("gui.quinta.roulette.odd");
            case Roulette.HIGH -> Component.literal("19-36");
            default -> Component.empty();
        };
    }

    // ---- drawing ----

    @Override
    void renderGame(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        drawFlame(g, 125, 201);
        RouletteBlockEntity table = table();
        if (table == null) return;
        drawWheel(g, table, partialTick);
        List<Integer> numbers = table.numbers();
        // The number that the ball is on its way to is still a secret.
        int skip = table.isMoving() ? 1 : 0;
        for (int i = skip; i < numbers.size(); i++) {
            int number = numbers.get(i), x = TEXT_X + (i - skip) * 16;
            g.fill(leftPos + x + 2, topPos + NUMBERS_Y, leftPos + x + 13, topPos + NUMBERS_Y + 10, color(number));
            String text = String.valueOf(number);
            g.drawString(font, text, leftPos + x + 8 - font.width(text) / 2, topPos + NUMBERS_Y + 1, WHITE, false);
        }
        int place = placeAt(mouseX, mouseY);
        for (int number = 0; place >= 0 && number < Roulette.NUMBERS; number++) {
            if (number == place || Roulette.wins(place, number)) light(g, number, 0.28f);
        }
        if (place >= Roulette.NUMBERS) light(g, place, 0.28f);
        if (!menu.isMoving() && !numbers.isEmpty()) light(g, numbers.get(0), 0.2f + 0.45f * pulse());
        for (int i = 0; i < Roulette.PLACES; i++) {
            Cell cell = CELLS[i];
            Component text = label(i);
            // In a font with uneven widths a single digit looks best a little to the right.
            g.drawString(font, text, leftPos + cell.x + (cell.width - font.width(text)) / 2 + 1, topPos + cell.y + (cell.height - 7) / 2 + 1, WHITE, false);
        }
        bets.forEach((where, bet) -> drawCoins(g, CELLS[where], where, bet));
        draw(g, canChange() && !bets.isEmpty() ? CROSS : DIM_CROSS, CROSS_X - 5, CROSS_Y - 5);
    }

    private static int color(int number) {
        return number == 0 ? 0xFF2F7D28 : Roulette.isRed(number) ? 0xFF97201A : 0xFF221E27;
    }

    private void light(GuiGraphics g, int place, float alpha) {
        Cell cell = CELLS[place];
        g.fill(leftPos + cell.x + 1, topPos + cell.y + 1, leftPos + cell.x + cell.width, topPos + cell.y + cell.height, (int) (alpha * 255) << 24 | 0xFFE9A0);
    }

    /** A pile of coins, next to what is written there. */
    private void drawCoins(GuiGraphics g, Cell cell, int place, long bet) {
        Sprite chip = CHIPS[bet >= 10_000 ? 2 : bet >= 1_000 ? 1 : 0];
        long worth = bet >= 10_000 ? 10_000 : bet >= 1_000 ? 1_000 : 100;
        int x = place == 0 ? cell.x + 4 : cell.x + cell.width - (place < Roulette.NUMBERS ? 10 : 12), y = cell.y + cell.height - 10;
        for (int i = 0; i < Math.min(3, bet / worth); i++) draw(g, chip, x, y - i * 2);
    }

    private void drawWheel(GuiGraphics g, RouletteBlockEntity table, float partialTick) {
        float turn = table.wheel(partialTick);
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(leftPos + WHEEL_X, topPos + WHEEL_Y, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(turn));
        RenderSystem.enableBlend();
        g.blit(MAGIC, -WHEEL.width() / 2, -WHEEL.height() / 2, WHEEL.u(), WHEEL.v(), WHEEL.width(), WHEEL.height(), SHEET_WIDTH, SHEET_HEIGHT);
        pose.popPose();
        draw(g, SHINE, WHEEL_X - 48, WHEEL_Y - 48);
        draw(g, HUB, WHEEL_X - 13, WHEEL_Y - 13);
        if (table.numbers().isEmpty()) return;
        float ball = table.ball(partialTick), far = Mth.lerp(table.height(partialTick), POCKET, EDGE), angle = ball * Mth.DEG_TO_RAD;
        pose.pushPose();
        pose.translate(Mth.sin(angle) * far - 2.5f, -Mth.cos(angle) * far - 2.5f, 0);
        draw(g, BALL, WHEEL_X, WHEEL_Y);
        pose.popPose();
        int number = Roulette.number(Math.round((ball - turn) * Roulette.NUMBERS / 360));
        String text = String.valueOf(number);
        g.drawString(font, text, leftPos + WHEEL_X - font.width(text) / 2 + 1, topPos + WHEEL_Y - 3,
                number == 0 ? 0x8FDC5A : Roulette.isRed(number) ? 0xFF8A70 : WHITE);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        super.renderLabels(g, mouseX, mouseY);
        RouletteBlockEntity table = table();
        if (table == null) return;
        Component first, second = null;
        int seconds = Mth.positiveCeilDiv(menu.waiting(), 20);
        if (menu.isMoving()) {
            first = Component.translatable("gui.quinta.roulette.rolling");
        } else if (menu.waiting() > 0) {
            first = menu.hasBet() ? Component.translatable("gui.quinta.roulette.waiting.short") : Component.translatable("gui.quinta.roulette.place");
            second = Component.translatable("gui.quinta.roulette.last_call", seconds);
        } else if (menu.hasPlayed()) {
            first = RouletteBlockEntity.name(table.number());
            second = result();
        } else {
            first = Component.translatable("gui.quinta.roulette.place");
        }
        if (note != null && Util.getMillis() < noteUntil) second = note;
        g.drawString(font, gothic(first.copy()), TEXT_X, 57, INK, false);
        if (second != null) {
            Component line = gothic(second.copy());
            // A long one goes in ordinary letters.
            g.drawString(font, font.width(line) <= TEXT_WIDTH ? line : second, TEXT_X, 70, RED, false);
        }
        g.drawString(font, balance(60), TEXT_X, 93, INK, false);
        g.drawString(font, gothic(Component.translatable("gui.quinta.roulette.total", number(total(), 50))), TEXT_X, 106,
                total() > 0 && canChange() && problem(total()) != null ? RED : INK, false);
    }
}
