package com.example.naim.study;

import com.example.naim.study.service.Sm2Scheduler;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class Sm2SchedulerTest {

    @Test
    void failedRecallResetsRepetitionsAndInterval() {
        Sm2Scheduler.ScheduleResult res = Sm2Scheduler.computeNext(2.5, 6, 3, 1);
        assertEquals(0, res.repetitions());
        assertEquals(1, res.intervalDays());
        assertTrue(res.easeFactor() >= 1.3);
    }

    @Test
    void goodRecallAdvancesIntervalAndRepetitions() {
        Sm2Scheduler.ScheduleResult first = Sm2Scheduler.computeNext(2.5, 1, 0, 4);
        assertEquals(1, first.repetitions());
        assertEquals(1, first.intervalDays());

        Sm2Scheduler.ScheduleResult second = Sm2Scheduler.computeNext(first.easeFactor(), first.intervalDays(), first.repetitions(), 5);
        assertEquals(2, second.repetitions());
        assertEquals(6, second.intervalDays());
    }
}
