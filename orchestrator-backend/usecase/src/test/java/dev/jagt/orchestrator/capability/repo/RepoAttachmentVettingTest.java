package dev.jagt.orchestrator.capability.repo;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.RepoAttach;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RepoAttachmentVettingTest {

  @TempDir private Path root;

  private final ConfigService config = mock(ConfigService.class);
  private RepoAttachment attachment;

  @BeforeEach
  void setUp() {
    attachment =
        new RepoAttachment(
            config,
            stateService().withRoot(root).build(),
            mock(RepoAttach.class),
            mock(StepRelay.class));
    when(config.load()).thenReturn(ConfigFile.defaults());
  }

  @Test
  void acceptsProjectJagtYmlHolds() {
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of("registry", new ProjectConfig("/reg", "origin/main", null, List.of()))));

    assertThatNoException().isThrownBy(() -> attachment.vet("registry"));
  }

  @Test
  void refusesProjectJagtYmlDoesNotHoldNamingTheOnesItDoes() {
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of("registry", new ProjectConfig("/reg", "origin/main", null, List.of()))));

    assertThatThrownBy(() -> attachment.vet("gamma"))
        .isInstanceOf(Refusal.class)
        .hasMessageContaining("Unknown project 'gamma'")
        .hasMessageContaining("registry");
  }
}
