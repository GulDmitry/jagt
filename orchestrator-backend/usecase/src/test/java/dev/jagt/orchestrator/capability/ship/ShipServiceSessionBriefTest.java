package dev.jagt.orchestrator.capability.ship;

import static dev.jagt.orchestrator.job.TestSessionBriefBuilder.sessionBrief;
import static dev.jagt.orchestrator.service.TestNewRepoBuilder.proj;
import static dev.jagt.orchestrator.service.TestRepoChangeBuilder.repoChange;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.conflict.SessionBriefWorldModel;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.service.delivery.ShipModes;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.NewRepo;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;

class ShipServiceSessionBriefTest {

  @TempDir private Path root;
  private SessionBriefWorldModel world;

  @BeforeEach
  void openState() {
    world = new SessionBriefWorldModel(root);
  }

  @Test
  void shipNamesOnlyWorktreesTheBriefListsAsTheSessionsAndPushesOnlyItsBranch() throws Exception {
    NewRepo web =
        proj()
            .withProject("web")
            .withProjectPath(Path.of("/repo/web"))
            .withWorktree(Path.of("/w/ABC-42"))
            .withGitDir(Path.of("/repo/web/.git"))
            .withDeployBranch("dev")
            .build();
    NewRepo api =
        proj()
            .withProject("api")
            .withProjectPath(Path.of("/repo/api"))
            .withWorktree(Path.of("/w/ABC-42-api"))
            .withGitDir(Path.of("/repo/api/.git"))
            .withDeployBranch("stage")
            .withPrimary(false)
            .build();
    final String brief =
        sessionBrief().withRoot(root).build(world.scenarios(), web, List.of(web, api));
    world
        .state()
        .putTask(
            "ABC-42",
            TaskStateBuilder.of("web", "/w/ABC-42", TaskStatus.REVIEW_PENDING)
                .repos(
                    List.of(TaskRepo.of("web", "/w/ABC-42"), TaskRepo.of("api", "/w/ABC-42-api")))
                .ticket(tb -> tb.title("Widget"))
                .build());
    ConfigService config = mock(ConfigService.class);
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "web", new ProjectConfig("/repo/web", "origin/main", "dev", List.of()),
                        "api", new ProjectConfig("/repo/api", "origin/main", "stage", List.of()))));
    when(config.project("web"))
        .thenReturn(new ProjectConfig("/repo/web", "origin/main", "dev", List.of()));
    when(config.project("api"))
        .thenReturn(new ProjectConfig("/repo/api", "origin/main", "stage", List.of()));
    WorktreeChanges changes = mock(WorktreeChanges.class);
    when(changes.snapshot(anyString(), anyString(), anyString()))
        .thenAnswer(
            call -> repoChange(call.getArgument(0, String.class)).withUntracked(true).build());

    ShipService ships =
        world.ships(
            config, new ShipReview(config, changes, _ -> Optional.empty(), new ShipModes(config)));

    OriginContext.as(ActionOrigin.BOARD, () -> ships.ship("ABC-42"));

    ArgumentCaptor<String> relayed = ArgumentCaptor.captor();
    verify(world.sessionRelay()).writeTaskContext(eq("ABC-42"), relayed.capture());
    assertThat(relayed.getValue())
        .contains(
            "web: /w/ABC-42,",
            "api: /w/ABC-42-api,",
            "Push branch ABC-42.",
            "ONE commit and ONE push PER REPOSITORY listed above")
        .doesNotContain("cherry-pick", "--amend", "reset --hard", "git merge");
    assertThat(brief)
        .contains("(your CWD): /w/ABC-42\n", "api: /w/ABC-42-api", "push only to `ABC-42`");
  }
}
