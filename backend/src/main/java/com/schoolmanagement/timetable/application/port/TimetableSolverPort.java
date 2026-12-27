package com.schoolmanagement.timetable.application.port;

import java.time.Duration;
import java.util.UUID;
import java.util.function.Consumer;

/** Runs timetable optimisation in the background (implemented with Timefold Solver). */
public interface TimetableSolverPort {

    /**
     * Starts solving and returns immediately. {@code onBestScore} receives every improvement; {@code onFinished}
     * receives the best result when the time limit is reached or the job is stopped; {@code onError} on failure.
     */
    void solve(UUID jobId, TimetableProblem problem, Duration timeLimit, Consumer<String> onBestScore,
               Consumer<TimetableProblem.Result> onFinished, Consumer<Throwable> onError);

    /** Stops early; the best result so far is still delivered to {@code onFinished}. */
    void stop(UUID jobId);
}
