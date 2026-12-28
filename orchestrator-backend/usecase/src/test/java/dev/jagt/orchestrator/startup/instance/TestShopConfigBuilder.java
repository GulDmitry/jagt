package dev.jagt.orchestrator.startup.instance;

import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

record TestShopConfigBuilder(Path repository) {

  static TestShopConfigBuilder shop(Path repository) {
    return new TestShopConfigBuilder(repository);
  }

  ConfigFile build() {
    return ConfigFile.defaults()
        .withProjects(
            Map.of("shop", new ProjectConfig(repository.toString(), "main", null, List.of())));
  }
}
