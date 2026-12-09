package dev.jagt.orchestrator.job.review;

import static dev.jagt.orchestrator.job.review.TestYourMoveJobBuilder.yourMoveJob;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.notify.Notifications;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterReview;
import dev.jagt.orchestrator.service.master.ReviewSeal;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.testing.FakeClock;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.Getter;

@Getter
public final class FakeYourMoveWorld {

  private final Notifications notifications = mock(Notifications.class);
  private final WorktreeChanges worktreeChanges = mock(WorktreeChanges.class);
  private final ConfigService configService = mock(ConfigService.class);
  private final FakeClock clock = new FakeClock();
  private final StateService state;
  private final MasterReview reviews;
  private final String worktree;
  private YourMoveJob job;

  public FakeYourMoveWorld(Path root) throws IOException {
    state = stateService().withRoot(root).build();
    reviews = new MasterReview(new ReviewSeal(state));
    Files.createDirectories(root.resolve("wt"));
    worktree = root.resolve("wt").toString();
    configured(yourMoveJob());
  }

  public YourMoveJob configured(TestYourMoveJobBuilder builder) {
    when(configService.load()).thenReturn(builder.config());
    job = builder.build(state, notifications, worktreeChanges, configService, clock);
    return job;
  }
}
