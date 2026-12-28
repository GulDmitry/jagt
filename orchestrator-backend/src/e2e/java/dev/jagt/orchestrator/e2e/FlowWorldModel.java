package dev.jagt.orchestrator.e2e;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.service.StateService;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Map;
import java.util.Objects;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.junit.jupiter.SpringExtension;

@Tag("scenario:test-gates/two-flow-contexts-live-in-one-fork")
@ContextConfiguration(initializers = FlowWorldModel.OwnWorld.class)
@ExtendWith(FlowWorldModel.LeavesNoTask.class)
class FlowWorldModel {

  private static final String PREFIX = "flow-world";
  private static final String ROOT = "orchestrator.root";

  protected FlowWorldModel() {}

  protected final Path workspace(ApplicationContext context) {
    return Objects.requireNonNull(
        Path.of(context.getEnvironment().getRequiredProperty(ROOT)).getParent());
  }

  static void livesIn(DynamicPropertyRegistry registry, Path workspace) {
    properties(workspace).forEach((key, value) -> registry.add(key, () -> value));
  }

  private static Map<String, Object> properties(Path workspace) {
    String root = workspace.resolve("root").toString();
    return Map.of(
        ROOT,
        root,
        "orchestrator.data",
        root,
        "orchestrator.config-file",
        workspace.resolve("root/jagt.yml").toString(),
        "orchestrator.state-file",
        workspace.resolve("root/state.json").toString());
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

  static final class OwnWorld
      implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    @Override
    public void initialize(ConfigurableApplicationContext context) {
      context
          .getEnvironment()
          .getPropertySources()
          .addFirst(new MapPropertySource(PREFIX, properties(createWorld())));
    }
  }

  static final class LeavesNoTask implements AfterAllCallback {

    @Override
    public void afterAll(ExtensionContext context) {
      assertThat(SpringExtension.getApplicationContext(context).getBean(StateService.class).tasks())
          .as("tasks a flow class left on the board its context hands the next flow class")
          .isEmpty();
    }
  }
}
