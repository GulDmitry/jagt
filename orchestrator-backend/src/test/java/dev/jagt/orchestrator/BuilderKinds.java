package dev.jagt.orchestrator;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.util.Set;
import java.util.stream.Stream;

public final class BuilderKinds {

  private static final String SUITE_GUARD = "org.junit.platform.launcher.LauncherSessionListener";

  private static final Set<String> LANGUAGE_ROOTS =
      Set.of(Object.class.getName(), Record.class.getName());

  private BuilderKinds() {}

  public static ArchCondition<JavaClass> beTestBuilderFakeOrScanner() {
    return new ArchCondition<>(
        "be a test, a Test<Thing>Builder record, a fake, a scanner, a model or arbitraries") {
      @Override
      public void check(JavaClass type, ConditionEvents events) {
        if (!isTestBuilderFakeOrScanner(type)) {
          events.add(SimpleConditionEvent.violated(type, type.getName()));
        }
      }
    };
  }

  private static boolean isTestBuilderFakeOrScanner(JavaClass type) {
    return hasKindSuffix(type.getSimpleName())
        || isBuilderRecord(type)
        || isFakeOfMainType(type)
        || isSuiteGuardOrRootTestSet(type);
  }

  private static boolean hasKindSuffix(String name) {
    return name.endsWith("Test")
        || name.endsWith("Properties")
        || name.endsWith("Model")
        || name.endsWith("Arbitraries");
  }

  private static boolean isBuilderRecord(JavaClass type) {
    return type.getSimpleName().startsWith("Test")
        && type.getSimpleName().endsWith("Builder")
        && type.isRecord();
  }

  private static boolean isFakeOfMainType(JavaClass type) {
    return type.getSimpleName().startsWith("Fake") && extendsMainType(type);
  }

  private static boolean isSuiteGuardOrRootTestSet(JavaClass type) {
    return type.getAllRawInterfaces().stream()
            .anyMatch(parent -> SUITE_GUARD.equals(parent.getName()))
        || SuiteKinds.location(type).contains(SuiteKinds.ROOT_TEST_SET);
  }

  private static boolean extendsMainType(JavaClass type) {
    return Stream.concat(type.getAllRawSuperclasses().stream(), type.getAllRawInterfaces().stream())
        .filter(parent -> !LANGUAGE_ROOTS.contains(parent.getName()))
        .anyMatch(parent ->
            SuiteKinds.location(parent).contains(SuiteKinds.CLASSES + "main/")
                || !parent.getPackageName().startsWith("dev.jagt"));
  }

  public static DescribedPredicate<JavaClass> testBuilders() {
    return DescribedPredicate.describe(
        "Test<Thing>Builders",
        type ->
            type.getSimpleName().startsWith("Test") && type.getSimpleName().endsWith("Builder"));
  }
}
