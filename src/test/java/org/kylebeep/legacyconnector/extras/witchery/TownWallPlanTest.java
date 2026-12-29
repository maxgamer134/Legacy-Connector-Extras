package org.kylebeep.legacyconnector.extras.witchery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.IntBinaryOperator;
import org.junit.jupiter.api.Test;

/** The planned wall over ground of a given height; the surface block of a column is at that height. */
class TownWallPlanTest {
    /** A straight wall along the first index. */
    private static byte[][] line(int length) {
        byte[][] grid = new byte[length + 2][5];
        for (int i = 1; i <= length; i++) grid[i][2] = 2;
        return grid;
    }

    private static byte[][] plan(byte[][] grid, IntBinaryOperator height) {
        return plan(grid, height, (i, j) -> TownWallPlan.UNKNOWN);
    }

    private static byte[][] plan(byte[][] grid, IntBinaryOperator height, IntBinaryOperator land) {
        TownWallPlan.plan(grid, new TownWallPlan.Ground() {
            @Override
            public int from(int i, int j) {
                int h = height.applyAsInt(i, j);
                if (h == TownWallPlan.UNKNOWN) return h;
                for (int a = -1; a <= 1; a++) {
                    for (int b = -1; b <= 1; b++) {
                        int beside = height.applyAsInt(i + a, j + b);
                        if (beside == TownWallPlan.UNKNOWN) return beside; // as in the world: a chunk that is not there beside the column
                        h = Math.max(h, beside);
                    }
                }
                return h + 1;
            }

            @Override
            public boolean solid(int i, int j, int y) {
                return y <= height.applyAsInt(i, j);
            }

            @Override
            public int land(int i, int j) {
                return land.applyAsInt(i, j);
            }
        });
        return grid;
    }

    private static int top(byte[][] grid, int i) {
        return TownWallPlan.top(grid, i, 2, 0, -99);
    }

    @Test
    void flatGroundKeepsTheModsNineBlocks() {
        byte[][] grid = plan(line(20), (i, j) -> 63);
        // the mod: the ground's search ends one below the surface block, the top is nine above that
        for (int i = 1; i <= 20; i++) {
            assertEquals(62 + 9, top(grid, i));
        }
    }

    @Test
    void theWallGoesOverAHillHigherThanThePost() {
        IntBinaryOperator hill = (i, j) -> 63 + Math.max(0, 30 - Math.abs(i - 40));
        byte[][] grid = plan(line(80), hill);
        for (int i = 1; i <= 80; i++) {
            assertTrue(top(grid, i) >= hill.applyAsInt(i, 2) + 5, "column " + i);
            if (i > 1) assertTrue(Math.abs(top(grid, i) - top(grid, i - 1)) <= 1, "step at " + i);
        }
    }

    @Test
    void aSlopeOfTwoBlocksAStepLeavesNoGap() {
        IntBinaryOperator slope = (i, j) -> 63 + Math.min(20, Math.max(0, 2 * (i - 20)));
        byte[][] grid = plan(line(50), slope);
        for (int i = 1; i <= 50; i++) assertTrue(top(grid, i) >= slope.applyAsInt(i, 2) + 5, "column " + i);
        for (int i = 2; i <= 50; i++) assertTrue(Math.abs(top(grid, i) - top(grid, i - 1)) <= 1, "step at " + i);
    }

    @Test
    void atACliffTheWallGoesDownBlockByBlock() {
        byte[][] grid = plan(line(100), (i, j) -> i < 80 ? 63 : 110);
        assertEquals(62 + 9, top(grid, 1));
        for (int i = 2; i <= 100; i++) assertTrue(Math.abs(top(grid, i) - top(grid, i - 1)) <= 1, "step at " + i);
        assertTrue(top(grid, 98) >= 109 + 6 && top(grid, 98) <= 109 + 12, "top " + top(grid, 98));
    }

    @Test
    void aLongSteepClimbHasLevelPiecesAndTheWallStaysNearTheLand() {
        IntBinaryOperator climb = (i, j) -> 63 + Math.clamp(i - 30, 0, 25);
        byte[][] grid = plan(line(100), climb);
        int level = 0;
        for (int i = 3; i <= 99; i++) {
            int over = top(grid, i) - (climb.applyAsInt(i - 1, 2) - 1);
            assertTrue(over >= 6 && over <= 13, over + " over the ground at " + i);
            assertTrue(Math.abs(top(grid, i) - top(grid, i - 1)) <= 1, "step at " + i);
            if (i > 31 && i <= 56 && top(grid, i) == top(grid, i - 1)) level++;
        }
        assertTrue(level >= 5, "level columns on the climb: " + level); // none before: a step in every column
    }

