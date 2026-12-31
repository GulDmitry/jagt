package fitness.archunit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import fitness.core.FitnessConfigException;
import fitness.core.FitnessFunction;
import fitness.core.Project;
import fitness.core.Reason;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ArchUnitEngineContractTest {

  private final ArchUnitEngine engine = new ArchUnitEngine();
  private final Project project =
      new Project(Path.of("."), "fitness", List.of("all"), Map.of(), Map.of());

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
  void failsTheLoadForOneSetNoSourceRootHas() {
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
              assertThat(e.reason()).isEqualTo(Reason.BAD_EXCEPT);
              assertThat(e.key())
                  .contains("technical.maintainability.testability.r.except", "GoneClass");
            });
  }

  @Test
  void loadsAnExceptNamingAnExistingClassAndAnExistingPackage() {
    FitnessFunction function =
        new TestFitnessFunctionBuilder().select("except", "WidelyBuilt,archunit..").build();

    assertThatCode(() -> engine.validate(function, project)).doesNotThrowAnyException();
  }
}
