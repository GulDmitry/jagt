package technical.maintainability.analysability;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JobRunOutcomeFitnessTest {

  @Test
  void countsCatchThatLogsInsideBackgroundJob(@TempDir Path dir) throws IOException {
    Path file =
        Files.writeString(
            dir.resolve("TidyJob.java"),
            """
            class TidyJob implements BackgroundJob {
              public JobOutcome run() {
                try {
                  sweep();
                } catch (IOException e) {
                  log.atWarn().setMessage("sweep failed").log();
                }
                return JobOutcome.ran();
              }
            }
            """);

    assertThat(JobRunOutcomeFitness.failures(Stream.of(file)))
        .singleElement()
        .asString()
        .contains("TidyJob.java");
  }

  @Test
  void countsCatchOfJobDeclaringItsInterfacesOnManyLines(@TempDir Path dir) throws IOException {
    Path file =
        Files.writeString(
            dir.resolve("TidyJob.java"),
            """
            class TidyJob<T>
                extends Base<T>
                implements Named, BackgroundJob {
              public JobOutcome run() {
                try {
                  sweep();
                } catch (IOException e) {
                  return JobOutcome.faulted(e.toString());
                }
                return JobOutcome.ran();
              }
            }
            """);

    assertThat(JobRunOutcomeFitness.failures(Stream.of(file))).hasSize(1);
  }

  @Test
  void ignoresCatchThatRethrowsTypedFailure(@TempDir Path dir) throws IOException {
    Path file =
        Files.writeString(
            dir.resolve("TidyJob.java"),
            """
            class TidyJob implements BackgroundJob {
              public JobOutcome run() {
                try {
                  sweep();
                } catch (IOException e) {
                  throw new UncheckedIOException("cannot sweep", e);
                }
                return JobOutcome.ran();
              }
            }
            """);

    assertThat(JobRunOutcomeFitness.failures(Stream.of(file))).isEmpty();
  }

  @Test
  void countsRunThatReturnsNothing(@TempDir Path dir) throws IOException {
    Path file =
        Files.writeString(
            dir.resolve("TidyJob.java"),
            """
            class TidyJob implements BackgroundJob {
              public void run() {
                sweep();
              }
            }
            """);

    assertThat(JobRunOutcomeFitness.failures(Stream.of(file)))
        .singleElement()
        .asString()
        .contains("TidyJob.java");
  }

  @Test
  void countsErrorLoggedByTheJobItself(@TempDir Path dir) throws IOException {
    Path file =
        Files.writeString(
            dir.resolve("TidyJob.java"),
            """
            class TidyJob implements BackgroundJob {
              public JobOutcome run() {
                log.atError().setMessage("sweep failed").log();
                return JobOutcome.ran();
              }
            }
            """);

    assertThat(JobRunOutcomeFitness.failures(Stream.of(file)))
        .singleElement()
        .asString()
        .contains("TidyJob.java");
  }

  @Test
  void countsFaultBookedByTheJobItself(@TempDir Path dir) throws IOException {
    Path file =
        Files.writeString(
            dir.resolve("TidyJob.java"),
            """
            class TidyJob implements BackgroundJob {
              public JobOutcome run() {
                faults.faulted("sweep failed");
                return JobOutcome.ran();
              }
            }
            """);

    assertThat(JobRunOutcomeFitness.failures(Stream.of(file)))
        .singleElement()
        .asString()
        .contains("TidyJob.java");
  }

  @Test
  void ignoresJobReturningItsOutcomes(@TempDir Path dir) throws IOException {
    Path file =
        Files.writeString(
            dir.resolve("TidyJob.java"),
            """
            class TidyJob implements BackgroundJob {
              public JobOutcome run() {
                if (off()) {
                  return JobOutcome.skipped("off");
                }
                return JobOutcome.faulted("sweep failed");
              }
            }
            """);

    assertThat(JobRunOutcomeFitness.failures(Stream.of(file))).isEmpty();
  }

  @Test
  void ignoresCatchInClassThatIsNoBackgroundJob(@TempDir Path dir) throws IOException {
    Path file =
        Files.writeString(
            dir.resolve("TidyReads.java"),
            """
            class TidyReads {
              void run() {
                try {
                  load();
                } catch (IOException e) {
                  log.atError().setMessage("read failed").log();
                }
              }
            }
            """);

    assertThat(JobRunOutcomeFitness.failures(Stream.of(file))).isEmpty();
  }

  @Test
  void ignoresClassMentioningBackgroundJobOutsideItsImplementsClause(@TempDir Path dir)
      throws IOException {
    Path file =
        Files.writeString(
            dir.resolve("Jobs.java"),
            """
            class Jobs {
              void register(BackgroundJob job) {
                try {
                  job.run();
                } catch (IOException e) {
                  log.atWarn().setMessage("run failed").log();
                }
              }
            }
            """);

    assertThat(JobRunOutcomeFitness.failures(Stream.of(file))).isEmpty();
  }
}
