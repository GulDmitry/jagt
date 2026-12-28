package dev.jagt.orchestrator.protocol;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class AgentStatusMessageRequestLinkTest {

  @Test
  void refusesRoundThatIsOutForReviewWithNoRequestAnywhereInIt() {
    var said = AgentStatusMessage.of("CI_POLLING", "shipped it");

    assertThat(said.reportViolations(MessageContext.NONE))
        .extracting(Violation::expected)
        .allSatisfy(expected -> assertThat(expected).contains("required with CI_POLLING"));
  }

  @Test
  @Tag("scenario:protocol/ci-polling-without-a-request-a-question-without-a-message")
  void acceptsRoundWithNoRequestWhereJagtOpensIt() {
    var said = AgentStatusMessage.of("CI_POLLING", "committed");

    assertThat(said.reportViolations(MessageContext.NONE.withJagtOpensRequest(true))).isEmpty();
  }

  @Test
  void acceptsRoundWhoseRequestWasWrittenIntoTheMessage() {
    var said = AgentStatusMessage.of("CI_POLLING", "review request: https://host/mr/9");

    assertThat(said.reportViolations(MessageContext.NONE)).isEmpty();
  }

  @Test
  void refusesBothLinkFormsAtOnceBecauseNeitherWinsWithoutGuessing() {
    var said =
        AgentStatusMessage.of("CI_POLLING", "shipped")
            .withRequest(
                new AgentStatusMessage.Request(
                    "https://host/mr/9", Map.of("api", "https://host/api/mr/1")));

    assertThat(
            said.reportViolations(new MessageContext(List.of("api"), false, java.util.List.of())))
        .extracting(Violation::field)
        .containsExactly("reviewRequests");
  }

  @Test
  void refusesLinkNobodyCanOpen() {
    var said =
        AgentStatusMessage.of("CI_POLLING", "shipped")
            .withRequest(new AgentStatusMessage.Request("git@host:proj.git", Map.of()));

    assertThat(said.reportViolations(MessageContext.NONE))
        .extracting(Violation::field)
        .contains("reviewRequestUrl");
  }

  @Test
  void readsTheSessionsOwnRepositoryAsTheLinkHumanFollowsFirst() {
    var said =
        AgentStatusMessage.of("CI_POLLING", "shipped")
            .withRequest(
                new AgentStatusMessage.Request(
                    null, Map.of("api", "https://host/api/mr/1", "web", "https://host/web/mr/2")));

    assertThat(
            said.accepted(new MessageContext(List.of("web", "api"), false, java.util.List.of()))
                .orElseThrow()
                .link())
        .isEqualTo("https://host/web/mr/2");
  }

  @Test
  void readsTheLinkFromTheFieldTheMapAndTheMessageInThatOrder() {
    var field =
        AgentStatusMessage.of("CI_POLLING", "see https://host/other")
            .withRequest(new AgentStatusMessage.Request("  https://host/mr/1 ", Map.of()));
    var message = AgentStatusMessage.of("CI_POLLING", "request https://host/mr/2 opened");
    var neither = AgentStatusMessage.of("REVIEW_PENDING", "all handled");

    assertThat(field.accepted(MessageContext.NONE).orElseThrow().link())
        .isEqualTo("https://host/mr/1");
    assertThat(message.accepted(MessageContext.NONE).orElseThrow().link())
        .isEqualTo("https://host/mr/2");
    assertThat(neither.accepted(MessageContext.NONE).orElseThrow().link()).isNull();
  }

  @Test
  void keepsEveryRequestTheReportNamedForTheRoundToRecord() {
    var said =
        AgentStatusMessage.of("CI_POLLING", "shipped")
            .withRequest(
                new AgentStatusMessage.Request(
                    null, Map.of("api", "https://host/api/mr/1", "web", "https://host/web/mr/2")));

    assertThat(
            said.accepted(new MessageContext(List.of("api", "web"), false, java.util.List.of()))
                .orElseThrow()
                .requests())
        .containsOnlyKeys("api", "web");
  }
}
