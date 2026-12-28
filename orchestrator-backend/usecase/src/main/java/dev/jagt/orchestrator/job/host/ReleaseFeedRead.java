package dev.jagt.orchestrator.job.host;

import dev.jagt.orchestrator.port.host.ReleaseFeed;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.task.observe.Reading;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import org.springframework.stereotype.Component;

@Component
public class ReleaseFeedRead {

  private final ReleaseFeed feed;
  private final Reach reach;

  public ReleaseFeedRead(ReleaseFeed feed, Reach reach) {
    this.feed = feed;
    this.reach = reach;
  }

  void latest(Consumer<Optional<String>> onRead) {
    Reading<String> latest = feed.latest();
    if (latest instanceof Reading.Read<String>(String version)) {
      reach.reached(feed.driver(), feed.host());
      onRead.accept(Optional.of(version));
    } else if (latest instanceof Reading.Gone<String>) {
      reach.reached(feed.driver(), feed.host());
      onRead.accept(Optional.empty());
    } else {
      reach.marked(
          new ReachLost(
              feed.driver(),
              feed.host(),
              List.of(),
              feed.driver() + " cannot read the release feed on " + feed.host()));
    }
  }
}
