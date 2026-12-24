package dev.jagt.orchestrator.job.custom;

import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.CustomJobConfig;
import dev.jagt.orchestrator.service.JobsConfig;
import java.util.List;

record TestCustomJobsConfigBuilder(List<CustomJobConfig> jobs) {

  static TestCustomJobsConfigBuilder customJobs(CustomJobConfig... jobs) {
    return new TestCustomJobsConfigBuilder(List.of(jobs));
  }

  ConfigFile build() {
    return ConfigFile.defaults()
        .withOutside(new ConfigFile.Outside(null, null, null, null, new JobsConfig(jobs)));
  }
}
