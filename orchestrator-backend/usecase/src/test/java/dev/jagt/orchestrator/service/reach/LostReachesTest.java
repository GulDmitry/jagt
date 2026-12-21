package dev.jagt.orchestrator.service.reach;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.port.reach.ReachNeed;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class LostReachesTest {

  @Test
  void listsEveryLostReachWithTheTasksItHolds() {
    ReachLedger ledger = new ReachLedger();
    ledger.lost(
        new ReachLost("gh", "git.example.test", List.of("gh auth login"), "token rejected")
            .withProject("app"));
    ledger.lost(
        new ReachLost(
                "tracker",
                "tracker.example.test",
                List.of(),
                "token expired",
                0L,
                ReachLost.Scope.defaults())
            .withNeed(ReachNeed.OPTIONAL)
            .withVariable("TRACKER_TOKEN"));
    StateService state = mock(StateService.class);
    when(state.tasks())
        .thenReturn(
            Map.of(
                "ABC-42",
                TaskStateBuilder.of("app", "/wt", TaskStatus.REVIEWED)
                    .repos(
                        List.of(
                            new TaskRepo(
                                "app", "/wt", "https://git.example.test/team/app.git", null)))
                    .build()));

    String listed = new LostReaches(ledger, new ReachHold(ledger), state).section();

    assertThat(listed)
        .contains(
            "project=app seam=gh host=git.example.test need=needed cause=token rejected"
                + " fix=gh auth login holds=ABC-42",
            "project=- seam=tracker host=tracker.example.test need=optional cause=token expired"
                + " fix=- variable=TRACKER_TOKEN holds=-");
  }
}
