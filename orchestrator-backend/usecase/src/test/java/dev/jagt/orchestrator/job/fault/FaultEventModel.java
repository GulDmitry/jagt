package dev.jagt.orchestrator.job.fault;

import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

public enum FaultEventModel {
  TICK(Group.TICK),
  QUESTION(Group.SESSION),
  MASTER_RETRY(Group.SESSION),
  PUSH(Group.SESSION),
  WRONG_STATUS(Group.SESSION),
  STALE_TOKEN(Group.SESSION),
  SILENT(Group.SESSION),
  DIES(Group.SESSION),
  WIN_UNREADABLE(Group.SESSION),
  GREEN(Group.CHECKS),
  RED(Group.CHECKS),
  SLOW(Group.CHECKS),
  SLOW_PAST_CHECKS(Group.CHECKS),
  FLAKY(Group.CHECKS),
  UNREAD(Group.CHECKS),
  LATE(Group.CHECKS),
  BREAKER(Group.CHECKS),
  PARTIAL(Group.OUTSIDE),
  TRACKER_OFFLINE(Group.OUTSIDE),
  POST_FAILS(Group.OUTSIDE),
  RESTART(Group.RESTART),
  PRESS_ANSWER(Group.PRESS),
  PRESS_SHIP(Group.PRESS),
  PRESS_DEPLOY(Group.PRESS),
  PRESS_DONE(Group.PRESS),
  HOST_READ(Group.HOST_READ),
  AUTO_POLL(Group.JOB),
  YOUR_MOVE(Group.JOB);

  private final Group group;

  FaultEventModel(Group group) {
    this.group = group;
  }

  public Group group() {
    return group;
  }

  public static FaultEventModel named(String spelled) {
    return valueOf(spelled.strip().toUpperCase(Locale.ROOT).replace('-', '_'));
  }

  public static List<FaultEventModel> faults() {
    return Stream.of(values()).filter(FaultEventModel::isFault).toList();
  }

  public static List<FaultEventModel> steps() {
    return List.of(values());
  }

  private boolean isFault() {
    return group != Group.TICK
        && group != Group.PRESS
        && group != Group.HOST_READ
        && group != Group.JOB;
  }

  public String spelled() {
    return name().toLowerCase(Locale.ROOT).replace('_', '-');
  }

  public enum Group {
    TICK,
    SESSION,
    CHECKS,
    OUTSIDE,
    RESTART,
    PRESS,
    HOST_READ,
    JOB
  }
}
