package dev.jagt.orchestrator.capability.ship;

import static dev.jagt.orchestrator.service.TestRepoChangeBuilder.repoChange;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ShipServiceRequestsTest {

  @TempDir private Path root;
  private ShipWorldModel world;

  @BeforeEach
  void oneProjectAndTasksAddressedByTheirId() {
    world = ShipWorldModel.of(root);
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
    world.tasks().holdsTwoRepositories("t");

    Outcome outcome = world.ships().ship("ABC-42");

    assertThat(outcome.message()).contains("until it reports the requests");
  }

  @Test
  void asksForNoPushAndNoRequestFromRepositoryWithNoRemote() {
    String instruction =
        ShipFacts.of(
            "ABC-42 Widget layout is off",
            "ABC-42",
            List.of(new ShipTarget("demo", "/wt", "dev", false, false, false, false)),
            false,
            "",
            "");

    assertThat(instruction)
        .contains("Push nothing: no repository of this task has a remote.")
        .contains("demo: /wt, merges into dev — it has no remote: push nothing and open NO request")
        .doesNotContain("Push branch");
  }

  @Test
  void asksForTheRequestMapWhereOnlyOneRepositoryOfTwoRepoTaskCarriesWork() {
    world.tasks().holdsTwoRepositories("t");
    when(world.changes().snapshot("web", "/wt-web", "master"))
        .thenReturn(repoChange("web").build());

    world.ships().ship("ABC-42");

    assertThat(world.tasks().instructionShipped())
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

    assertThat(world.tasks().instructionShipped())
        .contains("reviewRequestUrl=<the url>")
        .doesNotContain("reviewRequests=");
  }
}
