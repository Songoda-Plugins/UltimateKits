package com.songoda.ultimatekits.startup;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

class ImportRunnerTest {

    private final List<LogRecord> logged = new ArrayList<>();
    private final Logger log = recordingLogger();

    @Test
    void onlyTheFirstApplicableImporterRuns() {
        Recording skipped = new Recording(false);
        Recording first = new Recording(true);
        Recording second = new Recording(true);

        new ImportRunner(List.of(skipped, first, second), log).runAll();

        assertThat(skipped.ran).isFalse();
        assertThat(first.ran).isTrue();
        assertThat(second.ran).isFalse();
    }

    @Test
    void anImporterThatThrowsIsLoggedAndDoesNotPropagate() {
        KitImporter broken = new KitImporter() {
            @Override
            public boolean applies() {
                return true;
            }

            @Override
            public void run() {
                throw new IllegalStateException("no");
            }
        };

        assertThatCode(() -> new ImportRunner(List.of(broken), log).runAll()).doesNotThrowAnyException();
        assertThat(logged).extracting(LogRecord::getLevel).containsExactly(Level.WARNING);
    }

    @Test
    void anImporterThatCannotDecideIsSkippedSoALaterOneStillRuns() {
        KitImporter broken = new KitImporter() {
            @Override
            public boolean applies() {
                throw new IllegalStateException("no");
            }

            @Override
            public void run() {
                throw new AssertionError("must not run");
            }
        };
        Recording fallback = new Recording(true);

        new ImportRunner(List.of(broken, fallback), log).runAll();

        assertThat(fallback.ran).isTrue();
        assertThat(logged).hasSize(1);
    }

    @Test
    void anImporterThatFailedIsNotFollowedByTheNextOne() {
        KitImporter broken = new KitImporter() {
            @Override
            public boolean applies() {
                return true;
            }

            @Override
            public void run() {
                throw new IllegalStateException("half way through");
            }
        };
        Recording fallback = new Recording(true);

        new ImportRunner(List.of(broken, fallback), log).runAll();

        assertThat(fallback.ran).isFalse();
    }

    private Logger recordingLogger() {
        Logger logger = Logger.getLogger(ImportRunnerTest.class.getName() + System.nanoTime());
        logger.setUseParentHandlers(false);
        logger.addHandler(new Handler() {
            @Override
            public void publish(LogRecord record) {
                logged.add(record);
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        });
        return logger;
    }

    private static final class Recording implements KitImporter {

        private final boolean applies;
        private boolean ran;

        private Recording(boolean applies) {
            this.applies = applies;
        }

        @Override
        public boolean applies() {
            return applies;
        }

        @Override
        public void run() {
            ran = true;
        }
    }
}
