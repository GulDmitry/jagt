package dev.jagt.orchestrator.notify.channel;

/** The seconds a failed delivery waits before its next try: ten, twenty, then thirty. */
public final class Backoff {

  private Backoff() {}

  public static long seconds(int attempt) {
    return switch (attempt) {
      case 0 -> 10;
      case 1 -> 20;
      default -> 30;
    };
  }
}
