package quinta;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmithingRecipe;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * What every item is worth, in Quint.
 *
 * Raw materials get a fixed value from data/&lt;namespace&gt;/quinta_values/*.json. Everything else is worked out
 * from recipes: an item is worth what its cheapest recipe costs, so crafting never creates value.
 */
public final class Values {
    private static final Set<RecipeType<?>> USED_TYPES = Set.of(RecipeType.CRAFTING, RecipeType.SMELTING,
            RecipeType.BLASTING, RecipeType.SMOKING, RecipeType.CAMPFIRE_COOKING, RecipeType.STONECUTTING,
            RecipeType.SMITHING);
    /** Data an item may carry and still be sold. Anything else (a filled shulker box, a potion) would be lost. */
    private static final Set<String> SELLABLE_TAGS = Set.of("Damage", "RepairCost", "Enchantments", "display",
            MendingCharmItem.ASLEEP);

    /** Shown in warnings about the settings. */
    private static final ResourceLocation SETTINGS = Quinta.id("settings");

    private static volatile Map<Item, Long> values = Map.of();
    private static Map<ResourceLocation, JsonElement> files = Map.of();

    private Values() {}

    /** A recipe reduced to what matters here: the possible items per ingredient, and what comes out. */
    public record Formula(ResourceLocation id, List<List<Item>> inputs, Item output, int count) {
        /** The lowest cost with the given values, or -1 when an ingredient has no value. */
        public long cost(Map<Item, Long> known) {
            long total = 0;
            for (List<Item> options : inputs) {
                long best = Long.MAX_VALUE;
                for (Item option : options) {
                    Long value = known.get(option);
                    if (value == null || value <= 0) continue;
                    // A bucket or bottle comes back after crafting, so it is not part of the cost.
                    ItemStack rest = new ItemStack(option).getCraftingRemainingItem();
                    long restValue = rest.isEmpty() ? 0 : known.getOrDefault(rest.getItem(), 0L) * rest.getCount();
                    best = Math.min(best, Math.max(0, value - restValue));
                }
                if (best == Long.MAX_VALUE) return -1;
                total = saturatedAdd(total, best);
            }
            return total;
        }
    }

    public static Map<Item, Long> all() {
        return values;
    }

    static void replace(Map<Item, Long> map) {
        values = Map.copyOf(map);
    }

    public static long of(Item item) {
        return values.getOrDefault(item, 0L);
    }

    /** What one item of this stack brings in when sold. Worn tools are worth less. */
    public static long sellValue(ItemStack stack) {
        if (stack.isEmpty() || !isPlain(stack)) return 0;
        long value = of(stack.getItem());
        if (value > 0 && stack.isDamageableItem() && stack.getDamageValue() > 0) {
            int max = stack.getMaxDamage();
            value = (long) ((double) value * Math.max(0, max - stack.getDamageValue()) / max);
        }
        return value;
    }

    private static boolean isPlain(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag == null || SELLABLE_TAGS.containsAll(tag.getAllKeys());
    }

    /** 1250000 becomes 1,250,000. */
    public static String format(long value) {
        return String.format(Locale.ROOT, "%,d", value);
    }

    static long saturatedAdd(long a, long b) {
        long sum = a + b;
        return sum < 0 ? Long.MAX_VALUE : sum;
    }

    static long saturatedMultiply(long a, long b) {
        return a != 0 && b > Long.MAX_VALUE / a ? Long.MAX_VALUE : a * b;
    }

    public static void recalculate(RecipeManager recipes, RegistryAccess registries) {
        long start = System.nanoTime();
        Map<Item, Long> fixed = readFixedValues();
        List<Formula> formulas = formulas(recipes, registries);
        Map<Item, Long> result = new HashMap<>(fixed);

        // Keep lowering values until no recipe is cheaper than what we already have.
        boolean changed = true;
        for (int round = 0; changed && round < 500; round++) {
            changed = false;
            for (Formula f : formulas) {
                if (fixed.containsKey(f.output)) continue;
                long cost = f.cost(result);
                if (cost < 0) continue;
                long value = cost / f.count;
                Long old = result.get(f.output);
                if (old == null || value < old) {
                    result.put(f.output, value);
                    changed = true;
                }
            }
        }
        for (Formula f : profitable(formulas, result)) {
            logProfit(f, result);
        }
        result.values().removeIf(v -> v <= 0);
        replace(result);
        Quinta.LOG.info("Quinta: {} items have a value ({} fixed, {} recipes read) in {} ms", result.size(),
                fixed.size(), formulas.size(), (System.nanoTime() - start) / 1_000_000);
    }

    private static void logProfit(Formula f, Map<Item, Long> map) {
        Quinta.LOG.warn("Quinta: recipe {} makes a profit: costs {}, gives {} x {}", f.id, f.cost(map), f.count,
                map.get(f.output));
    }

    /** Recipes whose result is worth more than the ingredients: a way to get endless Quint. */
    public static List<Formula> profitable(List<Formula> formulas, Map<Item, Long> map) {
        List<Formula> found = new ArrayList<>();
        for (Formula f : formulas) {
            long cost = f.cost(map);
            if (cost >= 0 && saturatedMultiply(map.getOrDefault(f.output, 0L), f.count) > cost) found.add(f);
        }
        return found;
    }

