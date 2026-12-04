package dev.jagt.orchestrator.task.turn;

/**
 * The last sign of a step in flight as stored, with the counter it was written at: how many retries
 * and restarts a missed beat spent, and how many red reads it had.
 */
public record StepBeat(long since, long lastAt, int attempts, int reds, String generation) {

  /** One more attempt spent; the step's deadline counts again from {@code now}. */
  public StepBeat attempted(long now) {
    return new StepBeat(since, now, attempts + 1, reds, generation);
  }
}
