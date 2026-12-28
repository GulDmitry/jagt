package dev.jagt.orchestrator.notify.delivery;

import dev.jagt.orchestrator.notify.channel.ChannelPosts;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.port.reach.ReachNeed;
import dev.jagt.orchestrator.service.OneLine;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * What a delivery's ending says: one log line each, and the board-head mark of a channel that did
 * not tell, ended by that channel's next delivered answer.
 */
@Component
@Slf4j
public class DeliveryReports {

  private static final int FIRST_TRY = 1;

  private final Reach reach;

  public DeliveryReports(Reach reach) {
    this.reach = reach;
  }

  void delivered(DeliveryRef ref, int attempt) {
    reach.reached(ChannelPosts.DRIVER, ref.channel());
    log.atInfo()
        .setMessage("notification delivered")
        .addKeyValue("channel", ref.channel())
        .addKeyValue("point", ref.point())
        .addKeyValue("task", ref.taskId())
        .addKeyValue("attempt", attempt)
        .log();
  }

  void skipped(DeliveryRef ref, String reason) {
    log.atInfo()
        .setMessage("notification skipped")
        .addKeyValue("channel", ref.channel())
        .addKeyValue("point", ref.point())
        .addKeyValue("task", ref.taskId())
        .addKeyValue("reason", OneLine.clipped(reason))
        .log();
  }

  void dropped(DeliveryRef ref, String reason) {
    log.atInfo()
        .setMessage("notification dropped")
        .addKeyValue("channel", ref.channel())
        .addKeyValue("point", ref.point())
        .addKeyValue("task", ref.taskId())
        .addKeyValue("reason", reason)
        .log();
  }

  void retrying(DeliveryRef ref, int attempt, String cause) {
    if (attempt == FIRST_TRY) {
      warn(ref, cause, "tried again until it lands");
    }
    mark(ref, cause);
  }

  void notDelivered(DeliveryRef ref, String cause) {
    warn(ref, cause, "settled as not delivered");
    mark(ref, cause);
  }

  private void warn(DeliveryRef ref, String cause, String effect) {
    log.atWarn()
        .setMessage("notification not delivered")
        .addKeyValue("channel", ref.channel())
        .addKeyValue("point", ref.point())
        .addKeyValue("task", ref.taskId())
        .addKeyValue("cause", cause)
        .addKeyValue("effect", effect)
        .log();
  }

  private void mark(DeliveryRef ref, String cause) {
    reach.marked(
        new ReachLost(
                ChannelPosts.DRIVER,
                ref.channel(),
                List.of(),
                ref.channel() + " cannot tell " + ref.point() + ": " + cause)
            .withNeed(ReachNeed.OPTIONAL));
  }
}
