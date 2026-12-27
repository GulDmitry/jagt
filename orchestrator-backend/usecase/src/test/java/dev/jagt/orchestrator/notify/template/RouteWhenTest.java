package dev.jagt.orchestrator.notify.template;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.notify.template.sphere.Values;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RouteWhenTest {

  private final Values values =
      new Values(
          Map.of(
              "request", () -> Optional.of("https://host/mr/1"),
              "said", () -> Optional.of(""),
              "requestTitle", Optional::empty));

  @ParameterizedTest
  @CsvSource({
    "request,present,true",
    "request,absent,false",
    "said,present,false",
    "said,absent,true",
    "request,https://host/mr/1,true",
    "request,https://host/mr/2,false"
  })
  void comparesTheValueWithWhatTheEntryWants(String name, String wanted, boolean expected) {
    assertThat(RouteWhen.holds(Map.of(name, wanted), values)).isEqualTo(expected);
  }

  @ParameterizedTest
  @CsvSource({"requestTitle,present", "requestTitle,absent", "nope,present", "nope,absent"})
  @Tag("scenario:notification-routing/a-value-cannot-be-read")
  void holdsNothingOfValueThatCannotBeReadOrIsNotDeclared(String name, String wanted) {
    assertThat(RouteWhen.holds(Map.of(name, wanted), values)).isFalse();
  }

  @Test
  void holdsWhenEveryEntryHolds() {
    assertThat(RouteWhen.holds(Map.of("request", "present", "said", "absent"), values)).isTrue();
  }

  @Test
  void failsWhenOneEntryFails() {
    assertThat(RouteWhen.holds(Map.of("request", "present", "said", "present"), values)).isFalse();
  }

  @Test
  void holdsWhenTheRouteNamesNoEntry() {
    assertThat(RouteWhen.holds(Map.of(), values)).isTrue();
  }
}
