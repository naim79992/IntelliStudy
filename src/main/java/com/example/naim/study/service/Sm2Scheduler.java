package com.example.naim.study.service;

import java.time.LocalDateTime;

public final class Sm2Scheduler {

    public record ScheduleResult(double easeFactor, int intervalDays, int repetitions, LocalDateTime nextReviewAt) {}

    private Sm2Scheduler() {}

    public static ScheduleResult computeNext(double currentEase, int currentInterval, int currentReps, int quality) {
        int q = Math.max(0, Math.min(5, quality));
        int nextReps;
        int nextInterval;

        if (q < 3) {
            nextReps = 0;
            nextInterval = 1;
        } else {
            nextReps = currentReps + 1;
            if (nextReps == 1) {
                nextInterval = 1;
            } else if (nextReps == 2) {
                nextInterval = 6;
            } else {
                nextInterval = (int) Math.round(currentInterval * currentEase);
            }
        }

        double nextEase = currentEase + (0.1 - (5 - q) * (0.08 + (5 - q) * 0.02));
        nextEase = Math.max(1.3, nextEase);

        return new ScheduleResult(nextEase, nextInterval, nextReps, LocalDateTime.now().plusDays(nextInterval));
    }
}
