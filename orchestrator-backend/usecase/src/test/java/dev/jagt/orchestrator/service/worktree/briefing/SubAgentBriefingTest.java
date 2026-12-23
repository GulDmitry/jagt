package dev.jagt.orchestrator.service.worktree.briefing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.config.role.brief.SessionBrief;
import dev.jagt.orchestrator.service.AutoplanConfig;
import dev.jagt.orchestrator.service.DiagnoseConfig;
import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.service.VisualizeConfig;
import dev.jagt.orchestrator.service.log.BoardUrl;
import dev.jagt.orchestrator.service.scenario.TicketScenarios;
import dev.jagt.orchestrator.task.launch.NewTask;
import dev.jagt.orchestrator.task.repo.NewRepo;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SubAgentBriefingTest {

  private final FakeHost host = FakeHost.machine();

  private final TicketScenarios scenarios = mock(TicketScenarios.class, _ -> "");
  private final NewRepo web =
      new NewRepo(
          "web",
          new ProjectConfig("/repo/web", "origin/main", "dev", List.of()),
          Path.of("/repo/web"),
          Path.of("/w/ABC-42"),
          Path.of("/repo/web/.git"),
          "origin/main",
          "git@host:g/web.git",
          true);
  private final NewRepo api =
      new NewRepo(
          "api",
          new ProjectConfig("/repo/api", "origin/develop", "stage", List.of()),
          Path.of("/repo/api"),
          Path.of("/w/ABC-42-api"),
          Path.of("/repo/api/.git"),
          "origin/develop",
          "git@host:g/api.git",
          false);
  private final NewTask plainTask = NewTask.builder("ABC-42", "web").build();
  private final AutoplanConfig autoplan = AutoplanConfig.defaults();
  private final VisualizeConfig visualize = VisualizeConfig.defaults();
  private final VisualizeConfig visualizeOn = new VisualizeConfig(true, null);
  private final DiagnoseConfig diagnose = DiagnoseConfig.defaults();

  @TempDir private Path root;

  private SubAgentBriefing agent;

  @BeforeEach
  void wireAgent() {
    agent =
        new SubAgentBriefing(
            new SessionBrief(
                new OrchestratorPaths(
                    OrchestratorProperties.defaults().withRoot(root.toString()), host)),
            scenarios,
            new OrchestratorPaths(
                OrchestratorProperties.defaults().withRoot(root.toString()), host),
            new BoardUrl("8290", ""));
  }

  @Nested
  class BriefingLinksAndContext {
    @Test
    void pointsTheAgentAtTheRequestTheTaskWasOpenedWithSinceLaterInstructionsReplaceTheContext()
        throws Exception {
      Files.createDirectories(root.resolve("roles/session"));
      Files.copy(
          Path.of("../../roles/session/brief.md.dist"),
          root.resolve("roles/session/brief.md.dist"));

      String briefing =
          agent.of(plainTask, web, List.of(web), autoplan, visualize, diagnose, Map.of());

      assertThat(briefing)
          .contains(
              "`task_request.md`, if present: the request the task opened with, never overwritten"
                  + ".");
    }

    @Test
    void namesTheTasksBoardLinkOnItsTaskLine() {

      String briefing =
          agent.of(plainTask, web, List.of(web), autoplan, visualize, diagnose, Map.of());

      assertThat(briefing)
          .contains(
              "ABC-42 (also your Git branch), on the board: http://localhost:8290/?task=ABC-42");
    }

    @Test
    void namesThePublicBoardLinkWhenTheTaskHasNoRepository() {
      OrchestratorPaths paths =
          new OrchestratorPaths(OrchestratorProperties.defaults().withRoot(root.toString()), host);

      String briefing =
          new SubAgentBriefing(
                  new SessionBrief(paths),
                  scenarios,
                  paths,
                  new BoardUrl("8290", "https://jagt.example.invalid/"))
              .ofScratch(
                  NewTask.unplacedBuilder("ABC-43").build(),
                  autoplan,
                  visualize,
                  diagnose,
                  Map.of());

      assertThat(briefing)
          .contains("- Task ID: ABC-43, on the board: https://jagt.example.invalid/?task=ABC-43");
    }

    @Test
    void namesLogicHardToFollowFromItsCodeAsWorthPictureWhenVisualizeIsOn() throws Exception {

      String briefing =
          agent.of(plainTask, web, List.of(web), autoplan, visualizeOn, diagnose, Map.of());

      assertThat(briefing)
          .contains(
              "logic hard to follow from its code, such as rules that combine or rows and columns"
                  + " that shift each other: draw a worked example, its input and its outcome");
    }

    @Test
    void addsNothingForContextSectionTheBriefLeavesEmpty() throws Exception {
      Path blank = Files.createDirectories(root.resolve("blank"));
      Path absent = Files.createDirectories(root.resolve("absent"));
      Files.createDirectories(blank.resolve("roles/session"));
      Files.writeString(blank.resolve("roles/session/brief.md"), "## context\n");
      Files.createDirectories(absent.resolve("roles/session"));
      Files.writeString(absent.resolve("roles/session/brief.md"), "## other\nText.\n");

      OrchestratorPaths sharedPaths =
          new OrchestratorPaths(
              OrchestratorProperties.defaults()
                  .withRoot(root.toString())
                  .withData(root.resolve("data").toString()),
              host);
      BoardUrl board = new BoardUrl("8290", "");
      String withBlank =
          new SubAgentBriefing(
                  new SessionBrief(
                      new OrchestratorPaths(
                          OrchestratorProperties.defaults().withRoot(blank.toString()), host)),
                  scenarios,
                  sharedPaths,
                  board)
              .of(plainTask, web, List.of(web), autoplan, visualize, diagnose, Map.of());
      String withNone =
          new SubAgentBriefing(
                  new SessionBrief(
                      new OrchestratorPaths(
                          OrchestratorProperties.defaults().withRoot(absent.toString()), host)),
                  scenarios,
                  sharedPaths,
                  board)
              .of(plainTask, web, List.of(web), autoplan, visualize, diagnose, Map.of());

      assertThat(withBlank).isEqualTo(withNone);
    }

    @Test
    void endsTheBriefingWithTheScenariosLineWhenThereIsOne() throws Exception {
      NewRepo repo =
          new NewRepo(
              "web",
              new ProjectConfig("/repo/web", "origin/main", "dev", List.of()),
              Path.of("/repo/web"),
              Path.of("/w/ABC-42"),
              Path.of("/repo/web/.git"),
              "origin/main",
              "git@host:g/web.git",
              true);
      TicketScenarios found = mock(TicketScenarios.class);
      when(found.briefingLine("ABC-42")).thenReturn("\n\n<scenarios>rows</scenarios>");

      String briefing =
          new SubAgentBriefing(
                  new SessionBrief(
                      new OrchestratorPaths(
                          OrchestratorProperties.defaults().withRoot(root.toString()), host)),
                  found,
                  new OrchestratorPaths(
                      OrchestratorProperties.defaults().withRoot(root.toString()), host),
                  new BoardUrl("8290", ""))
              .of(
                  NewTask.builder("ABC-42", "web").build(),
                  repo,
                  List.of(repo),
                  AutoplanConfig.defaults(),
                  VisualizeConfig.defaults(),
                  DiagnoseConfig.defaults(),
                  Map.of());

      assertThat(briefing).endsWith("<scenarios>rows</scenarios>");
    }

    @Test
    void endsTheScratchBriefingWithTheScenariosLineWhenThereIsOne() throws Exception {
      TicketScenarios found = mock(TicketScenarios.class);
      when(found.briefingLine("ABC-42")).thenReturn("\n\n<scenarios>rows</scenarios>");

      OrchestratorPaths paths =
          new OrchestratorPaths(OrchestratorProperties.defaults().withRoot(root.toString()), host);
      String briefing =
          new SubAgentBriefing(new SessionBrief(paths), found, paths, new BoardUrl("8290", ""))
              .ofScratch(
                  NewTask.builder("ABC-42", "web").build(),
                  AutoplanConfig.defaults(),
                  VisualizeConfig.defaults(),
                  DiagnoseConfig.defaults(),
                  Map.of());

      assertThat(briefing).endsWith("<scenarios>rows</scenarios>");
    }
  }

  @Nested
  class DeployAndBranches {
    @Test
    void grantsTheRebaseOntoTheMovedTargetWithLeaseAndStillForbidsForceAndMerge() throws Exception {

      String briefing =
          agent.of(plainTask, web, List.of(web), autoplan, visualize, diagnose, Map.of());

      assertThat(briefing)
          .contains(
              "No `git merge` or `cherry-pick`",
              "`git rebase` this branch onto its request's target",
              "then `push --force-with-lease`",
              "(`--force`, `--amend`,");
    }

    @Test
    void namesTheDeployBranchAsJagtsAloneSoTheAgentNeverMergesIntoIt() throws Exception {
      Files.createDirectories(root.resolve("roles/session"));
      Files.copy(
          Path.of("../../roles/session/brief.md.dist"),
          root.resolve("roles/session/brief.md.dist"));

      String briefing =
          agent.of(plainTask, web, List.of(web), autoplan, visualize, diagnose, Map.of());

      assertThat(briefing).contains("The deploy branch `dev` is jagt's `deploy` alone.");
    }

    @Test
    void listsTheDeployWorktreeConflictIsHandedOverInAsTheSessionsOwn() throws Exception {
      Files.createDirectories(root.resolve("roles/session"));
      Files.copy(
          Path.of("../../roles/session/brief.md.dist"),
          root.resolve("roles/session/brief.md.dist"));

      String briefing =
          agent.of(plainTask, web, List.of(web), autoplan, visualize, diagnose, Map.of());

      assertThat(briefing)
          .contains(
              "- Also yours while jagt hands you a deploy conflict there: "
                  + root.resolve("data/tasks/ABC-42/worktrees/web-deploy")
                  + ".");
    }

    @Test
    void namesTheDeployBranchOfEveryRepositoryOfTheTask() throws Exception {
      Files.createDirectories(root.resolve("roles/session"));
      Files.copy(
          Path.of("../../roles/session/brief.md.dist"),
          root.resolve("roles/session/brief.md.dist"));
      NewRepo apiOnMain =
          new NewRepo(
              "api",
              new ProjectConfig("/repo/api", "origin/main", "stage", List.of()),
              Path.of("/repo/api"),
              Path.of("/w/ABC-42-api"),
              Path.of("/repo/api/.git"),
              "origin/main",
              "git@host:g/api.git",
              false);

      String briefing =
          agent.of(
              plainTask, web, List.of(web, apiOnMain), autoplan, visualize, diagnose, Map.of());

      assertThat(briefing)
          .contains("The deploy branches `dev` (web), `stage` (api) are jagt's `deploy` alone.");
    }

    @Test
    void namesTheBaseBranchOfEveryRepositoryOfTheTaskReadOnly() throws Exception {
      Files.createDirectories(root.resolve("roles/session"));
      Files.copy(
          Path.of("../../roles/session/brief.md.dist"),
          root.resolve("roles/session/brief.md.dist"));

      String briefing =
          agent.of(plainTask, web, List.of(web, api), autoplan, visualize, diagnose, Map.of());

      assertThat(briefing)
          .contains("The base branches `origin/main` (web), `origin/develop` (api) are read-only.");
    }

    @Test
    void saysNothingOfDeployBranchWhenTheTaskHasNone() throws Exception {
      Files.createDirectories(root.resolve("roles/session"));
      Files.copy(
          Path.of("../../roles/session/brief.md.dist"),
          root.resolve("roles/session/brief.md.dist"));
      NewRepo repo =
          new NewRepo(
              "web",
              new ProjectConfig("/repo/web", "origin/main", null, List.of()),
              Path.of("/repo/web"),
              Path.of("/w/ABC-42"),
              Path.of("/repo/web/.git"),
              "origin/main",
              "git@host:g/web.git",
              true);

      String briefing =
          agent.of(plainTask, repo, List.of(repo), autoplan, visualize, diagnose, Map.of());

      assertThat(briefing).doesNotContain("deploy branch");
    }

    @Test
    void keepsTheBranchRuleWhereTheHumansCopyDropsIt() throws Exception {
      Files.createDirectories(root.resolve("roles/session"));
      Files.writeString(
          root.resolve("roles/session/brief.md"), "## context\n\n<rules>\n1. Work.\n</rules>\n");

      String briefing =
          agent.of(plainTask, web, List.of(web), autoplan, visualize, diagnose, Map.of());

      assertThat(briefing).contains("1. Work.", "<hard_safety>", "push only to `ABC-42`");
    }

    @Test
    void keepsTheCredentialEnvironmentAndDataRulesWhereTheHumansCopyDropsThem() throws Exception {
      Files.createDirectories(root.resolve("roles/session"));
      Files.writeString(
          root.resolve("roles/session/brief.md"), "## context\n\n<rules>\n1. Work.\n</rules>\n");

      String briefing =
          agent.of(plainTask, web, List.of(web), autoplan, visualize, diagnose, Map.of());

      assertThat(briefing)
          .contains(
              "A credential is named by its variable",
              "exposing a secret or the environment is a question",
              "Project data goes to no host the project does not already call");
    }
  }

  @Nested
  class PlanFirstSwitches {
    @Test
    void asksForPlanFirstWhenAutoplanIsOnNamingTheFileCount() throws Exception {
      Files.createDirectories(root.resolve("roles/session"));
      Files.copy(
          Path.of("../../roles/session/brief.md.dist"),
          root.resolve("roles/session/brief.md.dist"));

      String briefing =
          agent.of(
              plainTask,
              web,
              List.of(web),
              new AutoplanConfig(true, 12),
              visualize,
              diagnose,
              Map.of());

      assertThat(briefing)
          .contains("plan first if the task changes more than 12 files")
          .contains("report IN_PROGRESS with outcome `no_plan`");
    }

    @Test
    void tellsTheSessionToPlanFirstWhenTheTaskWasOpenedInPlanMode() throws Exception {
      Files.createDirectories(root.resolve("roles/session"));
      Files.copy(
          Path.of("../../roles/session/brief.md.dist"),
          root.resolve("roles/session/brief.md.dist"));

      String briefing =
          agent.of(
              NewTask.builder("ABC-42", "web").mode("plan").build(),
              web,
              List.of(web),
              autoplan,
              visualize,
              diagnose,
              Map.of());

      assertThat(briefing).contains("PLAN FIRST: the human asked for a plan.");
    }

    @Test
    void saysNothingOfPlanningFirstWhenTheTaskWasOpenedInAutoMode() throws Exception {
      Files.createDirectories(root.resolve("roles/session"));
      Files.copy(
          Path.of("../../roles/session/brief.md.dist"),
          root.resolve("roles/session/brief.md.dist"));

      String briefing =
          agent.of(
              NewTask.builder("ABC-42", "web").mode("auto").build(),
              web,
              List.of(web),
              autoplan,
              visualize,
              diagnose,
              Map.of());

      assertThat(briefing).doesNotContain("PLAN FIRST");
    }

    @Test
    void asksTheSessionOfTrackerTasksToJudgeTheTicketFirstAndNeverToSkipThePlan() throws Exception {
      Files.createDirectories(root.resolve("roles/session"));
      Files.copy(
          Path.of("../../roles/session/brief.md.dist"),
          root.resolve("roles/session/brief.md.dist"));

      String briefing =
          OriginContext.as(
              ActionOrigin.TRACKER,
              () ->
                  agent.of(plainTask, web, List.of(web), autoplan, visualize, diagnose, Map.of()));

      assertThat(briefing)
          .contains("JUDGE FIRST", "`verdict: unsound — <what is wrong>`", "`outcome=question`")
          .contains("never `no_plan`");
    }

    @Test
    void asksNoJudgementOfTasksHumansOpen() throws Exception {
      Files.createDirectories(root.resolve("roles/session"));
      Files.copy(
          Path.of("../../roles/session/brief.md.dist"),
          root.resolve("roles/session/brief.md.dist"));

      String briefing =
          OriginContext.as(
              ActionOrigin.BOARD,
              () ->
                  agent.of(plainTask, web, List.of(web), autoplan, visualize, diagnose, Map.of()));

      assertThat(briefing).doesNotContain("JUDGE FIRST");
    }

    @Test
    void saysNothingOfAutoplanWhenItIsLeftAtItsDefault() throws Exception {
      Files.createDirectories(root.resolve("roles/session"));
      Files.copy(
          Path.of("../../roles/session/brief.md.dist"),
          root.resolve("roles/session/brief.md.dist"));

      String briefing =
          agent.of(plainTask, web, List.of(web), autoplan, visualize, diagnose, Map.of());

      assertThat(briefing).doesNotContain("AUTOPLAN");
    }

    @Test
    void asksForTheJudgementOfEverySwitchThatIsOnInTheFirstReportAndThePlanHandBack()
        throws Exception {
      Files.createDirectories(root.resolve("roles/session"));
      Files.copy(
          Path.of("../../roles/session/brief.md.dist"),
          root.resolve("roles/session/brief.md.dist"));

      String briefing =
          agent.of(plainTask, web, List.of(web), autoplan, visualizeOn, diagnose, Map.of());

      assertThat(briefing)
          .contains(
              "first status report and the one handing back a plan carry `switches`: for each of"
                  + " visualize");
    }
  }

  @Nested
  class ProjectAndRepositoryNames {
    @Test
    void namesTheOtherWorktreesOfTaskAndNotTheOneTheAgentRunsIn() throws Exception {
      Files.createDirectories(root.resolve("roles/session"));
      Files.copy(
          Path.of("../../roles/session/brief.md.dist"),
          root.resolve("roles/session/brief.md.dist"));

      String briefing =
          agent.of(plainTask, web, List.of(web, api), autoplan, visualize, diagnose, Map.of());

      assertThat(briefing)
          .contains("- This task ALSO works in these worktrees")
          .contains("  - api: /w/ABC-42-api (cut from origin/develop)")
          .doesNotContain("  - web:");
    }

    @Test
    void saysTaskWorksInOneRepositoryOnlyWhereItHasNoOther() throws Exception {
      Files.createDirectories(root.resolve("roles/session"));
      Files.copy(
          Path.of("../../roles/session/brief.md.dist"),
          root.resolve("roles/session/brief.md.dist"));

      String briefing =
          agent.of(plainTask, web, List.of(web), autoplan, visualize, diagnose, Map.of());

      assertThat(briefing)
          .contains("- This task works in this repository only.")
          .doesNotContain("ALSO works");
    }

    @Test
    void tellsTaskWithNoRepositoryToNameEveryProjectItChangesInItsPlan() throws Exception {
      Files.createDirectories(root.resolve("roles/session"));
      Files.copy(
          Path.of("../../roles/session/brief.md.dist"),
          root.resolve("roles/session/brief.md.dist"));
      String briefing =
          new SubAgentBriefing(
                  new SessionBrief(
                      new OrchestratorPaths(
                          OrchestratorProperties.defaults().withRoot(root.toString()), host)),
                  scenarios,
                  new OrchestratorPaths(
                      OrchestratorProperties.defaults().withRoot(root.toString()), host),
                  new BoardUrl("8290", ""))
              .ofScratch(
                  NewTask.unplacedBuilder("ABC-42").mode("plan").build(),
                  AutoplanConfig.defaults(),
                  VisualizeConfig.defaults(),
                  DiagnoseConfig.defaults(),
                  Map.of());

      assertThat(briefing)
          .contains("## Repositories", "- [changed] <key>", "registered in", "No git of any kind")
          .contains("PLAN FIRST", "ASKING IS STOPPING", "no repository");
    }

    @Test
    void listsEachOtherProjectWithItsAboutOrPathAndWhereToReadItLeavingOutTheOnesItHolds()
        throws Exception {
      Files.createDirectories(root.resolve("roles/session"));
      Files.copy(
          Path.of("../../roles/session/brief.md.dist"),
          root.resolve("roles/session/brief.md.dist"));
      ProjectConfig docs =
          new ProjectConfig(
              new ProjectConfig.Repository(
                  "/repo/docs",
                  List.of(),
                  "the user guide",
                  List.of(),
                  List.of(),
                  null,
                  null,
                  null),
              new ProjectConfig.Branches("origin/main", null, null),
              ProjectConfig.CodeHost.defaults(),
              new ProjectConfig.Verify(List.of(), null, List.of()),
              new ProjectConfig.Setup(List.of(), null, List.of(), List.of(), null));

      String briefing =
          agent.of(
              plainTask,
              web,
              List.of(web),
              autoplan,
              visualize,
              diagnose,
              Map.of("web", web.config(), "api", api.config(), "docs", docs));

      assertThat(briefing)
          .contains(
              "`api` — read at /repo/api on origin/develop",
              "`docs` — the user guide, read at /repo/docs on origin/main")
          .doesNotContain("`web` —", "list_projects");
    }

    @Test
    void namesEveryRegisteredProjectToTaskWithNoRepository() throws Exception {
      Files.createDirectories(root.resolve("roles/session"));
      Files.copy(
          Path.of("../../roles/session/brief.md.dist"),
          root.resolve("roles/session/brief.md.dist"));

      String briefing =
          agent.ofScratch(
              NewTask.unplacedBuilder("ABC-42").build(),
              autoplan,
              visualize,
              diagnose,
              new TreeMap<>(Map.of("web", web.config(), "api", api.config())));

      assertThat(briefing).contains("(registered: `api`, `web`)").doesNotContain("list_projects");
    }

    @Test
    void saysThereIsNothingToAskForWhenTheTaskHoldsEveryProject() throws Exception {
      Files.createDirectories(root.resolve("roles/session"));
      Files.copy(
          Path.of("../../roles/session/brief.md.dist"),
          root.resolve("roles/session/brief.md.dist"));

      String briefing =
          agent.of(
              plainTask,
              web,
              List.of(web),
              autoplan,
              visualize,
              diagnose,
              Map.of("web", web.config()));

      assertThat(briefing)
          .contains("No other project is configured: there is no repository to ask for.");
    }
  }

  @Nested
  class VisualizeAndDiagnose {
    @ParameterizedTest
    @ValueSource(
        strings = {
          "write `task_visual.md` in the worktree as part of the plan when you plan first, else"
              + " before your first edit",
          "A two-line bug fix is not.",
          "A new or changed table, or a call between servers, services or a database, always is,",
          "an ER diagram draws every reference between the tables, a sequence diagram every call",
          "The picture repeats the plan and never replaces it: plan.md holds every field"
        })
    void asksForPictureByVisualizeRulesWhenVisualizeIsOn(String rule) throws Exception {
      Files.createDirectories(root.resolve("roles/session"));
      Files.copy(
          Path.of("../../roles/session/brief.md.dist"),
          root.resolve("roles/session/brief.md.dist"));

      String briefing =
          agent.of(plainTask, web, List.of(web), autoplan, visualizeOn, diagnose, Map.of());

      assertThat(briefing).contains(rule);
    }

    @Test
    void requiresPlanToNameEveryFieldAsOneSourceTargetRow() throws Exception {
      Files.createDirectories(root.resolve("roles/session"));
      Files.copy(
          Path.of("../../roles/session/brief.md.dist"),
          root.resolve("roles/session/brief.md.dist"));

      String briefing =
          agent.of(plainTask, web, List.of(web), autoplan, visualize, diagnose, Map.of());

      assertThat(briefing)
          .contains("`plan.md` covering the whole task: every field, value and behaviour")
          .contains("a mapping as one `source -> target` row each")
          .contains("tagged `[here]` with what it covers");
    }

    @Test
    void saysNothingOfPictureWhenVisualizeIsLeftAtItsDefault() throws Exception {
      Files.createDirectories(root.resolve("roles/session"));
      Files.copy(
          Path.of("../../roles/session/brief.md.dist"),
          root.resolve("roles/session/brief.md.dist"));

      String briefing =
          agent.of(plainTask, web, List.of(web), autoplan, visualize, diagnose, Map.of());

      assertThat(briefing).doesNotContain("VISUALIZE").doesNotContain("task_visual.md");
    }

    @Test
    void asksForFactsAndControlBeforeCauseWhenDiagnoseIsOn() throws Exception {
      Files.createDirectories(root.resolve("roles/session"));
      Files.copy(
          Path.of("../../roles/session/brief.md.dist"),
          root.resolve("roles/session/brief.md.dist"));

      String briefing =
          agent.of(
              plainTask,
              web,
              List.of(web),
              autoplan,
              visualize,
              new DiagnoseConfig(true),
              Map.of());

      assertThat(briefing)
          .contains("DIAGNOSE: a bug is diagnosed from facts before code.")
          .contains("A repro counts only when it shows the report's signal.");
    }

    @Test
    void saysNothingOfDiagnosingWhenDiagnoseIsLeftAtItsDefault() throws Exception {
      Files.createDirectories(root.resolve("roles/session"));
      Files.copy(
          Path.of("../../roles/session/brief.md.dist"),
          root.resolve("roles/session/brief.md.dist"));

      String briefing =
          agent.of(plainTask, web, List.of(web), autoplan, visualize, diagnose, Map.of());

      assertThat(briefing).doesNotContain("DIAGNOSE");
    }
  }
}
