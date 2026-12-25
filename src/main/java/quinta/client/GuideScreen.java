package quinta.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.advancements.Advancement;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.multiplayer.ClientAdvancements;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarvedPumpkinBlock;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.common.crafting.IShapedRecipe;
import org.joml.Matrix4f;
import quinta.Coffer;
import quinta.CollectorBlock;
import quinta.Guide;
import quinta.Pouch;
import quinta.Quinta;
import quinta.Ritual;
import quinta.ShiftGroups;
import quinta.Values;
import quinta.client.GrimoireScreen.Sprite;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.stream.Stream;

/** The Book of Quint, lying open on the table. What is on the pages comes from Guide. */
public final class GuideScreen extends Screen {
    private static final ResourceLocation SHEET = Quinta.id("textures/gui/guide.png");
    private static final Sprite BOOK = new Sprite(0, 0, 300, 224), GRID = new Sprite(300, 0, 60, 60),
            EMBLEM = new Sprite(362, 0, 84, 84), INITIAL = new Sprite(448, 0, 19, 19), CHAPTER = new Sprite(470, 0, 22, 22),
            RESULT = new Sprite(300, 62, 28, 28), HOLLOW = new Sprite(330, 62, 22, 22),
            PICK = new Sprite(476, 92, 28, 28), CIRCLE = new Sprite(300, 92, 118, 50), SMALL_CIRCLE = new Sprite(420, 92, 52, 22),
            HAND = new Sprite(32, 232, 17, 11), RED_HAND = new Sprite(32, 243, 17, 11);
    private static final String TEXT = "guide.quinta.";
    private static final int FADED = 0x7A5C36;
    private static final Style RED = Style.EMPTY.withColor(GrimoireScreen.RED);
    private static final int[] PAGE_X = {19, 156};
    private static final int PAGE_Y = 37, PAGE_WIDTH = 124, LINE = 9, CONTENTS_LINE = 11, CHAPTER_X = 40, CHAPTER_Y = 196;
    private static final int[][] FLAMES = {{11, 180}, {29, 188}, {262, 178}};
    /** How far we look down on blocks, in degrees. The circle they stand on is painted to match. */
    private static final float TILT = 25;
    /** The first look at blocks is from this side, with the front of everything in sight. */
    private static final float BEST_SIDE = 25;

    /** The book opens again where it was closed. */
    private static int spread;
    /** Which recipe was picked on every page. */
    private static final int[] PICKED = new int[Guide.PAGES.size()];

    /** Something on the pages to click on, which is laid out again with every frame. */
    private record Link(int x, int y, int width, int height, Runnable follow) {}

    private final List<Link> links = new ArrayList<>();
    private final Map<ResourceLocation, Optional<CraftingRecipe>> recipes = new HashMap<>();
    private int left, top;
    /** Where the mouse is on the book, and what it points at. */
    private double mouseX, mouseY;
    private ItemStack pointedAt = ItemStack.EMPTY;
    private Component hint;
    private float angle;
    private long lastFrame = Util.getMillis();
    private boolean turningBlocks;
    private PageButton previous, next;

    private GuideScreen() {
        super(Component.translatable("item.quinta.book_of_quint"));
    }

    /** Opens the book at the page about this. */
    static void open(Item subject) {
        Guide.Place place = Guide.find(subject);
        if (place != null) {
            spread = place.spread();
            PICKED[place.page()] = place.recipe();
        }
        open();
    }

