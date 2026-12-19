package technical.maintainability.modularity;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RepositoryStateLiteralsFitnessTest {

  @Test
  void failsNamingTheFile_whenLiteralNamesRepositoryCommit(@TempDir Path dir) throws IOException {
    String head =
        new String(
                new ProcessBuilder("git", "-C", "..", "rev-parse", "HEAD")
                    .start()
                    .getInputStream()
                    .readAllBytes(),
                UTF_8)
            .strip();
    Path holder =
        Files.writeString(
            dir.resolve("Holder.java"), "class Holder { String head = \"" + head + "\"; }");

    assertThat(RepositoryStateLiteralsFitness.failures(Stream.of(holder)))
        .singleElement()
        .asString()
        .contains("Holder.java")
        .contains(head);
  }

  @Test
  void passes_whenLiteralIsInventedHash(@TempDir Path dir) throws IOException {
    Path fixture =
        Files.writeString(
            dir.resolve("Fixture.java"), "class Fixture { String hash = \"0123456789abcdef\"; }");

    assertThat(RepositoryStateLiteralsFitness.failures(Stream.of(fixture))).isEmpty();
  }
}
