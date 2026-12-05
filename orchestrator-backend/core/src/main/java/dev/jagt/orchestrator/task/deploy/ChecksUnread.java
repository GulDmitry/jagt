package dev.jagt.orchestrator.task.deploy;

/** A read that could not list a task's checks: when, and the read's own words for why. */
public record ChecksUnread(long at, String cause) {

  /**
   * A second read can still be a blip spanning one poll; a third running spans two, as rounds
   * running do.
   */
  public static final int CEILING = 3;

  public ChecksUnread {
    cause = cause == null ? "" : cause.strip();
  }
}
