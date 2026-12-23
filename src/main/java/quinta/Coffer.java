package quinta;

import java.util.Locale;

/** The kinds of chests, each named after its metal. Unlike a pouch, every chest has things of its own in it. */
public enum Coffer {
    COPPER(9, 4), IRON(9, 5), GOLDEN(9, 6), DIAMOND(11, 6), EMERALD(13, 6);

    public final int columns, rows;

    Coffer(int columns, int rows) {
        this.columns = columns;
        this.rows = rows;
    }

    public int slots() {
        return columns * rows;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
