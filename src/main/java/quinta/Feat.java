package quinta;

import com.google.gson.JsonObject;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.advancements.critereon.AbstractCriterionTriggerInstance;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.DeserializationContext;
import net.minecraft.advancements.critereon.ItemPredicate;
import net.minecraft.advancements.critereon.SerializationContext;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.List;

/**
 * Something a player can do for a goal. The goals are advancements of the game itself, so what they are and what they
 * ask for is in data/quinta/advancements/goals. They can ask for a certain "item", and for a number of "at_least".
 */
public final class Feat extends SimpleCriterionTrigger<Feat.Wanted> {
    /** Selling an item, for this much Quint. */
    public static final Feat SELL = new Feat("sell");
    /** Buying this many of an item at once. */
    public static final Feat BUY = new Feat("buy");
    /** Owning this much Quint. */
    public static final Feat OWN_QUINT = new Feat("own_quint");
    /** Knowing this many different items, by selling them. The item is the last of them. */
    public static final Feat KNOW_ITEMS = new Feat("know_items");
    /** Changing this many blocks at once with the shifting stone. The item is what they have become. */
    public static final Feat SHIFT_BLOCKS = new Feat("shift_blocks");
    /** Being there when a condenser makes this many of an item at once. */
    public static final Feat CONDENSE = new Feat("condense");
    /** Being there when a condenser puts this many of an item in the chests next to it. */
    public static final Feat FILL_CHEST = new Feat("fill_chest");
    /** Being there when a condenser makes something with this many of the same collector around it. */
    public static final Feat FEED_CONDENSER = new Feat("feed_condenser");
    /** Lighting this magic candle. */
    public static final Feat LIGHT_CANDLE = new Feat("light_candle");
    /** Being there when a Harvest Candle helps this crop. */
    public static final Feat GROW_CROP = new Feat("grow_crop");
    /** Being there when an Alchemist's Furnace smelts this many of an item at once. */
    public static final Feat SMELT = new Feat("smelt");
    /** Having this item as good as new again, thanks to a Mending Charm. */
    public static final Feat MEND = new Feat("mend");
    /** Locking this chest. */
    public static final Feat LOCK_CHEST = new Feat("lock_chest");
    /** Putting this many of an item up for sale in a Market Stall. */
    public static final Feat OFFER = new Feat("offer");
    /** Doing a ritual. The item is its first offering, and the number is how many different ones this player has done. */
    public static final Feat RITUAL = new Feat("ritual");

    /** Playing a game of chance to the end. The item is the game, and the number is how many times the bet came back. */
    public static final Feat GAMBLE = new Feat("gamble");

    /** Buying this many of an item from the Night Trader. */
    public static final Feat DEAL = new Feat("deal");
    /** Living through a whole Blood Moon. The number is how many monsters this player killed. */
    public static final Feat SURVIVE = new Feat("survive");
    /** Putting this lens in a Light Collector. */
    public static final Feat FIT_LENS = new Feat("fit_lens");
    /** Being there when a Soul Collector catches this many souls at once. */
    public static final Feat CATCH_SOUL = new Feat("catch_soul");

    private static final List<Feat> ALL = List.of(SELL, BUY, OWN_QUINT, KNOW_ITEMS, SHIFT_BLOCKS, CONDENSE, FILL_CHEST,
            FEED_CONDENSER, LIGHT_CANDLE, GROW_CROP, SMELT, MEND, LOCK_CHEST, OFFER, RITUAL, GAMBLE, DEAL, SURVIVE, FIT_LENS, CATCH_SOUL);

    private final ResourceLocation id;

    private Feat(String name) {
        id = Quinta.id(name);
    }

    static void register() {
        ALL.forEach(CriteriaTriggers::register);
    }

    /** Counts this for every goal the player has not reached yet. */
    public void done(Player player, ItemStack item, long amount) {
        if (player instanceof ServerPlayer server) {
            trigger(server, wanted -> amount >= wanted.atLeast && wanted.item.matches(item));
        }
    }

    /** Counts this for everyone who is around to see what this block does, just like a beacon does when it lights up. */
    void seen(BlockEntity block, Item item, long amount) {
        for (Player player : block.getLevel().players()) {
            if (block.getBlockPos().closerToCenterThan(player.position(), 16)) done(player, new ItemStack(item), amount);
        }
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    @Override
    protected Wanted createInstance(JsonObject json, ContextAwarePredicate player, DeserializationContext context) {
        return new Wanted(id, player, ItemPredicate.fromJson(json.get("item")), GsonHelper.getAsLong(json, "at_least", 1));
    }

    /** What a goal asks for. */
    public static final class Wanted extends AbstractCriterionTriggerInstance {
        private final ItemPredicate item;
        private final long atLeast;

        private Wanted(ResourceLocation id, ContextAwarePredicate player, ItemPredicate item, long atLeast) {
            super(id, player);
            this.item = item;
            this.atLeast = atLeast;
        }

        @Override
        public JsonObject serializeToJson(SerializationContext context) {
            JsonObject json = super.serializeToJson(context);
            json.add("item", item.serializeToJson());
            json.addProperty("at_least", atLeast);
            return json;
        }
    }
}
