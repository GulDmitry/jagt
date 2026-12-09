package dev.jagt.orchestrator.job.conflict;

import static dev.jagt.orchestrator.job.TestRolesRootBuilder.rolesRoot;
import static dev.jagt.orchestrator.job.TestSessionBriefBuilder.sessionBrief;
import static dev.jagt.orchestrator.job.TestStepRelayBuilder.stepRelay;
import static dev.jagt.orchestrator.service.TestCaseDoorBuilder.caseDoor;
import static dev.jagt.orchestrator.service.TestNewRepoBuilder.proj;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.service.stop.TestTaskStopsBuilder.taskStops;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.capability.ship.ShipService;
import dev.jagt.orchestrator.config.OrchestratorPaths;
import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.role.RoleDefinition;
import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.job.deploy.DeployConflicts;
import dev.jagt.orchestrator.port.codehost.review.RequestNotes;
import dev.jagt.orchestrator.service.AgentSessions;
import dev.jagt.orchestrator.service.CaseDoor;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.service.SessionRelay;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.ThreadAuthors;
import dev.jagt.orchestrator.service.launch.ResumeInstructions;
import dev.jagt.orchestrator.service.master.ReplyRight;
import dev.jagt.orchestrator.service.review.UnknownAuthors;
import dev.jagt.orchestrator.service.role.RoleSettings;
import dev.jagt.orchestrator.service.scenario.TicketScenarios;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Conflict;
import dev.jagt.orchestrator.task.repo.NewRepo;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.Remote;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;

class SessionBriefContractTest {

  @TempDir private Path root;

  private final TicketScenarios scenarios =
      new TicketScenarios(
          new RoleSettings(
              RoleDefinition.absent("acceptance"),
              mock(ConfigService.class),
              new OrchestratorPaths(OrchestratorProperties.defaults(), FakeHost.machine())));
  private final AgentSessions sessions = mock(AgentSessions.class);
  private final SessionRelay sessionRelay = mock(SessionRelay.class);
  private StateService state;
  private CaseDoor door;

  @BeforeEach
  void openState() throws Exception {
    rolesRoot().withRoot(root).build();
    Files.copy(
        Path.of("../../roles/session/brief.md.dist"), root.resolve("roles/session/brief.md.dist"));
    state = stateService().withRoot(root).build();
    door =
        caseDoor()
            .withRoot(root)
            .build(
                state, taskStops().withRoot(root).doors(state, new FakeClock()), new FakeClock());
  }

  @Test
  void deployConflictIsHandedOnlyInWorktreeTheBriefGrantsAsTheSessionsWithItsMergeExcepted()
      throws Exception {
    NewRepo repo =
        proj()
            .withProject("web")
            .withProjectPath(Path.of("/repo/web"))
            .withWorktree(Path.of("/w/ABC-42"))
            .withGitDir(Path.of("/repo/web/.git"))
            .withDeployBranch("dev")
            .build();
    final String brief = sessionBrief().withRoot(root).build(scenarios, repo, List.of(repo));
    state.putTask(
        "ABC-42", TaskStateBuilder.of("web", "/w/ABC-42", TaskStatus.DEPLOY_CONFLICT).build());

    new ConflictHandover(
            sessions,
            stepRelay()
                .withRoot(root)
                .build(state, sessionRelay, (_, _) -> "said", new FakeClock()))
        .hand(
            "ABC-42",
            new DeployConflicts.WaitingConflict(
                root.resolve("tasks/ABC-42/worktrees/web-deploy"),
                false,
                new Conflict.Progress(7, 0, "d"),
                null,
                false,
                new SessionStanding(TaskStatus.DEPLOY_CONFLICT, "NONE", 0, 0)));

    ArgumentCaptor<String> relayed = ArgumentCaptor.captor();
    verify(sessionRelay).writeTaskContext(eq("ABC-42"), relayed.capture());
    assertThat(relayed.getValue())
        .contains(root.resolve("tasks/ABC-42/worktrees/web-deploy").toString(), "`git merge`")
        .doesNotContain("rebase", "cherry-pick", "--force", "--amend", "reset --hard");
    assertThat(brief.lines())
        .anySatisfy(line ->
            assertThat(line)
                .contains(
                    root.resolve("tasks/ABC-42/worktrees/web-deploy").toString(),
                    "yours",
                    "is not a `git merge` of yours"));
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
    final String brief = sessionBrief().withRoot(root).build(scenarios, web, List.of(web, api));
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("web", "/w/ABC-42", TaskStatus.REVIEW_PENDING)
            .repos(List.of(TaskRepo.of("web", "/w/ABC-42"), TaskRepo.of("api", "/w/ABC-42-api")))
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
    when(changes.holdsWork(anyString(), anyString(), anyString())).thenReturn(true);

    ShipService ships =
        new ShipService(
            state,
            config,
            stepRelay()
                .withRoot(root)
                .build(state, sessionRelay, (_, _) -> "said", new FakeClock()),
            changes,
            new ReplyRight(
                door,
                state,
                new UnknownAuthors(new ThreadAuthors(state, mock(RequestNotes.class)))));

    OriginContext.as(ActionOrigin.BOARD, () -> ships.ship("ABC-42"));

    ArgumentCaptor<String> relayed = ArgumentCaptor.captor();
    verify(sessionRelay).writeTaskContext(eq("ABC-42"), relayed.capture());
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

  @Test
  void resumeAsksForTheOneRewriteTheBriefExceptsOnItsOwnBranch() throws Exception {
    NewRepo repo =
        proj()
            .withProject("web")
            .withProjectPath(Path.of("/repo/web"))
            .withWorktree(Path.of("/w/widget-fix"))
            .withGitDir(Path.of("/repo/web/.git"))
            .withDeployBranch("dev")
            .build();
    final String brief =
        sessionBrief().withRoot(root).withTask("widget-fix").build(scenarios, repo, List.of(repo));
    String instructions =
        ResumeInstructions.of("widget-fix", "https://host/mr/7", "origin/main", Remote.ORIGIN);

    assertThat(instructions)
        .contains("`git rebase --continue`", "`git push --force-with-lease origin widget-fix`")
        .doesNotContain("cherry-pick", "--amend");
    assertThat(brief).contains("`push --force-with-lease`", "push only to `widget-fix`");
  }
}
