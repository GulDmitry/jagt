package dev.jagt.orchestrator.stand.realwork;

import java.util.List;

public record RealWorkCase(
    String id,
    String family,
    Track track,
    List<ExampleProject> projects,
    Arrival arrives,
    Expectation expects,
    List<Owed> owed) {

  public enum Track {
    SERVER,
    DESKTOP,
    BOTH
  }

  /** The body is the first ticket's. */
  public record Arrival(List<String> tickets, String body, String event) {}

  /** The human's answer is blank where the case ends in no question for a human. */
  public record Expectation(String must, String human, String end) {}
}
