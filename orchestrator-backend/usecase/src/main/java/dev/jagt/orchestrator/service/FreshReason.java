package dev.jagt.orchestrator.service;

/** Why a relay starts a fresh session; {@link #IDLE_PAST_CACHE} only where the window is cold. */
enum FreshReason {
  ROUND_HANDED_BACK("the round was already handed back", true),
  COLD_PROMPT("a prompt typed after the cache lifetime", true),
  IDLE_PAST_CACHE("conversation idle past its cache lifetime", false);

  private final String cause;
  private final boolean always;

  FreshReason(String cause, boolean always) {
    this.cause = cause;
    this.always = always;
  }

  String cause() {
    return cause;
  }

  boolean always() {
    return always;
  }
}
