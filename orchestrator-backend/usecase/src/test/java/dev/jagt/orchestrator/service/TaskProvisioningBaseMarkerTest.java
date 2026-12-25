package dev.jagt.orchestrator.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.relay.InstructedStarts;
import dev.jagt.orchestrator.task.launch.NewTask;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;

class TaskProvisioningBaseMarkerTest {

  @TempDir private Path root;

  private final ConfigService config = mock(ConfigService.class);
  private final NewTaskWorktrees worktrees = mock(NewTaskWorktrees.class);
  private TaskProvisioning provisioning;

  @BeforeEach
  void setUp() {
    provisioning =
        new TaskProvisioning(
            config,
            TestStateServiceBuilder.stateService().withRoot(root).build(),
            worktrees,
            mock(InstructedStarts.class),
            new FakeClock());
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "proj",
                        TestProjectConfigBuilder.projectConfig()
                            .withBaseByMarker(Map.of("hotfix", "origin/production"))
                            .build())));
    when(worktrees.cut(any(), any(), any()))
        .thenReturn(
            List.of(TestNewRepoBuilder.proj().withWorktree(Path.of("/ABC-5-proj")).build()));
  }

  @Tag("scenario:task-start/a-task-starts")
  @ParameterizedTest
  @CsvSource(
      nullValues = "none",
      value = {
        "none, hotfix, origin/production",
        "origin/feature/parent, hotfix, origin/feature/parent",
        "none, backend, none"
      })
  void cutsFromTheBaseTheTicketsMarkerMapsToUnlessTheHumanTypedOne(
      String typed, String label, String expected) {
    provisioning.initializeTask(
        NewTask.builder("ABC-5", "proj").baseBranch(typed).labels(List.of(label)).build());

    ArgumentCaptor<NewTask> cut = ArgumentCaptor.forClass(NewTask.class);
    verify(worktrees).cut(cut.capture(), any(), any());
    assertThat(cut.getValue().baseBranch()).isEqualTo(expected);
  }
}
