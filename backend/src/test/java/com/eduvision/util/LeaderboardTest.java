package com.eduvision.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

/** Ordering, best-score retention and tie handling for the generic leaderboard. */
class LeaderboardTest {

    @Test
    void ranksByBestScoreDescending() {
        Leaderboard<Integer> leaderboard = new Leaderboard<>();
        leaderboard.add(1L, 80);
        leaderboard.add(2L, 95);
        leaderboard.add(3L, 70);
        leaderboard.add(2L, 90); // lower than 95, ignored

        List<Leaderboard.Standing<Integer>> rows = leaderboard.ranking();

        assertEquals(List.of(2L, 1L, 3L), rows.stream().map(Leaderboard.Standing::competitorId).toList());
        assertEquals(Integer.valueOf(95), rows.get(0).score());
        assertEquals(Integer.valueOf(80), rows.get(1).score());
        assertEquals(1, rows.get(0).rank());
        assertEquals(2, rows.get(1).rank());
        assertEquals(3, rows.get(2).rank());
    }

    @Test
    void equalScoresShareRankAndAreOrderedByCompetitorId() {
        Leaderboard<Integer> leaderboard = new Leaderboard<>();
        leaderboard.add(5L, 90);
        leaderboard.add(4L, 90);
        leaderboard.add(9L, 70);
        leaderboard.add(7L, 100);

        List<Leaderboard.Standing<Integer>> rows = leaderboard.ranking();

        assertEquals(List.of(7L, 4L, 5L, 9L),
                rows.stream().map(Leaderboard.Standing::competitorId).toList());
        assertEquals(List.of(1, 2, 2, 4), rows.stream().map(Leaderboard.Standing::rank).toList());
    }

    @Test
    void supportsOtherComparableScoreTypesAndEmptyBoard() {
        Leaderboard<String> strings = new Leaderboard<>();
        assertTrue(strings.ranking().isEmpty());

        strings.add(1L, "bronze");
        strings.add(2L, "gold");
        strings.add(3L, "silver");
        // Natural String ordering: silver > gold > bronze.
        assertEquals(List.of(3L, 2L, 1L),
                strings.ranking().stream().map(Leaderboard.Standing::competitorId).toList());
    }

    @Test
    void clearEmptiesTheBoard() {
        Leaderboard<Integer> leaderboard = new Leaderboard<>();
        leaderboard.add(1L, 50);
        leaderboard.clear();
        assertEquals(0, leaderboard.size());
        assertTrue(leaderboard.ranking().isEmpty());
    }
}
