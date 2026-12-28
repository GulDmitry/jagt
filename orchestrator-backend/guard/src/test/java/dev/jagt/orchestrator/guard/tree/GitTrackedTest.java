package dev.jagt.orchestrator.guard.tree;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class GitTrackedTest {

  @Tag("scenario:guards/a-new-file-beside-tracked-files")
  @ParameterizedTest(name = "folder {0} holds a tracked file: {1}")
  @CsvSource(
      delimiterString = " ⇒ ",
      textBlock =
          """
          docs ⇒ true
          docs/deep ⇒ true
          empty ⇒ false
          """)
  void folderHoldsTrackedFileAtAnyDepthBelowIt(String folder, boolean expected, @TempDir Path tmp)
      throws IOException, InterruptedException {
    Path repository = Files.createDirectories(tmp.resolve("repository"));
    Files.createDirectories(repository.resolve("docs/deep"));
    Files.createDirectories(repository.resolve("empty"));
    Files.writeString(repository.resolve("docs/deep/a.md"), "a");
    new ProcessBuilder("git", "init", "-q", repository.toString()).start().waitFor();
    new ProcessBuilder("git", "-C", repository.toString(), "add", "docs/deep/a.md")
        .start()
        .waitFor();

    boolean holds = new GitTracked(repository).holdsTracked(repository.resolve(folder));

    assertThat(holds).isEqualTo(expected);
  }

  @Tag("scenario:guards/a-write-that-leaves-the-tracked-tree")
  @ParameterizedTest(name = "folder {0} lies below the root at: {1}")
  @CsvSource(
      delimiterString = " ⇒ ",
      textBlock =
          """
          . ⇒ ''
          docs/deep ⇒ docs/deep/
          """)
  void folderLiesBelowTheRootAtItsPrefix(String folder, String expected, @TempDir Path tmp)
      throws IOException, InterruptedException {
    Path repository = Files.createDirectories(tmp.resolve("repository"));
    Files.createDirectories(repository.resolve("docs/deep"));
    new ProcessBuilder("git", "init", "-q", repository.toString()).start().waitFor();

    String prefix = new GitTracked(repository).prefix(repository.resolve(folder)).orElseThrow();

    assertThat(prefix).isEqualTo(expected);
  }

  @Tag("scenario:guards/a-write-that-leaves-the-tracked-tree")
  @Test
  void folderOutsideAnyRepositoryHasNoPrefix(@TempDir Path tmp) {
    assertThat(new GitTracked(tmp).prefix(tmp)).isEmpty();
  }
}
