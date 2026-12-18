package dev.jagt.gradle.testsfor;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RepoTest {

  @Test
  void listsTheDirectoryOnceWhenItIsRequestedRepeatedly(@TempDir Path top) throws Exception {
    Files.createDirectories(top.resolve("t"));
    Files.writeString(top.resolve("t/AFooTest.java"), "x");
    new ProcessBuilder("git", "-C", top.toString(), "init", "-q").start().waitFor();
    Repo repo = Repo.around(top);
    repo.filesIn(List.of("t"));
    Files.writeString(top.resolve("t/BarTest.java"), "x");

    List<String> files = repo.filesIn(List.of("t"));

    assertThat(files).containsExactly("t/AFooTest.java");
  }

  @Test
  void findsEveryFileHoldingTheWordWhenSeveralFilesHoldIt(@TempDir Path top) throws Exception {
    Files.createDirectories(top.resolve("t"));
    Files.writeString(top.resolve("t/AFooTest.java"), "Foo f;");
    Files.writeString(top.resolve("t/BFooTest.java"), "Foo f;");
    Files.writeString(top.resolve("t/CFoobarTest.java"), "Foobar f;");
    new ProcessBuilder("git", "-C", top.toString(), "init", "-q").start().waitFor();
    Repo repo = Repo.around(top);

    List<String> files = repo.filesWithWord("Foo", List.of("t"));

    assertThat(files).containsExactly("t/AFooTest.java", "t/BFooTest.java");
  }
}
