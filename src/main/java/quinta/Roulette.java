package quinta;

import java.util.Map;
import java.util.Set;

/**
 * The rules of roulette. There are 49 places for a bet: the numbers 0 to 36, three dozens, three columns, and at last low,
 * even, red, black, odd and high.
 */
public final class Roulette {
    public static final int NUMBERS = 37, DOZENS = 37, COLUMNS = 40, LOW = 43, EVEN = 44, RED = 45, BLACK = 46, ODD = 47, HIGH = 48, PLACES = 49;
    /** The numbers as they lie around the wheel. */
    private static final int[] WHEEL = {0, 32, 15, 19, 4, 21, 2, 25, 17, 34, 6, 27, 13, 36, 11, 30, 8, 23, 10, 5, 24, 16, 33, 1, 20, 14, 31, 9,
            22, 18, 29, 7, 28, 12, 35, 3, 26};
    private static final Set<Integer> REDS = Set.of(1, 3, 5, 7, 9, 12, 14, 16, 18, 19, 21, 23, 25, 27, 30, 32, 34, 36);

    private Roulette() {}

    public static boolean isRed(int number) {
        return REDS.contains(number);
    }

    /** Where a number lies on the wheel, counted from the 0. */
    public static int pocket(int number) {
        for (int i = 0; i < WHEEL.length; i++) if (WHEEL[i] == number) return i;
        return 0;
    }

    /** The number in this pocket. */
    public static int number(int pocket) {
        return WHEEL[Math.floorMod(pocket, NUMBERS)];
    }

    /** Whether a bet on this place wins when the ball falls on this number. The 0 only counts for itself. */
    public static boolean wins(int place, int number) {
        if (place < NUMBERS) return place == number;
        if (number == 0) return false;
        if (place < COLUMNS) return (number - 1) / 12 == place - DOZENS;
        if (place < LOW) return (number - 1) % 3 == place - COLUMNS;
        return switch (place) {
            case LOW -> number <= 18;
            case EVEN -> number % 2 == 0;
            case RED -> isRed(number);
            case BLACK -> !isRed(number);
            case ODD -> number % 2 == 1;
            case HIGH -> number > 18;
            default -> false;
        };
    }

    /** How many times the bet a player gets back when it wins. The bet itself is one of them. */
    public static int pays(int place) {
        return place < NUMBERS ? 36 : place < LOW ? 3 : 2;
    }

    public static long total(Map<Integer, Long> bets) {
        return bets.values().stream().mapToLong(Long::longValue).reduce(0, Values::saturatedAdd);
    }

    /** What all bets together bring in. */
    static long win(Map<Integer, Long> bets, int number) {
        long win = 0;
        for (var bet : bets.entrySet()) {
            if (wins(bet.getKey(), number)) win = Values.saturatedAdd(win, Values.saturatedMultiply(bet.getValue(), pays(bet.getKey())));
        }
        return win;
    }

    /** The best of the bets that win: 36, 3, 2, or 0 when there is none. */
    static int best(Map<Integer, Long> bets, int number) {
        return bets.keySet().stream().filter(place -> wins(place, number)).mapToInt(Roulette::pays).max().orElse(0);
    }
}
