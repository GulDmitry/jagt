package dev.jagt.gradle.paralleltests;

import static org.assertj.core.api.Assertions.assertThat;

import org.gradle.api.tasks.Internal;
import org.junit.jupiter.api.Test;

class DynamicFactorTest {

  @Test
  void passesTheFactorAsTheJunitDynamicFactorProperty() {
    assertThat(new DynamicFactor("2").asArguments())
        .containsExactly("-Djunit.jupiter.execution.parallel.config.dynamic.factor=2");
  }

  @Test
  void keepsTheFactorOutOfTheTestTasksCacheKey() throws NoSuchMethodException {
    assertThat(DynamicFactor.class.getMethod("getFactor").isAnnotationPresent(Internal.class))
        .isTrue();
  }
}
