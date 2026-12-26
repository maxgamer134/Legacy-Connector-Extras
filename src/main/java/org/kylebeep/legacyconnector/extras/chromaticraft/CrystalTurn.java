package org.kylebeep.legacyconnector.extras.chromaticraft;

/**
 * Turns the points of a crystal drawn on the floor so that it stands on another surface of its block. Only rotations, so the faces keep their front.
 * Sides are numbered as in every version of the game: 0 down, 1 up, 2 north (-z), 3 south, 4 west (-x), 5 east. No class of the game is used here.
 * The crystal renderer runs on the threads that build chunks: each has its own.
 */
public final class CrystalTurn {
    private static final ThreadLocal<CrystalTurn> TURN = ThreadLocal.withInitial(CrystalTurn::new);

    private int surface;
    private double x, y, z, u, v;

    /** The side of its block the crystal stands on, for the points that follow. */
    static void to(int surface) {
        TURN.get().surface = surface;
    }

    /** The surface a crystal stands on when nobody chose one: the floor, the ceiling, a wall; the floor where there is none at all, as the mod draws it. */
    static int surface(java.util.function.IntPredicate solid) {
        for (int side = 0; side < 6; side++) if (solid.test(side)) return side;
        return 0;
    }

    /** The end of the renderer's {@code renderWorldBlock}. */
    public static void done() {
        TURN.get().surface = 0;
    }

    /** Whether the block above belongs to the crystal's own column: a crystal on a wall does not grow into the one above it. */
    public static boolean above(boolean crystal) {
        return crystal && TURN.get().surface < 2;
    }

    /** Before every point the renderer draws: takes it, and the methods below give it back. */
    public static void point(double x, double y, double z, double u, double v) {
        CrystalTurn t = TURN.get();
        t.u = u;
        t.v = v;
        t.set(x, y, z);
    }

    private void set(double px, double py, double pz) {
        x = px;
        y = py;
        z = pz;
        switch (surface) {
            case 2 -> {
                y = 1 - pz;
                z = py;
            }
            case 3 -> {
                y = pz;
                z = 1 - py;
            }
            case 4 -> {
                x = py;
                y = 1 - px;
            }
            case 5 -> {
                x = 1 - py;
                y = px;
            }
            default -> { } // the floor; the mod draws the ceiling's itself
        }
    }

    public static double x() {
        return TURN.get().x;
    }

    public static double y() {
        return TURN.get().y;
    }

    public static double z() {
        return TURN.get().z;
    }

    public static double u() {
        return TURN.get().u;
    }

    public static double v() {
        return TURN.get().v;
    }
}
