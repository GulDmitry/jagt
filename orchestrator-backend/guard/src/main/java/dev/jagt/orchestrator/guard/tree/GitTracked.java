package dev.jagt.orchestrator.guard.tree;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Optional;

/** What git tracks and ignores, asked of the repository a directory is in. */
public final class GitTracked {

  private static final String LITERAL = "--literal-pathspecs";

  private final Path directory;

  public GitTracked(Path directory) {
    this.directory = directory;
  }

  /** Whether the index holds {@code path}, read from the working directory. */
  public boolean tracks(String path) {
    return ask(directory, LITERAL, "ls-files", "--error-unmatch", "--", path).exit() == 0;
  }

  /** Where {@code folder} lies below its repository's root, empty at the root or outside one. */
  public Optional<String> prefix(Path folder) {
    Answer answer = ask(folder, "rev-parse", "--show-prefix");
    return answer.exit() == 0 ? Optional.of(answer.text().strip()) : Optional.empty();
  }

  /** Whether git ignores {@code relative}, a path below {@code folder}. */
  public boolean ignores(Path folder, String relative) {
    return ask(folder, "check-ignore", "-q", "--", relative).exit() == 0;
  }

  /** Whether the index holds a file at any depth below {@code folder}. */
  public boolean holdsTracked(Path folder) {
    Answer answer = ask(folder, LITERAL, "ls-files", "--", ".");
    return answer.exit() == 0 && !answer.text().isEmpty();
  }

  private static Answer ask(Path in, String... arguments) {
    String[] command = new String[arguments.length + 3];
    command[0] = "git";
    command[1] = "-C";
    command[2] = in.toString();
    System.arraycopy(arguments, 0, command, 3, arguments.length);
    ProcessBuilder git = new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.DISCARD);
    try {
      Process process = git.start();
      String text = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
      return new Answer(process.waitFor(), text);
    } catch (IOException e) {
      throw new UncheckedIOException("cannot ask git about " + String.join(" ", arguments), e);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("interrupted asking git about " + arguments[0], e);
    }
  }

  private record Answer(int exit, String text) {}
}
