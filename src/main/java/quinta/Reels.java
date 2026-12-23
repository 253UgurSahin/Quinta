package quinta;

/** The rules of the One-Armed Skeleton: three reels that are all the same, with 24 pictures around each. */
public final class Reels {
    /** What can be on a reel, and how many times the bet a player gets back for two and for three of them. */
    public enum Picture {
        BONE(0, 3), CANDLE(1, 5), BAT(2, 10), EYE(2, 20), MOON(4, 50), CORE(5, 250);

        public final int two, three;

        Picture(int two, int three) {
            this.two = two;
            this.three = three;
        }
    }

    private static final Picture B = Picture.BONE, C = Picture.CANDLE, V = Picture.BAT, E = Picture.EYE, M = Picture.MOON, Q = Picture.CORE;
    private static final Picture[] REEL = {B, C, V, B, E, C, B, M, C, B, V, Q, B, C, E, V, B, C, M, B, E, C, V, Q};
    public static final int STOPS = REEL.length;

    private Reels() {}

    /** The picture at this place on a reel. They go around. */
    public static Picture picture(int stop) {
        return REEL[Math.floorMod(stop, STOPS)];
    }

    /** How many times the bet comes back. */
    public static int pays(int left, int middle, int right) {
        Picture a = picture(left), b = picture(middle), c = picture(right);
        if (a == b && b == c) return a.three;
        return a == b || a == c ? a.two : b == c ? b.two : 0;
    }
}
