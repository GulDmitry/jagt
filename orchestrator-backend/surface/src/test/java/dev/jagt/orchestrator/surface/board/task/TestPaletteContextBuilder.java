package dev.jagt.orchestrator.surface.board.task;

import static dev.jagt.orchestrator.testing.TestSessionRolesBuilder.sessionRoles;

import dev.jagt.orchestrator.command.GlobalCommands;
import dev.jagt.orchestrator.flow.Checkers;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.SessionScreens;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.review.ReachOffers;
import dev.jagt.orchestrator.service.review.Rounds;
import dev.jagt.orchestrator.service.task.LiveReads;
import dev.jagt.orchestrator.service.task.TaskViews;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import lombok.With;

@With
public record TestPaletteContextBuilder() {

  public static TestPaletteContextBuilder paletteContext() {
    return new TestPaletteContextBuilder();
  }

  public PaletteContext build(
      StateService state, ConfigService config, GlobalCommands globals, SessionScreens screens) {
    return new PaletteContext(
        state,
        new TaskViews(
            state,
            config,
            new LiveReads(
                new Rounds(
                    config,
                    _ -> false,
                    new ReachOffers(() -> false, () -> false, _ -> null, Facts.Host::defaults),
                    _ -> null,
                    new Checkers(new TaskChart(Composition.builtIn()))),
                screens,
                sessionRoles().build(),
                (_, _) -> List.of()),
            Clock.fixed(Instant.parse("2026-10-23T10:00:00Z"), ZoneOffset.UTC),
            new FlowRules(new TaskChart(Composition.builtIn()))),
        globals);
  }
}
