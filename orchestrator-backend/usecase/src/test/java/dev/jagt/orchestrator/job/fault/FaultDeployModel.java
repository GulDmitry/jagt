package dev.jagt.orchestrator.job.fault;

final class FaultDeployModel {

  private String tip = "c0ffee";
  private boolean partial;
  private boolean deployed;
  private int stoppedPartly;
  private boolean resumeDue;

  void pushed() {
    tip = tip + "+";
  }

  String tip() {
    return tip;
  }

  void markPartial() {
    partial = true;
  }

  boolean isPartial() {
    return partial;
  }

  void completePartial() {
    partial = false;
    stoppedPartly++;
    resumeDue = true;
  }

  String takePressName() {
    String name = resumeDue ? "resumed after stop " + stoppedPartly : "pressed";
    resumeDue = false;
    return name;
  }

  void markDeployed() {
    deployed = true;
  }

  boolean isDeployed() {
    return deployed;
  }
}
