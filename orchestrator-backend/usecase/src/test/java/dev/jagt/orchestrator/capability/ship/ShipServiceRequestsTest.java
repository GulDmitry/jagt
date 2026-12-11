package dev.jagt.orchestrator.capability.ship;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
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
import org.mockito.ArgumentCaptor;

class ShipServiceRequestsTest {

  @TempDir private Path root;
  private FakeShipWorld world;

  @BeforeEach
  void oneProjectAndTasksAddressedByTheirId() {
    world = FakeShipWorld.of(root);
  }

  @Test
  void speaksOfOneRequestWhereOnlyOneRepositoryCarriesWork() {
    world
        .state()
        .putTask(
            "ABC-42",
            TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
                .ticket(tb -> tb.title("t"))
                .build());

    Outcome outcome = world.ships().ship("ABC-42");

    assertThat(outcome.message())
        .contains("until it reports the request")
        .doesNotContain("requests");
  }

  @Test
  void speaksOfRequestsWhereSeveralRepositoriesCarryWork() {
    world
        .state()
        .putTask(
            "ABC-42",
            TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
                .repos(
                    List.of(
                        TaskRepo.of("demo", "/wt").withRemoteUrl("git@host:demo/demo.git"),
                        TaskRepo.of("web", "/wt-web").withRemoteUrl("git@host:demo/web.git")))
                .ticket(tb -> tb.title("t"))
                .build());

    Outcome outcome = world.ships().ship("ABC-42");

    assertThat(outcome.message()).contains("until it reports the requests");
  }

  @Test
  void asksForNoPushAndNoRequestFromRepositoryWithNoRemote() {
    String instruction =
        ShipFacts.of(
            "ABC-42 Widget layout is off",
            "ABC-42",
            List.of(new ShipTarget("demo", "/wt", "dev", false, false, false)),
            false,
            "");

    assertThat(instruction)
        .contains("Push nothing: no repository of this task has a remote.")
        .contains("demo: /wt, merges into dev — it has no remote: push nothing and open NO request")
        .doesNotContain("Push branch");
  }

  @Test
  void asksForTheRequestMapWhereOnlyOneRepositoryOfTwoRepoTaskCarriesWork() {
    world
        .state()
        .putTask(
            "ABC-42",
            TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
                .repos(
                    List.of(
                        TaskRepo.of("demo", "/wt").withRemoteUrl("git@host:demo/demo.git"),
                        TaskRepo.of("web", "/wt-web").withRemoteUrl("git@host:demo/web.git")))
                .ticket(tb -> tb.title("t"))
                .build());
    when(world.changes().holdsWork("web", "/wt-web", "master")).thenReturn(false);

    world.ships().ship("ABC-42");

    ArgumentCaptor<String> instruction = ArgumentCaptor.captor();
    verify(world.relay())
        .write(eq("ABC-42"), eq(Step.SHIP), instruction.capture(), any(SessionStanding.class));
    assertThat(instruction.getValue())
        .contains("reviewRequests={\"demo\": \"<its url>\"}")
        .doesNotContain("reviewRequestUrl");
  }

  @Test
  void asksForTheBareRequestUrlWhereTheTaskHasOneRepository() {
    world
        .state()
        .putTask(
            "ABC-42",
            TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
                .ticket(tb -> tb.title("t"))
                .build());

    world.ships().ship("ABC-42");

    ArgumentCaptor<String> instruction = ArgumentCaptor.captor();
    verify(world.relay())
        .write(eq("ABC-42"), eq(Step.SHIP), instruction.capture(), any(SessionStanding.class));
    assertThat(instruction.getValue())
        .contains("reviewRequestUrl=<the url>")
        .doesNotContain("reviewRequests=");
  }
}
