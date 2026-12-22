package dev.jagt.orchestrator.task.observe;

/** Parts seen of the parts the source holds; a source with no part counted is never whole. */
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
