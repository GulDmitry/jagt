package dev.jagt.orchestrator.service.report;

import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.delivery.TestShipModesBuilder;
import lombok.With;

@With
public record TestMessageContextsBuilder() {

  public static TestMessageContextsBuilder messageContexts() {
    return new TestMessageContextsBuilder();
  }

  public MessageContexts build(StateService state, ConfigService configService) {
    return new MessageContexts(
        state,
        configService,
        TestPictureProblemsBuilder.pictureProblems().build(),
        TestShipModesBuilder.shipModes().build(configService));
  }
}