    public static void open() {
        Minecraft.getInstance().setScreen(new GuideScreen());
        play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1f));
    }

    private static void play(SimpleSoundInstance sound) {
        Minecraft.getInstance().getSoundManager().play(sound);
    }

    @Override
    protected void init() {
        left = (width - BOOK.width()) / 2;
        top = (height - BOOK.height()) / 2;
        previous = addRenderableWidget(new PageButton(left + PAGE_X[0], top + 164, false, () -> show(spread - 1)));
        next = addRenderableWidget(new PageButton(left + PAGE_X[1] + PAGE_WIDTH - 17, top + 164, true, () -> show(spread + 1)));
        show(spread);
    }

    /** Turns to these two pages. */
    private void show(int number) {
        spread = Mth.clamp(number, 0, PICKED.length / 2 - 1);
        angle = BEST_SIDE;
        previous.visible = spread > 0;
        next.visible = spread < PICKED.length / 2 - 1;
    }

    /** The same, but with the sound of paper. The pointing hands make that sound themselves. */
    private void leafTo(int number) {
        if (number == spread || number < 0 || number >= PICKED.length / 2) return;
        show(number);
        play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1f));
    }

    private void lookUp(Guide.Place place) {
        if (place.spread() == spread && place.recipe() != PICKED[place.page()]) {
            play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
        }
        PICKED[place.page()] = place.recipe();
        leafTo(place.spread());
    }

    // ---- reading ----

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (minecraft.options.keyInventory.isActiveAndMatches(InputConstants.getKey(key, scanCode))) {
            onClose();
            return true;
        }
        switch (key) {
            case InputConstants.KEY_LEFT, InputConstants.KEY_PAGEUP -> leafTo(spread - 1);
            case InputConstants.KEY_RIGHT, InputConstants.KEY_PAGEDOWN -> leafTo(spread + 1);
            case InputConstants.KEY_HOME -> leafTo(0);
            default -> {
                return super.keyPressed(key, scanCode, modifiers);
            }
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double delta) {
        leafTo(delta > 0 ? spread - 1 : spread + 1);
        return true;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (super.mouseClicked(x, y, button)) return true;
        if (button != InputConstants.MOUSE_BUTTON_LEFT) return false;
        for (Link link : links) {
            if (x - left >= link.x && x - left < link.x + link.width && y - top >= link.y && y - top < link.y + link.height) {
                link.follow.run();
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double byX, double byY) {
        if (turningBlocks) angle += (float) byX * 2;
        return turningBlocks || super.mouseDragged(x, y, button, byX, byY);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        turningBlocks = false;
        return super.mouseReleased(x, y, button);
    }

    // ---- drawing, measured from the corner of the book ----

    @Override
    public void render(GuiGraphics g, int x, int y, float partialTick) {
        long now = Util.getMillis();
        if (!turningBlocks) angle += (now - lastFrame) * 0.012f;
        lastFrame = now;
        mouseX = x - left;
        mouseY = y - top;
        pointedAt = ItemStack.EMPTY;
        hint = null;
        links.clear();

        renderBackground(g);
        g.pose().pushPose();
        g.pose().translate(left, top, 0);
        draw(g, BOOK, 0, 0);
        for (int[] at : FLAMES) drawShared(g, GrimoireScreen.flame(at[0]), at[0], at[1]);
        drawChapters(g);
        for (int side = 0; side < 2; side++) drawPage(g, spread * 2 + side, PAGE_X[side]);
        g.pose().popPose();
        super.render(g, x, y, partialTick);

        if (!pointedAt.isEmpty()) {
            List<Component> lines = getTooltipFromItem(minecraft, pointedAt);
            Guide.Place place = Guide.find(pointedAt.getItem());
            if (place != null && (place.spread() != spread || place.recipe() != PICKED[place.page()])) {
                lines.add(Component.translatable("guide.quinta.look_up").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            }
            g.renderTooltip(font, lines, pointedAt.getTooltipImage(), pointedAt, x, y);
        } else if (hint != null) {
            g.renderTooltip(font, hint, x, y);
        }
    }

    /** The row of hollows in the table, with an item for every chapter. */
    private void drawChapters(GuiGraphics g) {
        int current = 0;
        for (int i = 0; i < Guide.CHAPTERS.size(); i++) {
            if (Guide.start(Guide.CHAPTERS.get(i)) <= spread) current = i;
        }
        for (int i = 0; i < Guide.CHAPTERS.size(); i++) {
            Guide.Chapter chapter = Guide.CHAPTERS.get(i);
            int x = CHAPTER_X + i * 18;
            g.renderItem(new ItemStack(chapter.icon().get()), x, CHAPTER_Y);
            if (i != current && isOver(x, CHAPTER_Y, 16, 16)) {
                light(g, x, CHAPTER_Y);
                hint = title(chapter.pages().get(0));
            }
            links.add(new Link(x, CHAPTER_Y, 16, 16, () -> leafTo(Guide.start(chapter))));
        }
        draw(g, CHAPTER, CHAPTER_X + current * 18 - 3, CHAPTER_Y - 3);
    }

    private void drawPage(GuiGraphics g, int number, int x) {
        Guide.Page page = Guide.PAGES.get(number);
        draw(g, INITIAL, x, 11);
        GrimoireScreen.drawTitle(g, font, title(page), x + 3, 14);
        int y = PAGE_Y;
        for (Guide.Part part : page.parts()) y = drawPart(g, part, number, x, y) + 4;
        g.drawString(font, pageNumber(number), x + (PAGE_WIDTH - font.width(pageNumber(number))) / 2, 165, FADED, false);
    }

    private static Component pageNumber(int page) {
        return GrimoireScreen.gothic(Component.literal(String.valueOf(page + 1)));
    }

    private static Component title(Guide.Page page) {
        return Component.translatable(TEXT + page.name());
    }

    private static Component words(Guide.Text text) {
        return Component.translatable(TEXT + text.name(), text.numbers().stream().map(Supplier::get).toArray());
    }

    /** Returns where the next part can start. */
    private int drawPart(GuiGraphics g, Guide.Part part, int page, int x, int y) {
        if (part instanceof Guide.Text text) return drawText(g, words(text), x, y, PAGE_WIDTH);
        if (part instanceof Guide.Picked picked) return drawText(g, words(picked.texts().get(PICKED[page])), x, y, PAGE_WIDTH);
        if (part instanceof Guide.Rule rule) {
            Component lead = Component.translatable(TEXT + rule.name() + ".lead").withStyle(RED);
            return drawText(g, Component.empty().append(lead).append(" ").append(Component.translatable(TEXT + rule.name())),
                    x, y, PAGE_WIDTH);
        }
        if (part instanceof Guide.Step step) {
            ItemStack stack = new ItemStack(step.item().get());
            Component text = Component.translatable(TEXT + step.name());
            int height = Math.max(20, font.split(text, PAGE_WIDTH - 21).size() * LINE);
            drawItem(g, stack, x, y + (height - 16) / 2);
            drawText(g, isOver(x, y, PAGE_WIDTH, height) ? text.copy().withStyle(RED) : text, x + 21, y, PAGE_WIDTH - 21);
            Guide.Place place = Guide.find(stack.getItem());
            if (place != null) links.add(new Link(x, y, PAGE_WIDTH, height, () -> lookUp(place)));
            return y + height;
        }
        if (part instanceof Guide.Row row) {
            for (int i = 0; i < row.items().size(); i++) drawItem(g, new ItemStack(row.items().get(i).get()), x + i * 18, y);
            return y + 18;
        }
        if (part instanceof Guide.Picture picture) return drawPicture(g, new ItemStack(picture.item().get()), x, y);
        if (part instanceof Guide.Recipes recipes) return drawRecipes(g, recipes.names(), page, x, y);
        if (part instanceof Guide.Setup setup) return drawSetup(g, setup, x, y);
        return switch ((Guide.Special) part) {
            case EMBLEM -> drawEmblem(g, x, y);
            case GOALS -> drawGoals(g, x, y);
            case CONTENTS -> drawContents(g, x, y);
            case VALUES -> drawValues(g, x, y);
            case RITUALS -> drawRituals(g, page, x, y);
            // These are about what was picked on the page before.
            case OFFERINGS -> drawOfferings(g, Ritual.values()[PICKED[page - 1]], x, y);
            case LIGHT -> drawLight(g, (CollectorBlock) Quinta.COLLECTORS.get(PICKED[page - 1]).get(), x, y);
            case POCKET -> {
                Pouch pouch = Pouch.values()[PICKED[page - 1]];
                yield drawHoles(g, Quinta.POUCHES.get(pouch).get(), 9, pouch.rows, x, y);
            }
            case CHEST -> {
                Coffer chest = Coffer.values()[PICKED[page - 1]];
                yield drawHoles(g, Quinta.COFFERS.get(chest).get(), chest.columns, chest.rows, x, y);
            }
            case SHIFTING -> drawShifting(g, x, y);
        };
    }

    private int drawText(GuiGraphics g, Component text, int x, int y, int width) {
        for (FormattedCharSequence line : font.split(text, width)) {
            g.drawString(font, line, x, y, GrimoireScreen.INK, false);
            y += LINE;
        }
        return y;
    }

    private int drawEmblem(GuiGraphics g, int x, int y) {
        int middle = x + PAGE_WIDTH / 2;
        draw(g, EMBLEM, middle - 42, y);
        g.pose().pushPose();
        g.pose().translate(middle - 12, y + 30, 0);
        g.pose().scale(1.5f, 1.5f, 1.5f);
        g.renderItem(new ItemStack(Quinta.CORE.get()), 0, 0);
        g.pose().popPose();
        y += 92;
        for (FormattedCharSequence line : font.split(Component.translatable("guide.quinta.motto"), PAGE_WIDTH)) {
            g.drawString(font, line, middle - font.width(line) / 2, y, GrimoireScreen.INK, false);
            y += LINE;
        }
        return y;
    }

    /** The way to the goals, which are on a tab of the game's own advancements. */
    private int drawGoals(GuiGraphics g, int x, int y) {
        ClientAdvancements advancements = minecraft.player.connection.getAdvancements();
        Advancement goals = advancements.getAdvancements().get(Guide.GOALS);
        if (goals == null) return y;
        Component text = Component.translatable("guide.quinta.goals");
        int width = HAND.width() + 4 + font.width(text);
        x += (PAGE_WIDTH - width) / 2;
        boolean over = isOver(x, y, width, HAND.height());
        drawShared(g, over ? RED_HAND : HAND, x, y);
        g.drawString(font, text, x + HAND.width() + 4, y + 2, over ? GrimoireScreen.RED : GrimoireScreen.INK, false);
        KeyMapping key = minecraft.options.keyAdvancements;
        if (over && !key.isUnbound()) hint = Component.translatable("guide.quinta.goals.key", key.getTranslatedKeyMessage());
        links.add(new Link(x, y, width, HAND.height(), () -> {
            play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
            advancements.setSelectedTab(goals, true);
            minecraft.setScreen(new AdvancementsScreen(advancements));
        }));
        return y + HAND.height();
    }

    private int drawContents(GuiGraphics g, int x, int y) {
        y -= 1;
        for (Guide.Chapter chapter : Guide.CHAPTERS.subList(1, Guide.CHAPTERS.size())) {
            int start = Guide.start(chapter);
            boolean over = isOver(x, y, PAGE_WIDTH, CONTENTS_LINE);
            g.pose().pushPose();
            g.pose().translate(x, y - 0.5f, 0);
            g.pose().scale(0.75f, 0.75f, 0.75f);
            g.renderItem(new ItemStack(chapter.icon().get()), 0, 0);
            g.pose().popPose();
            g.drawString(font, GrimoireScreen.gothic(title(chapter.pages().get(0)).copy()), x + 16, y + 2,
                    over ? GrimoireScreen.RED : GrimoireScreen.INK, false);
            Component number = pageNumber(start * 2);
            g.drawString(font, number, x + PAGE_WIDTH + 2 - font.width(number), y + 2, over ? GrimoireScreen.RED : FADED, false);
            links.add(new Link(x, y, PAGE_WIDTH, CONTENTS_LINE, () -> leafTo(start)));
            y += CONTENTS_LINE;
        }
        return y;
    }

    private int drawValues(GuiGraphics g, int x, int y) {
        Item[] samples = {Items.COBBLESTONE, Items.IRON_INGOT, Items.GOLD_INGOT, Items.DIAMOND};
        for (int i = 0; i < samples.length; i++) {
            int column = x + i % 2 * 62, row = y + i / 2 * 18;
            drawItem(g, new ItemStack(samples[i]), column, row);
            g.drawString(font, Values.format(Values.of(samples[i])), column + 20, row + 4, GrimoireScreen.INK, false);
        }
        y += 39;
        // How many iron ingots it takes to buy a diamond, if both are for sale in this world.
        long iron = Values.of(Items.IRON_INGOT), diamond = Values.of(Items.DIAMOND);
        if (iron > 0 && diamond > 0) {
            drawItem(g, new ItemStack(Items.IRON_INGOT, (int) Math.min(9999, (diamond + iron - 1) / iron)), x + 31, y);
            drawShared(g, HAND, x + 54, y + 3);
            drawItem(g, new ItemStack(Items.DIAMOND), x + 78, y);
        }
        return y + 16;
    }

    /** An item twice as large as usual, in a hollow in the middle of the page. */
    private int drawPicture(GuiGraphics g, ItemStack stack, int x, int y) {
        int size = RESULT.width() * 2;
        x += (PAGE_WIDTH - size) / 2;
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(2, 2, 2);
        draw(g, RESULT, 0, 0);
        g.renderItem(stack, 6, 6);
        g.pose().popPose();
        if (isOver(x, y, size, size)) pointedAt = stack;
        return y + size;
    }

    // ---- rituals ----

    private static Sprite icon(Ritual ritual) {
        return Sprite.magic(ritual.ordinal() * 16, 264, 16, 16);
    }

    private static void drawMagic(GuiGraphics g, Sprite sprite, int x, int y) {
        draw(g, GrimoireScreen.MAGIC, sprite, x, y, GrimoireScreen.SHEET_WIDTH, GrimoireScreen.SHEET_HEIGHT);
    }

    /** Three rows of rituals to pick from, and what the picked one does. */
    private int drawRituals(GuiGraphics g, int page, int x, int y) {
        Ritual[] rituals = Ritual.values();
        for (int i = 0; i < rituals.length; i++) {
            Guide.Place place = new Guide.Place(page, i);
            int column = x + i % 4 * 32 + 3, row = y + 1 + i / 4 * 24;
            draw(g, HOLLOW, column, row);
            if (i == PICKED[page]) draw(g, PICK, column - 3, row - 3);
            drawMagic(g, icon(rituals[i]), column + 3, row + 3);
            if (i != PICKED[page] && isOver(column, row, 22, 22)) {
                light(g, column + 3, row + 3);
                hint = rituals[i].title();
            }
            links.add(new Link(column, row, 22, 22, () -> lookUp(place)));
        }
        Ritual picked = rituals[PICKED[page]];
        y = drawText(g, picked.title().copy().withStyle(RED), x, y + 76, PAGE_WIDTH) + 2;
        return drawText(g, Component.translatable("ritual.quinta." + picked.id() + ".text"), x, y, PAGE_WIDTH);
    }

    /** The five offerings on the points of a star, and what else the ritual takes. */
    private int drawOfferings(GuiGraphics g, Ritual ritual, int x, int y) {
        int middleX = x + PAGE_WIDTH / 2, middleY = y + 44;
        draw(g, EMBLEM, middleX - 42, middleY - 42);
        drawMagic(g, icon(ritual), middleX - 8, middleY - 8);
        for (int i = 0; i < 5; i++) {
            double angle = i * Math.PI * 0.4;
            drawItem(g, new ItemStack(ritual.offerings().get(i)), middleX - 8 + (int) Math.round(35 * Math.sin(angle)),
                    middleY - 8 - (int) Math.round(35 * Math.cos(angle)));
        }
        y = middleY + 47;
        drawNeed(g, 0, Component.translatable("gui.quinta.ritual.souls", ritual.souls), x + 4, y);
        drawNeed(g, 3, Component.translatable("guide.quinta.ritual.hearts", ritual.hearts), x + 68, y);
        drawNeed(g, 2, Component.translatable("guide.quinta.ritual.candles", ritual.candles), x + 4, y + 11);
        drawNeed(g, 1, Component.translatable("gui.quinta.amount", Values.format(ritual.quint)), x + 4, y + 22);
        return y + 32;
    }

    private void drawNeed(GuiGraphics g, int kind, Component text, int x, int y) {
        drawMagic(g, Sprite.magic(200 + kind * 10, 264, 9, 9), x, y);
        g.drawString(font, text, x + 11, y + 1, GrimoireScreen.INK, false);
    }

    // ---- recipes ----

    private int drawRecipes(GuiGraphics g, List<String> names, int page, int x, int y) {
        if (names.size() > 1) {
            int column = x + (PAGE_WIDTH - names.size() * 25 + 3) / 2;
            for (int i = 0; i < names.size(); i++) {
                ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(Quinta.id(names.get(i))));
                Guide.Place place = new Guide.Place(page, i);
                draw(g, HOLLOW, column, y);
                if (i == PICKED[page]) draw(g, PICK, column - 3, y - 3);
                g.renderItem(stack, column + 3, y + 3);
                // Only the name: more would cover the other page, which changes along.
                if (i != PICKED[page] && isOver(column, y, 22, 22)) {
                    light(g, column + 3, y + 3);
                    hint = stack.getHoverName();
                }
                links.add(new Link(column, y, 22, 22, () -> lookUp(place)));
                column += 25;
            }
            y += 26;
        }
        drawRecipe(g, Quinta.id(names.get(PICKED[page])), x, y);
        return y + 60;
    }

    /** How this item is made in this world. A pack may have changed the recipe, renamed it or taken it away. */
    private Optional<CraftingRecipe> findRecipe(ResourceLocation id) {
        Item item = BuiltInRegistries.ITEM.get(id);
        RecipeManager all = minecraft.level.getRecipeManager();
        return Stream.concat(all.byKey(id).stream(), all.getAllRecipesFor(RecipeType.CRAFTING).stream())
                .filter(recipe -> recipe instanceof CraftingRecipe && recipe.canCraftInDimensions(3, 3)
                        && recipe.getResultItem(minecraft.level.registryAccess()).is(item))
                .map(CraftingRecipe.class::cast).findFirst();
    }

    private void drawRecipe(GuiGraphics g, ResourceLocation id, int x, int y) {
        CraftingRecipe recipe = recipes.computeIfAbsent(id, this::findRecipe).orElse(null);
        if (recipe == null) {
            drawText(g, Component.translatable("guide.quinta.no_recipe"), x, y, PAGE_WIDTH);
            return;
        }
        draw(g, GRID, x, y);
        List<Ingredient> parts = recipe.getIngredients();
        for (int i = 0; i < Math.min(parts.size(), 9); i++) {
            ItemStack[] options = parts.get(i).getItems();
            int cell = recipe instanceof IShapedRecipe<?> shaped ? i / shaped.getRecipeWidth() * 3 + i % shaped.getRecipeWidth()
                    : parts.size() == 5 ? i * 2 : i;
            if (options.length > 0) {
                ItemStack option = options[(int) (Util.getMillis() / 1000 % options.length)];
                drawItem(g, option, x + 4 + cell % 3 * 18, y + 4 + cell / 3 * 18);
            }
        }
        drawShared(g, HAND, x + 69, y + 25);
        draw(g, RESULT, x + 94, y + 16);
        drawItem(g, recipe.getResultItem(minecraft.level.registryAccess()), x + 100, y + 22);
    }

    // ---- blocks in 3D ----

    private int drawSetup(GuiGraphics g, Guide.Setup setup, int x, int y) {
        y = drawBlocks(g, setup.blocks(), CIRCLE, x + PAGE_WIDTH / 2, y, setup.blocks().size() > 3 ? 17 : 22) + 3;
        Map<Item, Integer> needed = new LinkedHashMap<>();
        for (Guide.Placed block : setup.blocks()) needed.merge(block.state().get().getBlock().asItem(), 1, Integer::sum);
        int column = x + (PAGE_WIDTH - needed.size() * 22 + 6) / 2;
        for (var entry : needed.entrySet()) {
            drawItem(g, new ItemStack(entry.getKey(), entry.getValue()), column, y);
            column += 22;
        }
        return y + 16;
    }

    /** What a collector makes, next to one that has a light of its own. */
    private int drawLight(GuiGraphics g, CollectorBlock collector, int x, int y) {
        drawText(g, Component.translatable("guide.quinta.light.rates").withStyle(RED), x, y, PAGE_WIDTH);
        String[] names = {"guide.quinta.light.sun", "guide.quinta.light.rain", "guide.quinta.light.night"};
        int[] levels = {15, 12, 4};
        for (int i = 0; i < names.length; i++) {
            int row = y + 14 + i * 12;
            g.drawString(font, Component.translatable(names[i]), x, row, GrimoireScreen.INK, false);
            String rate = Values.format(collector.rate(levels[i]));
            g.drawString(font, rate, x + 66 - font.width(rate), row, GrimoireScreen.INK, false);
        }
        drawBlocks(g, List.of(new Guide.Placed(0, 0, 0, collector::defaultBlockState),
                new Guide.Placed(0, 1, 0, () -> Blocks.JACK_O_LANTERN.defaultBlockState()
                        .setValue(CarvedPumpkinBlock.FACING, Direction.SOUTH))), SMALL_CIRCLE, x + 97, y + 8, 18);
        return y + 60;
    }

    private int drawShifting(GuiGraphics g, int x, int y) {
        Block[] first = {Blocks.STONE, Blocks.OAK_PLANKS, Blocks.WHITE_WOOL};
        List<Guide.Placed> blocks = new ArrayList<>();
        for (int i = 0; i < first.length; i++) {
            // One block changes at a time. After 48 steps every kind is back at its first block.
            long steps = (Util.getMillis() / 600 + i) / 3 % 48;
            Block block = first[i];
            for (int step = 0; step < steps; step++) block = ShiftGroups.next(block, false);
            Block now = block;
            blocks.add(new Guide.Placed(i - 1, 0, 0, now::defaultBlockState));
        }
        return drawBlocks(g, blocks, CIRCLE, x + PAGE_WIDTH / 2, y, 18);
    }

    /**
     * Blocks on a magic circle, seen a little from above. They turn slowly, or as far as they are dragged.
     * They never come above y, whichever way they are turned. Returns where the circle ends.
     */
    private int drawBlocks(GuiGraphics g, List<Guide.Placed> blocks, Sprite circle, int x, int y, float size) {
        double height = 0;
        for (Guide.Placed block : blocks) {
            double farCorner = Math.hypot(Math.abs(block.x()) + 0.5, Math.abs(block.z()) + 0.5);
            height = Math.max(height, (block.y() + 1) * Math.cos(Math.toRadians(TILT)) + farCorner * Math.sin(Math.toRadians(TILT)));
        }
        int above = y, below = y + Math.max(circle.height() / 2, Mth.ceil(height * size)) + circle.height() / 2;
        y = below - circle.height() / 2;
        draw(g, circle, x - circle.width() / 2, y - circle.height() / 2);
        links.add(new Link(x - circle.width() / 2, above, circle.width(), below - above, () -> turningBlocks = true));
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(x, y, 150);
        pose.mulPoseMatrix(new Matrix4f().scaling(1, -1, 1));
        pose.scale(size, size, size);
        pose.mulPose(Axis.XP.rotationDegrees(TILT));
        pose.mulPose(Axis.YP.rotationDegrees(angle));
        for (Guide.Placed block : blocks) {
            pose.pushPose();
            pose.translate(block.x() - 0.5f, block.y(), block.z() - 0.5f);
            minecraft.getBlockRenderer().renderSingleBlock(block.state().get(), pose, g.bufferSource(),
                    LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
            pose.popPose();
        }
        g.flush();
        pose.popPose();
        return below;
    }

    /** As many holes as there are in this pouch or chest. */
    private int drawHoles(GuiGraphics g, ItemLike item, int columns, int rows, int x, int y) {
        Component name = new ItemStack(item).getHoverName();
        y = drawText(g, Component.translatable("guide.quinta.pocket.slots", name, columns * rows), x, y, PAGE_WIDTH) + 2;
        int width = columns * 8 + 1;
        draw(g, new Sprite(300, 144, width, rows * 8 + 1), x + (PAGE_WIDTH - width) / 2, y);
        return y + 49;
    }

    // ---- small things ----

    /** An item that tells what it is when you point at it, and leads to its own page if it has one. */
    private void drawItem(GuiGraphics g, ItemStack stack, int x, int y) {
        g.renderItem(stack, x, y);
        g.renderItemDecorations(font, stack, x, y);
        if (isOver(x, y, 16, 16)) {
            light(g, x, y);
            pointedAt = stack;
        }
        Guide.Place place = Guide.find(stack.getItem());
        if (place != null) links.add(new Link(x, y, 16, 16, () -> lookUp(place)));
    }

    /** Lets the candles shine on the item that the mouse is on. */
    private static void light(GuiGraphics g, int x, int y) {
        g.fill(RenderType.guiOverlay(), x, y, x + 16, y + 16, 0x50FFD890);
    }

    private boolean isOver(int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    private void draw(GuiGraphics g, Sprite sprite, int x, int y) {
        draw(g, SHEET, sprite, x, y, 512, 256);
    }

    /** From the sheet of the menus, which the book shares its candle flames and hands with. */
    private static void drawShared(GuiGraphics g, Sprite sprite, int x, int y) {
        draw(g, GrimoireScreen.SHEET, sprite, x, y, GrimoireScreen.SHEET_WIDTH, GrimoireScreen.SHEET_HEIGHT);
    }

    private static void draw(GuiGraphics g, ResourceLocation sheet, Sprite sprite, int x, int y, int sheetWidth, int sheetHeight) {
        RenderSystem.enableBlend();
        g.blit(sheet, x, y, sprite.u(), sprite.v(), sprite.width(), sprite.height(), sheetWidth, sheetHeight);
        RenderSystem.disableBlend();
    }
}
