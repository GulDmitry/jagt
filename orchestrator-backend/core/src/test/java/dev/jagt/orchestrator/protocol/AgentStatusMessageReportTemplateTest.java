package dev.jagt.orchestrator.protocol;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class AgentStatusMessageReportTemplateTest {

  private final MessageContext templated =
      new MessageContext(List.of("api"), false, List.of("api"))
          .withReportTemplate(List.of("Behaviour", "Risks"));

  @Test
  @Tag("scenario:protocol/a-section-missing")
  void refusesHandBackNamingTheSectionLeftOut() {
    var said =
        AgentStatusMessage.of("REVIEW_PENDING", "done")
            .withRequest(
                new AgentStatusMessage.Request(
                    null, Map.of(), null, Map.of("Behaviour", "the list sorts by date")));

    assertThat(said.reportViolations(templated))
        .singleElement()
        .satisfies(violation -> {
          assertThat(violation.field()).isEqualTo("reportSections");
          assertThat(violation.expected()).contains("[Risks]").doesNotContain("Behaviour");
        });
  }

  @Test
  @Tag("scenario:protocol/a-section-missing")
  void refusesHandBackNamingTheSectionGivenEmpty() {
    var said =
        AgentStatusMessage.of("REVIEW_PENDING", "done")
            .withRequest(
                new AgentStatusMessage.Request(
                    null,
                    Map.of(),
                    null,
                    Map.of("Behaviour", "the list sorts by date", "Risks", " ")));

    assertThat(said.reportViolations(templated))
        .singleElement()
        .satisfies(violation -> assertThat(violation.expected()).contains("[Risks]"));
  }

  @Test
  @Tag("scenario:protocol/every-section-given")
  void acceptsHandBackCarryingEverySection() {
    var said =
        AgentStatusMessage.of("REVIEW_PENDING", "done")
            .withRequest(
                new AgentStatusMessage.Request(
                    null,
                    Map.of(),
                    null,
                    Map.of("Behaviour", "the list sorts by date", "Risks", "none known")));

    assertThat(said.reportViolations(templated)).isEmpty();
  }

  @Test
  @Tag("scenario:protocol/no-template")
  void acceptsHandBackWithNoSectionsWhereProjectListsNoTemplate() {
    var said = AgentStatusMessage.of("REVIEW_PENDING", "done");

    assertThat(said.reportViolations(new MessageContext(List.of("api"), false, List.of("api"))))
        .isEmpty();
  }

  @Test
  @Tag("scenario:protocol/a-section-missing")
  void asksNoSectionsOfReportThatIsNoHandBack() {
    var said = AgentStatusMessage.of("IN_PROGRESS", "working");

    assertThat(said.reportViolations(templated)).isEmpty();
  }
}
