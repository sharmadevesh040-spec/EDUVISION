package com.eduvision.util;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * Reusable best-score leaderboard over an arbitrary {@link Comparable} score type.
 *
 * <p>Only each competitor's best score is kept. Ranking is score-descending; equal scores share a
 * rank (competition ranking, e.g. 1, 1, 3) and are ordered deterministically by competitor id.
 * The ordering is produced through a priority queue so a caller never has to sort externally.
 *
 * @param <T> score type; larger values rank higher
 */
public final class Leaderboard<T extends Comparable<T>> {

    private final Map<Long, T> bestByCompetitor = new HashMap<>();

    /** Insert a score; keeps it only when it beats the competitor's current best. */
    public void add(Long competitorId, T score) {
        if (competitorId == null || score == null) {
            return;
        }
        bestByCompetitor.merge(competitorId, score,
                (current, candidate) -> candidate.compareTo(current) > 0 ? candidate : current);
    }

    /** @return competitors ordered by best score, with competition ranks and deterministic ties. */
    public List<Standing<T>> ranking() {
        PriorityQueue<Map.Entry<Long, T>> queue = new PriorityQueue<>((left, right) -> {
            int byScore = right.getValue().compareTo(left.getValue());
            return byScore != 0 ? byScore : Long.compare(left.getKey(), right.getKey());
        });
        queue.addAll(bestByCompetitor.entrySet());

        List<Standing<T>> ordered = new ArrayList<>(queue.size());
        T previousScore = null;
        int previousRank = 0;
        int position = 0;
        while (!queue.isEmpty()) {
            Map.Entry<Long, T> next = queue.poll();
            position++;
            if (previousScore == null || next.getValue().compareTo(previousScore) != 0) {
                previousRank = position;
                previousScore = next.getValue();
            }
            ordered.add(new Standing<>(previousRank, next.getKey(), next.getValue()));
        }
        return ordered;
    }

    public int size() {
        return bestByCompetitor.size();
    }

    public void clear() {
        bestByCompetitor.clear();
    }

    public record Standing<T extends Comparable<T>>(int rank, Long competitorId, T score) {
    }
}
