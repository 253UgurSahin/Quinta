package quinta;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;

import java.util.Locale;

/** What can lie in the basin of a Light Collector to change how it works. */
public enum Lens implements StringRepresentable {
    NONE,
    /** Twice as fast in full sunlight. */
    SUN,
    /** Twice as fast at night under the open sky, and four times when the moon is red, but only half as fast by day. */
    MOON,
    /** Reaches twice as far. */
    FAR;

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** What to hold in your hand for it, or null for none. */
    public Item item() {
        return this == NONE ? null : Quinta.LENSES.get(this).get();
    }

    public String itemName() {
        return getSerializedName() + "_lens";
    }

    int range() {
        return Settings.collectorRange() * (this == FAR ? 2 : 1);
    }
}
