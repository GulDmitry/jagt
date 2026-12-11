package dev.jagt.orchestrator.job.fault;

final class FaultOutsideModel {

  private boolean trackerReachable = true;
  private boolean postFails;

  void trackerOffline() {
    trackerReachable = false;
  }

  boolean isTrackerReachable() {
    return trackerReachable;
  }

  void markPostFails() {
    postFails = true;
  }

  boolean takePostFailure() {
    boolean was = postFails;
    postFails = false;
    return was;
  }
}
