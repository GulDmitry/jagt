package dev.jagt.orchestrator.stand;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class KindEngineTest {

  private static final String DIST =
      """
      kind: Secret
      stringData:
        JAGT_PASSWORD_HASH: ""
      ---
      spec:
        replicas: 1
              image: registry.example.com/my-jagt:latest
      """;

  @TempDir private Path dir;

  private final List<List<String>> seen = new ArrayList<>();
  private final StandBoard board = mock(StandBoard.class);
  private final Process forwarding = mock(Process.class);
  private final List<Integer> forwards = new ArrayList<>();
  private final StandConsole console =
      new StandConsole(
          new PrintStream(OutputStream.nullOutputStream(), true, StandardCharsets.UTF_8));
  private Path root;
  private Path manifest;

  @BeforeEach
  void placeTheRootAndTheDistributedManifest() throws IOException {
    root = Files.createDirectories(dir.resolve("jagt-stand-41-1"));
    manifest = Files.writeString(dir.resolve("kubernetes.yml"), DIST);
    when(forwarding.isAlive()).thenReturn(true);
  }

  @Nested
  class ClusterUp {
    @Test
    void upCreatesClusterNamedAfterTheRootLoadsTheImageAndAppliesTheManifestAsDistributed()
        throws IOException {
      FakeStandShell shell = new FakeStandShell("");
      when(board.ready()).thenReturn(false, true);

      new KindEngine(
              root,
              9000,
              board,
              shell,
              (_, local) -> {
                forwards.add(local);
                return forwarding;
              },
              new KindEngine.Setup(manifest, Duration.ofMinutes(5)),
              console)
          .up();

      assertThat(shell.seen().get(0))
          .containsSubsequence("kind", "create", "cluster", "--name", "jagt-stand-41-1");
      assertThat(shell.seen())
          .anyMatch(command ->
              command.containsAll(List.of("kind", "load", "docker-image", "jagt-stand:run")));
      assertThat(shell.seen())
          .anyMatch(command -> command.containsAll(List.of("kubectl", "scale", "--replicas=1")));
      assertThat(Files.readString(root.resolve("kubernetes.yml")))
          .contains("image: jagt-stand:run")
          .contains("replicas: 0")
          .contains("ORCHESTRATOR_CONFIG_FILE: /data/stand/jagt.yml");
      assertThat(forwards).containsExactly(9000);
    }

    @Test
    void upCopiesEveryFixtureIntoTheVolumeThroughTheSeedPodBeforeTheJagtPodStarts()
        throws IOException {
      FakeStandShell shell = new FakeStandShell("");
      when(board.ready()).thenReturn(true);

      new KindEngine(
              root,
              9000,
              board,
              shell,
              (_, _) -> forwarding,
              new KindEngine.Setup(manifest, Duration.ofMinutes(5)),
              console)
          .up();

      List<String> copies =
          shell.seen().stream()
              .filter(command -> command.contains("cp"))
              .map(List::getLast)
              .toList();
      assertThat(copies)
          .containsExactly(
              "seed:/data/stand/jagt.yml",
              "seed:/data/stand/password-hash",
              "seed:/data/stand/fake-claude.sh",
              "seed:/data/stand/origin.git");
      assertThat(shell.seen().stream().map(command -> command.contains("scale")).toList())
          .containsSubsequence(false, true);
      assertThat(shell.seen()).anyMatch(command -> command.contains("pod/seed"));
      assertThat(Files.readString(root.resolve("seed.yml")))
          .contains("terminationGracePeriodSeconds: 0");
    }

    @Test
    void requestComesFromThePodsOwnAddressNotFromTheLoopbackPortForward() throws Exception {
      String podAddress =
          InetAddress.getByAddress(new byte[] {10, (byte) 244, 0, 7}).getHostAddress();
      StandShell.Runner shell =
          (_, command, _) -> {
            seen.add(command);
            return new StandShell.Result(0, command.contains("get") ? podAddress : "401");
          };
      try (var kind =
          new KindEngine(
              root,
              9000,
              board,
              shell,
              (_, _) -> forwarding,
              new KindEngine.Setup(manifest, Duration.ofMinutes(5)),
              console)) {

        int status = kind.fromOutside("/mcp", Map.of("X-Probe", "1"), "{}");

        assertThat(status).isEqualTo(401);
        assertThat(seen.getLast())
            .containsSubsequence("kubectl", "exec", "deployment/jagt", "--", "curl")
            .contains("Origin: http://10.244.0.7:8290", "X-Probe: 1", "--data", "{}")
            .endsWith("http://10.244.0.7:8290/mcp");
      }
    }

    @Test
    void clusterIsDeletedAndTheFailureNamesTheStepWhenTheClusterCannotBeCreated() {
      StandShell.Runner shell =
          (_, command, _) -> {
            seen.add(command);
            return new StandShell.Result(command.contains("create") ? 1 : 0, "no docker");
          };

      try (var kind =
          new KindEngine(
              root,
              9000,
              board,
              shell,
              (_, _) -> forwarding,
              new KindEngine.Setup(manifest, Duration.ofMinutes(5)),
              console)) {

        assertThatThrownBy(kind::up)
            .isInstanceOf(StandFailure.class)
            .hasMessageContaining("cannot create the cluster in jagt-stand-41-1: no docker");
        assertThat(seen.getLast())
            .containsExactly("kind", "delete", "cluster", "--name", "jagt-stand-41-1");
      }
    }

    @Test
    void manifestThatLostAnEditedLineFailsNamingIt() throws IOException {
      Files.writeString(manifest, "kind: Secret\n");
      FakeStandShell shell = new FakeStandShell("");

      try (var kind =
          new KindEngine(
              root,
              9000,
              board,
              shell,
              (_, _) -> forwarding,
              new KindEngine.Setup(manifest, Duration.ofMinutes(5)),
              console)) {

        assertThatThrownBy(kind::up)
            .isInstanceOf(StandFailure.class)
            .hasMessageContaining("no longer holds registry.example.com/my-jagt:latest");
        assertThat(shell.seen().getLast()).contains("delete");
      }
    }

    @Test
    void startFailureKeepsItsCauseWhenTheClusterCannotBeDeletedEither() {
      StandShell.Runner shell =
          (_, command, _) ->
              new StandShell.Result(
                  command.contains("create") || command.contains("delete") ? 1 : 0,
                  command.contains("get") ? "jagt-stand-41-1" : "");
      assertThatThrownBy(
              new KindEngine(
                      root,
                      9000,
                      board,
                      shell,
                      (_, _) -> forwarding,
                      new KindEngine.Setup(manifest, Duration.ofMinutes(5)),
                      console)
                  ::up)
          .isInstanceOf(StandFailure.class)
          .hasMessageContaining("cannot create the cluster in jagt-stand-41-1")
          .hasSuppressedException(
              new StandFailure(
                  "cluster jagt-stand-41-1 still exists: kind delete cluster exited 1: "));
    }

    @Test
    void upgradeLoadsTheNewImageIntoTheClusterAndRollsTheDeploymentOntoIt() {
      FakeStandShell shell = new FakeStandShell("log");
      when(board.ready()).thenReturn(true);
      try (var kind =
          new KindEngine(
              root,
              9000,
              board,
              shell,
              (_, _) -> forwarding,
              new KindEngine.Setup(manifest, Duration.ofMinutes(5)),
              console)) {

        kind.restart(Restart.UPGRADE);

        assertThat(shell.seen())
            .anyMatch(command ->
                command.containsAll(List.of("docker", "tag", "jagt-stand:run", "jagt-stand:next")));
        assertThat(shell.seen())
            .anyMatch(command ->
                command.containsAll(List.of("kind", "load", "docker-image", "jagt-stand:next")));
        assertThat(shell.seen())
            .anyMatch(command ->
                command.containsAll(List.of("kubectl", "set", "image", "jagt=jagt-stand:next")));
        assertThat(shell.seen())
            .anyMatch(command -> command.containsAll(List.of("rollout", "status")));
      }
    }
  }

  @Nested
  class ClusterClose {
    @Test
    void closeKeepsThePodLogThenDeletesTheCluster() throws IOException {
      FakeStandShell shell = new FakeStandShell("pod log");

      new KindEngine(
              root,
              9000,
              board,
              shell,
              (_, _) -> forwarding,
              new KindEngine.Setup(manifest, Duration.ofMinutes(5)),
              console)
          .close();

      assertThat(root.resolve("jagt.out")).hasContent("pod log");
      assertThat(shell.seen().getLast())
          .containsExactly("kind", "delete", "cluster", "--name", "jagt-stand-41-1");
    }

    @Test
    void closeEndsTheOwnerOfItsPortForwards() throws IOException {
      StandShell.Runner shell = (_, _, _) -> new StandShell.Result(0, "");
      KindEngine.Forwarder forwarder = mock(KindEngine.Forwarder.class);

      new KindEngine(
              root,
              9000,
              board,
              shell,
              forwarder,
              new KindEngine.Setup(manifest, Duration.ofMinutes(5)),
              console)
          .close();

      verify(forwarder).close();
    }

    @Test
    void closeDeletesTheClusterAgainWhenDockerHasNotYetKilledItsContainer() {
      int[] deletes = {0};
      StandShell.Runner shell =
          (_, command, _) -> {
            seen.add(command);
            boolean delete = command.contains("delete");
            if (delete) {
              deletes[0]++;
            }
            return new StandShell.Result(delete && deletes[0] == 1 ? 1 : 0, "");
          };

      new KindEngine(
              root,
              9000,
              board,
              shell,
              (_, _) -> forwarding,
              new KindEngine.Setup(manifest, Duration.ofMinutes(5)),
              console)
          .close();

      assertThat(deletes[0]).isEqualTo(2);
    }

    @Test
    void closeWaitsForTheNodeContainerToExitBeforeDeletingTheClusterAgain() {
      boolean[] exited = {false};
      StandShell.Runner shell =
          (_, command, _) -> {
            seen.add(command);
            exited[0] |= command.containsAll(List.of("docker", "wait"));
            boolean refused = command.contains("delete") && !exited[0];
            return new StandShell.Result(
                refused ? 1 : 0, command.contains("get") ? "jagt-stand-41-1" : "");
          };

      new KindEngine(
              root,
              9000,
              board,
              shell,
              (_, _) -> forwarding,
              new KindEngine.Setup(manifest, Duration.ofMinutes(5)),
              console)
          .close();

      assertThat(seen)
          .contains(List.of("docker", "wait", "jagt-stand-41-1-control-plane"))
          .last()
          .isEqualTo(List.of("kind", "delete", "cluster", "--name", "jagt-stand-41-1"));
    }

    @Test
    void closeSucceedsWhenTheDeleteFailedButTheClusterIsGone() {
      StandShell.Runner shell =
          (_, command, _) -> new StandShell.Result(command.contains("delete") ? 1 : 0, "");

      new KindEngine(
              root,
              9000,
              board,
              shell,
              (_, _) -> forwarding,
              new KindEngine.Setup(manifest, Duration.ofMinutes(5)),
              console)
          .close();

      assertThat(root.resolve("jagt.out")).exists();
    }

    @Test
    void closeFailsNamingTheClusterAndTheExitWhenTheClusterCannotBeDeleted() {
      StandShell.Runner shell =
          (_, command, _) ->
              new StandShell.Result(
                  command.contains("delete") ? -1 : 0,
                  command.contains("get") ? "jagt-stand-41-1" : "");
      assertThatThrownBy(
              new KindEngine(
                      root,
                      9000,
                      board,
                      shell,
                      (_, _) -> forwarding,
                      new KindEngine.Setup(manifest, Duration.ofMinutes(5)),
                      console)
                  ::close)
          .isInstanceOf(StandFailure.class)
          .hasMessageContaining("cluster jagt-stand-41-1 still exists")
          .hasMessageContaining("exited -1");
    }

    @Test
    void terminateScalesThePodAwayAndWaitsForItsExit() {
      FakeStandShell shell = new FakeStandShell("");

      when(board.ready()).thenReturn(false, true);
      try (var kind =
          new KindEngine(
                  root,
                  9000,
                  board,
                  shell,
                  (_, _) -> forwarding,
                  new KindEngine.Setup(manifest, Duration.ofMinutes(5)),
                  console)
              .up()) {
        shell.seen().clear();

        kind.terminate();

        assertThat(shell.seen().getFirst())
            .containsSubsequence("kubectl", "scale", "deployment/jagt", "--replicas=0");
        assertThat(shell.seen().getLast())
            .containsSubsequence("kubectl", "wait", "--for=delete", "pod");
        verify(forwarding).destroy();
      }
    }
  }

  @Nested
  class PodExecAndWindows {
    @Test
    void execRunsInsideTheDeploymentsPod() {
      FakeStandShell shell = new FakeStandShell("4242\n");
      try (var kind =
          new KindEngine(
              root,
              9000,
              board,
              shell,
              (_, _) -> forwarding,
              new KindEngine.Setup(manifest, Duration.ofMinutes(5)),
              console)) {

        long pid = kind.inspection().pid();

        assertThat(pid).isEqualTo(4242);
        assertThat(shell.seen().get(0))
            .containsExactly("kubectl", "exec", "deployment/jagt", "--", "pgrep", "-f", "jagt.jar");
      }
    }

    @Test
    void windowsAreReadFromTheTmuxServerInsideThePod() {
      StandShell.Runner shell = (_, _, _) -> new StandShell.Result(0, "work\nverify\n");
      try (var kind =
          new KindEngine(
              root,
              9000,
              board,
              shell,
              (_, _) -> forwarding,
              new KindEngine.Setup(manifest, Duration.ofMinutes(5)),
              console)) {

        assertThat(kind.inspection().windows()).isEqualTo("work verify");
      }
    }

    @Test
    void noWindowsWhenThePodHasNoTmuxServer() {
      StandShell.Runner shell =
          (_, command, _) -> new StandShell.Result(command.contains("delete") ? 0 : 1, "no server");
      try (var kind =
          new KindEngine(
              root,
              9000,
              board,
              shell,
              (_, _) -> forwarding,
              new KindEngine.Setup(manifest, Duration.ofMinutes(5)),
              console)) {

        assertThat(kind.inspection().windows()).isEmpty();
        assertThat(kind.inspection().screens()).isEmpty();
      }
    }

    @Test
    void deletingThePodForwardsThePortAgainAndWaitsForTheBoard() {
      FakeStandShell shell = new FakeStandShell("log");
      when(board.ready()).thenReturn(false, true);
      try (var kind =
          new KindEngine(
              root,
              9000,
              board,
              shell,
              (_, local) -> {
                forwards.add(local);
                return forwarding;
              },
              new KindEngine.Setup(manifest, Duration.ofMinutes(5)),
              console)) {

        try (JagtEngine restarted = kind.restart(Restart.UNIT)) {

          assertThat(restarted).isSameAs(kind);
          assertThat(shell.seen())
              .anyMatch(
                  command -> command.containsAll(List.of("kubectl", "delete", "pod", "app=jagt")));
          assertThat(forwards).containsExactly(9000);
        }
      }
    }

    @Test
    void stateIsReadFromTheVolumeThroughTheSeedPodThatIsRemovedAfterwards() {
      StandShell.Runner shell =
          (_, command, _) -> {
            seen.add(command);
            return new StandShell.Result(0, command.contains("cat") ? "{\"tasks\":{}}" : "");
          };

      String state =
          new KindEngine(
                  root,
                  9000,
                  board,
                  shell,
                  (_, _) -> forwarding,
                  new KindEngine.Setup(manifest, Duration.ofMinutes(5)),
                  console)
              .inspection()
              .state();

      assertThat(state).isEqualTo("{\"tasks\":{}}");
      assertThat(seen.getFirst()).containsSubsequence("kubectl", "apply", "-f");
      assertThat(seen.getLast()).containsSubsequence("kubectl", "delete", "pod", "seed");
    }

    @Test
    void stateThatCannotBeReadFailsNamingTheCluster() {
      StandShell.Runner shell =
          (_, command, _) -> new StandShell.Result(command.contains("cat") ? 1 : 0, "no file");

      try (var kind =
          new KindEngine(
              root,
              9000,
              board,
              shell,
              (_, _) -> forwarding,
              new KindEngine.Setup(manifest, Duration.ofMinutes(5)),
              console)) {

        assertThatThrownBy(kind.inspection()::state)
            .isInstanceOf(StandFailure.class)
            .hasMessageContaining("cannot read state.json in jagt-stand-41-1: no file");
      }
    }
  }

  @Nested
  class JvmRestart {
    @Test
    void killingTheJvmWaitsForTheBoardToGoDownThenForItToComeBack() {
      FakeStandShell shell = new FakeStandShell("log");
      when(board.ready()).thenReturn(true, false, true);
      try (var kind =
          new KindEngine(
              root,
              9000,
              board,
              shell,
              (_, _) -> forwarding,
              new KindEngine.Setup(manifest, Duration.ofMinutes(5)),
              console)) {

        try (JagtEngine restarted = kind.restart(Restart.JVM)) {

          assertThat(restarted).isSameAs(kind);
          assertThat(shell.seen()).anyMatch(command -> command.contains("pkill"));
        }
      }
    }

    @Test
    void restartKeepsThePodsStateBeforeAndAfterAndGoesOnWhenOneProbeFails() throws IOException {
      StandShell.Runner shell =
          (_, command, _) -> {
            if (command.contains("ps")) {
              throw new StandFailure("exec refused");
            }
            return new StandShell.Result(0, String.join(" ", command));
          };
      when(board.ready()).thenReturn(true, false, true);
      try (var kind =
          new KindEngine(
              root,
              9000,
              board,
              shell,
              (_, _) -> forwarding,
              new KindEngine.Setup(manifest, Duration.ofMinutes(5)),
              console)) {

        kind.restart(Restart.JVM);

        assertThat(Files.readString(root.resolve("pod-before-restart.txt")))
            .contains("get pod -l app=jagt -o yaml", "tmux list-sessions")
            .doesNotContain("ps -ef");
        assertThat(Files.readString(root.resolve("pod-after-restart.txt")))
            .contains("get pod -l app=jagt -o yaml", "tmux list-sessions");
      }
    }

    @Test
    void jvmThatWasNotRunningFailsTheRestart() {
      StandShell.Runner shell =
          (_, command, _) -> new StandShell.Result(command.contains("pkill") ? 1 : 0, "none");
      try (var kind =
          new KindEngine(
              root,
              9000,
              board,
              shell,
              (_, _) -> forwarding,
              new KindEngine.Setup(manifest, Duration.ofMinutes(5)),
              console)) {

        assertThatThrownBy(() -> kind.restart(Restart.JVM))
            .isInstanceOf(StandFailure.class)
            .hasMessageContaining("jagt's JVM was not running in its pod");
      }
    }

    @Test
    void jagtThatKeepsAnsweringAfterTheKillFailsTheRestartAndDeletesTheCluster() {
      FakeStandShell shell = new FakeStandShell("log");
      when(board.ready()).thenReturn(true);
      try (var kind =
          new KindEngine(
              root,
              9000,
              board,
              shell,
              (_, _) -> forwarding,
              new KindEngine.Setup(manifest, Duration.ofSeconds(-1)),
              console)) {

        assertThatThrownBy(() -> kind.restart(Restart.JVM))
            .isInstanceOf(StandFailure.class)
            .hasMessageContaining("did not stop on port 9000");
        assertThat(shell.seen().getLast()).contains("delete");
      }
    }

    @Test
    void jagtThatNeverComesUpFailsNamingThePortAndDeletesTheCluster() {
      FakeStandShell shell = new FakeStandShell("log");
      when(board.ready()).thenReturn(false);

      try (var kind =
          new KindEngine(
              root,
              9000,
              board,
              shell,
              (_, _) -> forwarding,
              new KindEngine.Setup(manifest, Duration.ofSeconds(-1)),
              console)) {

        assertThatThrownBy(kind::up)
            .isInstanceOf(StandFailure.class)
            .hasMessageContaining("did not come up on port 9000");
        assertThat(shell.seen().getLast()).contains("delete");
      }
    }

    @Test
    void deadForwardIsOpenedAgainWhileTheBoardIsDown() {
      StandShell.Runner shell = (_, _, _) -> new StandShell.Result(0, "log");
      Process dead = mock(Process.class);
      when(dead.isAlive()).thenReturn(false);
      when(board.ready()).thenReturn(false, false, true);
      List<Process> opened = new ArrayList<>(List.of(dead, forwarding));
      AtomicInteger count = new AtomicInteger();

      new KindEngine(
              root,
              9000,
              board,
              shell,
              (_, _) -> opened.get(count.getAndIncrement()),
              new KindEngine.Setup(manifest, Duration.ofMinutes(5)),
              console)
          .up();

      assertThat(count.get()).isEqualTo(2);
    }
  }
}
