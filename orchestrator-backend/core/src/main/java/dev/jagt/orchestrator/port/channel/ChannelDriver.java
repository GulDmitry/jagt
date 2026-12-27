package dev.jagt.orchestrator.port.channel;

import java.util.List;

/**
 * One kind of channel a point can be told through. A driver holds no route and no text: it posts
 * what it is given where the address says and answers how that went; it throws only when it cannot
 * tell, which its caller counts as a failure worth a retry. Retry and report are its caller's.
 */
public interface ChannelDriver {

  /** The {@code kind} a channel names in {@code jagt.yml}. */
  String kind();

  /** Whether a channel of this kind must name the environment variable holding its secret. */
  default boolean needsSecret() {
    return false;
  }

  /** What is wrong with a channel of this kind as written, one fault per setting at fault. */
  default List<Fault> faults(ChannelAddress address) {
    return List.of();
  }

  Delivery deliver(ChannelAddress address, ChannelMessage message);

  /** A setting of the channel, its name under the channel and what is wrong with it. */
  record Fault(String setting, String problem) {}

  /** What a channel answers for one delivery: told, left alone on purpose, or not told. */
  sealed interface Delivery {

    /** The point reached its place. */
    record Delivered() implements Delivery {}

    /**
     * The channel judged there was nothing to tell; the delivery is settled and never retried.
     * {@code reason} is the channel's own sentence, empty where it gave none.
     */
    record Skipped(String reason) implements Delivery {}

    /** Not told. {@code retry} says whether the same delivery may be sent again. */
    record Failed(boolean retry, String reason) implements Delivery {}
  }
}
