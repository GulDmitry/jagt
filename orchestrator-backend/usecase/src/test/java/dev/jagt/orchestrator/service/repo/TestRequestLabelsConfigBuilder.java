package dev.jagt.orchestrator.service.repo;

import static dev.jagt.orchestrator.service.TestFixedConfigServiceBuilder.fixedConfigService;
import static dev.jagt.orchestrator.service.TestProjectConfigBuilder.projectConfig;

import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.stop.RequestLabels;
import java.util.List;
import java.util.Map;
import lombok.With;

@With
public record TestRequestLabelsConfigBuilder(Map<String, List<String>> labels) {

  public static TestRequestLabelsConfigBuilder requestLabelsConfig() {
    return new TestRequestLabelsConfigBuilder(Map.of());
  }

  public ConfigService build() {
    ConfigFile config =
        ConfigFile.defaults()
            .withProjects(
                Map.of(
                    "proj",
                    projectConfig()
                        .withWrites(new ProjectConfig.Writes(List.of(), new RequestLabels(labels)))
                        .build()));
    return fixedConfigService().withConfig(config).build();
  }
}
