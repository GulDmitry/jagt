package dev.jagt.orchestrator.service.master;

/** What a ready round's ship came to; every member but {@code SHIPPED} pressed nothing. */
public enum ShipResult {
  SHIPPED("shipped"),
  REFUSED("press refused"),
  MERGED("requests merged"),
  DRAFTS_HELD("drafts held for the human"),
  HOLDS_EVERYTHING("request holds everything"),
  NOTHING_NEW("nothing new to ship and no request recorded"),
  FINDINGS_AWAITING("findings awaiting"),
  LOOP_STOPPED("loop stop");

  private final String cause;

  ShipResult(String cause) {
    this.cause = cause;
  }

  public String cause() {
    return cause;
  }
}
