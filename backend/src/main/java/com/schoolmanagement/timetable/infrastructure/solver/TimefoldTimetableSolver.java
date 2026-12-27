package com.schoolmanagement.timetable.infrastructure.solver;

import ai.timefold.solver.core.api.score.HardMediumSoftScore;
import ai.timefold.solver.core.api.solver.SolverConfigOverride;
import ai.timefold.solver.core.api.solver.SolverManager;
import ai.timefold.solver.core.config.solver.SolverConfig;
import ai.timefold.solver.core.config.solver.termination.TerminationConfig;
import com.schoolmanagement.timetable.application.port.TimetableProblem;
import com.schoolmanagement.timetable.application.port.TimetableSolverPort;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/** Timefold Solver adapter: maps the plain problem to the planning model and back. */
@Component
class TimefoldTimetableSolver implements TimetableSolverPort {

    private final SolverManager<TimetableSolution> solverManager;

    TimefoldTimetableSolver() {
        SolverConfig config = new SolverConfig()
                .withSolutionClass(TimetableSolution.class)
                .withEntityClasses(Lesson.class)
                .withConstraintProviderClass(TimetableConstraints.class)
                .withTerminationSpentLimit(Duration.ofSeconds(30));
        this.solverManager = SolverManager.create(config);
    }

    @Override
    public void solve(UUID jobId, TimetableProblem problem, Duration timeLimit, Consumer<String> onBestScore,
                      Consumer<TimetableProblem.Result> onFinished, Consumer<Throwable> onError) {
        TimetableSolution solution = toSolution(problem);
        solverManager.solveBuilder()
                .withProblemId(jobId)
                .withProblem(solution)
                .withConfigOverride(new SolverConfigOverride().withTerminationConfig(new TerminationConfig()
                        .withSpentLimit(timeLimit)
                        .withBestScoreLimit("0hard/0medium/0soft")))
                .withBestSolutionEventConsumer(event -> onBestScore.accept(String.valueOf(event.solution().getScore())))
                .withFinalBestSolutionEventConsumer(event -> onFinished.accept(toResult(event.solution())))
                .withExceptionHandler((id, error) -> onError.accept(error))
                .run();
    }

    @Override
    public void stop(UUID jobId) {
        solverManager.terminateEarly(jobId);
    }

    @PreDestroy
    void close() {
        solverManager.close();
    }

    static TimetableSolution toSolution(TimetableProblem problem) {
        List<Timeslot> timeslots = problem.slots().stream()
                .sorted(Comparator.comparingInt(TimetableProblem.Slot::dayOfWeek).thenComparing(TimetableProblem.Slot::start))
                .map(s -> new Timeslot(s.periodSet(), s.dayOfWeek(), s.periodId(), s.nextPeriodId(), s.start(), s.end(),
                        s.doubleEnd()))
                .toList();
        Map<String, List<Room>> roomsByType = new HashMap<>();
        List<Room> rooms = new ArrayList<>();
        rooms.add(Room.NONE);
        for (TimetableProblem.RoomSpec spec : problem.rooms()) {
            Room room = Room.of(spec.roomId(), spec.roomType());
            rooms.add(room);
            roomsByType.computeIfAbsent(spec.roomType(), k -> new ArrayList<>()).add(room);
        }
        Map<String, List<Timeslot>> singles = new HashMap<>();
        Map<String, List<Timeslot>> doubles = new HashMap<>();
        for (Timeslot slot : timeslots) {
            singles.computeIfAbsent(slot.getPeriodSet(), k -> new ArrayList<>()).add(slot);
            if (slot.allowsDouble()) {
                doubles.computeIfAbsent(slot.getPeriodSet(), k -> new ArrayList<>()).add(slot);
            }
        }
        List<Lesson> lessons = problem.lessons().stream().map(spec -> {
            List<Timeslot> possible = (spec.length() == 2 ? doubles : singles).getOrDefault(spec.periodSet(), List.of());
            List<Room> possibleRooms = spec.roomType() == null ? List.of(Room.NONE)
                    : roomsByType.getOrDefault(spec.roomType(), List.of(Room.NONE));
            return new Lesson(spec.id(), spec.classSubjectId(), spec.classId(), spec.subjectId(), spec.teacherId(),
                    spec.length(), spec.heavy(), possible, possibleRooms);
        }).toList();
        List<TeacherLimit> limits = problem.teacherLimits().entrySet().stream()
                .map(e -> new TeacherLimit(e.getKey(), e.getValue())).toList();
        List<RoomBlock> blocks = problem.roomBlocks().stream().map(b -> new RoomBlock(b.roomId(), b.dayOfWeek(),
                b.start().toSecondOfDay() / 60, b.end().toSecondOfDay() / 60)).toList();
        return new TimetableSolution(timeslots, rooms, limits, blocks, lessons);
    }

    static TimetableProblem.Result toResult(TimetableSolution solution) {
        List<TimetableProblem.Placement> placements = solution.getLessons().stream().filter(Lesson::isAssigned)
                .map(l -> new TimetableProblem.Placement(l.getId(), l.getDay(), l.getTimeslot().getPeriodId(),
                        l.getLength() == 2 ? l.getTimeslot().getNextPeriodId() : null, l.getRoomId()))
                .toList();
        HardMediumSoftScore score = solution.getScore();
        return new TimetableProblem.Result(placements, score == null ? null : score.toString(),
                score != null && score.hardScore() == 0);
    }
}
