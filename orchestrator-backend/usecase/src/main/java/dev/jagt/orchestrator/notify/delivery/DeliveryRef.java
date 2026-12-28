package dev.jagt.orchestrator.notify.delivery;

import dev.jagt.orchestrator.task.turn.ToldOnce.Due;
import java.time.Instant;

/** One delivery on record: a point's standing told to one channel, owed since a moment. */
public record DeliveryRef(String taskId, String point, String channel, String key, long since) {

  public static DeliveryRef of(String taskId, Due due) {
    return new DeliveryRef(taskId, due.point(), due.channel(), due.key(), due.since());
  }

  /** The same string on every try and every restart. */
  String deliveryKey() {
    return String.join(":", taskId, point, channel, key);
  }

  boolean isOwed(Due due) {
    return due.point().equals(point) && due.channel().equals(channel) && due.key().equals(key);
  }

  Instant owedSince() {
    return Instant.ofEpochMilli(since);
  }
}
