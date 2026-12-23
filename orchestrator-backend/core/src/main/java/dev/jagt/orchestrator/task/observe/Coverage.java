package dev.jagt.orchestrator.task.observe;

/** Pieces seen of the pieces the source holds; a source with no piece counted is never whole. */
public record Coverage(int seen, int held) {

  public static final Coverage NONE = new Coverage(0, 0);

  public Coverage {
    if (seen < 0 || seen > held) {
      throw new IllegalArgumentException("seen " + seen + " of held " + held);
    }
  }

  public boolean isWhole() {
    return held > 0 && seen == held;
  }
}
