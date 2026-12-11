package dev.jagt.orchestrator.job.fault;

record FaultTask(String id, String project, String request) {

  static FaultTask standard() {
    return new FaultTask("ABC-1", "proj", "http://mr/1");
  }
}
