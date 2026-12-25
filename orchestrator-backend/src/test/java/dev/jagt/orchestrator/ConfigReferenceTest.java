package dev.jagt.orchestrator;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.config.AssistantProperties;
import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.ToolchainProperties;
import dev.jagt.orchestrator.startup.config.ConfigSchema;
import dev.jagt.orchestrator.startup.config.ConfigSchemas;
import java.io.IOException;
import java.lang.reflect.RecordComponent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.dataformat.yaml.YAMLMapper;

class ConfigReferenceTest {

  private static final List<Path> ROOTS =
      List.of(
          Path.of("usecase/src/main/java"),
          Path.of("adapter/src/main/java"),
          Path.of("surface/src/main/java"),
          Path.of("src/main/java"));

  @Test
  void configurationPagesDescribeEveryKeyTheBackendReads() {
    String dist = DocFiles.markdownJoinedIn(Path.of("../docs/configuration"));
    Pattern named = Pattern.compile("[\"{]orchestrator\\.([a-z][a-z-]*)");
    Stream<String> bound =
        Stream.of(
                OrchestratorProperties.class, ToolchainProperties.class, AssistantProperties.class)
            .flatMap(type -> Arrays.stream(type.getRecordComponents()))
            .map(RecordComponent::getName);
    Stream<String> looked =
        ROOTS.stream()
            .flatMap(SourceRoots::javaFilesUnder)
            .flatMap(path -> named.matcher(SourceRoots.read(path)).results())
            .map(match ->
                Pattern.compile("-([a-z])")
                    .matcher(match.group(1))
                    .replaceAll(letter -> letter.group(1).toUpperCase(Locale.ROOT)));

    assertThat(
            Stream.concat(bound, looked)
                .distinct()
                .filter(
                    key -> !Pattern.compile("(?m)^\\s*#?\\s*" + key + ":").matcher(dist).find()))
        .isEmpty();
  }

  @Tag("scenario:config-keys/a-key-a-class-reads-by-hand-and-no-record-holds")
  @Test
  void everyTopLevelKeyOfTheGeneratedSchemaIsKnownToTheStartCheck() {
    ConfigSchema schema = ConfigSchemas.ofClasspath();
    Set<String> schemaKeys =
        Set.copyOf(
            JagtYmlSchema.generate()
                .path("properties")
                .path("orchestrator")
                .path("properties")
                .propertyNames());

    assertThat(schemaKeys).allSatisfy(key -> assertThat(schema.unknown(Map.of(key, 1))).isEmpty());
  }

  @Tag("scenario:config-keys/a-key-a-class-reads-by-hand-and-no-record-holds")
  @Test
  void everyTopLevelKeyMainClassesNameIsHeldByOneRecord() {
    ConfigSchema schema = ConfigSchemas.ofClasspath();
    Pattern named =
        Pattern.compile(
            "(?<![\\w.-])orchestrator\\.([a-z][a-z-]*)"
                + "|prefix\\s*=\\s*\"orchestrator\",\\s*name\\s*=\\s*\"([a-z][a-z-]*)\"");

    Stream<String> read =
        ROOTS.stream()
            .flatMap(SourceRoots::javaFilesUnder)
            .flatMap(path -> named.matcher(SourceRoots.read(path)).results())
            .map(match -> match.group(1) == null ? match.group(2) : match.group(1))
            .map(key ->
                Pattern.compile("-([a-z])")
                    .matcher(key)
                    .replaceAll(letter -> letter.group(1).toUpperCase(Locale.ROOT)));

    assertThat(read.distinct().filter(key -> !schema.unknown(Map.of(key, 1)).isEmpty())).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {"../jagt.desktop.yml.dist", "../jagt.server.yml.dist"})
  void startCheckRefusesNoKeyOfTheShippedConfigurationFiles(String file) throws IOException {
    Map<?, ?> written = new YAMLMapper().readValue(Files.readString(Path.of(file)), Map.class);

    assertThat(ConfigSchemas.ofClasspath().unknown(written.get("orchestrator"))).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {"../jagt.desktop.yml.dist", "../jagt.server.yml.dist"})
  void shippedConfigurationFilesValidateAgainstTheSchemaOfTheirRecords(String file)
      throws IOException {
    assertThat(
            JagtYmlSchema.compiled()
                .validate(new YAMLMapper().readTree(Files.readString(Path.of(file)))))
        .isEmpty();
  }

  @Test
  void schemaRejectsValueOfWrongType() {
    assertThat(
            JagtYmlSchema.compiled()
                .validate(
                    new YAMLMapper()
                        .readTree("orchestrator:\n  usageLimits:\n    enabled: nope\n")))
        .isNotEmpty();
  }

  @Test
  void schemaRejectsKeyNoRecordHolds() {
    assertThat(
            JagtYmlSchema.compiled()
                .validate(new YAMLMapper().readTree("orchestrator:\n  agent:\n    noSuchKey: 1\n")))
        .isNotEmpty();
  }

  @Test
  void schemaTakesProjectsAndRolesOnlyTheConfigFileHolds() {
    assertThat(
            JagtYmlSchema.compiled()
                .validate(
                    new YAMLMapper()
                        .readTree(
                            """
                            orchestrator:
                              projects:
                                widgets:
                                  path: /w
                              roles:
                                master:
                                  mode: act
                            """)))
        .isEmpty();
  }
}
