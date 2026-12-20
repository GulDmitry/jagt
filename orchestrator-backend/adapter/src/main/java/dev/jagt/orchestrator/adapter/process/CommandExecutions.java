package dev.jagt.orchestrator.adapter.process;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.Causes;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

/** One command run to its end: spawned, fed, drained, awaited and judged against a stop. */
@RequiredArgsConstructor
@Slf4j
public final class CommandExecutions {

  private final ChildProcesses children;
  private final AtomicBoolean closing;

  public static void inDirectory(ProcessBuilder builder, @Nullable Path workingDir) {
    if (workingDir != null) {
      builder.directory(workingDir.toFile());
      builder.environment().put("PWD", workingDir.toAbsolutePath().toString());
    }
  }

  public Processes.Result execute(
      @Nullable Path workingDir,
      Duration timeout,
      Map<String, String> env,
      @Nullable String stdin,
      int maxStdoutChars,
      List<String> command) {
    Process process = null;
    try {
      ProcessBuilder builder = new ProcessBuilder(command);
      inDirectory(builder, workingDir);
      builder.environment().put("GIT_OPTIONAL_LOCKS", "0");
      builder.environment().putAll(env);
      // /dev/null so no subprocess steals the console's stdin, and a CLI waiting on it gets instant
      // EOF.
      if (stdin == null) {
        builder.redirectInput(ProcessBuilder.Redirect.from(new java.io.File("/dev/null")));
      }
      process = children.spawn(builder);
      if (stdin != null) {
        feed(process, stdin);
      }
      // Drain both streams before waitFor to avoid pipe-buffer deadlock on chatty commands.
      BoundedText stdout = new BoundedText(maxStdoutChars);
      StringBuilder stderr = new StringBuilder();
      Thread outThread = Thread.startVirtualThread(new OutputDrain(process.inputReader(), stdout));
      Thread errThread = Thread.startVirtualThread(new OutputDrain(process.errorReader(), stderr));
      awaitExit(process, timeout, command);
      outThread.join(2_000);
      errThread.join(2_000);
      requireNotStopped(process, command);
      return new Processes.Result(
          stdout.cut() ? 0 : process.exitValue(),
          stdout.toString().trim(),
          stderr.toString().trim());
    } catch (IOException e) {
      throw new Processes.CommandFailed("Failed to start command: " + String.join(" ", command), e);
    } catch (InterruptedException e) {
      throw interrupted(process, command, e);
    } finally {
      if (process != null) {
        children.release(process);
      }
    }
  }

  private void awaitExit(Process process, Duration timeout, List<String> command)
      throws InterruptedException {
    if (!process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS)) {
      children.kill(process, "timeout");
      throw new Processes.CommandFailed(
          "Command timed out after " + timeout + ": " + String.join(" ", command));
    }
  }

  private void requireNotStopped(Process process, List<String> command) {
    if (children.wasStopped(process) || closing.get()) {
      throw new Processes.Stopped(command);
    }
  }

  private RuntimeException interrupted(
      @Nullable Process process, List<String> command, InterruptedException e) {
    if (process != null) {
      children.kill(process, "interrupted");
    }
    Thread.currentThread().interrupt();
    if (closing.get()) {
      return new Processes.Stopped(command);
    }
    return new Processes.CommandFailed(
        "Interrupted while running: " + String.join(" ", command), e);
  }

  private static void feed(Process process, String stdin) {
    Thread.startVirtualThread(() -> writeStdin(process, stdin));
  }

  private static void writeStdin(Process process, String stdin) {
    try (var out = process.getOutputStream()) {
      out.write(stdin.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    } catch (IOException e) {
      log.atDebug()
          .setMessage("stdin feed ended")
          .addKeyValue("cause", Causes.of(e))
          .addKeyValue("effect", "the command's exit is judged")
          .log();
    }
  }
}
