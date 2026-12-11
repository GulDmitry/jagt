package dev.jagt.orchestrator.surface.mcp.refusal;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterTokenTest {

  @Test
  void admitsWhatItLeftBesideTheStateForTheRootsOwnConfigOnly(@TempDir Path root) throws Exception {
    MasterToken token =
        new MasterToken(
            new OrchestratorPaths(
                    OrchestratorProperties.defaults()
                        .withRoot(root.toString())
                        .withData(root.toString()),
                    FakeHost.machine())
                .markerPaths());

    String written = Files.readString(root.resolve("jagt/master-token"));

    assertThat(token.matches(written)).isTrue();
    assertThat(token.matches(written + "0")).isFalse();
    assertThat(token.matches("")).isFalse();
    assertThat(
            PosixFilePermissions.toString(
                Files.getPosixFilePermissions(root.resolve("jagt/master-token"))))
        .isEqualTo("rw-------");
  }

  @Test
  void startsWhenTheRootIsReadOnlyAndTheStateFolderWritable(@TempDir Path root, @TempDir Path state)
      throws Exception {
    OrchestratorPaths paths =
        new OrchestratorPaths(
            OrchestratorProperties.defaults()
                .withRoot(root.toString())
                .withStateFile(state.resolve("state.json").toString()),
            FakeHost.machine());
    Files.setPosixFilePermissions(root, PosixFilePermissions.fromString("r-xr-xr-x"));

    MasterToken token = new MasterToken(paths.markerPaths());

    assertThat(token.matches(Files.readString(state.resolve("master-token")))).isTrue();
    Files.setPosixFilePermissions(root, PosixFilePermissions.fromString("rwxr-xr-x"));
  }

  @Test
  void drawsNewTokenAtEachStart(@TempDir Path root) throws Exception {
    OrchestratorPaths paths =
        new OrchestratorPaths(
            OrchestratorProperties.defaults().withRoot(root.toString()).withData(root.toString()),
            FakeHost.machine());
    new MasterToken(paths.markerPaths());
    String first = Files.readString(root.resolve("jagt/master-token"));

    MasterToken restarted = new MasterToken(paths.markerPaths());

    assertThat(restarted.matches(first)).isFalse();
  }
}
