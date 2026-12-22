package dev.jagt.orchestrator;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;

public final class SuiteKinds {

  static final String CLASSES = "/build/classes/java/";
  static final String EVAL_SUPPORT = CLASSES + "evalSupport/";
  static final String ROOT_TEST_SET = "orchestrator-backend/build/classes/java/test/";

  private SuiteKinds() {}

  public static DescribedPredicate<JavaClass> declaredInTestClass() {
    return DescribedPredicate.describe(
        "a test class", type -> outermost(type).getSimpleName().endsWith("Test"));
  }

  static JavaClass outermost(JavaClass type) {
    return type.getEnclosingClass().map(SuiteKinds::outermost).orElse(type);
  }

  public static DescribedPredicate<JavaClass> areTopLevelInTestSet() {
    return DescribedPredicate.describe(
        "top-level in a test source set",
        type ->
            type.isTopLevelClass()
                && !"package-info".equals(type.getSimpleName())
                && !location(type).contains(CLASSES + "main/")
                && !location(type).contains(EVAL_SUPPORT));
  }

  static String location(JavaClass type) {
    return type.getSource().map(source -> source.getUri().toString()).orElse("");
  }

  public static DescribedPredicate<JavaClass> moduleUnitTests() {
    return DescribedPredicate.describe(
        "unit tests of a module",
        type ->
            type.isTopLevelClass()
                && type.getSimpleName().endsWith("Test")
                && location(type).contains(CLASSES + "test/")
                && !location(type).contains(ROOT_TEST_SET));
  }

  public static ArchCondition<JavaClass> beNamedAfterMainClassOfItsPackage() {
    return new ArchCondition<>("be named after a main class of its package") {
      @Override
      public void check(JavaClass test, ConditionEvents events) {
        String tested = test.getSimpleName().replaceFirst("Test$", "");
        boolean named =
            SourceRoots.ALL.stream()
                .filter(JavaClass::isTopLevelClass)
                .filter(type -> !location(type).contains(CLASSES + "test/"))
                .filter(type -> type.getPackageName().equals(test.getPackageName()))
                .anyMatch(type -> tested.startsWith(type.getSimpleName()));
        if (!named) {
          events.add(SimpleConditionEvent.violated(test, test.getName()));
        }
      }
    };
  }
}
