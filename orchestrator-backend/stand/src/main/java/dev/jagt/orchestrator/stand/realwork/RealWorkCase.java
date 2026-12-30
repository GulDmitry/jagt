package dev.jagt.orchestrator.stand.realwork;

import java.util.List;

public record RealWorkCase(
    String id,
    String family,
    Track track,
    List<ExampleProject> projects,
    Arrival arrives,
    Expectation expects,
    Host host,
    List<Owed> owed) {

  /**
   * A ticket opens a task only in a project: with none, intake meets the ticket and starts nothing.
   */
  public boolean opensTask() {
    return !projects.isEmpty() && !arrives.tickets().isEmpty();
  }

  public enum Track {
    SERVER,
    DESKTOP,
    BOTH
  }

  /** The code host a project's requests live on: its own commands, or a GitLab the stand fakes. */
  public enum Host {
    COMMAND,
    GITLAB
  }

  /** The body is the first ticket's. */
  public record Arrival(List<String> tickets, String body, String event) {}

  /**
   * The human's answer is blank where the case ends in no question for a human. {@code dry} is the
   * line the dry run's record must hold; {@code red} names the task that closes a case shipped
   * failing, blank for a case that must pass.
   */
  public record Expectation(String must, String human, String end, String dry, String red) {}
}
