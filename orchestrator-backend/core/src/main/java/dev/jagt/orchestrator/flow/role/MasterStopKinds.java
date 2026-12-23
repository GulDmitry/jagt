package dev.jagt.orchestrator.flow.role;

import dev.jagt.orchestrator.flow.session.StopKind;
import dev.jagt.orchestrator.task.ClosedTable;
import java.util.Arrays;
import java.util.Map;

/**
 * Which stops the Master is asked about, one row per kind: a loop jagt suspects ends on a lift or
 * on the session's report; every other kind ends on a read or on the human, which no model adds to.
 */
public final class MasterStopKinds {

  private static final Map<StopKind, Boolean> ASKED =
      ClosedTable.over(
          StopKind.class,
          Map.of(
              StopKind.LIFT, true,
              StopKind.SESSION_REPORT, true,
              StopKind.NONE, false,
              StopKind.HOST_READ, false,
              StopKind.SESSION_ALIVE, false,
              StopKind.DEPLOY_READ, false,
              StopKind.INPUT_READ, false,
              StopKind.VERIFY_READ, false,
              StopKind.PAUSE, false));

  private MasterStopKinds() {}

  public static boolean asked(StopKind kind) {
    return ClosedTable.row(ASKED, kind);
  }

  public static StopKind[] askedKinds() {
    return Arrays.stream(StopKind.values()).filter(MasterStopKinds::asked).toArray(StopKind[]::new);
  }
}
