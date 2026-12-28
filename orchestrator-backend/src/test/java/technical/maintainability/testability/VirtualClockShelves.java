package technical.maintainability.testability;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

interface VirtualClockShelves {

  final class FixedWiring {
    Clock clock() {
      return Clock.fixed(Instant.EPOCH, ZoneOffset.UTC);
    }
  }

  final class OwnClock extends Clock {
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
      return Instant.EPOCH;
    }
  }

  final class VirtualWiring {
    Instant now(Clock virtual) {
      return virtual.instant();
    }
  }
}
