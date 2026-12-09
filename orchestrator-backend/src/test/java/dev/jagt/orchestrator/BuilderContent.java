package dev.jagt.orchestrator;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaAccess;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaMethodCall;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.util.Set;

public final class BuilderContent {

  private static final long ONE_COMPONENT = 1;
  private static final String COMPONENT = "org.springframework.stereotype.Component";
  private static final Set<String> OUTSIDE_VALUES =
      Set.of(
          "java.time.Clock.systemUTC",
          "java.time.Clock.systemDefaultZone",
          "java.time.Instant.now",
          "java.lang.System.currentTimeMillis",
          "java.lang.System.nanoTime",
          "java.lang.Math.random",
          "java.util.UUID.randomUUID");
  private static final Set<String> OUTSIDE_OWNERS =
      Set.of(
          "org.junit.jupiter.api.Assertions",
          "java.util.Random",
          "java.util.concurrent.ThreadLocalRandom");

  private BuilderContent() {}

  public static DescribedPredicate<JavaMethodCall> readClockRandomMockOrAssertion() {
    return DescribedPredicate.describe(
        "a clock, random, mock or assertion call", BuilderContent::readsOutsideValue);
  }

  private static boolean readsOutsideValue(JavaMethodCall call) {
    String owner = call.getTargetOwner().getName();
    return OUTSIDE_VALUES.contains(owner + "." + call.getName())
        || owner.startsWith("org.mockito.")
        || owner.startsWith("org.assertj.")
        || OUTSIDE_OWNERS.contains(owner);
  }

  public static ArchCondition<JavaClass> wireOneComponentAtMost() {
    return new ArchCondition<>("construct one Spring component at most") {
      @Override
      public void check(JavaClass builder, ConditionEvents events) {
        long components =
            builder.getConstructorCallsFromSelf().stream()
                .map(JavaAccess::getTargetOwner)
                .filter(type -> type.isMetaAnnotatedWith(COMPONENT))
                .distinct()
                .count();
        if (components > ONE_COMPONENT) {
          events.add(SimpleConditionEvent.violated(builder, builder.getName()));
        }
      }
    };
  }
}
