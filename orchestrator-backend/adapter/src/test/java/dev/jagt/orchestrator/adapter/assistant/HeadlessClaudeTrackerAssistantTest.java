package dev.jagt.orchestrator.adapter.assistant;

import static dev.jagt.orchestrator.adapter.assistant.TestHeadlessClaudeBuilder.headlessClaude;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.adapter.FakeProcesses;
import dev.jagt.orchestrator.config.outside.TrackerConfig;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.usage.UsageTracker;
import dev.jagt.orchestrator.task.ticket.TicketCopy;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class HeadlessClaudeTrackerAssistantTest {

  private final FakeProcesses runner =
      new FakeProcesses()
          .answering(new Processes.Result(0, "{\"structured_output\":{\"exists\":false}}", ""));
  private final ConfigService configService = mock(ConfigService.class);
  private final HeadlessClaudeTrackerAssistant assistant =
      new HeadlessClaudeTrackerAssistant(
          headlessClaude().build(runner, mock(UsageTracker.class), mock(ReadOnlyTools.class)),
          configService,
          mock(HeadlessClaudeTrackerWrites.class));

  @BeforeEach
  void configuresNoCriteriaField() {
    when(configService.load()).thenReturn(ConfigFile.defaults());
  }

  @Nested
  class TicketReading {
    @Test
    void readsTheTicketOutOfTheEnvelopesStructuredOutput() {
      runner.answering(
          new Processes.Result(
              0,
              """
              {"type":"result","is_error":false,"total_cost_usd":0.05,
               "usage":{"input_tokens":10,"cache_creation_input_tokens":24000,\
              "cache_read_input_tokens":0,"output_tokens":170},
               "structured_output":{"exists":true,"key":"ABC-42","title":"Widget layout is off",\
              "trackerProject":"ABC","labels":["backend"],"url":"https://tracker/ABC-42"}}\
              """,
              ""));

      var facts = assistant.readTicket("ABC-42").facts();

      assertThat(facts).isPresent();
      assertThat(facts.get().key()).isEqualTo("ABC-42");
      assertThat(facts.get().title()).isEqualTo("Widget layout is off");
      assertThat(facts.get().labels()).containsExactly("backend");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  "})
    void readsNoTicketWithoutReference(String ref) {

      assertThat(assistant.readTicket(ref, List.of()).facts()).isEmpty();
      assertThat(assistant.readTicketText(ref).facts()).isEmpty();
      assertThat(runner.issued()).isEmpty();
    }

    @Test
    void copiesTheTicketTextOutStrippedAndAnswersNothingForAnEmptyOne() {
      runner.answeringInTurn(
          new Processes.Result(
              0, "{\"structured_output\":{\"text\":\"  # Summary\\nbody  \"}}", ""),
          new Processes.Result(0, "{\"structured_output\":{\"text\":\"  \"}}", ""));

      var copied = assistant.readTicketText("ABC-42").facts().map(TicketCopy::text);
      var empty = assistant.readTicketText("ABC-42").facts().map(TicketCopy::text);

      assertThat(copied).contains("# Summary\nbody");
      assertThat(empty).isEmpty();
    }

    @Test
    void carriesTheFingerprintTheModelCopiedAndAsksForIt() {
      runner.answering(
          new Processes.Result(
              0,
              """
              {"structured_output":{"text":"# Summary","fingerprint":"c1,c2,2026-12-01"}}\
              """,
              ""));

      var copy = assistant.readTicketText("ABC-42").facts().orElseThrow();

      assertThat(copy.fingerprint()).isEqualTo("c1,c2,2026-12-01");
      assertThat(String.join(" ", runner.command())).contains("Answer fingerprint with the id");
    }

    @Test
    void carriesTheAttachmentTypesTheModelListedAndAsksForThem() {
      runner.answering(
          new Processes.Result(
              0,
              """
              {"structured_output":{"text":"# Summary","attachmentTypes":["png","xlsx"]}}\
              """,
              ""));

      var copy = assistant.readTicketText("ABC-42").facts().orElseThrow();

      assertThat(copy.attachmentTypes()).containsExactly("png", "xlsx");
      assertThat(String.join(" ", runner.command())).contains("Answer attachmentTypes with");
    }

    @Test
    void readsNoAttachmentTypesWhereTheModelListedNone() {
      runner.answering(
          new Processes.Result(0, "{\"structured_output\":{\"text\":\"# Summary\"}}", ""));

      var copy = assistant.readTicketText("ABC-42").facts().orElseThrow();

      assertThat(copy.attachmentTypes()).isEmpty();
    }

    @Test
    void namesTheCustomFieldHoldingTheCriteriaWhenOneIsConfigured() {
      when(configService.load())
          .thenReturn(
              ConfigFile.defaults()
                  .withTracker(
                      new TrackerConfig(
                          null,
                          null,
                          null,
                          null,
                          null,
                          null,
                          null,
                          null,
                          "Acceptance Criteria",
                          null,
                          null,
                          null,
                          null)));

      assistant.readTicketText("ABC-42");

      assertThat(String.join(" ", runner.command()))
          .contains("The acceptance criteria sit in the tracker field \"Acceptance Criteria\"");
    }

    @Test
    void namesNoCriteriaFieldWhenNoneIsConfigured() {
      assistant.readTicketText("ABC-42");

      assertThat(String.join(" ", runner.command())).doesNotContain("tracker field");
    }

    @Test
    void booksTheTicketTextCopyAsTicketTextCallNotMasterReview() {
      FakeProcesses runner =
          new FakeProcesses()
              .answering(
                  new Processes.Result(
                      0,
                      """
                      {"total_cost_usd":0.06,"usage":{"input_tokens":31000,"output_tokens":40},
                       "structured_output":{"text":"# Summary"}}\
                      """,
                      ""));
      UsageTracker usage = mock(UsageTracker.class);
      var assistant =
          new HeadlessClaudeTrackerAssistant(
              headlessClaude().build(runner, usage, mock(ReadOnlyTools.class)),
              configService,
              mock(HeadlessClaudeTrackerWrites.class));

      assistant.readTicketText("ABC-42");

      verify(usage).record(AssistantCallKind.TICKET_TEXT, TokenUsage.ofCall(31_000, 0, 40, 0.06));
    }
  }

  @Nested
  class ItemExistence {
    @ParameterizedTest
    @ValueSource(strings = {"True", "TRUE", "tRuE"})
    void readsTheItemAsExistingWhenTheModelWritesTrueAsText(String written) {
      runner.answering(
          new Processes.Result(
              0,
              "{\"result\":\"{\\\"exists\\\":\\\""
                  + written
                  + "\\\",\\\"failure\\\":\\\"\\\","
                  + "\\\"key\\\":\\\"ABC-42\\\",\\\"title\\\":\\\"Widget\\\"}\"}",
              ""));

      var facts = assistant.readTicket("ABC-42").facts();

      assertThat(facts).isPresent();
      assertThat(facts.get().exists()).isTrue();
    }

    @Test
    void refusesTheAnswerAsUnusableWhenTheModelWritesBooleanAsMaybe() {
      runner.answering(
          new Processes.Result(
              0,
              "{\"structured_output\":{\"exists\":\"maybe\",\"failure\":\"\",\"key\":\"ABC-42"
                  + "\"}}",
              ""));

      var facts = assistant.readTicket("ABC-42").facts();

      assertThat(facts).isEmpty();
    }
  }

  @Nested
  class SearchAnswers {
    @Test
    void takesTheSiteIdFromTheHostsOwnListingSoSearchIsNotSentToSiteNobodyGranted() {
      runner.answering(new Processes.Result(0, "{\"structured_output\":{\"keys\":[]}}", ""));

      assistant.findCandidates("assignee = currentUser()");

      List<String> command = runner.command();
      assertThat(command)
          .anyMatch(argument ->
              argument.contains(
                  "gets one the host's own listing of reachable sites answered, never one"
                      + " recalled or guessed"));
    }

    @Test
    void listsTheKeysTheSearchAnsweredWithoutBlanksOrPadding() {
      runner.answering(
          new Processes.Result(
              0, "{\"structured_output\":{\"keys\":[\" ABC-1 \",\"\",\"ABC-2\"]}}", ""));

      var keys = assistant.findCandidates("assignee = currentUser()").facts();

      assertThat(keys).contains(List.of("ABC-1", "ABC-2"));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  "})
    void searchesNoTrackerWithoutQuery(String query) {

      assertThat(assistant.findCandidates(query).facts()).isEmpty();
      assertThat(runner.issued()).isEmpty();
    }
  }

  @Nested
  class RetryCorrection {
    @Test
    void tellsTheNextAnswerWhatTheLastOneGotWrong() {

      assistant.readTicket("ABC-42", List.of("the url was empty", "the key was lowercase"));

      List<String> command = runner.command();
      assertThat(command)
          .anyMatch(argument ->
              argument.endsWith(
                  """


                  Your last answer was refused:
                  - the url was empty
                  - the key was lowercase
                  Answer again, fixing every one of those.\
                  """));
    }

    @Test
    void addsNoCorrectionToFirstAnswer() {

      assistant.readTicket("ABC-42", List.of());

      List<String> command = runner.command();
      assertThat(command).noneMatch(argument -> argument.contains("Your last answer was refused"));
    }
  }
}
