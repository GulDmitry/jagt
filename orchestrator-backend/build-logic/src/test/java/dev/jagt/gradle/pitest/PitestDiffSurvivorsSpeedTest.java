package dev.jagt.gradle.pitest;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class PitestDiffSurvivorsSpeedTest {

  @Test
  @Tag("scenario:test-gates/modules-mutate-one-after-another")
  void everyPitestTaskTakesTheOneUsageSlotSoTwoModulesNeverMutateAtOnce() throws IOException {
    String script = Files.readString(Path.of("src/main/groovy/jagt.pitest.gradle"));

    assertThat(script)
        .contains("registerIfAbsent('pitestSlot', PitestSlot) { maxParallelUsages = 1 }")
        .contains("usesService(pitestSlot)");
  }

  @Test
  @Tag("scenario:test-gates/modules-mutate-one-after-another")
  void eachPitestRunTakesEveryCoreWhereItHoldsTheSlotAlone() throws IOException {
    String script = Files.readString(Path.of("src/main/groovy/jagt.pitest.gradle"));

    assertThat(script)
        .contains("?: Runtime.runtime.availableProcessors()) as int")
        .doesNotContain("availableProcessors().intdiv");
  }
}
