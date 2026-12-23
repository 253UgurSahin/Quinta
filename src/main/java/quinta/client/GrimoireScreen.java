package quinta.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.ItemLike;
import quinta.Quinta;
import quinta.Settings;
import quinta.Values;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/** What the screens share: one painted sheet, burning candles and medieval lettering. */
abstract class GrimoireScreen<T extends AbstractContainerMenu> extends AbstractContainerScreen<T> {
    static final int INK = 0x21130B, RED = 0x7C1712, GOLD = 0xF0C45C, DIM = 0xBEA476;
    static final int SHEET_WIDTH = 1024, SHEET_HEIGHT = 1024;
    static final ResourceLocation SHEET = Quinta.id("textures/gui/menus.png");
    static final ResourceLocation MAGIC = Quinta.id("textures/gui/magic.png");
    private static final ResourceLocation GOTHIC = Quinta.id("gothic"), INITIALS = Quinta.id("initials");
    /** Light around a hollow that the mouse is on. */
    static final Sprite HALO = new Sprite(84, 232, 26, 26);
    /** A round shadow over something that cannot be had now. */
    static final Sprite SHADE = new Sprite(148, 232, 16, 16);
    /** A scroll for a short hint. */
    static final Sprite BANNER = new Sprite(168, 232, 118, 17);
    private static final Sprite SEAL = Sprite.magic(0, 0, 17, 17), BRIGHT_SEAL = Sprite.magic(17, 0, 17, 17);
    private static final Sprite SUN = Sprite.magic(34, 0, 17, 17), NO_SUN = Sprite.magic(51, 0, 17, 17);

    /** A part of a sheet that is drawn separately. */
    record Sprite(ResourceLocation sheet, int u, int v, int width, int height) {
        Sprite(int u, int v, int width, int height) {
            this(SHEET, u, v, width, height);
        }

        /** One from the second sheet. */
        static Sprite magic(int u, int v, int width, int height) {
            return new Sprite(MAGIC, u, v, width, height);
        }

        /** The same, without so many rows at the top. */
        Sprite below(int rows) {
            return new Sprite(sheet, u, v + rows, width, height - rows);
        }
    }

    /** A part of the menu that tells something when the mouse is on it. The click may be null. */
    record Spot(int x, int y, int width, int height, Supplier<List<Component>> text, Runnable click) {}

    private final Sprite panel;
    final List<Spot> spots = new ArrayList<>();
    private Spot help, sun;
    private IntSupplier collectors;

    GrimoireScreen(T menu, Inventory inventory, Component title, Sprite panel) {
        super(menu, inventory, title);
        this.panel = panel;
        this.imageWidth = panel.width;
        this.imageHeight = panel.height;
        this.titleLabelX = 20;
        this.titleLabelY = 14;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        Spot spot = menu.getCarried().isEmpty() ? spotAt(mouseX, mouseY) : null;
        if (spot == null) renderTooltip(g, mouseX, mouseY);
        else g.renderTooltip(font, spot.text.get().stream().flatMap(line -> font.split(line, 170).stream()).toList(), mouseX, mouseY);
    }

    private Spot spotAt(double mouseX, double mouseY) {
        for (Spot spot : spots) {
            if (isHovering(spot.x, spot.y, spot.width, spot.height, mouseX, mouseY)) return spot;
        }
        return null;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        Spot spot = button == InputConstants.MOUSE_BUTTON_LEFT ? spotAt(mouseX, mouseY) : null;
        if (spot == null || spot.click == null) return super.mouseClicked(mouseX, mouseY, button);
        spot.click.run();
        return true;
    }

