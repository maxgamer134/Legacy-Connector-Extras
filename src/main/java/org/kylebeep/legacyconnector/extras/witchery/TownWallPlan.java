package org.kylebeep.legacyconnector.extras.witchery;

import java.lang.ref.WeakReference;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.PriorityQueue;

/** MOD-SPECIFIC (Witchery 1.7.10, town walls): the way of a ring of wall over its ground, without the game's classes. See {@link GentleTownWall}. */
final class TownWallPlan {
    /** The mod's own height: the top is nine blocks above the block below the ground's surface. */
    private static final int HEIGHT = 9;
    /** What the top has at least over the column's own ground, where the land peaks above its surroundings. */
    private static final int LOWEST = 6;
    /** What the top has at most over the column's own ground, where neither a cliff nor the ground beside it asks for more. */
    private static final int HIGHEST = 12;
    /** The rounds of straightening: each column takes the mean of its neighbours, as far as its lowest and highest allow. */
    private static final int ROUNDS = 600;
    /** What the top has at least over the highest ground beside the column, on a slope across the wall. */
    private static final int OVER_SIDE = 5;
    /** Ground so far below the land's height without caves is a cave's: the tolerance of the game's own surface rules. */
    private static final int CAVE = 8;
    static final int UNKNOWN = Integer.MIN_VALUE;

    private static WeakReference<byte[][]> planned = new WeakReference<>(null);
    private static int[][] starts, tops, floors;

    private TownWallPlan() {}

    /** The ground of the ring, by the columns of the mod's grid. */
    interface Ground {
        /** The height to look down from (no ground is above it), {@link #UNKNOWN} where the chunk is not there. */
        int from(int i, int j);

        /** What the mod's search for the ground counts: a full block that it would not replace. */
        boolean solid(int i, int j, int y);

        /** The height of the land here as if it had no caves, {@link #UNKNOWN} where the world cannot say. */
        default int land(int i, int j) {
            return UNKNOWN;
        }
    }

    /** Whether the ring planned last is this grid's. */
    static boolean knows(byte[][] grid) {
        return planned.get() == grid;
    }

    /** The height a column's search for the ground begins at: above its own ground, {@code postY} (the mod's) where nothing is known of it. */
    static int start(byte[][] grid, int i, int j, int postY) {
        return planned.get() != grid || starts[i][j] == UNKNOWN ? postY : starts[i][j];
    }

    /** The height a column's search for the ground ends at although it found none: 1 in the mod, over a cave the height of the rims. */
    static int floor(byte[][] grid, int i, int j) {
        return planned.get() != grid || floors[i][j] == UNKNOWN ? 1 : floors[i][j];
    }

    static int top(byte[][] grid, int i, int j, int base, int top) {
        if (planned.get() != grid || tops[i][j] == UNKNOWN) return top;
        return Math.max(base + LOWEST, tops[i][j]);
    }

    static void plan(byte[][] grid, Ground ground) {
        int[][] from = new int[grid.length][], need = new int[grid.length][], sides = new int[grid.length][], floor = new int[grid.length][];
        boolean[][] cave = new boolean[grid.length][];
        for (int i = 0; i < grid.length; i++) {
            from[i] = new int[grid[i].length];
            need[i] = new int[grid[i].length];
            sides[i] = new int[grid[i].length];
            floor[i] = new int[grid[i].length];
            cave[i] = new boolean[grid[i].length];
            for (int j = 0; j < grid[i].length; j++) {
                from[i][j] = need[i][j] = sides[i][j] = floor[i][j] = UNKNOWN;
                if (!wall(grid, i, j)) continue;
                int y = ground.from(i, j);
                if (y == UNKNOWN) continue;
                int side = UNKNOWN;
                for (int n; y > 1; y--) {
                    n = 0;
                    for (int a = i - 1; a <= i + 1; a++) {
                        for (int b = j - 1; b <= j + 1; b++) if (ground.solid(a, b, y)) n++;
                    }
                    if (n > 0 && side == UNKNOWN) side = y;
                    if (n == 9) break;
                }
                from[i][j] = y;
                int land = ground.land(i, j);
                cave[i][j] = land != UNKNOWN && y < land - CAVE;
                need[i][j] = y - 1;
                sides[i][j] = side == UNKNOWN ? UNKNOWN : side + OVER_SIDE;
            }
        }
        double[][] over = overCaves(from, cave);
        for (int i = 0; i < grid.length; i++) {
            for (int j = 0; j < grid[i].length; j++) {
                if (!cave[i][j] || Double.isNaN(over[i][j])) continue;
                int y = (int) Math.round(over[i][j]);
                if (y <= from[i][j]) continue;
                from[i][j] = y;
                floor[i][j] = y - 1;
                need[i][j] = y - 1;
                sides[i][j] = UNKNOWN;
            }
        }
        starts = from;
        floors = floor;
        tops = way(grid, need, sides);
        planned = new WeakReference<>(grid);
    }

