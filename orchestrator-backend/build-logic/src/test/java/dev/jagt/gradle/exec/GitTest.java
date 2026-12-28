package dev.jagt.gradle.exec;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GitTest {

  @Test
  void readsAnOutputLargerThanThePipeBufferWithoutHanging(@TempDir Path repo) throws Exception {
    Files.writeString(repo.resolve("big.txt"), "line\n".repeat(50_000));
    new ProcessBuilder("git", "-C", repo.toString(), "init", "-q").start().waitFor();
    new ProcessBuilder("git", "-C", repo.toString(), "add", "big.txt").start().waitFor();

    List<String> lines = new Git(repo).lines("show", ":big.txt");

    assertThat(lines).hasSize(50_000);
  }

  @Test
  void attemptIsEmptyWhenGitExitsNonZero(@TempDir Path repo) throws Exception {
    new ProcessBuilder("git", "-C", repo.toString(), "init", "-q").start().waitFor();

    Optional<List<String>> lines = new Git(repo).attempt("show", "no-such-commit:file");

    assertThat(lines).isEmpty();
  }

  @Test
  void attemptHoldsTheLinesWhenGitExitsZero(@TempDir Path repo) throws Exception {
    Files.writeString(repo.resolve("a.txt"), "one\ntwo\n");
    new ProcessBuilder("git", "-C", repo.toString(), "init", "-q").start().waitFor();
    new ProcessBuilder("git", "-C", repo.toString(), "add", "a.txt").start().waitFor();

    Optional<List<String>> lines = new Git(repo).attempt("show", ":a.txt");

    assertThat(lines).contains(List.of("one", "two"));
  }
}
