package dev.jagt.orchestrator.task.ticket;

import java.util.Locale;

/** What one {@link TrackerEvent} writes, and whether a person approves it first. */
public record TrackerEventWrite(TrackerWrite write, Mode mode) {

  public static final TrackerEventWrite NONE = new TrackerEventWrite(TrackerWrite.NONE, Mode.DRAFT);

  public static TrackerEventWrite of(String transition, String comment, String mode) {
    return new TrackerEventWrite(new TrackerWrite(transition, comment), Mode.of(mode));
  }

  /** {@code DRAFT} waits for a person's approval; {@code POST} writes unasked. */
  public enum Mode {
    DRAFT,
    POST;

    /** Anything but {@code post} reads as the safe default. */
    public static Mode of(String word) {
      return "post".equals(word.strip().toLowerCase(Locale.ROOT)) ? POST : DRAFT;
    }
  }
}
