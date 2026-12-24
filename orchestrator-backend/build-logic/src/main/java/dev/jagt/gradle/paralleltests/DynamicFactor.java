package dev.jagt.gradle.paralleltests;

import java.util.List;
import org.gradle.api.tasks.Internal;
import org.gradle.process.CommandLineArgumentProvider;

/** The factor sizes a run, never its result, so it stays out of the test task's cache key. */
public final class DynamicFactor implements CommandLineArgumentProvider {

  private final String factor;

  public DynamicFactor(String factor) {
    this.factor = factor;
  }

  @Internal
  public String getFactor() {
    return factor;
  }

  @Override
  public Iterable<String> asArguments() {
    return List.of("-Djunit.jupiter.execution.parallel.config.dynamic.factor=" + factor);
  }
}
