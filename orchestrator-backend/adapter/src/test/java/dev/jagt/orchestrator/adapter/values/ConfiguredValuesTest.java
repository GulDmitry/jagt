package dev.jagt.orchestrator.adapter.values;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;

class ConfiguredValuesTest {

  @TempDir private Path dir;

  @Test
  void aBoundKeyReadsTheFileItNamesOnceTheConfigFilesAreLoaded() throws IOException {
    Path secret = Files.writeString(dir.resolve("token"), "from-file\n");
    StandardEnvironment environment = new StandardEnvironment();
    environment
        .getPropertySources()
        .addLast(
            new MapPropertySource(
                "Config resource 'file [jagt.yml]'",
                Map.of("orchestrator.assistant.token", "${file:" + secret + "}")));

    new ConfiguredValues().postProcessEnvironment(environment, new SpringApplication());

    assertThat(environment.getProperty("orchestrator.assistant.token")).isEqualTo("from-file");
  }
}
