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

class ScanEngineSourcesTest {

  private final ScanEngine engine = new ScanEngine();

  @Test
  void readsOnlySourceRootsWithinOneModuleOfTheRoot(@TempDir Path root) throws IOException {
    Files.createDirectories(root.resolve("mod/src/main/java"));
    Files.createDirectories(root.resolve("mod/inner/src/main/java"));
    Files.writeString(root.resolve("mod/src/main/java/A.java"), "class A {}\n");
    Files.writeString(root.resolve("mod/inner/src/main/java/B.java"), "class B {}\n");

    Measurement found =
        engine.measure(
            new TestFitnessFunctionBuilder().select("set", "main").build(),
            new Project(root, "", List.of("all"), Map.of(), Map.of()));

    assertThat(found.items()).containsExactly("mod/src/main/java/A.java");
  }

  @Test
  void unitesTheFilesOfEveryGlobOfOneList(@TempDir Path root) throws IOException {
    Files.writeString(root.resolve("a.md"), "");
    Files.writeString(root.resolve("b.txt"), "");
    Files.writeString(root.resolve("c.md"), "");

    Measurement found =
        engine.measure(
            new TestFitnessFunctionBuilder()
                .select("glob", "*.txt,c.md")
                .select("per", "name")
                .build(),
            new Project(root, "", List.of("all"), Map.of(), Map.of()));

    assertThat(found.items()).containsExactly("b.txt", "c.md");
  }

  @Test
  void findsOneLiteralPathOutsideTheRootWithoutWalkingItsParent(@TempDir Path outer)
      throws IOException {
    Files.createDirectories(outer.resolve("inner"));
    Files.writeString(outer.resolve("AGENTS.md"), "");

    Measurement found =
        engine.measure(
            new TestFitnessFunctionBuilder().select("glob", "../AGENTS.md").build(),
            new Project(outer.resolve("inner"), "", List.of("all"), Map.of(), Map.of()));

    assertThat(found.items()).containsExactly("../AGENTS.md");
  }
}
