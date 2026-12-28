package dev.jagt.orchestrator;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.ProcessBuilder.Redirect;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

final class RepositoryGit {

  private RepositoryGit() {}

  static String output(String... arguments) {
    List<String> command =
        Stream.concat(Stream.of("git", "-C", ".."), Arrays.stream(arguments)).toList();
    try {
      Process git = new ProcessBuilder(command).redirectError(Redirect.DISCARD).start();
      String output = new String(git.getInputStream().readAllBytes(), UTF_8);
      if (waitFor(git) != 0) {
        throw new IllegalStateException("git failed: " + String.join(" ", command));
      }
      return output;
    } catch (IOException e) {
      throw new UncheckedIOException("cannot run " + String.join(" ", command), e);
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
