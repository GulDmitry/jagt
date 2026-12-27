package dev.jagt.orchestrator.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.awaitility.Awaitility.await;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.adapter.process.ChildProcesses;
import dev.jagt.orchestrator.adapter.process.DetachedLaunch;
import dev.jagt.orchestrator.adapter.process.OutputDrain;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.io.BufferedReader;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.context.SmartLifecycle;

class ProcessRunnerTest {

  private static final Duration WAIT_CEILING = Duration.ofMinutes(5);

  @Nested
  class CommandInput {
    @Test
    void takesNoOptionalGitLockSoReadNeverBlocksAnAgentsCommit() {
      try (var runner = new ProcessRunner(new ChildProcesses())) {

        String optionalLocks =
            runner
                .run(
                    null,
                    Duration.ofSeconds(5),
                    List.of("sh", "-c", "printf %s \"$GIT_OPTIONAL_LOCKS\""))
                .stdout();

        assertThat(optionalLocks).isEqualTo("0");
      }
    }

    @Test
    void stopsReadingAtTheBoundAndReportsSuccessForTheEndItForced() {
      try (var runner = new ProcessRunner(new ChildProcesses())) {

        Processes.Result result =
            runner.runBounded(
                null, Duration.ofSeconds(30), 10, List.of("sh", "-c", "yes abcdefghij"));

        assertThat(result.stdout()).isEqualTo("abcdefghij");
        assertThat(result.exitCode()).isZero();
      }
    }

    @Test
    void keepsWholeOutputUnderTheBound() {
      try (var runner = new ProcessRunner(new ChildProcesses())) {

        Processes.Result result =
            runner.runBounded(null, Duration.ofSeconds(5), 100, List.of("echo", "short"));

        assertThat(result.stdout()).isEqualTo("short");
      }
    }

    @Test
    void startsCommandWhoseInputAndOutputTheCallerHolds() throws Exception {
      Process started = new ProcessRunner(new ChildProcesses()).start(null, List.of("cat"));

      started.getOutputStream().write("hello\n".getBytes(java.nio.charset.StandardCharsets.UTF_8));
      started.getOutputStream().close();
      String echoed =
          new String(
              started.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);

      assertThat(echoed).isEqualTo("hello\n");
    }

    @Test
    void readsNothingFromTheConsoleWhenTheCommandWasGivenNoInput() {
      String stdinIsNull =
          new ProcessRunner(new ChildProcesses())
              .run(
                  null,
                  Duration.ofSeconds(5),
                  List.of(
                      "perl",
                      "-e",
                      "my @in = stat(STDIN); my @null = stat('/dev/null');"
                          + " print $in[1] == $null[1] && $in[6] == $null[6] ? 'null' : 'other';"))
              .stdout();

      assertThat(stdinIsNull).isEqualTo("null");
    }

    @Test
    void feedsTheGivenInputToTheCommandAndClosesIt() {
      String echoed =
          new ProcessRunner(new ChildProcesses())
              .run(null, Duration.ofSeconds(3), java.util.Map.of(), "{\"a\":1}", List.of("cat"))
              .stdout();

      assertThat(echoed).isEqualTo("{\"a\":1}");
    }
  }

  @Nested
  class CommandFolderAndEnvironment {
    @Test
    void startsCommandInTheFolderItWasGiven(@TempDir Path folder) throws Exception {
      Process started = new ProcessRunner(new ChildProcesses()).start(folder, List.of("pwd", "-P"));

      String printed =
          new String(
              started.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);

      assertThat(printed.trim()).isEqualTo(folder.toRealPath().toString());
    }

    @Test
    void setsPwdToTheFolderRunWasGiven(@TempDir Path folder) {
      String pwd =
          new ProcessRunner(new ChildProcesses())
              .run(folder, Duration.ofSeconds(5), List.of("printenv", "PWD"))
              .stdout();

      assertThat(pwd.trim()).isEqualTo(folder.toAbsolutePath().toString());
    }

    @Test
    void setsPwdToTheFolderStartWasGiven(@TempDir Path folder) throws Exception {
      Process started =
          new ProcessRunner(new ChildProcesses()).start(folder, List.of("printenv", "PWD"));

      String pwd =
          new String(
              started.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);

      assertThat(pwd.trim()).isEqualTo(folder.toAbsolutePath().toString());
    }

    @Test
    void keepsPwdTheCallerGaveExplicitly(@TempDir Path folder) {
      String pwd =
          new ProcessRunner(new ChildProcesses())
              .run(
                  folder,
                  Duration.ofSeconds(5),
                  Map.of("PWD", "/given"),
                  List.of("printenv", "PWD"))
              .stdout();

      assertThat(pwd.trim()).isEqualTo("/given");
    }

