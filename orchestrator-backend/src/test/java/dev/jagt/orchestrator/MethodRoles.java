package dev.jagt.orchestrator;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class MethodRoles {

  private static final String TESTABLE = "org.junit.platform.commons.annotation.Testable";
  private static final String METHOD_SOURCE = "org.junit.jupiter.params.provider.MethodSource";
  private static final Set<String> FRAMEWORK_CALLED =
      Set.of(
          "org.junit.jupiter.api.BeforeEach",
          "org.junit.jupiter.api.AfterEach",
          "org.junit.jupiter.api.BeforeAll",
          "org.junit.jupiter.api.AfterAll",
          "org.springframework.context.annotation.Bean",
          "org.springframework.test.context.DynamicPropertySource");

  private MethodRoles() {}

  public static ArchCondition<JavaMethod> beTestSetupOrArguments() {
    return new ArchCondition<>("be a test, its setup or its arguments") {
      @Override
      public void check(JavaMethod method, ConditionEvents events) {
        if (!isTestSetupOrArguments(method)) {
          events.add(SimpleConditionEvent.violated(method, method.getFullName()));
        }
      }
    };
  }

  private static boolean isTestSetupOrArguments(JavaMethod method) {
    return isSyntheticOrTestable(method)
        || MainMembers.overrides(method)
        || isContractSeam(method)
        || argumentsOf(SuiteKinds.outermost(method.getOwner())).contains(method.getName());
  }

  private static boolean isFrameworkCalled(JavaMethod method) {
    return method.getAnnotations().stream()
        .anyMatch(a -> FRAMEWORK_CALLED.contains(a.getRawType().getName()));
  }

  private static boolean isContractSeam(JavaMethod method) {
    return method.getModifiers().contains(JavaModifier.ABSTRACT)
        && method.getOwner().getSimpleName().endsWith("ContractTest");
  }

  private static boolean isSyntheticOrTestable(JavaMethod method) {
    return method.getModifiers().contains(JavaModifier.SYNTHETIC)
        || method.isMetaAnnotatedWith(TESTABLE)
        || isFrameworkCalled(method);
  }

  private static Set<String> argumentsOf(JavaClass testClass) {
    return SourceRoots.ALL.stream()
        .filter(type -> SuiteKinds.outermost(type).equals(testClass))
        .flatMap(type -> type.getMethods().stream())
        .flatMap(MethodRoles::sourcesNamedBy)
        .collect(Collectors.toSet());
  }

  private static Stream<String> sourcesNamedBy(JavaMethod test) {
    return test.tryGetAnnotationOfType(METHOD_SOURCE)
        .map(source -> (String[]) source.get("value").orElse(new String[0]))
        .map(names -> Arrays.stream(names).map(name -> name.isEmpty() ? test.getName() : name))
        .map(stream -> stream.map(name -> name.substring(name.indexOf('#') + 1)))
        .orElseGet(Stream::empty);
  }
}
