package net.gazeplay.games.rushhour.logic;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Breadth-first search of a shortest solution of a level with the rules of {@link Garage} (one cell per move): the
 * test that each v1 level can be won, and the moves played by the smoke test.
 */
public final class Solver {

    /** A push of {@code car} one cell in {@code way} (-1 or +1). */
    public record Push(int car, int way) {
    }

    /** Positions beyond this column are useless (a car out of the garage only moves away). */
    private static final int MAX_COLUMN = Garage.WIDTH + 6;

    private Solver() {
    }

    /** A shortest list of pushes freeing the taxi, the last one freeing it; empty if there is none. */
    public static Optional<List<Push>> solve(Level level) {
        State start = State.of(level);
        Map<State, State> parents = new HashMap<>();
        Map<State, Push> pushes = new HashMap<>();
        parents.put(start, start);
        Deque<State> queue = new ArrayDeque<>(List.of(start));
        while (!queue.isEmpty()) {
            State state = queue.poll();
            Level current = state.level(level);
            for (int car = 0; car < current.cars().size(); car++) {
                for (int way : new int[] {-1, 1}) {
                    Garage garage = new Garage(current);
                    Garage.Move move = garage.move(car, way);
                    if (move.taxiFreed()) {
                        List<Push> path = new ArrayList<>();
                        path.add(new Push(car, way));
                        for (State s = state; !s.equals(start); s = parents.get(s)) {
                            path.add(pushes.get(s));
                        }
                        Collections.reverse(path);
                        return Optional.of(path);
                    }
                    if (move.moved() && garage.column(car) <= MAX_COLUMN) {
                        State next = State.of(garage);
                        if (!parents.containsKey(next)) {
                            parents.put(next, state);
                            pushes.put(next, new Push(car, way));
                            queue.add(next);
                        }
                    }
                }
            }
        }
        return Optional.empty();
    }

    /** Columns then rows of every car. */
    private record State(List<Integer> positions) {

        static State of(Level level) {
            List<Integer> positions = new ArrayList<>();
            level.cars().forEach(car -> positions.add(car.x()));
            level.cars().forEach(car -> positions.add(car.y()));
            return new State(List.copyOf(positions));
        }

        static State of(Garage garage) {
            List<Integer> positions = new ArrayList<>();
            for (int car = 0; car < garage.carCount(); car++) {
                positions.add(garage.column(car));
            }
            for (int car = 0; car < garage.carCount(); car++) {
                positions.add(garage.row(car));
            }
            return new State(List.copyOf(positions));
        }

        Level level(Level template) {
            int count = template.cars().size();
            List<CarSpec> cars = new ArrayList<>();
            for (int car = 0; car < count; car++) {
                CarSpec spec = template.cars().get(car);
                cars.add(new CarSpec(positions.get(car), positions.get(count + car), spec.width(), spec.height(),
                    spec.horizontal()));
            }
            return new Level(cars);
        }
    }
}
