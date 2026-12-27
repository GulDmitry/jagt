package dev.jagt.orchestrator.service.task;

import static dev.jagt.orchestrator.service.report.TestReachOffersBuilder.reachOffers;
import static dev.jagt.orchestrator.testing.TestSessionRolesBuilder.sessionRoles;

import dev.jagt.orchestrator.flow.Checkers;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.SessionScreens;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.review.Rounds;
import dev.jagt.orchestrator.service.session.SessionRoles;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import lombok.With;

@With
public record TestTaskViewsBuilder(
    boolean scenariosReady, SessionRoles roles, RoleResults results) {

  public static TestTaskViewsBuilder defaults() {
    return new TestTaskViewsBuilder(false, sessionRoles().build(), (_, _) -> List.of());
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
            screens,
            roles,
            results),
        Clock.fixed(Instant.parse("2026-10-23T10:00:00Z"), ZoneOffset.UTC),
        new FlowRules(new TaskChart(Composition.builtIn())));
  }
}
