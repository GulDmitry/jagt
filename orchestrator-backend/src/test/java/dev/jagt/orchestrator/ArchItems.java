package dev.jagt.orchestrator;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.lang.ArchRule;
import fitness.core.Measurement;

public final class ArchItems {

  private ArchItems() {}

  // ArchUnit's rules check a JavaClasses; it has no interface to name
  @SuppressWarnings("PMD.LooseCoupling")
  public static Measurement of(ArchRule rule, JavaClasses classes) {
    return Measurement.of(rule.evaluate(classes).getFailureReport().getDetails());
  }
}
