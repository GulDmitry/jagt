package dev.jagt.orchestrator.capability.ship;

import static dev.jagt.orchestrator.service.TestRepoChangeBuilder.repoChange;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.turn.Step;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ShipServiceRepositoriesTest {

  @TempDir private Path root;
  private ShipWorldModel world;

  @BeforeEach
  void oneProjectAndTasksAddressedByTheirId() {
    world = ShipWorldModel.of(root);
  }

  @Test
  void namesEveryRepositoryTheTaskSpansSoNoneIsLeftUnshipped() {
    world.tasks().holdsTwoRepositories("Widget layout is off");

    world.ships().ship("ABC-42");

    assertThat(world.tasks().instructionShipped())
        .contains("demo: /wt, merges into main")
        .contains("web: /wt-web, merges into master")
        .contains("a repository left behind is a half-shipped task");
  }

  @Test
  void leavesOutTheRepositoryHoldingNothingSoNoEmptyRequestIsOpened() {
    world.tasks().holdsTwoRepositories("Widget layout is off");
    when(world.changes().snapshot("web", "/wt-web", "master"))
        .thenReturn(repoChange("web").build());

    Outcome outcome = world.ships().ship("ABC-42");

    assertThat(world.tasks().instructionShipped())
        .contains("demo: /wt")
        .doesNotContain("web: /wt-web");
    assertThat(outcome.message()).contains("nothing to ship in web");
  }

  @Test
  void shipsNothingWhereNoCaseSendsTheShipAtTheTasksStatus() {
    when(world.relay().write(anyString(), any(Step.class), anyString(), any(SessionStanding.class)))
        .thenReturn(false);
    world
        .state()
        .putTask(
            "ABC-42",
            TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
                .ticket(tb -> tb.title("t"))
                .build());

    Outcome outcome = world.ships().ship("ABC-42");

    assertThat(outcome.kind()).isEqualTo(Outcome.Kind.NOTHING);
    assertThat(outcome.message()).contains("no case sends ship at REVIEW_PENDING");
  }

  @Test
  void shipsNothingWhenNoRepositoryOfTheTaskHoldsWork() {
    world
        .state()
        .putTask(
            "ABC-42",
            TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
                .ticket(tb -> tb.title("t"))
                .build());
    when(world.changes().snapshot("demo", "/wt", "main")).thenReturn(repoChange("demo").build());

    Outcome outcome = world.ships().ship("ABC-42");

    assertThat(outcome.kind()).isEqualTo(Outcome.Kind.NOTHING);
    assertThat(outcome.message()).contains("nothing to ship");
    verify(world.relay(), never())
        .write(anyString(), any(Step.class), anyString(), any(SessionStanding.class));
  }

  @Test
  void refusesToShipWhereGitCannotReadOneRepositoryAndRelaysNothing() {
    world
        .state()
        .putTask(
            "ABC-42",
            TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
                .ticket(tb -> tb.title("t"))
                .build());
    when(world.changes().snapshot("demo", "/wt", "main"))
        .thenReturn(repoChange("demo").unreadable());

    Outcome outcome = world.ships().ship("ABC-42");

    assertThat(outcome.kind()).isEqualTo(Outcome.Kind.NOTHING);
    assertThat(outcome.message()).contains("git cannot read demo");
    verify(world.relay(), never())
        .write(anyString(), any(Step.class), anyString(), any(SessionStanding.class));
  }

  @Test
  void shipsRepositoryAlreadyInReviewEvenWhenItHoldsNothingNew() {
    world
        .state()
        .putTask(
            "ABC-42",
            TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
                .repos(
                    List.of(
                        new TaskRepo(
                            "demo",
                            "/wt",
                            "git@host:demo/demo.git",
                            "https://code.example/demo/-/merge_requests/1")))
                .ticket(tb -> tb.title("t"))
                .build());

    Outcome outcome = world.ships().ship("ABC-42");

    assertThat(outcome.kind()).isEqualTo(Outcome.Kind.RELAYED);
    verify(world.relay())
        .write(
            eq("ABC-42"),
            eq(Step.SHIP),
            contains("its request is already open"),
            any(SessionStanding.class));
  }

  @Test
  void opensOneNewRequestWhereTheMergedRequestsRepositoryHoldsNewWork() {
    world
        .state()
        .putTask(
            "ABC-42",
            TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEWED)
                .repos(
                    List.of(
                        new TaskRepo("demo", "/wt", null, "http://mr/1"),
                        new TaskRepo("web", "/wt-web", null, "http://mr/2").withMergedByHost()))
                .ticket(tb -> tb.title("t"))
                .build());
    when(world.changes().snapshot("web", "/wt-web", "master"))
        .thenReturn(repoChange("web").withAheadOfTarget(true).build());

    world.ships().ship("ABC-42");

    assertThat(world.tasks().instructionShipped())
        .contains("demo: /wt, merges into main — its request is already open")
        .contains("web: /wt-web, merges into master — NO request yet, open one");
  }

  @Test
  void leavesOutTheMergedRequestsRepositoryThatHoldsNoNewWork() {
    world
        .state()
        .putTask(
            "ABC-42",
            TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEWED)
                .repos(
                    List.of(
                        new TaskRepo("demo", "/wt", null, "http://mr/1"),
                        new TaskRepo("web", "/wt-web", null, "http://mr/2").withMergedByHost()))
                .ticket(tb -> tb.title("t"))
                .build());
    when(world.changes().snapshot("web", "/wt-web", "master"))
        .thenReturn(repoChange("web").build());

    Outcome outcome = world.ships().ship("ABC-42");

    assertThat(world.tasks().instructionShipped()).doesNotContain("web: /wt-web");
    assertThat(outcome.message()).contains("nothing to ship in web");
  }

  @Test
  void namesTheExactTitleAndTheRepositoryWhoseRequestIsStillMissing() {
    String instruction =
        ShipFacts.of(
            "ABC-42 Widget layout is off",
            "ABC-42",
            List.of(new ShipTarget("demo", "/wt", "dev", false, true, true)),
            false,
            "");

    assertThat(instruction)
        .contains("EXACTLY \"ABC-42 Widget layout is off\"")
        .contains("demo: /wt, merges into dev — NO request yet, open one");
  }

  @Test
  void tellsTheAgentWhichRepositoryOfTwoRepoTaskIsRoundBehind() {
    String instruction =
        ShipFacts.of(
            "ABC-42 Widget layout is off",
            "ABC-42",
            List.of(
                new ShipTarget("demo", "/wt", "dev", true, true, true),
                new ShipTarget("web", "/wt-web", "dev", false, true, true)),
            true,
            "");

    assertThat(instruction)
        .contains("demo: /wt, merges into dev — its request is already open")
        .contains("web: /wt-web, merges into dev — NO request yet, open one");
  }
}
