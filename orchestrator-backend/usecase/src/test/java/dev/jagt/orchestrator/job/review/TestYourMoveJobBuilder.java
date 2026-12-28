package dev.jagt.orchestrator.job.review;

import static dev.jagt.orchestrator.service.plan.TestStackOrderBuilder.stackOrder;

import dev.jagt.orchestrator.config.review.ArbiterConfig;
import dev.jagt.orchestrator.flow.Checkers;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.notify.Notifications;
import dev.jagt.orchestrator.port.terminal.TaskWindows;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.HandBack;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.WindowStates;
import dev.jagt.orchestrator.service.review.ReachOffers;
import dev.jagt.orchestrator.service.review.Rounds;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.testing.FakeTaskWindows;
import java.time.Clock;
import java.util.List;
import lombok.With;
import org.jspecify.annotations.Nullable;

@With
public record TestYourMoveJobBuilder(String mode, @Nullable List<String> mine) {

  public static TestYourMoveJobBuilder yourMoveJob() {
    return new TestYourMoveJobBuilder("off", List.of());
  }

  public ConfigFile config() {
    return ConfigFile.defaults().withArbiter(new ArbiterConfig(mode, null, null, mine, null));
  }

  public YourMoveJob build(
      StateService state,
      Notifications notifications,
      WorktreeChanges worktreeChanges,
      ConfigService configService,
      Clock clock) {
    return build(
        state, notifications, worktreeChanges, configService, clock, new FakeTaskWindows());
  }

  public YourMoveJob build(
      StateService state,
      Notifications notifications,
      WorktreeChanges worktreeChanges,
      ConfigService configService,
      Clock clock,
      TaskWindows windows) {
    return new YourMoveJob(
        state,
        notifications,
        new YourMoves(
            new HandBack(
                worktreeChanges,
                new Rounds(
                    configService,
                    _ -> false,
                    new ReachOffers(() -> false, () -> false, _ -> null, Facts.Host::defaults),
                    _ -> null,
                    new Checkers(new TaskChart(Composition.builtIn()))),
                configService,
                stackOrder().build()),
            new FlowRules(new TaskChart(Composition.builtIn()))),
        clock,
        new WindowStates(configService, windows));
  }
}
