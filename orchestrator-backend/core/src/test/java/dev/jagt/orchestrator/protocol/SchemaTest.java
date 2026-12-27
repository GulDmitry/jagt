package dev.jagt.orchestrator.protocol;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.orchestrator.protocol.Schema.Need;
import dev.jagt.orchestrator.protocol.message.NoArguments;
import dev.jagt.orchestrator.protocol.message.TaskRef;
import dev.jagt.orchestrator.protocol.read.RoundRead;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class SchemaTest {

  private final JsonMapper mapper = new JsonMapper();

  @Nested
  class StatusAndOutcomeEnums {
    @Test
    void offersOnlyTheStatusesSessionMayReport() {
      JsonNode schema = mapper.readTree(AgentStatusMessage.SCHEMA.json());

      assertThat(schema.path("properties").path("status").path("enum"))
          .extracting(JsonNode::asString)
          .containsExactly(
              "PLAN_PENDING",
              "IN_PROGRESS",
              "REVIEW_PENDING",
              "SHIPPING",
              "CI_POLLING",
              "CI_FAILED");
    }

    @Test
    void asksForTheStatusAndTheReasonForIt() {
      JsonNode schema = mapper.readTree(AgentStatusMessage.SCHEMA.json());

      assertThat(schema.path("required"))
          .extracting(JsonNode::asString)
          .containsExactly("status", "why");
    }

    @Test
    void offersTheSameOutcomesTheRulesJudge() {
      JsonNode schema = mapper.readTree(AgentStatusMessage.SCHEMA.json());

      assertThat(schema.path("properties").path("outcome").path("enum"))
          .extracting(JsonNode::asString)
          .containsExactlyInAnyOrderElementsOf(AgentStatusMessage.OUTCOMES);
    }

    @Test
    void holdsFindingToTheSeveritiesRoundIsJudgedBy() {
      JsonNode schema = mapper.readTree(RoundRead.SCHEMA.json());

      assertThat(
              schema
                  .path("properties")
                  .path("findings")
                  .path("items")
                  .path("properties")
                  .path("severity")
                  .path("enum"))
          .extracting(JsonNode::asString)
          .containsExactly("blocking", "wrong", "unproven", "unguarded", "noise");
    }

    @Test
    void holdsCommandMappingToTheWordsTheBoardOffers() {
      JsonNode properties =
          mapper
              .readTree(
                  CommandRead.schemaFor(List.of("ship", "do"), List.of("ABC-42", "a1")).json())
              .path("properties");

      assertThat(properties.path("command").path("enum"))
          .extracting(JsonNode::asString)
          .containsExactly("ship", "do", "none");
      assertThat(properties.path("task").path("enum"))
          .extracting(JsonNode::asString)
          .containsExactly("ABC-42", "a1", "");
    }
  }

  @Nested
  class SchemaFieldRendering {
    @Test
    void escapesDescriptionCarryingTheBracesOfAnExample() {
      JsonNode schema = mapper.readTree(AgentStatusMessage.SCHEMA.json());

      assertThat(schema.path("properties").path("reviewRequests").path("description").asString())
          .contains("{\"<project>\": \"<url>\"}");
    }

    @Test
    void rendersTextRequiredAndChoiceFieldsWithTheirDescriptions() {
      String json =
          Schema.of("What it does")
              .text("note", "Free words")
              .field("count", "integer", Need.REQUIRED, null)
              .choice("kind", List.of("a", "b"), Need.REQUIRED, "One of them")
              .choice("mood", List.of("calm"), Need.OPTIONAL, null)
              .json();

      assertThat(json)
          .isEqualTo(
              "{\"description\":\"What it"
                  + " does\",\"type\":\"object\",\"properties\":{\"note\":{\"type\":\"string\",\""
                  + "desc"
                  + "ription\":\"Free"
                  + " words\"},"
                  + "\"count\":{\"type\":\"integer\"},\"kind\":{\"type\":\"string\",\"descriptio"
                  + "n\":"
                  + "\"One"
                  + " of them\",\"enum\":[\"a\",\"b\"]},"
                  + "\"mood\":{\"type\":\"string\",\"enum\":[\"calm\"]}},\"required\":[\"count\",\""
                  + "kind\"]}");
    }

    @Test
    void rendersListOfStringsAsOptionalOrRequired() {
      String json =
          Schema.answer()
              .texts("tags", Need.OPTIONAL, null)
              .texts("labels", Need.REQUIRED, null)
              .json();

      assertThat(json)
          .isEqualTo(
              "{\"type\":\"object\",\"properties\":{"
                  + "\"tags\":{\"type\":\"array\",\"items\":{\"type\":\"string\"}},"
                  + "\"labels\":{\"type\":\"array\",\"items\":{\"type\":\"string\"}}},\"required\":"
                  + "[\"labels\"]}");
    }

    @Test
    void rendersEveryFieldOfRecordAsRequiredAndOnlyTheChosenOnesAsAnEnum() {
      String json =
          Schema.answer()
              .records(
                  "findings",
                  null,
                  List.of("file", "severity"),
                  Map.of("severity", List.of("low", "high")))
              .json();

      assertThat(json)
          .isEqualTo(
              "{\"type\":\"object\",\"properties\":{\"findings\":{\"type\":\"array\","
                  + "\"items\":{\"type\":\"object\",\"properties\":{\"file\":{\"type\":\"string\"},"
                  + "\"severity\":{\"type\":\"string\",\"enum\":[\"low\",\"high\"]}},"
                  + "\"required\":[\"file\",\"severity\"]}}},\"required\":[]}");
    }

    @Test
    void rendersStringToStringObjectWithItsExamplesOnlyWhereThereAreSome() {
      String shown =
          Schema.answer().pairs("urls", null, List.of(Map.of("api", "https://host/1"))).json();
      String bare = Schema.answer().pairs("urls", null, List.of()).json();

      assertThat(shown)
          .isEqualTo(
              "{\"type\":\"object\",\"properties\":{\"urls\":{\"type\":\"object\","
                  + "\"additionalProperties\":{\"type\":\"string\"},\"examples\":[{\"api\":\"https://host/1\"}]}},"
                  + "\"required\":[]}");
      assertThat(bare).doesNotContain("examples");
    }
  }

  @Nested
  class PerCallerForm {
    @Test
    void givesEveryoneWhoAsksTheSameFixedSchema() {
      Schema schema = Schema.answer().text("note", null);

      assertThat(schema.apply("ABC-42")).isSameAs(schema);
      assertThat(schema.apply(null)).isSameAs(schema);
    }

    @Test
    void offersOfChoiceOnlyTheValuesGivenThatItAlreadyOffered() {
      Schema schema =
          Schema.of("What it does").choice("kind", List.of("a", "b", "c"), Need.REQUIRED, null);

      JsonNode narrowed =
          mapper.readTree(SchemaNarrowing.of(schema, "kind", List.of("c", "a", "z")).json());

      assertThat(narrowed.path("properties").path("kind").path("enum"))
          .extracting(JsonNode::asString)
          .containsExactly("a", "c");
    }

    @Test
    void keepsTheDescriptionTheOtherFieldsAndTheRequiredOnes() {
      Schema schema =
          Schema.of("What it does")
              .text("note", "Free words")
              .choice("kind", List.of("a", "b"), Need.REQUIRED, null);

      JsonNode narrowed = mapper.readTree(SchemaNarrowing.of(schema, "kind", List.of("a")).json());

      assertThat(narrowed.path("description").asString()).isEqualTo("What it does");
      assertThat(narrowed.path("properties").path("note").path("description").asString())
          .isEqualTo("Free words");
      assertThat(narrowed.path("required")).extracting(JsonNode::asString).containsExactly("kind");
    }

    @Test
    void narrowsCopyAndLeavesTheSchemaOfferingEverything() {
      Schema schema = Schema.answer().choice("kind", List.of("a", "b"), Need.REQUIRED, null);

      Schema narrowed = SchemaNarrowing.of(schema, "kind", List.of("a"));

      assertThat(mapper.readTree(narrowed.json()).path("properties").path("kind").path("enum"))
          .extracting(JsonNode::asString)
          .containsExactly("a");
      assertThat(mapper.readTree(schema.json()).path("properties").path("kind").path("enum"))
          .extracting(JsonNode::asString)
          .containsExactly("a", "b");
    }

    @Test
    void refusesToNarrowFieldThatIsNoChoice() {
      Schema schema = Schema.answer().text("note", null);

      assertThatThrownBy(() -> SchemaNarrowing.of(schema, "note", List.of("a")))
          .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void offersTheReportToolOnlyTheStatusesAndOutcomesTheOpenStepTakes() {
      Map<TaskStatus, Set<AgentReport>> allowed =
          Map.of(
              TaskStatus.CI_FAILED,
              Set.of(AgentReport.QUESTION),
              TaskStatus.IN_PROGRESS,
              Set.of(AgentReport.PLAIN));

      JsonNode properties =
          mapper.readTree(AgentStatusMessage.schemaFor(allowed).json()).path("properties");

      assertThat(properties.path("status").path("enum"))
          .extracting(JsonNode::asString)
          .containsExactly("IN_PROGRESS", "CI_FAILED");
      assertThat(properties.path("outcome").path("enum"))
          .extracting(JsonNode::asString)
          .containsExactlyInAnyOrder(
              "progress", "no_plan", "reproduced", "not_reproducible", "question");
    }

    @Test
    void offersOnlyQuestionWhereTheOpenStepTakesOnlyQuestion() {
      Map<TaskStatus, Set<AgentReport>> allowed =
          Map.of(TaskStatus.CI_FAILED, Set.of(AgentReport.QUESTION));

      JsonNode properties =
          mapper.readTree(AgentStatusMessage.schemaFor(allowed).json()).path("properties");

      assertThat(properties.path("outcome").path("enum"))
          .extracting(JsonNode::asString)
          .containsExactly("question");
    }

    @Test
    void offersTheReportToolEverythingWhereNoStepNarrowsIt() {
      assertThat(AgentStatusMessage.schemaFor(Map.of()).json())
          .isEqualTo(AgentStatusMessage.SCHEMA.json());
    }
  }

  @Nested
  class AnswerConstraints {
    @Test
    void constrainsProjectAnswerToTheConfiguredProjectsPlusNone() {
      JsonNode schema = mapper.readTree(ProjectRead.schemaFor(List.of("api", "web")).json());

      assertThat(schema.path("properties").path("project").path("enum"))
          .extracting(JsonNode::asString)
          .containsExactly("api", "web", "none");
      assertThat(schema.path("required"))
          .extracting(JsonNode::asString)
          .containsExactly("failure", "project", "reason", "rule");
    }

    @Test
    void constrainsRuleAnswerToTheHeldRulesPlusNone() {
      JsonNode single = mapper.readTree(RuleRead.schemaFor(List.of("labels carry it")).json());
      JsonNode pair = mapper.readTree(RuleRead.pairSchemaFor(List.of("labels carry it")).json());

      assertThat(single.path("properties").path("rule").path("enum"))
          .extracting(JsonNode::asString)
          .containsExactly("labels carry it", "none");
      assertThat(pair.path("properties").path("kept").path("enum"))
          .extracting(JsonNode::asString)
          .containsExactly("labels carry it", "none");
      assertThat(pair.path("properties").path("duplicate").path("enum"))
          .extracting(JsonNode::asString)
          .containsExactly("labels carry it", "none");
    }

    @Test
    void asksTaskToolForTheTaskAndToolWithNoArgumentsForNothing() {
      JsonNode task = mapper.readTree(TaskRef.schema("Do it").json());
      JsonNode nothing = mapper.readTree(NoArguments.schema("Just do it").json());

      assertThat(task.path("required")).extracting(JsonNode::asString).containsExactly("taskId");
      assertThat(nothing.path("description").asString()).isEqualTo("Just do it");
      assertThat(nothing.path("required")).isEmpty();
    }
  }
}
