package dev.jagt.orchestrator.port.reach;

import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * Where jagt's own reach of a third party stands, held per project, driver and host and only until
 * a read succeeds there.
 */
public interface Reach {

  void lost(ReachLost lost);

  /**
   * As {@link #lost(ReachLost)}, ending on the first read of {@link #standing()} where {@code
   * stands} is false.
   */
  void lost(ReachLost lost, BooleanSupplier stands);

  /** As {@link #lost(ReachLost)} for a caller that has logged the loss itself. */
  void marked(ReachLost lost);

  /** As {@link #lost(ReachLost, BooleanSupplier)} for a caller that has logged the loss itself. */
  void marked(ReachLost lost, BooleanSupplier stands);

  /** A read through {@code driver} on {@code host} succeeded: whatever stood for that pair ends. */
  default void reached(String driver, String host) {
    reached("", driver, host);
  }

  /** As {@link #reached(String, String)} for the loss a read of {@code project} stood for. */
  void reached(String project, String driver, String host);

  List<ReachLost> standing();
}
