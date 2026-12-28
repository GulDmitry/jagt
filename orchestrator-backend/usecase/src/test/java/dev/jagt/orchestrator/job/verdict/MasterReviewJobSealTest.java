package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.review.ArbiterConfig;
import dev.jagt.orchestrator.flow.role.MasterPhase;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterPanel;
import dev.jagt.orchestrator.service.master.MasterReview;
import dev.jagt.orchestrator.service.master.ReviewSeal;
import dev.jagt.orchestrator.service.master.StoredReview;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.Turn;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MasterReviewJobSealTest {

  @TempDir private Path root;

  @Test
  void settlesTheMastersSealAgainstTheVerdictFileOnEveryTick() throws Exception {
    StateService state = stateService().withRoot(root).build();
    MasterReview reviews = new MasterReview(new ReviewSeal(state));
    TaskState sealed =
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.REVIEW_PENDING)
            .standing(sb -> sb.lastActiveAt(2_000L))
            .build()
            .withWork(
                w -> w.withTurn(new Turn("round-not-ready", 5, "", 5_000, Map.of(), List.of())));
    state.putTask("ABC-1", sealed);
    reviews.write("ABC-1", sealed, new StoredReview(5, "", "", "", List.of()), "");
    Files.delete(root.resolve(".jagt").resolve("master-review.json"));
    ConfigService config = mock(ConfigService.class);
    MasterReviewJob job =
        new MasterReviewJob(
            state, config, mock(MasterPanel.class), reviews, mock(MasterRuling.class));
    when(config.load())
        .thenReturn(
            ConfigFile.defaults().withArbiter(new ArbiterConfig("judge", null, null, null, null)));

    job.run();

    assertThat(MasterPhase.of(state.task("ABC-1").orElseThrow())).isEqualTo(MasterPhase.STANDS_IN);
  }
}
