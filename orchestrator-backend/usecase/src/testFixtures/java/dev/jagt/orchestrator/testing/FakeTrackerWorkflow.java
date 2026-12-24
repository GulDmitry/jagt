package dev.jagt.orchestrator.testing;

import dev.jagt.orchestrator.port.TrackerWorkflow;
import dev.jagt.orchestrator.task.ticket.TicketFacts;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

public class FakeTrackerWorkflow implements TrackerWorkflow {

  private static final Pattern ITEM_KEY = Pattern.compile("[A-Za-z][A-Za-z0-9]*-[0-9]+");

  private final String startStage;
  private final String doneStage;

  public FakeTrackerWorkflow(String startStage, String doneStage) {
    this.startStage = startStage;
    this.doneStage = doneStage;
  }

  @Override
  public String id() {
    return "fake";
  }

  @Override
  public boolean isItemKey(@Nullable String name) {
    return name != null && ITEM_KEY.matcher(name).matches();
  }

  @Override
  public String candidateQuery() {
    return "the items at the stage " + startStage;
  }

  @Override
  public boolean startsWork(TicketFacts facts) {
    return atStage(facts, startStage);
  }

  @Override
  public boolean closesWork(TicketFacts facts) {
    return atStage(facts, doneStage);
  }

  private static boolean atStage(TicketFacts facts, String stage) {
    String read = facts.trackerStatus();
    return read != null && read.strip().equalsIgnoreCase(stage);
  }
}
