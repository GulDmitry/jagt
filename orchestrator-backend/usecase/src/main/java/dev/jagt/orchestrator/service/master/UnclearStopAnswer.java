package dev.jagt.orchestrator.service.master;

/** A stop answer whose first line is no `lift`, `return` or `human` with words after it. */
public class UnclearStopAnswer extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public UnclearStopAnswer(String firstLine) {
    super("the first line is no lift, return or human with words after it: " + firstLine);
  }
}
