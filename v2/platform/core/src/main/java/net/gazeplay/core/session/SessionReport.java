package net.gazeplay.core.session;

import javafx.application.Platform;
import net.gazeplay.core.stats.CsvReport;
import net.gazeplay.core.stats.StatsService;
import net.gazeplay.sdk.GameDescriptor;
import net.gazeplay.sdk.Report;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * {@link Report} of a game session (ADR-0015): written by the profile's {@link StatsService} next to the
 * statistics, not written at all when the profile records none ({@code STATS_RECORDING = none}), or, in tests
 * without statistics, kept in memory ({@link #reports()}).
 */
final class SessionReport implements Report {

    private static final Logger log = LoggerFactory.getLogger(SessionReport.class);

    private final GameDescriptor descriptor;
    private final BooleanSupplier open;
    private StatsService statistics;
    private boolean recorded = true;
    /** Without statistics (tests): the CSV texts written. */
    private final List<String> memory = new CopyOnWriteArrayList<>();

    SessionReport(GameDescriptor descriptor, BooleanSupplier open) {
        this.descriptor = descriptor;
        this.open = open;
    }

    /** Where reports go: {@code statistics}, or nowhere when {@code recorded} is false. */
    void recordIn(StatsService statistics, boolean recorded) {
        this.statistics = Objects.requireNonNull(statistics, "statistics");
        this.recorded = recorded;
    }

    @Override
    @SuppressWarnings("FutureReturnValueIgnored") // the outcome is handed over in the callback
    public void save(List<List<String>> rows, Consumer<Outcome> onDone) {
        Objects.requireNonNull(onDone, "onDone");
        String csv = CsvReport.format(rows);
        if (!recorded) {
            log.info("Report of {} not written: the profile records no statistics", descriptor.id());
            deliver(Outcome.NOT_RECORDED, onDone);
        } else if (statistics == null) {
            memory.add(csv);
            deliver(Outcome.SAVED, onDone);
        } else {
            statistics.saveReport(descriptor.legacyName(), descriptor.id(), OffsetDateTime.now(ZoneId.systemDefault()),
                csv).whenComplete((path, failure) -> deliver(failure == null ? Outcome.SAVED : Outcome.FAILED, onDone));
        }
    }

    /** The reports kept in memory (no statistics: tests). */
    List<String> reports() {
        return List.copyOf(memory);
    }

    private void deliver(Outcome outcome, Consumer<Outcome> onDone) {
        Platform.runLater(() -> {
            if (open.getAsBoolean()) {
                try {
                    onDone.accept(outcome);
                } catch (RuntimeException e) {
                    log.error("Error in the game while receiving the outcome of its report", e);
                }
            }
        });
    }
}
