package dev.jagt.orchestrator.job.review;

import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.testing.AssistantsModel;
import dev.jagt.orchestrator.testing.FakeChannelDriver;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeTaskWindows;
import dev.jagt.orchestrator.testing.FakeWindowInput;
import dev.jagt.orchestrator.testing.FakeWindowScreen;
import java.util.concurrent.ScheduledExecutorService;
import lombok.Getter;

@Getter
final class JobFakesModel {

  private final FakeClock clock = new FakeClock();
  private final FakeChannelDriver driver = new FakeChannelDriver();
  private final FakeTaskWindows windows = new FakeTaskWindows();
  private final FakeWindowScreen screen = new FakeWindowScreen();
  private final FakeWindowInput input = new FakeWindowInput();
  private final AssistantsModel assistants = new AssistantsModel();
  private final ScheduledExecutorService retries = mock(ScheduledExecutorService.class);
}
