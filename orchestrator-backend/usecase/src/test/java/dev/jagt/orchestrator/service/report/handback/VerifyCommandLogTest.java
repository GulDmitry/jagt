package dev.jagt.orchestrator.service.report.handback;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.TestProjectConfigBuilder;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class VerifyCommandLogTest {

  private final FakeClock clock = new FakeClock();
  private final Processes processes = mock(Processes.class);
  private final VerifyCommand verifyCommand = new VerifyCommand(processes, clock);

  @ParameterizedTest
  @CsvSource({"0,90,exit=0,tookMs=90000", "1,210,exit=1,tookMs=210000"})
  @Tag("scenario:task-flow/a-verification-run")
  void logsTheExitAndTheDurationOfEveryRunGreenOrRed(
      int exit, long seconds, String exitPair, String durationPair) {
    when(processes.run(any(), any(), any()))
        .thenAnswer(_ -> {
          clock.advance(Duration.ofSeconds(seconds));
          return new Processes.Result(exit, "output", "");
        });
    try (FakeLogCapture log = new FakeLogCapture(VerifyCommand.class)) {
      verifyCommand.run(
          TaskRepo.of("proj", "/wt"),
          TestProjectConfigBuilder.projectConfig().build(),
          List.of("./gradlew", "test"));

      assertThat(log.events())
          .filteredOn(event -> "verification ran".equals(event.getMessage()))
          .singleElement()
          .satisfies(event ->
              assertThat(event.getKeyValuePairs())
                  .extracting(pair -> pair.key + "=" + pair.value)
                  .contains("project=proj", "cmd=./gradlew test", exitPair, durationPair));
    }
  }
}
