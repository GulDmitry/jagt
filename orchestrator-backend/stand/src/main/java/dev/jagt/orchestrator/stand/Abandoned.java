package dev.jagt.orchestrator.stand;

final class Abandoned {

  private Abandoned() {}

  static <T extends RuntimeException> T of(T failure, Runnable close) {
    try {
      close.run();
    } catch (StandFailure left) {
      failure.addSuppressed(left);
    }
    return failure;
  }
}