    @Test
    void passesTheGivenEnvironmentToTheCommand() {
      String seen =
          new ProcessRunner(new ChildProcesses())
              .run(
                  null,
                  Duration.ofSeconds(5),
                  java.util.Map.of("ABC_HOOK", "x"),
                  List.of("sh", "-c", "printf %s \"$ABC_HOOK\""))
              .stdout();

      assertThat(seen).isEqualTo("x");
    }

    @Test
    void runsTheCommandInTheDirectoryItWasGiven(@TempDir Path dir) throws Exception {
      var result =
          new ProcessRunner(new ChildProcesses()).run(dir, Duration.ofSeconds(5), List.of("pwd"));

      assertThat(Path.of(result.stdout()).toRealPath()).isEqualTo(dir.toRealPath());
    }

    @Test
    void handsTheCommandTheEnvironmentItWasGiven() {
      var result =
          new ProcessRunner(new ChildProcesses())
              .run(
                  null,
                  Duration.ofSeconds(5),
                  Map.of("JAGT_PROBE", "on"),
                  List.of("sh", "-c", "echo $JAGT_PROBE"));

      assertThat(result.stdout()).isEqualTo("on");
    }
  }

  @Nested
  class AppInterruptHandling {
    @Test
    void launchesTheAppOutsideTheProcessGroupTheTerminalSendsInterruptTo() {
      try (var runner = new ProcessRunner(new ChildProcesses())) {
        Process launched = runner.runDetached(null, List.of("sleep", "5"));

        try {
          String launchedGroup =
              runner
                  .run(
                      null,
                      Duration.ofSeconds(5),
                      List.of("ps", "-o", "pgid=", "-p", String.valueOf(launched.pid())))
                  .stdout()
                  .strip();
          String ownGroup =
              runner
                  .run(
                      null,
                      Duration.ofSeconds(5),
                      List.of(
                          "ps", "-o", "pgid=", "-p", String.valueOf(ProcessHandle.current().pid())))
                  .stdout()
                  .strip();

          assertThat(launchedGroup).isNotEqualTo(ownGroup);
        } finally {
          launched.destroyForcibly();
        }
      }
    }

    @Test
    void leavesTheAppKillableByPidSoTheWrapperIsNotWhatSurvives() {
      try (var runner = new ProcessRunner(new ChildProcesses())) {
        Process launched = runner.runDetached(null, List.of("sleep", "5"));

        try {
          await()
              .atMost(WAIT_CEILING)
              .untilAsserted(() ->
                  assertThat(
                          runner
                              .run(
                                  null,
                                  Duration.ofSeconds(5),
                                  List.of(
                                      "ps", "-o", "comm=", "-p", String.valueOf(launched.pid())))
                              .stdout()
                              .strip())
                      .isEqualTo("sleep"));
        } finally {
          launched.destroyForcibly();
        }
      }
    }

    @Test
    void tellsTheCallerItWasStoppedWithJagtWhenInterruptedWhileJagtCloses() {
      try (var runner = new ProcessRunner(new ChildProcesses())) {
        runner.lifecycle().closes();
        Thread.currentThread().interrupt();

        Throwable ended =
            catchThrowable(() -> runner.run(null, Duration.ofSeconds(30), List.of("sleep", "30")));

        assertThat(ended).isInstanceOf(Processes.Stopped.class);
        assertThat(Thread.interrupted()).isTrue();
      }
    }

    @Test
    void leavesTheAppInterruptibleByItsOwnTooling() throws Exception {
      Process launched =
          new ProcessRunner(new ChildProcesses()).runDetached(null, List.of("sleep", "5"));

      try {
        Process kill = new ProcessBuilder("kill", "-INT", String.valueOf(launched.pid())).start();

        assertThat(kill.waitFor(5, TimeUnit.SECONDS)).isTrue();
        assertThat(kill.exitValue()).isZero();
        assertThat(launched.waitFor(2, TimeUnit.SECONDS)).isTrue();
      } finally {
        launched.destroyForcibly();
      }
    }

    @Test
    void leavesTheAppInterruptibleWhenJagtItselfWasStartedIgnoringInterrupt() throws Exception {
      List<String> ignoringParent =
          List.of("perl", "-e", "$SIG{INT} = 'IGNORE'; exec @ARGV or exit 127;", "--");
      List<String> command = new java.util.ArrayList<>(ignoringParent);
      command.addAll(DetachedLaunch.detachedFrom(List.of("sleep", "30")));
      Process launched = new ProcessBuilder(command).start();

      try {
        await()
            .atMost(WAIT_CEILING)
            .until(() -> launched.info().command().filter(c -> c.endsWith("/sleep")).isPresent());
        Process kill = new ProcessBuilder("kill", "-INT", String.valueOf(launched.pid())).start();

        assertThat(kill.waitFor(5, TimeUnit.SECONDS)).isTrue();
        assertThat(kill.exitValue()).isZero();
        assertThat(launched.waitFor(3, TimeUnit.SECONDS)).isTrue();
      } finally {
        launched.destroyForcibly();
      }
    }

