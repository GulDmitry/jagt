package dev.jagt.orchestrator.job.review;

import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.notify.FakeChannelDriver;
import dev.jagt.orchestrator.testing.FakeAssistants;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeTaskWindows;
import dev.jagt.orchestrator.testing.FakeWindowInput;
import dev.jagt.orchestrator.testing.FakeWindowScreen;
import java.util.concurrent.ScheduledExecutorService;
import lombok.Getter;

@Getter
final class FakeJobFakes {

  private final FakeClock clock = new FakeClock();
  private final FakeChannelDriver driver = new FakeChannelDriver();
  private final FakeTaskWindows windows = new FakeTaskWindows();
  private final FakeWindowScreen screen = new FakeWindowScreen();
  private final FakeWindowInput input = new FakeWindowInput();
  private final FakeAssistants assistants = new FakeAssistants();
  private final ScheduledExecutorService retries = mock(ScheduledExecutorService.class);
}
