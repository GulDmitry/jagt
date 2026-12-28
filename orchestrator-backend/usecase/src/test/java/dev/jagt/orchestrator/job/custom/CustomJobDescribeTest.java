package dev.jagt.orchestrator.job.custom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.config.outside.CustomJobConfig;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.support.CronExpression;

class CustomJobDescribeTest {

  @Test
  void theJobIsDescribedOnTheBoardByItsCronInUtc() {
    CustomJob job =
        new CustomJob(
            new CustomJobConfig("sweep", "0 0 7 * * *", "sweep.md", List.of()),
            CronExpression.parse("0 0 7 * * *"),
            Path.of("sweep.md"),
            mock(CustomJobRuns.class));

    assertThat(job.describe()).isEqualTo("your own job: 0 0 7 * * * UTC");
  }
}
