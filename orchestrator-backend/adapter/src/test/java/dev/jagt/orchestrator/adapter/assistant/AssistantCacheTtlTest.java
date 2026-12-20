package dev.jagt.orchestrator.adapter.assistant;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import dev.jagt.orchestrator.testing.FakeIntakeCadence;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AssistantCacheTtlTest {

  @ParameterizedTest
  @CsvSource({"3,false", "5,false", "6,true", "10,true", "60,true", "61,false"})
  void cachesIntakeForAnHourOnlyWhenItsCadenceIsOverFiveAndAtMostSixtyMinutes(
      int cadence, boolean hour) {
    boolean cached =
        new AssistantCacheTtl(new FakeIntakeCadence(cadence))
            .hourKinds()
            .contains(AssistantCallKind.INTAKE);

    assertThat(cached).isEqualTo(hour);
  }
}
