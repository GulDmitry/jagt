package fitness.archunit;

import static org.assertj.core.api.Assertions.assertThat;

import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ArchUnitEngineKindsTest {

  private final ArchUnitEngine engine = new ArchUnitEngine();
  private final Project project =
      new Project(Path.of("."), "fitness", List.of("all"), Map.of(), Map.of());

  @Test
  void listsOneConcreteClassButNeitherAnAbstractOneNorAnInterface() {
    FitnessFunction function = new TestFitnessFunctionBuilder().select("interface", false).build();

    Measurement found = engine.measure(function, project);

    assertThat(found.items())
        .contains("fitness.archunit.WidelyBuilt")
        .doesNotContain("fitness.archunit.AbstractShape", "fitness.archunit.Marked");
  }

  @Test
  void listsAnAbstractClassAmongTheTypesOfOnePackage() {
    FitnessFunction function = new TestFitnessFunctionBuilder().build();

    Measurement found = engine.measure(function, project);

    assertThat(found.items()).contains("fitness.archunit.AbstractShape");
  }

  @Test
  void leavesOutClassesWithoutTheAnnotationWhenOneIsNamed() {
    FitnessFunction function =
        new TestFitnessFunctionBuilder().select("annotated", "fitness.archunit.Marked").build();

    Measurement found = engine.measure(function, project);

    assertThat(found.items())
        .contains("fitness.archunit.ViaStereotype")
        .doesNotContain("fitness.archunit.Unstereotyped");
  }

  @Test
  void listsEveryPublicStaticMethodOfOneStereotypedClass() {
    FitnessFunction function =
        new TestFitnessFunctionBuilder()
            .select("measure", "static-helpers")
            .select("annotated", "fitness.archunit.Stereotype")
            .build();

    Measurement found = engine.measure(function, project);

    assertThat(found.items()).containsExactly("fitness.archunit.Flagged.shout(java.lang.String)");
  }
}
