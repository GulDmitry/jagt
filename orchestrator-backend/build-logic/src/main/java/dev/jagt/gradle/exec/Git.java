package dev.jagt.gradle.exec;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

public final class Git {

  private final Path directory;

  public Git(Path directory) {
    this.directory = directory;
  }

  public List<String> lines(String... arguments) {
    return split(run(arguments), "\r?\n");
  }

  public List<String> nulSeparated(String... arguments) {
    return split(run(arguments), "\0");
  }

  private static List<String> split(String output, String separator) {
    return Stream.of(output.split(separator)).filter(entry -> !entry.isEmpty()).toList();
  }

  public Optional<List<String>> attempt(String... arguments) {
    Execution execution = execute(arguments);
    return execution.exit() == 0
        ? Optional.of(split(execution.output(), "\r?\n"))
        : Optional.empty();
  }

  private String run(String... arguments) {
    Execution execution = execute(arguments);
    if (execution.exit() != 0) {
      throw new IllegalStateException(
          "git failed, exit "
              + execution.exit()
              + ": "
              + String.join(" ", execution.command())
              + ": "
              + execution.error());
    }
    return execution.output();
  }

  private Execution execute(String... arguments) {
    List<String> command = new ArrayList<>(List.of("git", "-C", directory.toString()));
    command.addAll(Arrays.asList(arguments));
    try {
      Path errorFile = Files.createTempFile("git-error", ".txt");
      Process process = new ProcessBuilder(command).redirectError(errorFile.toFile()).start();
      String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
      int exit = process.waitFor();
      byte[] error = Files.readAllBytes(errorFile);
      Files.delete(errorFile);
      return new Execution(
          command, exit, output, new String(error, StandardCharsets.UTF_8).strip());
    } catch (IOException e) {
      throw new UncheckedIOException("cannot run " + String.join(" ", command), e);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("interrupted running git in " + directory, e);
    }
  }

  private record Execution(List<String> command, int exit, String output, String error) {}
}
