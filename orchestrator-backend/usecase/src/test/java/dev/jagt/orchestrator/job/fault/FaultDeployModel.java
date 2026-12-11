package dev.jagt.orchestrator.job.fault;

final class FaultDeployModel {

  private String tip = "c0ffee";
  private boolean partial;
  private boolean deployed;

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
  }

  void markDeployed() {
    deployed = true;
  }

  boolean isDeployed() {
    return deployed;
  }
}
