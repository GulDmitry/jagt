package dev.jagt.orchestrator.flow.role;

import dev.jagt.orchestrator.flow.session.StopKind;
import java.util.Arrays;

/**
 * Which stops the Master is asked about, one row per kind: a loop jagt suspects ends on a lift or
 * on the session's report; every other kind ends on a read or on the human, which no model adds to.
 */
public final class MasterStopKinds {

  private MasterStopKinds() {}

  public static boolean asked(StopKind kind) {
    return switch (kind) {
      case LIFT, SESSION_REPORT -> true;
      case NONE, HOST_READ, SESSION_ALIVE, DEPLOY_READ, INPUT_READ, VERIFY_READ, PAUSE -> false;
    };
  }

  public static StopKind[] askedKinds() {
    return Arrays.stream(StopKind.values()).filter(MasterStopKinds::asked).toArray(StopKind[]::new);
  }
}
