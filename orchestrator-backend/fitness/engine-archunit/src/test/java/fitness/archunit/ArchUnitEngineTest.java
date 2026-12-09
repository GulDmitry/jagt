package fitness.archunit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import fitness.core.Direction;
import fitness.core.FitnessConfigException;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;
import fitness.core.Reason;
import fitness.core.Threshold;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ArchUnitEngineTest {

  private final ArchUnitEngine engine = new ArchUnitEngine();
  private final Project project = new Project(Path.of("."), "fitness", List.of("all"), Map.of());

  @Test
  void countsOnlyTheRealInterfacesWhenAPackageHoldsAPackageInfo() {
    FitnessFunction function =
        new FitnessFunction(
            "r",
            "s",
            "archunit",
            "count",
            new Threshold(Direction.MAX, 0),
            Map.of("kind", "class", "set", "test", "interface", true, "package", "archunit.port.."),
            null,
            Map.of());

    Measurement found = engine.measure(function, project);

    assertThat(found.items())
        .containsExactlyInAnyOrder(
            "fitness.archunit.port.FlaggedPort", "fitness.archunit.port.inner.FlaggedInnerPort");
  }

  @Test
  void listsTheInterfacesOfAPackageAndItsSubpackages() {
    FitnessFunction function =
        new FitnessFunction(
            "r",
            "s",
            "archunit",
            "count",
            new Threshold(Direction.MAX, 0),
            Map.of("kind", "class", "set", "test", "interface", true, "package", "archunit.."),
            null,
            Map.of());

    Measurement found = engine.measure(function, project);

    assertThat(found.items()).contains("fitness.archunit.Marked");
  }

  @Test
  void anEmptyBasePackageMeasuresEveryPackage() {
    FitnessFunction function =
        new TestFitnessFunctionBuilder()
            .select("package", "fitness.archunit..")
            .select("interface", true)
            .build();

    Measurement found =
        engine.measure(function, new Project(Path.of("."), "", List.of("all"), Map.of()));

    assertThat(found.items()).contains("fitness.archunit.Marked");
  }

  @Test
  void listsTheWidestConstructorOfAnnotatedAndMetaAnnotatedClassesOverTheLimit() {
    FitnessFunction function =
        new FitnessFunction(
            "r",
            "s",
            "archunit",
            "coupling",
            new Threshold(Direction.MAX, 0),
            Map.of(
                "kind", "class",
                "set", "test",
                "annotated","fitness.archunit.Marked",
                "measure", "constructor-parameters"),
            null,
            Map.of());

    Measurement found = engine.measure(function, project);

    assertThat(found.value()).isEqualTo(3);
    assertThat(found.items())
        .containsExactly("1 fitness.archunit.ViaStereotype", "3 fitness.archunit.WidelyBuilt");
  }

  @Test
  void listsTheClassesDeclaringMoreMethodsThanTheLimitCountingPrivateOnesNotLambdas() {
    FitnessFunction function =
        new FitnessFunction(
            "r",
            "s",
            "archunit",
            "size",
            new Threshold(Direction.MAX, 1),
            Map.of(
                "kind", "class",
                "set", "test",
                "package", "archunit.methods..",
                "measure", "declared-methods"),
            null,
            Map.of());

    Measurement found = engine.measure(function, project);

    assertThat(found.value()).isEqualTo(3);
    assertThat(found.items()).containsExactly("3 fitness.archunit.methods.ThreeMethods");
  }

  @Test
  void listsTheConcreteTypesAssignableToASupertypeButNotItself() {
    FitnessFunction function =
        new FitnessFunction(
            "r",
            "s",
            "archunit",
            "count",
            new Threshold(Direction.MAX, 0),
            Map.of("kind", "class", "interface", false, "assignableTo", "core.Engine"),
            null,
            Map.of());

    Measurement found = engine.measure(function, project);

    assertThat(found.items()).containsExactly("fitness.archunit.ArchUnitEngine");
  }

  @Test
  void listsAnInterfaceWhoseOnlyImplementerSharesItsPackage() {
    FitnessFunction function =
        new TestFitnessFunctionBuilder()
            .select("interface", true)
            .select("measure", "single-implementer")
            .build();

    Measurement found = engine.measure(function, project);

    assertThat(found.items()).containsExactly("fitness.archunit.Lone");
  }

  @Test
  void listsEveryBooleanParameterOfAStereotypedClassAndOfAPortInterface() {
    FitnessFunction function =
        new TestFitnessFunctionBuilder()
            .select("measure", "flag-arguments")
            .select("annotated", "fitness.archunit.Stereotype")
            .build();

    Measurement found = engine.measure(function, project);

    assertThat(found.items())
        .containsExactly(
            "fitness.archunit.Flagged#tell(1)",
            "fitness.archunit.Flagged#tell(2)",
            "fitness.archunit.port.FlaggedPort#launch(0)",
            "fitness.archunit.port.inner.FlaggedInnerPort#launch(0)");
  }

  @Test
  void listsEachSimpleNameTwoTopLevelClassesShareAcrossPackages() {
    FitnessFunction function =
        new TestFitnessFunctionBuilder().select("measure", "duplicate-simple-names").build();

    Measurement found = engine.measure(function, project);

    assertThat(found.items())
        .containsExactly("Twin: fitness.archunit.Twin, fitness.archunit.port.Twin");
  }

  @Test
  void isNamedArchunit() {
    assertThat(engine.name()).isEqualTo("archunit");
  }

  @Test
  void acceptsEachMeasureTheEngineImplements() {
    assertThat(engine.vocabulary().get("measure"))
        .containsExactlyInAnyOrder(
            "constructor-parameters",
            "module-isolation",
            "single-implementer",
            "flag-arguments",
            "static-helpers",
            "duplicate-simple-names",
            "declared-methods");
  }

  @Test
  void readsEverySelectorKeyItAcceptsValuesFor() {
    assertThat(engine.vocabulary())
        .containsOnlyKeys(
            "kind",
            "set",
            "interface",
            "static",
            "mutable",
            "assignableTo",
            "annotated",
            "calls",
            "without",
            "except",
            "measure",
            "package");
  }

  @Test
  void needsTheArchunitLibraryRecognisedByItsImporter() {
    FitnessFunction function = new TestFitnessFunctionBuilder().build();

    assertThat(engine.needs(function)).containsExactly("archunit");
    assertThat(engine.libraries())
        .containsExactly(
            Map.entry("archunit", "com.tngtech.archunit.core.importer.ClassFileImporter"));
  }

  @Test
  void failsTheLoadForASetNoSourceRootHas() {
    FitnessFunction function = new TestFitnessFunctionBuilder().select("set", "nowhere").build();

    assertThatThrownBy(() -> engine.validate(function, project))
        .isInstanceOf(FitnessConfigException.class);
  }

  @Test
  void failsTheLoadForAnExceptEntryNamingNoClass() {
    FitnessFunction function =
        new TestFitnessFunctionBuilder().select("except", "WidelyBuilt,GoneClass").build();

    assertThatThrownBy(() -> engine.validate(function, project))
        .isInstanceOfSatisfying(
            FitnessConfigException.class,
            e -> {
              assertThat(e.reason()).isEqualTo(Reason.UNKNOWN_EXCEPT_ENTRY);
              assertThat(e.key()).contains("technical.maintainability.testability.r.except", "GoneClass");
            });
  }

  @Test
  void loadsAnExceptNamingAnExistingClassAndAnExistingPackage() {
    FitnessFunction function =
        new TestFitnessFunctionBuilder().select("except", "WidelyBuilt,archunit..").build();

    assertThatCode(() -> engine.validate(function, project)).doesNotThrowAnyException();
  }

  @Test
  void listsAConcreteClassButNeitherAnAbstractOneNorAnInterface() {
    FitnessFunction function = new TestFitnessFunctionBuilder().select("interface", false).build();

    Measurement found = engine.measure(function, project);

    assertThat(found.items())
        .contains("fitness.archunit.WidelyBuilt")
        .doesNotContain("fitness.archunit.AbstractShape", "fitness.archunit.Marked");
  }

  @Test
  void listsAnAbstractClassAmongTheTypesOfAPackage() {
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
  void listsEveryPublicStaticMethodOfAStereotypedClass() {
    FitnessFunction function =
        new TestFitnessFunctionBuilder()
            .select("measure", "static-helpers")
            .select("annotated", "fitness.archunit.Stereotype")
            .build();

    Measurement found = engine.measure(function, project);

    assertThat(found.items()).containsExactly("fitness.archunit.Flagged.shout(java.lang.String)");
  }
}
