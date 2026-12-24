package dev.jagt.orchestrator.flow.role;

import dev.jagt.orchestrator.task.stop.StopReason;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

/** Every point there is: the built-in ones and those the given roles declare. */
public final class Points {

  private static final List<Point> BUILT_IN =
      Stream.concat(
              Stream.of(
                  Point.YOUR_MOVE,
                  Point.STOPPED,
                  Point.AUTO_REVIEW,
                  Point.CONFLICT_STALLED,
                  Point.REQUEST_OPENED,
                  Point.CHECKS_GREEN,
                  Point.CHECKS_FAILED,
                  Point.APPROVED,
                  Point.DEPLOY_PRESSED,
                  Point.DEPLOYED,
                  Point.DEPLOY_CONFLICT,
                  Point.REVERTED,
                  Point.MERGED,
                  Point.DONE,
                  Point.MASTER_SEALED,
                  Point.MASTER_ASKED_STOP,
                  Point.MASTER_LEFT,
                  Point.MASTER_UNANSWERED,
                  Point.MASTER_DEPLOY,
                  Point.MASTER_SHIPPED,
                  Point.HOUSEKEEPING,
                  Point.INSTALL,
                  Point.USAGE,
                  Point.CUSTOM_JOB),
              Arrays.stream(StopReason.values()).map(Point::stoppedFor))
          .toList();

  private Points() {}

  public static List<Point> builtIn() {
    return BUILT_IN;
  }

  public static List<Point> all(List<CheckerRole> roles) {
    List<Point> all = new ArrayList<>(BUILT_IN);
    for (CheckerRole role : roles) {
      role.points().forEach(kind -> all.add(Point.of(role.id(), kind)));
    }
    return List.copyOf(all);
  }
}