    @Test
    void handsTheAppBackWhileItIsStillRunningSoNothingWaitsOnTheEditor() {
      Process launched =
          new ProcessRunner(new ChildProcesses()).runDetached(null, List.of("sleep", "30"));

      try {
        assertThat(launched.isAlive()).isTrue();
      } finally {
        launched.destroyForcibly();
      }
    }

    @Test
    void keepsTheCallersInterruptSetAfterKillingTheCommand() {
      Thread.currentThread().interrupt();

      Throwable ended =
          catchThrowable(() ->
              new ProcessRunner(new ChildProcesses())
                  .run(null, Duration.ofSeconds(30), List.of("sleep", "30")));

      assertThat(ended)
          .isInstanceOf(IllegalStateException.class)
          .hasMessageContaining("Interrupted while running");
      assertThat(Thread.interrupted()).isTrue();
    }

    @Test
    void keepsTheCallersInterruptSetWhenItIsInterruptedWhileLaunching() {
      Thread.currentThread().interrupt();

      Throwable thrown =
          catchThrowable(() ->
              new ProcessRunner(new ChildProcesses()).runDetached(null, List.of("sleep", "1")));

      assertThat(thrown)
          .isInstanceOf(IllegalStateException.class)
          .hasMessageContaining("Interrupted while launching");
      assertThat(Thread.interrupted()).isTrue();
    }
  }

  @Nested
  class CommandStopLifecycle {
    @Test
    void killsWhatTimedOutCommandSpawnedSoNoChildOutlivesIt(@TempDir Path dir) throws Exception {
      Path childPid = dir.resolve("pid");

      assertThatThrownBy(() ->
              new ProcessRunner(new ChildProcesses())
                  .run(
                      null,
                      Duration.ofSeconds(5),
                      List.of("sh", "-c", "sleep 30 & echo $! > " + childPid + "; wait")))
          .isInstanceOf(IllegalStateException.class)
          .hasMessageContaining("timed out");

      long child = Long.parseLong(Files.readString(childPid).strip());
      try {
        ProcessHandle.of(child).ifPresent(handle -> handle.onExit().join());
      } finally {
        ProcessHandle.of(child).ifPresent(ProcessHandle::destroyForcibly);
      }
    }

    @Test
    void endsTheReadQuietlyWhenKillingTheCommandClosedItsStream() throws Exception {
      OutputDrain drain =
          new OutputDrain(new BufferedReader(new StringReader("a")), new StringBuilder());
      drain.run();

      Throwable ended = catchThrowable(drain::run);

      assertThat(ended).isNull();
    }

    @Test
    void runsCommandsAgainWhenPausedContextStartsItAfterStopping() {
      try (var runner = new ProcessRunner(new ChildProcesses())) {
        runner.lifecycle().stop();
        runner.lifecycle().start();

        String printed =
            runner.run(null, Duration.ofSeconds(5), List.of("sh", "-c", "printf ok")).stdout();

        assertThat(printed).isEqualTo("ok");
      }
    }

    @Test
    void stopsWithoutWaitingTheCommandThatStartsAfterJagtHasStopped() {
      try (var runner = new ProcessRunner(new ChildProcesses())) {
        runner.lifecycle().stop();

        Throwable answered =
            catchThrowable(() -> runner.run(null, Duration.ofSeconds(5), List.of("sleep", "30")));

        assertThat(answered).isInstanceOf(Processes.Stopped.class);
      }
    }

    @Test
    void stopsAfterTheSessionEndingsWhichStillRunCommandsThroughIt() {
      try (var runner = new ProcessRunner(new ChildProcesses())) {

        assertThat(runner.lifecycle().getPhase())
            .isBetween(SmartLifecycle.DEFAULT_PHASE - 8192, SmartLifecycle.DEFAULT_PHASE - 3073);
      }
    }

    @Test
    void isRunningUntilItIsStopped() {
      try (var runner = new ProcessRunner(new ChildProcesses())) {
        boolean before = runner.lifecycle().isRunning();

        runner.lifecycle().stop();

        assertThat(before).isTrue();
        assertThat(runner.lifecycle().isRunning()).isFalse();
      }
    }

