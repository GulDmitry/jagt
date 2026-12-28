package dev.jagt.orchestrator.protocol;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AgentStatusMessageRequestRepositoryTest {

  @Test
  void refusesRequestFiledUnderProjectTheTaskDoesNotHave() {
    var said =
        AgentStatusMessage.of("CI_POLLING", "shipped")
            .withRequest(new AgentStatusMessage.Request(null, Map.of("nope", "https://host/mr/9")));

    assertThat(
            said.reportViolations(
                new MessageContext(List.of("api", "web"), false, java.util.List.of())))
        .extracting(Violation::expected)
        .allSatisfy(expected -> assertThat(expected).contains("not on this task"));
  }

  @Test
  void refusesEveryRequestUnderProjectTheTaskDoesNotHaveByNamingIt() {
    var said =
        AgentStatusMessage.of("CI_POLLING", "shipped")
            .withRequest(new AgentStatusMessage.Request(null, Map.of("nope", "https://host/mr/9")));

    assertThat(
            said.reportViolations(
                new MessageContext(List.of("api", "web"), false, java.util.List.of())))
        .singleElement()
        .satisfies(violation -> assertThat(violation.field()).isEqualTo("reviewRequests"))
        .satisfies(violation ->
            assertThat(violation.expected())
                .isEqualTo("project 'nope' is not on this task; its projects are [api, web]"));
  }

  @Test
  void acceptsRequestFiledUnderProjectOfTheTask() {
    var said =
        AgentStatusMessage.of("CI_POLLING", "shipped")
            .withRequest(new AgentStatusMessage.Request(null, Map.of("web", "https://host/mr/9")));

    assertThat(
            said.reportViolations(
                new MessageContext(List.of("api", "web"), false, java.util.List.of())))
        .isEmpty();
  }

  @Test
  void leavesTheProjectsAloneWhenTheTaskIsNotKnown() {
    var said =
        AgentStatusMessage.of("CI_POLLING", "shipped")
            .withRequest(new AgentStatusMessage.Request(null, Map.of("nope", "https://host/mr/9")));

    assertThat(said.reportViolations(MessageContext.NONE)).isEmpty();
  }

  @Test
  void readsTheOnlyRequestAsTheLinkWhenTheSessionsOwnRepositoryHasNone() {
    var said =
        AgentStatusMessage.of("CI_POLLING", "shipped")
            .withRequest(
                new AgentStatusMessage.Request(null, Map.of("web", "https://host/web/mr/2")));

    assertThat(
            said.accepted(new MessageContext(List.of("api", "web"), false, java.util.List.of()))
                .orElseThrow()
                .link())
        .isEqualTo("https://host/web/mr/2");
  }

  @Test
  void readsTheOnlyRequestAsTheLinkWhenTheTaskIsNotKnown() {
    var said =
        AgentStatusMessage.of("CI_POLLING", "shipped")
            .withRequest(
                new AgentStatusMessage.Request(null, Map.of("web", "https://host/web/mr/2")));

    assertThat(said.accepted(MessageContext.NONE).orElseThrow().link())
        .isEqualTo("https://host/web/mr/2");
  }

  @Test
  void linksTheFirstRequestInTheTasksRepositoryOrderWhenNoneIsOnThePrimaryRepository() {
    Map<String, String> requests = new LinkedHashMap<>();
    requests.put("auth", "https://host/auth/mr/6");
    requests.put("queue", "https://host/queue/mr/5");
    requests.put("cache", "https://host/cache/mr/4");
    requests.put("web", "https://host/web/mr/3");
    requests.put("db", "https://host/db/mr/2");
    requests.put("api", "https://host/api/mr/1");
    var said =
        AgentStatusMessage.of("CI_POLLING", "shipped")
            .withRequest(new AgentStatusMessage.Request(null, requests));

    assertThat(
            said.accepted(
                    new MessageContext(
                        List.of("main", "api", "db", "web", "cache", "queue", "auth"),
                        false,
                        java.util.List.of()))
                .orElseThrow()
                .link())
        .isEqualTo("https://host/api/mr/1");
  }
}
