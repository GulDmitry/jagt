package dev.jagt.orchestrator.job.host;

import dev.jagt.orchestrator.port.host.ReleaseFeed;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.port.reach.ReachLost;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class ReleaseFeedRead {

  private final ReleaseFeed feed;
  private final Reach reach;

  public ReleaseFeedRead(ReleaseFeed feed, Reach reach) {
    this.feed = feed;
    this.reach = reach;
  }

  void latest(Consumer<Optional<String>> onRead) {
    Optional<String> latest;
    try {
      latest = feed.latest();
      reach.reached(feed.driver(), feed.host());
    } catch (IOException e) {
      reach.marked(
          new ReachLost(
              feed.driver(),
              feed.host(),
              List.of(),
              feed.driver() + " cannot read the release feed on " + feed.host()));
      log.atWarn()
          .setMessage("release read failed")
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", "no newer release looked for until the next run")
          .setCause(e)
          .log();
      return;
    }
    onRead.accept(latest);
  }
}
