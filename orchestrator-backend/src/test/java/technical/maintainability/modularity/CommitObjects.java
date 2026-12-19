package technical.maintainability.modularity;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.ProcessBuilder.Redirect;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

final class CommitObjects {

  private static final String PEEL = "^{commit}";

  private CommitObjects() {}

  static Set<String> resolving(Collection<String> tokens) {
    List<String> ordered = List.copyOf(tokens);
    if (ordered.isEmpty()) {
      return Set.of();
    }
    List<String> answers = batchCheck(ordered);
    return IntStream.range(0, ordered.size())
        .filter(i -> answers.get(i).contains(" commit "))
        .mapToObj(ordered::get)
        .collect(Collectors.toSet());
  }

  private static List<String> batchCheck(List<String> tokens) {
    try {
      Path input = Files.createTempFile("commit-objects", ".txt");
      try {
        Files.writeString(
            input,
            tokens.stream().map(token -> token + PEEL + "\n").collect(Collectors.joining()),
            UTF_8);
        Process git =
            new ProcessBuilder("git", "-C", "..", "cat-file", "--batch-check")
                .redirectInput(input.toFile())
                .redirectError(Redirect.DISCARD)
                .start();
        String output = new String(git.getInputStream().readAllBytes(), UTF_8);
        int exit = waitFor(git);
        if (exit != 0) {
          throw new IllegalStateException(
              "git cat-file --batch-check exited " + exit + " for " + tokens.size() + " tokens");
        }
        return output.lines().toList();
      } finally {
        Files.deleteIfExists(input);
      }
    } catch (IOException e) {
      throw new UncheckedIOException("cannot run git cat-file for " + tokens.size() + " tokens", e);
    }
  }

  private static int waitFor(Process process) {
    try {
      return process.waitFor();
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("interrupted while waiting for " + process, e);
    }
  }
}
