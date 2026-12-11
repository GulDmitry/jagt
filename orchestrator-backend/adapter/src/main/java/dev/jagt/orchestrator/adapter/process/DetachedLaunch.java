package dev.jagt.orchestrator.adapter.process;

import dev.jagt.orchestrator.adapter.host.Executables;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.OneLine;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

/** A launch that outlives the call: its own session, its start check and the record of its end. */
@Slf4j
public final class DetachedLaunch {

  /**
   * POSIX tools that can put a launch in its own session; absolute because they ARE the mechanism.
   */
  private static final List<String> SETSID = List.of("/usr/bin/setsid", "/bin/setsid");

  private static final List<String> PERL = List.of("/usr/bin/perl", "/bin/perl");

  /** Long enough for a wrapper that could not exec to have exited, short enough to be invisible. */
  private static final Duration LAUNCH_CHECK = Duration.ofMillis(200);

  /**
   * Only the signal numbers that agree across platforms; anything else stays the number it exited
   * with.
   */
  private static final Map<Integer, String> SIGNALS =
      Map.of(
          1, "HUP", 2, "INT", 3, "QUIT", 6, "ABRT", 9, "KILL", 11, "SEGV", 13, "PIPE", 15, "TERM");

  public static void requireOnPath(List<String> command) {
    if (!command.get(0).contains("/") && !Executables.onPath(command.get(0))) {
      throw new Processes.CommandFailed(
          "Failed to launch: " + String.join(" ", command) + " (not on PATH)");
    }
  }

  public static void requireNotExitedFailing(Process launched, List<String> command)
      throws InterruptedException {
    if (launched.waitFor(LAUNCH_CHECK.toMillis(), TimeUnit.MILLISECONDS)
        && launched.exitValue() != 0) {
      throw new Processes.CommandFailed(
          "Failed to launch: "
              + String.join(" ", command)
              + " (exit "
              + launched.exitValue()
              + ")");
    }
  }

  /**
   * A session of its OWN, because the terminal delivers Ctrl-C to jagt's whole process group, and
   * SIGINT back at its default: a parent started with it ignored (a daemon born in a background
   * shell) hands the ignore to every child, and a code viewer's Stop button IS a SIGINT. Only perl
   * can reset it before the {@code exec}, so {@code setsid} alone is the fallback. Both wrappers
   * {@code exec}, so the returned process is the app itself and still killable by pid. With neither
   * tool present the command is returned unchanged — no session, but a launch.
   */
  public static List<String> detachedFrom(List<String> command) {
    if (command.isEmpty()) {
      throw new IllegalArgumentException("Nothing to launch: the command is empty");
    }
    List<String> wrapped = new java.util.ArrayList<>();
    String perl = firstExecutable(PERL);
    if (perl != null) {
      wrapped.addAll(
          List.of(
              perl,
              "-MPOSIX",
              "-e",
              "POSIX::setsid(); $SIG{INT} = 'DEFAULT'; exec @ARGV or exit 127;",
              "--"));
    } else {
      String setsid = firstExecutable(SETSID);
      if (setsid == null) {
        return command;
      }
      wrapped.add(setsid);
    }
    wrapped.addAll(command);
    return List.copyOf(wrapped);
  }

  /**
   * A launch outlives the call, so only how it ENDED can later attribute a death nobody asked for.
   */
  public static void reportLifeOf(
      Process launched, List<String> command, boolean ownSession, long startedAt) {
    log.atInfo()
        .setMessage("process launched")
        .addKeyValue("pid", launched.pid())
        .addKeyValue("session", ownSession ? "own" : "jagt")
        .addKeyValue("cmd", OneLine.clipped(String.join(" ", command)))
        .log();
    CompletableFuture<Void> _ =
        launched
            .onExit()
            .thenAccept(ended ->
                log.atInfo()
                    .setMessage("process ended")
                    .addKeyValue("pid", ended.pid())
                    .addKeyValue("exit", endedBy(ended.exitValue()))
                    .addKeyValue("after", Duration.ofNanos(System.nanoTime() - startedAt))
                    .log());
  }

  /**
   * A process killed by a signal exits {@code 128 + signal}, which is what tells a kill from a
   * quit.
   */
  public static String endedBy(int exitValue) {
    String signal = SIGNALS.get(exitValue - 128);
    return signal != null ? "on SIG" + signal + " (" + exitValue + ")" : "with exit " + exitValue;
  }

  private static @Nullable String firstExecutable(List<String> candidates) {
    return candidates.stream()
        .filter(candidate -> Files.isExecutable(Path.of(candidate)))
        .findFirst()
        .orElse(null);
  }

  private DetachedLaunch() {}
}