    @Test
    void tellsTheCallerCommandEndingWhileJagtClosesWasStoppedWithItRatherThanAnswered() {
      try (var runner = new ProcessRunner(new ChildProcesses())) {
        runner.lifecycle().closes();

        Throwable answered =
            catchThrowable(() -> runner.run(null, Duration.ofSeconds(5), List.of("true")));

        assertThat(answered).isInstanceOf(Processes.Stopped.class);
      }
    }
  }

  @Nested
  class LaunchEndAndFailure {
    @Test
    void refusesToStartCommandThatIsNotThere() {
      assertThatThrownBy(() ->
              new ProcessRunner(new ChildProcesses()).start(null, List.of("jagt-no-such-binary")))
          .isInstanceOf(IllegalStateException.class);
    }

    @ParameterizedTest
    @CsvSource({
      "143, on SIGTERM (143)",
      "130, on SIGINT (130)",
      "0, with exit 0",
      "128, with exit 128",
      "1, with exit 1"
    })
    void namesTheSignalKilledLaunchDiedOnAndLeavesEveryOtherEndCode(
        int exitValue, String expected) {
      assertThat(DetachedLaunch.endedBy(exitValue)).isEqualTo(expected);
    }

    @Test
    void recordsHowLaunchEndedSoDeathNobodyAskedForCanBeAttributed() {
      Process launched = mock(Process.class);
      when(launched.pid()).thenReturn(4242L);
      when(launched.exitValue()).thenReturn(143);
      when(launched.onExit()).thenReturn(CompletableFuture.completedFuture(launched));
      try (FakeLogCapture log = new FakeLogCapture(DetachedLaunch.class)) {
        DetachedLaunch.reportLifeOf(launched, List.of("sleep", "30"), true, System.nanoTime());

        assertThat(log.events())
            .filteredOn(event -> "process ended".equals(event.getMessage()))
            .flatExtracting(ILoggingEvent::getKeyValuePairs)
            .extracting(pair -> pair.key + "=" + pair.value)
            .contains("pid=4242", "exit=on SIGTERM (143)");
      }
    }

    @Test
    void reportsTheLaunchWithTheLaunchedPid() {
      try (FakeLogCapture log = new FakeLogCapture(DetachedLaunch.class)) {
        Process launched =
            new ProcessRunner(new ChildProcesses()).runDetached(null, List.of("sleep", "5"));
        launched.destroy();

        assertThat(log.events())
            .filteredOn(event -> "process launched".equals(event.getMessage()))
            .flatExtracting(ILoggingEvent::getKeyValuePairs)
            .extracting(pair -> pair.key + "=" + pair.value)
            .contains("pid=" + launched.pid());
      }
    }

    @Test
    void namesTheLaunchThatCouldNotStartInsteadOfAnsweringWithProcess() {
      assertThatThrownBy(() ->
              new ProcessRunner(new ChildProcesses())
                  .runDetached(null, List.of("jagt-no-such-binary")))
          .isInstanceOf(IllegalStateException.class)
          .hasMessageContaining("jagt-no-such-binary");
    }

    @Test
    void refusesAnEmptyCommandInsteadOfLaunchingNothing() {
      assertThatThrownBy(() -> new ProcessRunner(new ChildProcesses()).runDetached(null, List.of()))
          .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void answersTheExitCodeAndBothStreamsOfCommandThatFailed() {
      var result =
          new ProcessRunner(new ChildProcesses())
              .run(
                  null,
                  Duration.ofSeconds(5),
                  List.of("sh", "-c", "echo out; echo err >&2; exit 3"));

      assertThat(result.exitCode()).isEqualTo(3);
      assertThat(result.stdout()).isEqualTo("out");
      assertThat(result.stderr()).isEqualTo("err");
    }

    @Test
    void namesTheCommandThatCouldNotStart() {
      assertThatThrownBy(() ->
              new ProcessRunner(new ChildProcesses())
                  .run(null, Duration.ofSeconds(5), List.of("jagt-no-such-binary")))
          .isInstanceOf(IllegalStateException.class)
          .hasMessageContaining("Failed to start command: jagt-no-such-binary");
    }

    @Test
    void namesTheLaunchWhoseWrapperExitedNonZeroAtOnce() {
      assertThatThrownBy(() ->
              new ProcessRunner(new ChildProcesses())
                  .runDetached(null, List.of("sh", "-c", "exit 3")))
          .isInstanceOf(IllegalStateException.class)
          .hasMessageContaining("(exit 3)");
    }

    @Test
    void handsBackLauncherThatHandedOffToRunningInstanceAndExitedZero() throws Exception {
      Process launched =
          new ProcessRunner(new ChildProcesses())
              .runDetached(null, List.of("/bin/sh", "-c", "exit 0"));

      assertThat(launched.waitFor(5, TimeUnit.SECONDS)).isTrue();
      assertThat(launched.exitValue()).isZero();
    }
  }
}
