package dev.jagt.orchestrator.stand.realwork.home;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.orchestrator.stand.StandFailure;
import dev.jagt.orchestrator.stand.StandShell;
import dev.jagt.orchestrator.stand.realwork.ExampleProject;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FixtureProofTest {

  @TempDir private Path dir;

  @Test
  void answersWhatEachCommandSaidWhenPipelineIsGreenAndThePeerMovedTheBase() throws Exception {
    Files.createDirectories(dir.resolve("checkouts/shelf-client"));
    Files.writeString(dir.resolve("checkouts/shelf-client/README.md"), "# shelf-client\n");
    Map<String, String> said =
        Map.of("rev-parse", "aaa", "state", "success", "--git-dir", "bbb", "", "deployed on 9");
    StandShell.Runner shell =
        (_, command, _) ->
            new StandShell.Result(
                0, said.getOrDefault(command.size() > 1 ? command.get(1) : "", ""));

    List<String> answers =
        new FixtureProof(shell, dir, 9).answers(List.of(ExampleProject.SHELF_CLIENT));

    assertThat(answers)
        .containsExactly(
            "shelf-client pipeline of the seed: success",
            "shelf-client retry: the state is forgotten",
            "shelf-client deploy: deployed on 9",
            "shelf-client peer: the base moved to bbb");
  }

  @Test
  void failsNamingTheProjectWhenItsSeedsPipelineIsRed() throws Exception {
    Files.createDirectories(dir.resolve("checkouts/shelf-client"));
    StandShell.Runner shell = (_, _, _) -> new StandShell.Result(0, "failed");
    FixtureProof proof = new FixtureProof(shell, dir, 9);

    assertThatThrownBy(() -> proof.answers(List.of(ExampleProject.SHELF_CLIENT)))
        .isInstanceOf(StandFailure.class)
        .hasMessage("shelf-client: the seed's pipeline is failed");
  }

  @Test
  void failsWhenThePeersCommitDidNotReachTheBase() throws Exception {
    Files.createDirectories(dir.resolve("checkouts/shelf-client"));
    Files.writeString(dir.resolve("checkouts/shelf-client/README.md"), "# shelf-client\n");
    StandShell.Runner shell = (_, _, _) -> new StandShell.Result(0, "success");
    FixtureProof proof = new FixtureProof(shell, dir, 9);

    assertThatThrownBy(() -> proof.answers(List.of(ExampleProject.SHELF_CLIENT)))
        .isInstanceOf(StandFailure.class)
        .hasMessage("shelf-client: the peer's commit did not reach the base");
  }

  @Test
  void failsNamingTheCommandThatExitedNonZeroWithWhatItSaid() throws Exception {
    Files.createDirectories(dir.resolve("checkouts/shelf-client"));
    StandShell.Runner shell = (_, _, _) -> new StandShell.Result(2, "no such commit\n");
    FixtureProof proof = new FixtureProof(shell, dir, 9);

    assertThatThrownBy(() -> proof.answers(List.of(ExampleProject.SHELF_CLIENT)))
        .isInstanceOf(StandFailure.class)
        .hasMessage("shelf-client: git rev-parse HEAD exited 2: no such commit");
  }

  @Test
  void everyCommandRunsWithTheProjectsPipelineStoreAndThePortOfTheDeployedService()
      throws Exception {
    Files.createDirectories(dir.resolve("checkouts/shelf-api"));
    List<Map<String, String>> environments = new ArrayList<>();
    StandShell.Runner shell =
        (_, _, environment) -> {
          environments.add(environment);
          return new StandShell.Result(0, "failed");
        };
    FixtureProof proof = new FixtureProof(shell, dir, 9);

    assertThatThrownBy(() -> proof.answers(List.of(ExampleProject.SHELF_API)))
        .isInstanceOf(StandFailure.class);
    assertThat(environments.getFirst())
        .containsEntry("SHELF_PORT", "9")
        .containsEntry("SHELF_API", "http://127.0.0.1:9")
        .containsKeys("CI_STORE", "DEPLOY_ROOT", "SHELF_API_DIR");
  }

  @Test
  void stopsTheDeployedServiceWhateverTheProofFound() throws Exception {
    Files.createDirectories(dir.resolve("checkouts/shelf-api"));
    List<List<String>> ran = new ArrayList<>();
    StandShell.Runner shell =
        (_, command, _) -> {
          ran.add(command);
          return new StandShell.Result(0, "failed");
        };
    FixtureProof proof = new FixtureProof(shell, dir, 9);

    assertThatThrownBy(() -> proof.answers(List.of(ExampleProject.SHELF_API)))
        .isInstanceOf(StandFailure.class);
    assertThat(ran).last().isEqualTo(List.of("./deploy.sh", "stop"));
  }
}