    /**
     * The height at which each column over a cave crosses it: an even way from rim to rim along the wall, which is what the mean of a column's
     * neighbours comes to. Not a number for a cave the wall never leaves; that one keeps its floor.
     */
    private static double[][] overCaves(int[][] ground, boolean[][] cave) {
        double[][] over = new double[ground.length][];
        ArrayDeque<int[]> next = new ArrayDeque<>();
        for (int i = 0; i < ground.length; i++) {
            over[i] = new double[ground[i].length];
            for (int j = 0; j < ground[i].length; j++) {
                over[i][j] = cave[i][j] || ground[i][j] == UNKNOWN ? Double.NaN : ground[i][j];
                if (!Double.isNaN(over[i][j])) next.add(new int[] {i, j});
            }
        }
        // the nearest rim's height first, so that the evening out has little to do
        ArrayList<int[]> cells = new ArrayList<>();
        while (!next.isEmpty()) {
            int[] c = next.poll();
            for (int[] d : BESIDE) {
                int i = c[0] + d[0], j = c[1] + d[1];
                if (i < 0 || j < 0 || i >= ground.length || j >= ground[i].length || !cave[i][j] || !Double.isNaN(over[i][j])) continue;
                over[i][j] = over[c[0]][c[1]];
                cells.add(new int[] {i, j});
                next.add(new int[] {i, j});
            }
        }
        double moved = 1;
        for (int round = 0; round < 20000 && moved > 0.0005D; round++) {
            moved = 0;
            for (int k = 0; k < cells.size(); k++) {
                int[] c = cells.get(round % 2 == 0 ? k : cells.size() - 1 - k);
                double sum = 0;
                int n = 0;
                for (int[] d : BESIDE) {
                    int i = c[0] + d[0], j = c[1] + d[1];
                    if (i < 0 || j < 0 || i >= ground.length || j >= ground[i].length || Double.isNaN(over[i][j])) continue;
                    sum += over[i][j];
                    n++;
                }
                moved = Math.max(moved, Math.abs(sum / n - over[c[0]][c[1]]));
                over[c[0]][c[1]] = sum / n;
            }
        }
        return over;
    }

    /** The tops over a ground of these heights, none under {@code least}. */
    private static int[][] way(byte[][] grid, int[][] ground, int[][] least) {
        double[][] low = new double[ground.length][], high = new double[ground.length][];
        for (int i = 0; i < ground.length; i++) {
            low[i] = new double[ground[i].length];
            high[i] = new double[ground[i].length];
            for (int j = 0; j < ground[i].length; j++) {
                if (ground[i][j] == UNKNOWN) continue;
                low[i][j] = Math.max(least[i][j], ground[i][j] + (gate(grid, i, j) ? HEIGHT : LOWEST));
                high[i][j] = Math.max(low[i][j], ground[i][j] + HIGHEST);
            }
        }
        double[][] straight = straightened(ground, low, high);
        int[][] wanted = new int[ground.length][];
        for (int i = 0; i < ground.length; i++) {
            wanted[i] = new int[ground[i].length];
            for (int j = 0; j < ground[i].length; j++) wanted[i][j] = ground[i][j] == UNKNOWN ? UNKNOWN : (int) Math.round(straight[i][j]);
        }
        return tops(wanted);
    }

    /** Whether a gate is here or so near that its opening, which the mod cuts by its height over the ground, is in this column. */
    private static boolean gate(byte[][] grid, int i, int j) {
        for (int a = Math.max(0, i - 2); a <= Math.min(grid.length - 1, i + 2); a++) {
            for (int b = Math.max(0, j - 2); b <= Math.min(grid[a].length - 1, j + 2); b++) if (grid[a][b] == 3) return true;
        }
        return false;
    }

    /** The straightest way between the lowest and the highest heights, from the mod's own height over the ground. */
    private static double[][] straightened(int[][] ground, double[][] low, double[][] high) {
        double[][] way = new double[ground.length][], next = new double[ground.length][];
        ArrayList<int[]> cells = new ArrayList<>();
        for (int i = 0; i < ground.length; i++) {
            way[i] = new double[ground[i].length];
            next[i] = new double[ground[i].length];
            for (int j = 0; j < ground[i].length; j++) {
                if (ground[i][j] == UNKNOWN) continue;
                way[i][j] = Math.max(low[i][j], ground[i][j] + HEIGHT);
                cells.add(new int[] {i, j});
            }
        }
        for (int round = 0; round < ROUNDS; round++) {
            for (int[] c : cells) {
                double sum = way[c[0]][c[1]];
                int n = 1;
                for (int[] d : BESIDE) {
                    int i = c[0] + d[0], j = c[1] + d[1];
                    if (i < 0 || j < 0 || i >= ground.length || j >= ground[i].length || ground[i][j] == UNKNOWN) continue;
                    sum += way[i][j];
                    n++;
                }
                next[c[0]][c[1]] = Math.clamp(sum / n, low[c[0]][c[1]], high[c[0]][c[1]]);
            }
            for (int[] c : cells) way[c[0]][c[1]] = next[c[0]][c[1]];
        }
        return way;
    }

    private static final int[][] BESIDE = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    /** As the mod's loop: the border of the grid gets no wall. */
    static boolean wall(byte[][] grid, int i, int j) {
        return i > 0 && j > 0 && i < grid.length - 1 && j < grid[i].length - 1 && grid[i][j] >= 2;
    }

    /** The lowest tops that are nowhere below {@code need} and fall by one block a column. */
    static int[][] tops(int[][] need) {
        int[][] top = new int[need.length][];
        PriorityQueue<int[]> open = new PriorityQueue<>(Comparator.comparingInt((int[] c) -> -c[2]));
        for (int i = 0; i < need.length; i++) {
            top[i] = need[i].clone();
            for (int j = 0; j < need[i].length; j++) if (need[i][j] != UNKNOWN) open.add(new int[] {i, j, need[i][j]});
        }
        while (!open.isEmpty()) {
            int[] c = open.poll();
            if (top[c[0]][c[1]] != c[2]) continue;
            for (int[] d : BESIDE) {
                int i = c[0] + d[0], j = c[1] + d[1];
                if (i < 0 || j < 0 || i >= need.length || j >= need[i].length || need[i][j] == UNKNOWN) continue;
                int t = c[2] - 1;
                if (t <= top[i][j]) continue;
                top[i][j] = t;
                open.add(new int[] {i, j, t});
            }
        }
        return top;
    }
}
