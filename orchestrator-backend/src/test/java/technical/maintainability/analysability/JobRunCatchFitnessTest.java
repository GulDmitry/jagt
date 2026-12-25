package technical.maintainability.analysability;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JobRunCatchFitnessTest {

  @Test
  void countsCatchThatLogsInsideBackgroundJob(@TempDir Path dir) throws IOException {
    Path file =
        Files.writeString(
            dir.resolve("TidyJob.java"),
            """
            class TidyJob implements BackgroundJob {
              public void run() {
                try {
                  sweep();
                } catch (IOException e) {
                  log.atWarn().setMessage("sweep failed").log();
                }
              }
            }
            """);

    assertThat(JobRunCatchFitness.failures(Stream.of(file)))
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
              public void run() {
                try {
                  sweep();
                } catch (IOException e) {
                  faults.faulted(e.toString());
                }
              }
            }
            """);

    assertThat(JobRunCatchFitness.failures(Stream.of(file))).hasSize(1);
  }

  @Test
  void ignoresCatchThatRethrowsTypedFailure(@TempDir Path dir) throws IOException {
    Path file =
        Files.writeString(
            dir.resolve("TidyJob.java"),
            """
            class TidyJob implements BackgroundJob {
              public void run() {
                try {
                  sweep();
                } catch (IOException e) {
                  throw new UncheckedIOException("cannot sweep", e);
                }
              }
            }
            """);

    assertThat(JobRunCatchFitness.failures(Stream.of(file))).isEmpty();
  }

  @Test
  void ignoresCatchInClassThatIsNoBackgroundJob(@TempDir Path dir) throws IOException {
    Path file =
        Files.writeString(
            dir.resolve("TidyReads.java"),
            """
            class TidyReads {
              String read() {
                try {
                  return load();
                } catch (IOException e) {
                  log.atWarn().setMessage("read failed").log();
                  return "";
                }
              }
            }
            """);

    assertThat(JobRunCatchFitness.failures(Stream.of(file))).isEmpty();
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

    assertThat(JobRunCatchFitness.failures(Stream.of(file))).isEmpty();
  }
}
