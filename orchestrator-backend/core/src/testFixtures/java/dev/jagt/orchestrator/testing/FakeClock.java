package dev.jagt.orchestrator.testing;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

public final class FakeClock extends Clock {

  private Instant now;

  public FakeClock() {
    this(Instant.parse("2026-10-23T10:00:00Z"));
  }

  public FakeClock(Instant start) {
    super();
    now = start;
  }

  public void advance(Duration by) {
    now = now.plus(by);
  }

  @Override
  public ZoneId getZone() {
    return ZoneOffset.UTC;
  }

  @Override
  public Clock withZone(ZoneId zone) {
    return this;
  }

  @Override
  public Instant instant() {
    return now;
  }
}
