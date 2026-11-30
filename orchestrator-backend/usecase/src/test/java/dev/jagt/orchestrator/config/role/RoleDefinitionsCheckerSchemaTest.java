package dev.jagt.orchestrator.config.role;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class RoleDefinitionsCheckerSchemaTest {

  @Test
  void acceptanceAnswerAndDeclineCarryNoStatusOrMoveField() {
    RoleDefinition acceptance =
        RoleDefinitions.fromFile(Path.of("../../roles/acceptance/role.yml.dist"));
    JsonMapper mapper = JsonMapper.builder().build();

    assertThat(
            mapper.readTree(acceptance.replies().answer().json()).get("properties").propertyNames())
        .doesNotContain("status", "move", "press", "outcome", "verdict");
    assertThat(
            mapper
                .readTree(acceptance.replies().decline().json())
                .get("properties")
                .propertyNames())
        .doesNotContain("status", "move", "press", "outcome", "verdict");
  }

  @Test
  void theAcceptanceSchemaFromItsDefinitionIsTheOneAcceptanceAnsweredBefore() {
    String answer =
        RoleDefinitions.fromFile(Path.of("../../roles/acceptance/role.yml.dist"))
            .replies()
            .answer()
            .json();
    String decline =
        RoleDefinitions.fromFile(Path.of("../../roles/acceptance/role.yml.dist"))
            .replies()
            .decline()
            .json();

    assertThat(answer)
        .isEqualTo(
            "{\"type\":\"object\",\"properties\":{\"failure\":{\"type\":\"string\"},"
                + "\"rows\":{\"type\":\"array\",\"items\":{\"type\":\"object\",\"properties\":{\"cr"
                + "iterion\":{\"type\":\"string\"},\"status\":{\"type\":\"string\",\"enum\":[\"met"
                + "\",\"not"
                + " met\","
                + "\"unprovable\"]},\"evidence\":{\"type\":\"string\"}},\"required\":[\"criterion\""
                + ",\"status\","
                + "\"evidence\"]}},\"question\":{\"type\":\"string\"},\"waitingOn\":{\"type\":\"str"
                + "ing\"},"
                + "\"flows\":{\"type\":\"array\",\"items\":{\"type\":\"object\",\"properties\":{\"i"
                + "d\":{\"type\":\"string\"},\"criterion\":{\"type\":\"string\"}},\"required\":[\"i"
                + "d\",\"criterion\"]}},"
                + "\"environment\":{\"type\":\"string\"}},\"required\":[\"failure\"]}");
    assertThat(decline)
        .isEqualTo(
            "{\"type\":\"object\",\"properties\":{\"failure\":{\"type\":\"string\"},"
                + "\"dispute\":{\"type\":\"string\"}},\"required\":[\"failure\"]}");
  }
}
