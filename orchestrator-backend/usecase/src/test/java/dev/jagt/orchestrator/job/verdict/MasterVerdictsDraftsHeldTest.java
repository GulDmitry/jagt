package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.job.verdict.TestMasterVerdictsBuilder.masterVerdicts;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.master.MasterShip;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterDecisions;
import dev.jagt.orchestrator.service.master.ShipResult;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MasterVerdictsDraftsHeldTest {

  @TempDir private Path root;

  @ParameterizedTest
  @CsvSource({"deploy, UNOWNED, roles.master.mine keeps no reply", "reply, none, ''"})
  void repliesHeldForYouStopTheTaskUnownedNamingReplyUnlessMineKeepsReply(
      String kept, String expected, String evidence) throws Exception {
    MasterShip ship = mock(MasterShip.class);
    TestMasterVerdictsBuilder round = masterVerdicts().withRoot(root);
    StateService state = stateService().withRoot(root).build();
    TaskState reviewPending = round.reviewPending();
    state.putTask("ABC-42", reviewPending);
    when(ship.ship("ABC-42", reviewPending)).thenReturn(ShipResult.DRAFTS_HELD);
    var mine = new ConfigFile.ArbiterConfig("act", null, null, List.of(kept), null);

    round
        .verdicts(state, mock(), mock(), ship, new MasterDecisions(mock()), mock())
        .act("ABC-42", reviewPending, round.ready(1), mine);

    Optional<TaskStop> stop =
        Optional.ofNullable(state.task("ABC-42").orElseThrow().standing().pendingStop());
    assertThat(stop.map(found -> found.trigger().name()).orElse("none")).isEqualTo(expected);
    assertThat(stop.map(TaskStop::evidence).orElse("")).contains(evidence);
  }
}
