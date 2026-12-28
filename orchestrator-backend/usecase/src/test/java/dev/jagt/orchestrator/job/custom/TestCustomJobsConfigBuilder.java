package dev.jagt.orchestrator.job.custom;

import dev.jagt.orchestrator.config.outside.CustomJobConfig;
import dev.jagt.orchestrator.config.outside.JobsConfig;
import dev.jagt.orchestrator.config.outside.OutsideConfig;
import dev.jagt.orchestrator.service.ConfigFile;
import java.util.List;

record TestCustomJobsConfigBuilder(List<CustomJobConfig> jobs) {

  static TestCustomJobsConfigBuilder customJobs(CustomJobConfig... jobs) {
    return new TestCustomJobsConfigBuilder(List.of(jobs));
  }

  ConfigFile build() {
    return ConfigFile.defaults()
        .withOutside(new OutsideConfig(null, null, null, null, new JobsConfig(jobs)));
  }
}
