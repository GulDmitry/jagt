package dev.jagt.orchestrator.service.assistant;

final class Unusable extends RuntimeException {

  private static final long serialVersionUID = 1L;

  Unusable() {
    super(null, null, false, false);
  }
}
