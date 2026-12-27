package dev.jagt.orchestrator.notify.channel;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.channel.Attempt;
import dev.jagt.orchestrator.port.channel.ChannelAddress;
import dev.jagt.orchestrator.port.channel.ChannelDriver;
import dev.jagt.orchestrator.port.channel.ChannelMessage;
import dev.jagt.orchestrator.port.reach.Reach;
import java.util.List;
import java.util.concurrent.ScheduledExecutorService;

record ChannelPostsWorldModel(
    ChannelDriver driver, Reach reach, ScheduledExecutorService retries, ChannelPosts posts) {

  static final ChannelAddress TEAM = new ChannelAddress("team", "teams", "HOOK", List.of());
  static final ChannelMessage DEPLOYED =
      new ChannelMessage("deployed", "ABC-42", "p3", "", "p3 is live", Attempt.untracked());

  static ChannelPostsWorldModel of() {
    ChannelDriver driver = mock(ChannelDriver.class);
    when(driver.kind()).thenReturn("teams");
    Reach reach = mock(Reach.class);
    ScheduledExecutorService retries = mock(ScheduledExecutorService.class);
    return new ChannelPostsWorldModel(
        driver, reach, retries, new ChannelPosts(List.of(driver), reach, Runnable::run, retries));
  }
}