    /** Puts down a seal with a question mark, which tells how this works and opens the book at the page about it. */
    void addHelp(int x, int y, String name, ItemLike subject) {
        String key = "gui.quinta.help." + name;
        spots.add(new Spot(x, y, 17, 17, () -> List.of(Component.translatable(key, Settings.collectorRange()),
                Component.translatable("gui.quinta.help.book").withStyle(ChatFormatting.GRAY)), () -> {
            minecraft.player.closeContainer();
            GuideScreen.open(subject.asItem());
        }));
        help = spots.get(spots.size() - 1);
    }

    /** Puts down the sign of the sun, which shines when there are Light Collectors near enough for this block. */
    void addSun(int x, int y, IntSupplier collectors, Supplier<List<Component>> text) {
        sun = new Spot(x, y, 17, 17, text, null);
        this.collectors = collectors;
        spots.add(sun);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        draw(g, panel, 0, 0);
        if (help != null) draw(g, spotAt(mouseX, mouseY) == help ? BRIGHT_SEAL : SEAL, help.x, help.y);
        if (sun == null) return;
        int count = collectors.getAsInt();
        draw(g, count > 0 ? SUN : NO_SUN, sun.x, sun.y);
        if (count > 1) g.drawString(font, String.valueOf(count), leftPos + sun.x + 19 - font.width(String.valueOf(count)), topPos + sun.y + 10, 0xFFFFFF);
    }

    /** The title, with its first letter large and gilded like in a manuscript. */
    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        drawTitle(g, font, title, titleLabelX, titleLabelY);
    }

    static void drawTitle(GuiGraphics g, Font font, Component title, int x, int y) {
        String text = title.getString();
        int rest = text.offsetByCodePoints(0, 1);
        g.drawString(font, Component.literal(text.substring(0, rest)).withStyle(s -> s.withFont(INITIALS)), x, y, GOLD, false);
        g.drawString(font, gothic(Component.literal(text.substring(rest))), x + 19, y + 3, INK, false);
    }

    /** The slots are dark, so the light on them is that of a candle and not white. */
    @Override
    public int getSlotColor(int index) {
        return 0x50FFD890;
    }

    static MutableComponent gothic(MutableComponent text) {
        return text.withStyle(style -> style.withFont(GOTHIC));
    }

    /** A number in full if there is room for it, and otherwise something like "12.3M". */
    Component number(long amount, int width) {
        Component full = gothic(Component.literal(Values.format(amount)));
        if (font.width(full) <= width) return full;
        NumberFormat compact = NumberFormat.getCompactNumberInstance(Locale.ENGLISH, NumberFormat.Style.SHORT);
        compact.setMaximumFractionDigits(1);
        return gothic(Component.literal(compact.format(amount)));
    }

    void drawCentered(GuiGraphics g, Component text, int centerX, int y, int color) {
        g.drawString(font, text, centerX - font.width(text) / 2, y, color, false);
    }

    void draw(GuiGraphics g, Sprite sprite, int x, int y) {
        draw(g, sprite, x, y, 0);
    }

    void draw(GuiGraphics g, Sprite sprite, int x, int y, int z) {
        RenderSystem.enableBlend();
        g.blit(sprite.sheet, leftPos + x, topPos + y, z, sprite.u, sprite.v, sprite.width, sprite.height, SHEET_WIDTH, SHEET_HEIGHT);
        RenderSystem.disableBlend();
    }

    void drawFlame(GuiGraphics g, int x, int y) {
        draw(g, flame(x), x, y);
    }

    /** Flickers without a rhythm, and no two flames move alike. */
    static Sprite flame(int seed) {
        int frame = Mth.murmurHash3Mixer((int) (Util.getMillis() / 120) + seed * 1000) & 3;
        return new Sprite(frame * 7, 232, 7, 9);
    }

    boolean isOver(Slot slot, double mouseX, double mouseY) {
        return isHovering(slot.x, slot.y, 16, 16, mouseX, mouseY);
    }

    void explain(GuiGraphics g, String key, int mouseX, int mouseY) {
        g.renderTooltip(font, font.split(Component.translatable(key), 170), mouseX, mouseY);
    }
}
