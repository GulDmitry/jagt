package dev.jagt.orchestrator.service.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.source.ConfigSource;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.SessionScreens;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.StatusChange;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TaskViewsTest {

  @TempDir private Path worktree;

  private final StateService stateService = mock(StateService.class);
  private final ConfigService configService = mock(ConfigService.class);
  private final SessionScreens screens = mock(SessionScreens.class);
  private TaskViews views;

  @BeforeEach
  void setUp() {
    views = TestTaskViewsBuilder.defaults().build(stateService, configService, screens);
    when(stateService.tasks())
        .thenReturn(
            Map.of(
                "ABC-1",
                TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING)
                    .build()));
    when(configService.load()).thenReturn(ConfigFile.defaults());
  }

  @Nested
  class DraftRepliesAnnouncements {
    @Test
    void announcesTheDraftedRepliesWaitingInTheWorktree() throws Exception {
      Files.writeString(worktree.resolve("review_replies.md"), "> rename x\n\nRenamed it.\n");

      assertThat(views.all()).singleElement().extracting("draftedReplies").isEqualTo(true);
    }

    @Test
    void announcesNoDraftedRepliesWhenTheAgentHasWrittenNone() {
      assertThat(views.all()).singleElement().extracting("draftedReplies").isEqualTo(false);
    }

    @Test
    void carriesWhenTheDraftedRepliesWereLastWritten() throws Exception {
      Path replies =
          Files.writeString(worktree.resolve("review_replies.md"), "> rename x\n\nRenamed it.\n");
      Files.setLastModifiedTime(replies, FileTime.fromMillis(1_700_000_000_000L));

      assertThat(views.all())
          .singleElement()
          .extracting(view -> view.replies().repliesWrittenAt())
          .isEqualTo(1_700_000_000_000L);
    }

    @Test
    void carriesNoWriteTimeWhenTheAgentHasWrittenNoReplies() {
      assertThat(views.all())
          .singleElement()
          .extracting(view -> view.replies().repliesWrittenAt())
          .isEqualTo(0L);
    }
  }

  @Nested
  class KeptRightsOnTheCard {
    @BeforeEach
    void theMasterActs() {
      when(configService.load())
          .thenReturn(
              ConfigFile.defaults()
                  .withArbiter(
                      new ConfigFile.ArbiterConfig(
                          "act",
                          null,
                          null,
                          List.of("scope", "plan", "replan", "deploy", "revert"),
                          null)));
    }

    @Test
    @Tag("scenario:board-workspace/a-card-names-the-rights-you-keep")
    void listsTheHandableRightsMineKeepsWhereNoneIsHanded() {
      assertThat(views.all())
          .singleElement()
          .extracting(view -> view.rights().kept())
          .isEqualTo(List.of("scope", "plan", "replan"));
    }

    @Test
    @Tag("scenario:board-workspace/a-card-names-the-rights-you-keep")
    void dropsTheRightHandedToTheMasterFromTheKeptOnesAndListsItHanded() {
      TaskState task =
          TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING)
              .build()
              .withWork(w -> w.withMaster(w.arbiterOrNone().withHanded("replan", true)));
      when(stateService.tasks()).thenReturn(Map.of("ABC-1", task));

      assertThat(views.all())
          .singleElement()
          .extracting(view -> view.rights().kept(), view -> view.rights().handed())
          .containsExactly(List.of("scope", "plan"), List.of("replan"));
    }
  }

  @Nested
  class OptionsOnTheCard {
    @Test
    @Tag("scenario:board-workspace/options-stand-as-chips-under-the-question")
    void carriesTheOptionsAndPickTheSessionWroteInItsNotes() throws Exception {
      Files.writeString(
          worktree.resolve("task_notes.md"), "question:\noption: 3\noption: 5\npick: 5\n");
      TaskState task =
          TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.IN_PROGRESS)
              .standing(sb -> sb.report(AgentReport.QUESTION))
              .build();
      when(stateService.tasks()).thenReturn(Map.of("ABC-1", task));

      assertThat(views.all())
          .singleElement()
          .extracting(view -> view.live().options(), view -> view.live().pick())
          .containsExactly(List.of("3", "5"), "5");
    }

    @Test
    @Tag("scenario:board-workspace/options-stand-as-chips-under-the-question")
    void carriesNoOptionsWhenTheSessionAsksNothing() throws Exception {
      Files.writeString(worktree.resolve("task_notes.md"), "option: 3\noption: 5\npick: 5\n");

      assertThat(views.all())
          .singleElement()
          .extracting(view -> view.live().options())
          .isEqualTo(List.of());
    }

    @Test
    @Tag("scenario:board-workspace/options-stand-as-chips-under-the-question")
    void carriesNoOptionsWhenTheSessionWroteNoNotes() {
      TaskState asked =
          TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING)
              .standing(sb -> sb.report(AgentReport.QUESTION))
              .build();
      when(stateService.tasks()).thenReturn(Map.of("ABC-1", asked));

      assertThat(views.all().get(0).live().options()).isEmpty();
    }
  }

  @Nested
  class TaskLineRendering {
    @Test
    void showsRoundTheMasterHasYetToReadAsItsReview() {
      when(configService.load())
          .thenReturn(
              ConfigFile.defaults()
                  .withArbiter(new ConfigFile.ArbiterConfig("judge", null, null, List.of(), null)));

      assertThat(views.all()).singleElement().extracting("statusLabel").isEqualTo("master review");
    }

    @Test
    void listsEachTaskOnOneLineWithItsAliasAndLegalVerbsButNotItsHistory() {
      TaskState task =
          TaskStateBuilder.of("alpha", "/wt/ABC-1", TaskStatus.REVIEW_PENDING)
              .repos(List.of(TaskRepo.of("alpha", "/wt/ABC-1").withMrUrl("https://host/mr/7")))
              .standing(sb ->
                  sb.message("ready")
                      .history(
                          List.of(
                              new StatusChange(TaskStatus.IN_PROGRESS, 1L, ActionOrigin.BOARD))))
              .ticket(tb -> tb.alias("a1").title("Fix the login"))
              .build();
      when(stateService.tasks()).thenReturn(Map.of("ABC-1", task));
      when(stateService.task("ABC-1")).thenReturn(Optional.of(task));

      assertThat(views.listing())
          .isEqualTo(
              "ABC-1 [REVIEW_PENDING] Fix the login — ready | /wt/ABC-1 https://host/mr/7"
                  + " alias=a1 legal=ship,sweep,pause,done,shelve,focus,respawn,refresh,code,diff");
    }

    @Test
    void cutsTitleAndMessagePastTheirCapsSayingHowManyCharactersWentMissing() {
      TaskState task =
          TaskStateBuilder.of("alpha", "/wt/ABC-1", TaskStatus.REVIEW_PENDING)
              .standing(sb -> sb.message("m".repeat(TaskViews.MAX_MESSAGE + 7)))
              .ticket(tb -> tb.title("t".repeat(TaskViews.MAX_TITLE + 3)))
              .build();
      when(stateService.tasks()).thenReturn(Map.of("ABC-1", task));
      when(stateService.task("ABC-1")).thenReturn(Optional.of(task));

      assertThat(views.listing())
          .contains(
              "t".repeat(TaskViews.MAX_TITLE)
                  + "… 3 more characters — "
                  + "m".repeat(TaskViews.MAX_MESSAGE)
                  + "… 7 more characters");
    }

    @Test
    void listsScenariosAmongTheLegalVerbsWhereAcceptanceIsReady() {
      TaskState task = TaskStateBuilder.of("alpha", "/wt/ABC-1", TaskStatus.REVIEW_PENDING).build();
      when(stateService.tasks()).thenReturn(Map.of("ABC-1", task));
      when(stateService.task("ABC-1")).thenReturn(Optional.of(task));
      TaskViews ready =
          TestTaskViewsBuilder.defaults()
              .withScenariosReady(true)
              .build(stateService, configService, screens);

      assertThat(ready.listing()).contains("pause,done,shelve,scenarios,focus");
    }

    @Test
    void saysThereAreNoTasksWhenNoneIsOpen() {
      when(stateService.tasks()).thenReturn(Map.of());

      assertThat(views.listing()).isEqualTo("no tasks");
    }

    @Test
    void asksForTheDeployConfirmationNamingEachRepositorysDeployBranch() {
      when(stateService.tasks())
          .thenReturn(
              Map.of(
                  "ABC-1",
                  TaskStateBuilder.of("proj", "/wt/ABC-1", TaskStatus.REVIEW_PENDING).build()));
      when(configService.load())
          .thenReturn(
              ConfigFile.defaults()
                  .withProjects(
                      Map.of("proj", new ProjectConfig("/repo", "origin/main", "dev", List.of()))));

      assertThat(views.all())
          .singleElement()
          .extracting("confirmations")
          .asInstanceOf(InstanceOfAssertFactories.MAP)
          .containsEntry("deploy", "Deploy ABC-1?\n\nThis merges and pushes:\nproj → dev");
    }
  }

  @Nested
  @Tag("scenario:board-workspace/a-row-shows-what-its-agent-does")
  class LastScreenLine {
    @Test
    void carriesTheLastNonBlankScreenLineWhenTheAgentWorks() {
      when(stateService.tasks())
          .thenReturn(
              Map.of(
                  "ABC-1",
                  TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.IN_PROGRESS)
                      .build()));
      when(screens.screen("ABC-1"))
          .thenReturn(new Reading.Read<>("Reading files\n  running the tests  \n\n   \n"));

      assertThat(views.snapshot().tasks())
          .singleElement()
          .extracting(view -> view.live().activity())
          .isEqualTo("running the tests");
    }

    @Test
    void cutsTheLineAtFiveHundredCharacters() {
      when(stateService.tasks())
          .thenReturn(
              Map.of(
                  "ABC-1",
                  TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.IN_PROGRESS)
                      .build()));
      when(screens.screen("ABC-1")).thenReturn(new Reading.Read<>("x".repeat(501)));

      assertThat(views.snapshot().tasks())
          .singleElement()
          .extracting(view -> view.live().activity())
          .isEqualTo("x".repeat(500) + "… 1 more characters");
    }

    @Test
    void carriesNoLineWhenTheTaskIsTheHumans() {
      when(screens.screen("ABC-1")).thenReturn(new Reading.Read<>("running the tests"));

      assertThat(views.snapshot().tasks())
          .singleElement()
          .extracting(view -> view.live().activity())
          .isNull();
    }

    @Test
    void carriesNoLineWhenNoWindowHoldsTheSession() {
      when(stateService.tasks())
          .thenReturn(
              Map.of(
                  "ABC-1",
                  TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.IN_PROGRESS)
                      .build()));
      when(screens.screen("ABC-1")).thenReturn(new Reading.Gone<>());

      assertThat(views.snapshot().tasks())
          .singleElement()
          .extracting(view -> view.live().activity())
          .isNull();
    }
  }

  @Nested
  class RenderSafety {
    @Test
    void keepsRenderingWhenTheConfigurationCannotBeRead() {
      when(stateService.tasks())
          .thenReturn(
              Map.of(
                  "ABC-1",
                  TaskStateBuilder.of("proj", "/nowhere/ABC-1-proj", TaskStatus.CI_POLLING)
                      .build()));
      when(configService.load())
          .thenThrow(new ConfigSource.Unreadable("jagt.yml is not valid YAML", null));

      var snapshot = views.snapshot();

      assertThat(snapshot.tasks()).hasSize(1);
      assertThat(snapshot.cadence().enabled()).isFalse();
      assertThat(snapshot.projects()).isEmpty();
    }

    @Test
    void survivesTaskWhoseWorktreeIsAlreadyGone() {
      when(stateService.tasks())
          .thenReturn(
              Map.of(
                  "ABC-1",
                  TaskStateBuilder.of("proj", "/nowhere/ABC-1-proj", TaskStatus.DONE).build()));

      assertThat(views.all()).singleElement().extracting("draftedReplies").isEqualTo(false);
    }
  }
}
