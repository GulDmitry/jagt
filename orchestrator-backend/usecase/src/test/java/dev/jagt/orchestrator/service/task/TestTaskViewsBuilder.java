package dev.jagt.orchestrator.service.task;

import static dev.jagt.orchestrator.service.report.TestReachOffersBuilder.reachOffers;

import dev.jagt.orchestrator.flow.Checkers;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.SessionScreens;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.review.Rounds;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import lombok.With;

@With
public record TestTaskViewsBuilder(boolean scenariosReady) {

  public static TestTaskViewsBuilder defaults() {
    return new TestTaskViewsBuilder(false);
  }

  public TaskViews build(
      StateService stateService, ConfigService configService, SessionScreens screens) {
    return new TaskViews(
        stateService,
        configService,
        new LiveReads(
            new Rounds(
                configService,
                _ -> false,
                reachOffers().withScenarios(scenariosReady).build(),
                _ -> null,
                new Checkers(new TaskChart(Composition.builtIn()))),
            screens),
        Clock.fixed(Instant.parse("2026-10-23T10:00:00Z"), ZoneOffset.UTC),
        new FlowRules(new TaskChart(Composition.builtIn())));
  }
}
