package dev.jagt.orchestrator.job.tracker;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.service.assistant.KeptTicketTexts;
import dev.jagt.orchestrator.service.assistant.TicketTexts;
import dev.jagt.orchestrator.service.usage.UsageLedger;
import dev.jagt.orchestrator.service.usage.UsageTracker;
import dev.jagt.orchestrator.testing.FakeClock;
import tools.jackson.databind.json.JsonMapper;

public record TicketTextsWorldModel() {

  public static TicketTextsWorldModel ticketTexts() {
    return new TicketTextsWorldModel();
  }

  public TicketTexts build(Assistants assistants, StateService state, OrchestratorPaths paths) {
    return new TicketTexts(
        assistants,
        new UsageTracker(
            state, new UsageLedger(new JsonMapper(), paths.recordPaths(), new FakeClock())),
        new KeptTicketTexts(paths));
  }
}
