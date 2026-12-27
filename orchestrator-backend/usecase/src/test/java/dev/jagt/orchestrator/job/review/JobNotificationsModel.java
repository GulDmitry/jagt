package dev.jagt.orchestrator.job.review;

import static dev.jagt.orchestrator.service.plan.TestStackOrderBuilder.stackOrder;

import dev.jagt.orchestrator.flow.Checkers;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.notify.Notifications;
import dev.jagt.orchestrator.notify.channel.ChannelPosts;
import dev.jagt.orchestrator.notify.channel.DroppedChannels;
import dev.jagt.orchestrator.notify.route.Messages;
import dev.jagt.orchestrator.notify.route.Routes;
import dev.jagt.orchestrator.notify.template.Placeholders;
import dev.jagt.orchestrator.service.HandBack;
import dev.jagt.orchestrator.service.NextMove;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.log.BoardUrl;
import dev.jagt.orchestrator.service.review.ReachOffers;
import dev.jagt.orchestrator.service.review.Rounds;
import dev.jagt.orchestrator.testing.FakeCodeHost;
import dev.jagt.orchestrator.testing.FakeReach;
import java.util.List;
import org.springframework.core.env.StandardEnvironment;

record JobNotificationsModel(Notifications notifications) {

  static JobNotificationsModel of(
      JobConfigModel base, JobGitModel git, JobFakesModel fakes, StateService state) {
    HandBack handBack =
        new HandBack(
            git.changes(),
            new Rounds(
                base.config(),
                _ -> false,
                new ReachOffers(() -> false, () -> false, _ -> null, Facts.Host::defaults),
                _ -> null,
                new Checkers(new TaskChart(Composition.builtIn()))),
            base.config(),
            stackOrder().build());
    return new JobNotificationsModel(
        new Notifications(
            new Routes(base.config(), new DroppedChannels(new StandardEnvironment())),
            new Messages(
                new Placeholders(
                    new BoardUrl("8290", ""),
                    new NextMove(handBack, base.rules()),
                    base.config(),
                    new FakeCodeHost())),
            new ChannelPosts(
                List.of(fakes.getDriver()), new FakeReach(), Runnable::run, fakes.getRetries()),
            state));
  }
}