    @Test
    void aBankIsClimbedInALongerWay() {
        // a bank of ten blocks: before, the wall climbed it in ten columns
        byte[][] grid = plan(line(100), (i, j) -> i < 50 ? 63 : 73);
        int steps = 0, together = 0;
        for (int i = 2; i <= 100; i++) {
            int step = top(grid, i) - top(grid, i - 1);
            assertTrue(step >= 0 && step <= 1, "step at " + i);
            if (step == 1 && i > 2 && top(grid, i - 1) > top(grid, i - 2)) together++;
            steps += step;
            assertTrue(top(grid, i) >= (i < 50 ? 62 : 72) + 6, "height at " + i);
        }
        assertEquals(10, steps);
        assertTrue(together <= 6, "steps side by side: " + together);
    }

    @Test
    void theWallFollowsRoughLandWithoutEveryBump() {
        IntBinaryOperator bumps = (i, j) -> 63 + (i / 3) % 2 * 4;
        byte[][] grid = plan(line(90), bumps);
        int turns = 0;
        for (int i = 10; i <= 80; i++) {
            if (top(grid, i) != top(grid, i - 1)) turns++;
            int over = top(grid, i) - bumps.applyAsInt(i, 2);
            assertTrue(over >= 5 && over <= 12, over + " over the ground at " + i);
        }
        assertTrue(turns <= 6, "turns " + turns);
    }

    @Test
    void overAPeakTheWallIsLowerThanNineBlocksButNotAtAGate() {
        IntBinaryOperator peak = (i, j) -> 63 + Math.max(0, 6 - 2 * Math.abs(i - 30));
        byte[][] grid = plan(line(60), peak), gate = line(60);
        assertTrue(top(grid, 30) >= 68 + 6 && top(grid, 30) < 68 + 9, "top " + top(grid, 30));
        gate[30][2] = 3;
        plan(gate, peak);
        assertTrue(top(gate, 30) >= 66 + 9); // the nine full blocks of the column's own search are up to 67
    }

    @Test
    void theMouthOfACaveIsCrossedFromRimToRim() {
        // rims of 63 and 73 with a hole down to 10 between them
        IntBinaryOperator land = (i, j) -> i <= 20 ? 63 : i >= 50 ? 73 : 66;
        byte[][] grid = plan(line(70), (i, j) -> i > 20 && i < 50 ? 10 : land.applyAsInt(i, j), land);
        for (int i = 2; i <= 70; i++) {
            assertTrue(top(grid, i) >= 62 + 6 && top(grid, i) <= 72 + 13, "top at " + i);
            assertTrue(Math.abs(top(grid, i) - top(grid, i - 1)) <= 1, "step at " + i);
        }
    }

    @Test
    void aVillageDownInACaveKeepsItsGround() {
        byte[][] grid = plan(line(20), (i, j) -> 10, (i, j) -> 63);
        assertEquals(9 + 9, top(grid, 10));
    }

    @Test
    void groundRisingBesideTheWallStaysBelowItsTop() {
        byte[][] grid = plan(line(20), (i, j) -> j > 2 ? 70 : 63);
        assertEquals(70 + 5, top(grid, 10));
    }

    @Test
    void aColumnOfUnknownGroundStaysTheModsAndDoesNotPullTheOthers() {
        byte[][] grid = plan(line(20), (i, j) -> i > 10 ? TownWallPlan.UNKNOWN : 63);
        assertEquals(62 + 9, top(grid, 9));
        assertEquals(10, TownWallPlan.top(grid, 15, 2, 1, 10));
    }

    @Test
    void anotherVillagesGridIsNotAnswered() {
        plan(line(5), (i, j) -> 63);
        assertEquals(77, TownWallPlan.top(line(5), 2, 2, 60, 77));
    }

    @Test
    void aColumnBeginsAboveItsOwnGround() {
        byte[][] grid = plan(line(60), (i, j) -> i < 30 ? 63 : 80);
        assertEquals(63, TownWallPlan.start(grid, 10, 2, 70));
        assertEquals(80, TownWallPlan.start(grid, 45, 2, 70)); // above the post's 70: the mod built nothing here
        assertEquals(1, TownWallPlan.floor(grid, 45, 2));
        assertEquals(70, TownWallPlan.start(line(60), 10, 2, 70), "another village's grid is not answered");
    }

    @Test
    void overACaveTheSearchEndsAtTheRims() {
        IntBinaryOperator land = (i, j) -> i <= 20 ? 63 : i >= 50 ? 73 : 66;
        byte[][] grid = plan(line(70), (i, j) -> i > 20 && i < 50 ? 10 : land.applyAsInt(i, j), land);
        for (int i = 22; i < 49; i++) {
            int foot = TownWallPlan.floor(grid, i, 2);
            assertTrue(foot >= 62 && foot <= 72, "foot " + foot + " at " + i);
            assertEquals(foot + 1, TownWallPlan.start(grid, i, 2, 70));
        }
        assertEquals(1, TownWallPlan.floor(grid, 10, 2));
    }
}
