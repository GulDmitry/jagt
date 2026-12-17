package fitness.scan;

import static org.assertj.core.api.Assertions.assertThat;

import fitness.core.Measurement;
import fitness.core.Project;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ScanEngineSizedTest {

  private final ScanEngine engine = new ScanEngine();

  @Test
  void reportsTheLongestFileAndListsOnlyTheFilesOverTheLimit(@TempDir Path root)
      throws IOException {
    Files.writeString(root.resolve("a.md"), "1\n2\n3\n");
    Files.writeString(root.resolve("b.md"), "1\n");

    Measurement found =
        engine.measure(
            new TestFitnessFunctionBuilder()
                .select("glob", "*.md")
                .select("per", "file")
                .select("measure", "lines")
                .limit(2)
                .build(),
            new Project(root, "", List.of("all"), Map.of()));

    assertThat(found.value()).isEqualTo(3);
    assertThat(found.items()).containsExactly("3 a.md");
  }

  @Test
  void aFileOverTheLimitAndNotExceptedIsNamedWithItsCount(@TempDir Path root) throws IOException {
    Files.writeString(root.resolve("Big.java"), "1\n2\n3\n");
    Files.writeString(root.resolve("Excepted.java"), "1\n2\n3\n4\n");
    Files.writeString(root.resolve("Small.java"), "1\n");

    Measurement found =
        engine.measure(
            new TestFitnessFunctionBuilder()
                .select("glob", "*.java")
                .select("except", "Excepted.java")
                .select("per", "file")
                .select("measure", "lines")
                .limit(2)
                .build(),
            new Project(root, "", List.of("all"), Map.of()));

    assertThat(found.value()).isEqualTo(3);
    assertThat(found.items()).containsExactly("3 Big.java");
  }

  @Test
  void anExceptedFileUnderTheFloorIsNamedAsStale(@TempDir Path root) throws IOException {
    Files.writeString(root.resolve("Shrunk.java"), "1\n2\n");
    Files.writeString(root.resolve("Still.java"), "1\n2\n3\n");

    Measurement found =
        engine.measure(
            new TestFitnessFunctionBuilder()
                .select("glob", "*.java")
                .select("per", "file")
                .select("measure", "lines")
                .floor(3)
                .build(),
            new Project(root, "", List.of("all"), Map.of()));

    assertThat(found.value()).isEqualTo(2);
    assertThat(found.items()).containsExactly("2 Shrunk.java");
  }

  @Test
  void aSizeRowMatchingNoFileFails(@TempDir Path root) {
    Measurement found =
        engine.measure(
            new TestFitnessFunctionBuilder()
                .limit(2)
                .select("measure", "lines")
                .select("per", "file")
                .select("glob", "*.md")
                .build(),
            new Project(root, "", List.of("all"), Map.of()));

    assertThat(found.value()).isEqualTo(3);
    assertThat(found.items()).containsExactly("matches no file: *.md");
  }

  @Test
  void aZeroRowCheckingTheTextOfNoFileFails(@TempDir Path root) {
    Measurement found =
        engine.measure(
            new TestFitnessFunctionBuilder()
                .select("glob", "*.md")
                .select("per", "line")
                .select("regex", "word")
                .build(),
            new Project(root, "", List.of("all"), Map.of()));

    assertThat(found.items()).containsExactly("matches no file: *.md");
  }

  @Test
  void aZeroRowListingFilesMatchingNoneStillPasses(@TempDir Path root) {
    Measurement found =
        engine.measure(
            new TestFitnessFunctionBuilder().select("glob", "*.tmp").select("per", "name").build(),
            new Project(root, "", List.of("all"), Map.of()));

    assertThat(found.items()).isEmpty();
  }
}
