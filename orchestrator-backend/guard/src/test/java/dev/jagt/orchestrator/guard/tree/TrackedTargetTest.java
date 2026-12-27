package dev.jagt.orchestrator.guard.tree;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TrackedTargetTest {

  @Tag("scenario:guards/a-new-file-beside-tracked-files")
  @Tag("scenario:guards/a-write-that-leaves-the-tracked-tree")
  @ParameterizedTest(name = "{0}: writing {1} lands in the tracked tree: {2}")
  @CsvSource(
      delimiterString = " ⇒ ",
      textBlock =
          """
          tracked-file ⇒ docs/a.md ⇒ true
          new-file-beside-tracked ⇒ docs/new.md ⇒ true
          new-file-in-new-subfolders ⇒ docs/deep/er/new.md ⇒ true
          spelling-with-dots ⇒ docs/../docs/new.md ⇒ true
          tracked-at-root ⇒ top.md ⇒ true
          tracked-at-root-with-dots ⇒ docs/../top.md ⇒ true
          git-ignored ⇒ docs/ignored.md ⇒ false
          repository-root ⇒ scratch.txt ⇒ false
          dots-to-the-root ⇒ docs/../scratch.txt ⇒ false
          folder-without-tracked-files ⇒ fresh/new.md ⇒ false
          existing-folder-without-tracked-files ⇒ empty/new.md ⇒ false
          outside-the-repository ⇒ ../outside.txt ⇒ false
          existing-folder ⇒ docs ⇒ false
          git-directory ⇒ .git/hooks/new ⇒ false
          device ⇒ /dev/null ⇒ false
          option ⇒ -f ⇒ false
          """)
  void writeLandsInTheTrackedTree(String fix, String path, boolean expected, @TempDir Path tmp)
      throws IOException, InterruptedException {
    Path repository = Files.createDirectories(tmp.resolve("repository"));
    Files.createDirectories(repository.resolve("docs"));
    Files.createDirectories(repository.resolve("empty"));
    Files.writeString(repository.resolve("docs/a.md"), "a");
    Files.writeString(repository.resolve("top.md"), "t");
    Files.writeString(repository.resolve(".gitignore"), "docs/ignored.md\n");
    new ProcessBuilder("git", "init", "-q", repository.toString()).start().waitFor();
    new ProcessBuilder("git", "-C", repository.toString(), "add", "docs/a.md", "top.md")
        .start()
        .waitFor();

    boolean landed = new TrackedTarget(repository, new GitTracked(repository)).test(path);

    assertThat(landed).isEqualTo(expected);
  }
}
