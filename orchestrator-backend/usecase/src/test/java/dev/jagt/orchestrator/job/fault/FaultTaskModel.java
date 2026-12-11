package dev.jagt.orchestrator.job.fault;

record FaultTaskModel(String id, String project, String request) {

  static FaultTaskModel standard() {
    return new FaultTaskModel("ABC-1", "proj", "http://mr/1");
  }
}
