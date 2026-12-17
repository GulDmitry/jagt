package dev.jagt.orchestrator.e2e;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

class FlowWorldModel {

  private static final String PREFIX = "flow-world";

  static final Path WORKSPACE = createWorld();

  protected FlowWorldModel() {}

  protected final Path workspace() {
    return WORKSPACE;
  }

  static void livesIn(DynamicPropertyRegistry registry, Path workspace) {
    registry.add("orchestrator.root", () -> workspace.resolve("root").toString());
    registry.add("orchestrator.data", () -> workspace.resolve("root").toString());
    registry.add("orchestrator.config-file", () -> workspace.resolve("root/jagt.yml").toString());
    registry.add("orchestrator.state-file", () -> workspace.resolve("root/state.json").toString());
  }

  static void createThrowawayWorld(Path workspace, boolean withMasterBrief)
      throws IOException, InterruptedException {
    ConfigWorldModel.createRootMarker(workspace.resolve("root"));
    if (withMasterBrief) {
      Files.copy(
          Path.of("../roles/master/brief.md.dist"),
          workspace.resolve("root/roles/master/brief.md.dist"));
    }
    RepositoryWorldModel.createRepositoryWithOrigin(
        workspace.resolve("origin.git"), workspace.resolve("proj"));
    ConfigWorldModel.writeConfig(
        workspace.resolve("root/jagt.yml"), workspace.resolve("proj"), "shared", false);
    Files.writeString(
        workspace.resolve("root/jagt.yml"),
        "  master: { mode: \"off\" }\n",
        StandardOpenOption.APPEND);
  }

  private static Path createWorld() {
    try {
      Path created = Files.createTempDirectory(PREFIX);
      createThrowawayWorld(created, true);
      RepositoryWorldModel.createRepositoryWithOrigin(
          created.resolve("web-origin.git"), created.resolve("web"));
      return created;
    } catch (IOException e) {
      throw new UncheckedIOException(PREFIX + " could not be created", e);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(PREFIX + " creation was interrupted", e);
    }
  }

  @DynamicPropertySource
  static void orchestratorLivesInTheSharedWorld(DynamicPropertyRegistry registry) {
    livesIn(registry, WORKSPACE);
  }
}
