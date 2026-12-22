package dev.jagt.orchestrator.service.repo;

import static dev.jagt.orchestrator.service.TestRepoChangeBuilder.repoChange;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.TestProjectConfigBuilder;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.List;
import org.junit.jupiter.api.Test;

class OwedRequestsTest {

  private final ConfigService config = mock(ConfigService.class);
  private final WorktreeChanges worktreeChanges = mock(WorktreeChanges.class);
  private final OwedRequests owed =
      new OwedRequests(mock(StateService.class), config, worktreeChanges);

  @Test
  void owesRequestToHostedRepositoryWithNoneAndNotToOneWithNoCodeHost() {
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    java.util.Map.of(
                        "api", new ProjectConfig("/api", "origin/main", "dev", List.of()),
                        "web",
                            TestProjectConfigBuilder.projectConfig()
                                .withPath("/web")
                                .withBaseBranch("main")
                                .withCodeHost("none")
                                .build(),
                        "docs", new ProjectConfig("/docs", "origin/main", "dev", List.of()))));
    when(config.project("api"))
        .thenReturn(new ProjectConfig("/api", "origin/main", "dev", List.of()));
    when(worktreeChanges.snapshot(any(), any(), any()))
        .thenReturn(repoChange("api").withTrackedChanged(true).build());
    List<String> owing =
        owed.owingRequest(
            TaskStateBuilder.of(null, null, TaskStatus.CI_POLLING)
                .repos(
                    List.of(
                        TaskRepo.of("api", "/wt-api"),
                        TaskRepo.of("web", "/wt-web"),
                        new TaskRepo("docs", "/wt-docs", null, "http://mr/docs")))
                .build());

    assertThat(owing).containsExactly("api");
  }

  @Test
  void owesNoRequestForHostedRepositoryWhoseOnlyChangeIsAnUntrackedFile() {
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    java.util.Map.of(
                        "api", new ProjectConfig("/api", "origin/main", "dev", List.of()))));
    when(config.project("api"))
        .thenReturn(new ProjectConfig("/api", "origin/main", "dev", List.of()));
    when(worktreeChanges.snapshot(any(), any(), any()))
        .thenReturn(repoChange("api").withUntracked(true).build());
    List<String> owing =
        owed.owingRequest(
            TaskStateBuilder.of(null, null, TaskStatus.CI_POLLING)
                .repos(List.of(TaskRepo.of("api", "/wt-api")))
                .build());

    assertThat(owing).isEmpty();
  }

  @Test
  void refusesToSayWhatIsOwedWhereGitCannotAnswerForRepository() {
    when(config.load()).thenReturn(ConfigFile.defaults());
    when(config.project("api"))
        .thenReturn(new ProjectConfig("/api", "origin/main", "dev", List.of()));
    when(worktreeChanges.snapshot(any(), any(), any())).thenReturn(repoChange("api").unreadable());

    TaskState task =
        TaskStateBuilder.of(null, null, TaskStatus.CI_POLLING)
            .repos(List.of(TaskRepo.of("api", "/wt-api")))
            .build();

    assertThatThrownBy(() -> owed.owingRequest(task))
        .isInstanceOfSatisfying(
            ChangeUnread.class, unread -> assertThat(unread.project()).isEqualTo("api"));
  }
}