    private static Map<Item, Long> readFixedValues() {
        Map<Item, Long> byTag = new HashMap<>();
        Map<Item, Long> byItem = new HashMap<>();
        // Our own file goes first, so another datapack can override it.
        List<Map.Entry<ResourceLocation, JsonElement>> ordered = new ArrayList<>(files.entrySet());
        ordered.sort(Comparator.comparing((Map.Entry<ResourceLocation, JsonElement> e) ->
                !e.getKey().getNamespace().equals(Quinta.ID)).thenComparing(e -> e.getKey().toString()));
        for (Map.Entry<ResourceLocation, JsonElement> file : ordered) {
            try {
                JsonObject entries = GsonHelper.getAsJsonObject(file.getValue().getAsJsonObject(), "values");
                for (Map.Entry<String, JsonElement> entry : entries.entrySet()) {
                    readEntry(file.getKey(), entry.getKey(), entry.getValue().getAsLong(), byTag, byItem);
                }
            } catch (RuntimeException e) {
                Quinta.LOG.error("Quinta: could not read values from {}", file.getKey(), e);
            }
        }
        byTag.putAll(byItem);
        Map<Item, Long> ownByTag = new HashMap<>(), own = new HashMap<>();
        for (String line : Settings.prices()) readPrice(line, ownByTag, own);
        // What the owner of the world wrote in the settings goes before every file.
        byTag.putAll(ownByTag);
        byTag.putAll(own);
        return byTag;
    }

    /** A line of the settings, such as minecraft:diamond=10000. */
    private static void readPrice(String line, Map<Item, Long> byTag, Map<Item, Long> byItem) {
        int equals = line.lastIndexOf('=');
        try {
            // 10,000 and 10.000 are fine as well.
            long price = Long.parseLong(line.substring(equals + 1).trim().replaceAll("[ ,._](?=\\d{3}(\\D|$))", ""));
            readEntry(SETTINGS, line.substring(0, Math.max(0, equals)).trim(), price, byTag, byItem);
        } catch (NumberFormatException e) {
            Quinta.LOG.warn("Quinta: cannot read the price \"{}\" in the settings. Write it like \"minecraft:diamond=10000\"", line);
        }
    }

    private static void readEntry(ResourceLocation file, String key, long value, Map<Item, Long> byTag,
                                  Map<Item, Long> byItem) {
        boolean isTag = key.startsWith("#");
        ResourceLocation id = ResourceLocation.tryParse(isTag ? key.substring(1) : key);
        if (id == null || value < 0) {
            Quinta.LOG.warn("Quinta: ignoring \"{}\": {} in {}", key, value, file);
        } else if (isTag) {
            boolean found = false;
            for (Holder<Item> holder : BuiltInRegistries.ITEM.getTagOrEmpty(TagKey.create(Registries.ITEM, id))) {
                byTag.put(holder.value(), value);
                found = true;
            }
            if (!found && file == SETTINGS) Quinta.LOG.warn("Quinta: no items with the tag #{} in {}", id, file);
        } else if (BuiltInRegistries.ITEM.containsKey(id)) {
            byItem.put(BuiltInRegistries.ITEM.get(id), value);
        } else if (id.getNamespace().equals("minecraft") || file == SETTINGS) {
            Quinta.LOG.warn("Quinta: unknown item {} in {}", id, file);
        }
    }

    public static List<Formula> formulas(RecipeManager recipes, RegistryAccess registries) {
        List<Formula> list = new ArrayList<>();
        for (Recipe<?> recipe : recipes.getRecipes()) {
            if (recipe.isSpecial() || !USED_TYPES.contains(recipe.getType())) continue;
            try {
                ItemStack out = recipe.getResultItem(registries);
                // Tools always carry a damage tag; any other data means the result is not the plain item.
                if (out == null || out.isEmpty() || !isPlain(out)) continue;
                List<List<Item>> inputs = inputs(recipe);
                if (!inputs.isEmpty()) list.add(new Formula(recipe.getId(), inputs, out.getItem(), out.getCount()));
            } catch (RuntimeException e) {
                Quinta.LOG.debug("Quinta: skipping recipe {}", recipe.getId(), e);
            }
        }
        return list;
    }

    private static List<List<Item>> inputs(Recipe<?> recipe) {
        List<List<Item>> inputs = new ArrayList<>();
        if (recipe instanceof SmithingRecipe smithing) {
            // Smithing recipes do not list their ingredients, so ask for every item whether it fits.
            inputs.add(matching(smithing::isTemplateIngredient));
            inputs.add(matching(smithing::isBaseIngredient));
            inputs.add(matching(smithing::isAdditionIngredient));
            return inputs;
        }
        for (Ingredient ingredient : recipe.getIngredients()) {
            if (ingredient.isEmpty()) continue;
            List<Item> options = new ArrayList<>();
            for (ItemStack stack : ingredient.getItems()) options.add(stack.getItem());
            inputs.add(options);
        }
        return inputs;
    }

    private static List<Item> matching(Predicate<ItemStack> test) {
        List<Item> found = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (item != Items.AIR && test.test(new ItemStack(item))) found.add(item);
        }
        return found;
    }

    /** Reads the value files. Tags are not ready yet at this point, so the values are worked out later. */
    static class Loader extends SimpleJsonResourceReloadListener {
        Loader() {
            super(new com.google.gson.Gson(), "quinta_values");
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> found, ResourceManager manager, ProfilerFiller profiler) {
            files = Map.copyOf(found);
        }
    }
}
