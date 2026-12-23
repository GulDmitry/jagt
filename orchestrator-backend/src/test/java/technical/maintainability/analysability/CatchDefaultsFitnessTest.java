package technical.maintainability.analysability;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CatchDefaultsFitnessTest {

  @ParameterizedTest
  @ValueSource(
      strings = {
        "null",
        "false",
        "true",
        "0",
        "-1L",
        "\"\"",
        "List.of()",
        "Map.of()",
        "Optional.empty()",
        "new ArrayList<>()"
      })
  void countsCatchWhoseFirstStatementReturnsDefault(String value, @TempDir Path dir)
      throws IOException {
    Path file =
        Files.writeString(
            dir.resolve("Reader.java"),
            "class Reader { Object read() { try { return load(); }"
                + " catch (IOException e) { return "
                + value
                + "; } } }");

    assertThat(CatchDefaultsFitness.failures(Stream.of(file)))
        .singleElement()
        .asString()
        .contains("Reader.java");
  }

  @Test
  void ignoresCatchThatLogsBeforeItReturns(@TempDir Path dir) throws IOException {
    Path file =
        Files.writeString(
            dir.resolve("Reader.java"),
            """
            class Reader {
              Object read() {
                try {
                  return load();
                } catch (IOException e) {
                  log.warn("read failed");
                  return null;
                }
              }
            }
            """);

    assertThat(CatchDefaultsFitness.failures(Stream.of(file))).isEmpty();
  }

  @Test
  void ignoresCatchReturningTheCauseInsideTheResult(@TempDir Path dir) throws IOException {
    Path file =
        Files.writeString(
            dir.resolve("Reader.java"),
            """
            class Reader {
              Reading read() {
                try {
                  return load();
                } catch (IOException e) {
                  return new Reading.Unread(e.getMessage());
                }
              }
            }
            """);

    assertThat(CatchDefaultsFitness.failures(Stream.of(file))).isEmpty();
  }

  @Test
  void countsEachDefaultingCatchOnItsOwnLine(@TempDir Path dir) throws IOException {
    Path file =
        Files.writeString(
            dir.resolve("Reader.java"),
            """
            class Reader {
              boolean a() {
                try { return x(); } catch (IOException e) {
                  return false;
                }
              }
              boolean b() {
                try { return y(); } catch (IOException e) {
                  return false;
                }
              }
            }
            """);

    assertThat(CatchDefaultsFitness.failures(Stream.of(file))).hasSize(2).doesNotHaveDuplicates();
  }
}
