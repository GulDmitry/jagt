package dev.jagt.orchestrator.service.assistant.retry;

final class AnswerRefused extends RuntimeException {

  private static final long serialVersionUID = 1L;

  AnswerRefused() {
    super(null, null, false, false);
  }
}
