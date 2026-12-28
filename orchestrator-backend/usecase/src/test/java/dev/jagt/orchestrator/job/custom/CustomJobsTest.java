package dev.jagt.orchestrator.job.custom;

import static dev.jagt.orchestrator.job.custom.TestCustomJobsConfigBuilder.customJobs;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.outside.CustomJobConfig;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.job.ScheduledJob;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class CustomJobsTest {

  private final ConfigService config = mock(ConfigService.class);
  private final OrchestratorPaths paths = mock(OrchestratorPaths.class);
  private final CustomJobs source = new CustomJobs(config, paths, mock(CustomJobRuns.class));

  @Test
  void listsOneJobPerEntryByItsIdAndItsCronInUtc() {
    when(paths.configFile()).thenReturn(Path.of("/etc/abc/jagt.yml"));
    when(config.load())
        .thenReturn(
            customJobs(
                    new CustomJobConfig("sweep", "0 0 7 * * *", "sweep.md", null),
                    new CustomJobConfig("late", "0 0 18 * * *", "late.md", null))
                .build());

    List<ScheduledJob> jobs = source.jobs();

    assertThat(jobs).extracting(ScheduledJob::id).containsExactly("sweep", "late");
    assertThat(jobs).allMatch(job -> job.cron().isPresent());
  }

  @Test
  void leavesOutWhatTheStartCheckRefusesSoItCanNameTheKey() {
    when(paths.configFile()).thenReturn(Path.of("/etc/abc/jagt.yml"));
    when(config.load())
        .thenReturn(
            customJobs(
                    new CustomJobConfig("sweep", "0 0 7 * * *", "sweep.md", null),
                    new CustomJobConfig("sweep", "0 0 8 * * *", "sweep.md", null),
                    new CustomJobConfig(" ", "0 0 8 * * *", "sweep.md", null),
                    new CustomJobConfig("broken", "every day", "sweep.md", null))
                .build());

    assertThat(source.jobs()).extracting(ScheduledJob::id).containsExactly("sweep");
  }

  @Test
  void listsNothingWhereNoJobsSectionIsWritten() {
    when(config.load()).thenReturn(ConfigFile.defaults());

    assertThat(source.jobs()).isEmpty();
  }
}
