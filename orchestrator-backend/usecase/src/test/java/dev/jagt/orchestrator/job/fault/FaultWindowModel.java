package dev.jagt.orchestrator.job.fault;

import dev.jagt.orchestrator.task.session.Session;

final class FaultWindowModel {

  private Session.Window.State state = Session.Window.State.RUNNING;
  private long quietSince;
  private boolean unreadable;
  private boolean staleToken;

  void working() {
    state = Session.Window.State.RUNNING;
    quietSince = 0;
  }

  void quiet(long now) {
    state = Session.Window.State.RUNNING;
    quietSince = now;
  }

  void died(long now) {
    state = Session.Window.State.MISSING;
    quietSince = now;
  }

  void markUnreadable() {
    unreadable = true;
  }

  boolean takeUnreadable() {
    boolean was = unreadable;
    unreadable = false;
    return was;
  }

  void markStaleToken() {
    staleToken = true;
  }

  boolean takeStaleToken() {
    boolean was = staleToken;
    staleToken = false;
    return was;
  }

  Session.Window.State state() {
    return state;
  }

  long quietSince() {
    return quietSince;
  }
}
