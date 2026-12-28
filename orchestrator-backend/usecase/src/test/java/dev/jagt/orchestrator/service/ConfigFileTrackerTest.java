package dev.jagt.orchestrator.service;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.config.outside.TrackerConfig;
import dev.jagt.orchestrator.task.ticket.TicketScreen;
import java.util.Arrays;
import java.util.Map;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.json.JsonMapper;

class ConfigFileTrackerTest {

  @Nested
  class TrackerEvents {
    @Test
    void readsTheTransitionTheCommentAndTheModeOfConfiguredEvent() {
      ConfigFile config =
          new JsonMapper()
              .readValue(
                  """
                  {"tracker":{"events":{"requestOpened":{"transition":"In Review",\
                  "comment":"Opened: {link}","mode":"post"}}}}\
                  """,
                  ConfigFile.class);

      assertThat(config.tracker().events())
          .containsExactly(
              Map.entry(
                  "requestOpened", new TrackerConfig.Event("In Review", "Opened: {link}", "post")));
    }

    @Test
    void holdsNoEventWhereNobodyConfiguredOne() {

      assertThat(TrackerConfig.defaults().events()).isNull();
    }
  }

  @Nested
  class TrackerPolling {
    @ParameterizedTest
    @CsvSource(
        value = {"null,10", "1,1", "5,5"},
        nullValues = "null")
    void resolvesHowOftenTheTrackerIsPolled(Integer configured, int expected) {
      assertThat(TrackerConfig.defaults().withEveryMinutes(configured).everyMinutesOrDefault())
          .isEqualTo(expected);
    }

    @Test
    void readsNoCriteriaFieldWhereNoneIsConfigured() {
      assertThat(TrackerConfig.defaults().criteriaFieldOrBlank()).isEmpty();
    }

    @Test
    void namesTheConfiguredCriteriaFieldWithoutItsSurroundingSpaces() {
      TrackerConfig tracker =
          new TrackerConfig(
              null,
              null,
              null,
              null,
              null,
              null,
              null,
              null,
              " Acceptance Criteria ",
              null,
              null,
              null,
              null);

      assertThat(tracker.criteriaFieldOrBlank()).isEqualTo("Acceptance Criteria");
    }

    @Test
    void takesWorkFromEveryTrackerProjectWhereNoneIsNamed() {
      assertThat(TrackerConfig.defaults().projectsOrAll()).isEmpty();
    }

    @Test
    void takesWorkOnlyFromTheTrackerProjectsNamedLeavingOutBlankOnes() {
      TrackerConfig tracker =
          TrackerConfig.defaults().withProjects(Arrays.asList("ABC", " ", null, " XYZ "));

      assertThat(tracker.projectsOrAll()).containsExactly("ABC", "XYZ");
    }

    @Test
    void readsTheIntakeCapBesideTrackerProjects() {
      ConfigFile config =
          new JsonMapper()
              .readValue(
                  "{\"tracker\":{\"projects\":[\"ABC\"],\"intake\":{\"maxYours\":3}}}",
                  ConfigFile.class);

      assertThat(config.tracker().projectsOrAll()).containsExactly("ABC");
      assertThat(config.tracker().maxYours()).isEqualTo(3);
    }

    @Test
    void readsTheTakeScreenBesideTheIntakeCap() {
      ConfigFile config =
          new JsonMapper()
              .readValue(
                  """
                  {"tracker":{"screen":{"refusePatterns":["iban"],\
                  "allowedAttachmentTypes":["png"]}}}\
                  """,
                  ConfigFile.class);

      TicketScreen screen = config.tracker().screenOrEmpty();

      assertThat(screen.refusePatterns()).containsExactly("iban");
      assertThat(screen.allowedTypes()).containsExactly("png");
    }

    @Test
    void readsTheScreenAsEmptyWhereOnlyOneOfItsTwoListsIsSet() {
      ConfigFile config =
          new JsonMapper()
              .readValue(
                  "{\"tracker\":{\"screen\":{\"refusePatterns\":[\"iban\"]}}}", ConfigFile.class);

      assertThat(config.tracker().screenOrEmpty().allowedTypes()).isEmpty();
    }

    @Test
    void screensNothingWhereTheTrackerHasNoScreen() {
      assertThat(TrackerConfig.defaults().screenOrEmpty().isEmpty()).isTrue();
    }

    @Test
    void capsIntakeOnNothingWhereMaxYoursIsUnset() {
      assertThat(TrackerConfig.defaults().maxYours()).isNull();
    }
  }
}
