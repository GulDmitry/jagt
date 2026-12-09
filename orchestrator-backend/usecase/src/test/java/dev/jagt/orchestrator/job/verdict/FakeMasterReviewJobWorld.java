package dev.jagt.orchestrator.job.verdict;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Press;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Verdict;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterPanel;
import dev.jagt.orchestrator.service.master.MasterReview;
import dev.jagt.orchestrator.service.master.ReviewSeal;
import dev.jagt.orchestrator.service.master.RoleRead;
import java.nio.file.Path;
import java.util.List;
import lombok.Getter;

@Getter
public final class FakeMasterReviewJobWorld {

  private final ConfigService config = mock(ConfigService.class);
  private final MasterPanel panel = mock(MasterPanel.class);
  private final MasterRuling verdicts = mock(MasterRuling.class);
  private final RoleRead acceptanceReady =
      new RoleRead(
          "acceptance", new Judgement("", Verdict.READY, List.of(), "", List.of(), "", Press.NONE));
  private final StateService state;
  private final MasterReview reviews;
  private final MasterReviewJob job;

  public FakeMasterReviewJobWorld(Path root) {
    state = stateService().withRoot(root).build();
    reviews = new MasterReview(new ReviewSeal(state));
    job = new MasterReviewJob(state, config, panel, reviews, verdicts);
  }
}
