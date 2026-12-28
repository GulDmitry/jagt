package dev.jagt.orchestrator.job.fault;

import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.config.outside.CustomJobConfig;
import dev.jagt.orchestrator.job.custom.CustomJob;
import dev.jagt.orchestrator.job.custom.CustomJobRuns;
import dev.jagt.orchestrator.job.tracker.event.TrackerPostJob;
import dev.jagt.orchestrator.job.tracker.event.TrackerPosts;
import dev.jagt.orchestrator.job.tracker.event.TrackerWriter;
import dev.jagt.orchestrator.port.channel.NotificationSink;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.testing.AssistantsModel;
import dev.jagt.orchestrator.testing.FakeJobFaults;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.springframework.scheduling.support.CronExpression;

/** The jobs that send something out on their own clock: tracker posts and a custom job. */
final class FaultOutwardModel {

  private final Path root;

  FaultOutwardModel(Path root) {
    this.root = root;
  }

  FaultStackModel.Outward build(StateService state) {
    Path prompt = root.resolve("sweep.md");
    try {
      Files.writeString(prompt, "Sweep the tracker.");
    } catch (IOException unwritten) {
      throw new UncheckedIOException("no prompt file at " + prompt, unwritten);
    }
    return new FaultStackModel.Outward(
        new TrackerPostJob(new TrackerPosts(state, mock(TrackerWriter.class))),
        new CustomJob(
            new CustomJobConfig("sweep", "0 0 7 * * *", "sweep.md", List.of()),
            CronExpression.parse("0 0 7 * * *"),
            prompt,
            new CustomJobRuns(
                new AssistantsModel().assistants(),
                new FakeJobFaults(),
                mock(NotificationSink.class))));
  }
}
