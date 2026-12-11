package dev.jagt.orchestrator.job.fault;

public final class UnscriptedCallModel extends IllegalStateException {

  private static final long serialVersionUID = 1L;

  UnscriptedCallModel(String port, String method) {
    super(port + "." + method + " was asked, and no schedule answers it");
  }
}
