package dev.jagt.orchestrator.service;

/**
 * Why a relay starts a fresh session; {@link #ROUND_HANDED_BACK} and {@link #IDLE_PAST_CACHE} only
 * where the session cannot take it, and {@code ROUND_HANDED_BACK} also where it is gone.
 */
public enum FreshReason {
  ROUND_HANDED_BACK("the round was already handed back", false, true),
  COLD_PROMPT("a prompt typed after the cache lifetime", true, false),
  CONTEXT_LIMIT("the last call passed the context limit", true, false),
  IDLE_PAST_CACHE("conversation idle past its cache lifetime", false, false);

  private final String cause;
  private final boolean always;
  private final boolean freshWhenGone;

  FreshReason(String cause, boolean always, boolean freshWhenGone) {
    this.cause = cause;
    this.always = always;
    this.freshWhenGone = freshWhenGone;
  }

  public String cause() {
    return cause;
  }

  boolean always() {
    return always;
  }

  boolean freshWhenGone() {
    return freshWhenGone;
  }
}
