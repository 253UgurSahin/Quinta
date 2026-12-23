package quinta;

import net.minecraft.world.inventory.ContainerData;

/** Menus send their numbers as 16 bits, so an amount of Quint goes over in four parts. */
final class LongData {
    static final int PARTS = 4;

    private LongData() {}

    static int part(long amount, int part) {
        return (int) (amount >>> (16 * part)) & 0xFFFF;
    }

    static void put(ContainerData data, int index, long amount) {
        for (int part = 0; part < PARTS; part++) data.set(index + part, part(amount, part));
    }

    /** The amount of which the first part is at this index. */
    static long whole(ContainerData data, int index) {
        long amount = 0;
        for (int part = 0; part < PARTS; part++) amount |= (data.get(index + part) & 0xFFFFL) << (16 * part);
        return amount;
    }
}
