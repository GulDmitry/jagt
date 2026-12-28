package fitness.core.load;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import fitness.core.FakeEngine;
import fitness.core.FitnessConfigException;
import fitness.core.FitnessFunction;
import fitness.core.Reason;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class FitnessLoaderBaselineTest {

  private static final String ROW =
      "schema: 1\ntechnical: { maintainability: { modularity: { ports: { engine: fake, "
          + "governs: %s, %s: 3, baseline: true } } } }";

  private final FitnessLoader loader = new FitnessLoader(List.of(new FakeEngine()), List.of());

  @Test
  void aBaselinedRowHoldsTheKeysOfItsFile(@TempDir Path directory) throws IOException {
    Files.createDirectories(directory.resolve("fitness-baselines"));
    Files.writeString(directory.resolve("fitness-baselines/ports.txt"), "a.One\nb.Two\n");

    FitnessFunction function =
        loader.parse(ROW.formatted("count", "max"), directory).functions().getFirst();

    assertThat(function.baseline()).contains(Set.of("a.One", "b.Two"));
  }

  @Test
  void aRowWithoutTheBaselineKeyHoldsNone(@TempDir Path directory) {
    String yaml = ROW.formatted("count", "max").replace(", baseline: true", "");

    FitnessFunction function = loader.parse(yaml, directory).functions().getFirst();

    assertThat(function.baseline()).isEmpty();
  }

  @Test
  void aRowAskingForNoBaselineReadsNoFile(@TempDir Path directory) {
    String yaml = ROW.formatted("count", "max").replace("baseline: true", "baseline: false");

    FitnessFunction function = loader.parse(yaml, directory).functions().getFirst();

    assertThat(function.baseline()).isEmpty();
  }

  @Test
  void aBaselinedRowWithNoFileFailsTheLoad(@TempDir Path directory) {
    assertThatThrownBy(() -> loader.parse(ROW.formatted("count", "max"), directory))
        .isInstanceOfSatisfying(
            FitnessConfigException.class,
            thrown -> assertThat(thrown.reason()).isEqualTo(Reason.UNREADABLE));
  }

  @ParameterizedTest
  @CsvSource({"a.One\\na.One\\n", "a.One\\n\\nb.Two\\n"})
  void aRepeatedOrBlankLineFailsTheLoad(String text, @TempDir Path directory) throws IOException {
    Files.createDirectories(directory.resolve("fitness-baselines"));
    Files.writeString(directory.resolve("fitness-baselines/ports.txt"), text.replace("\\n", "\n"));

    assertThatThrownBy(() -> loader.parse(ROW.formatted("count", "max"), directory))
        .isInstanceOfSatisfying(
            FitnessConfigException.class,
            thrown -> assertThat(thrown.reason()).isEqualTo(Reason.BAD_BASELINE));
  }

  @ParameterizedTest
  @CsvSource({"size, max", "count, min"})
  void aBaselineOnRowsThatAreNotCountedMaxFailsTheLoad(
      String governs, String direction, @TempDir Path directory) {
    assertThatThrownBy(() -> loader.parse(ROW.formatted(governs, direction), directory))
        .isInstanceOfSatisfying(
            FitnessConfigException.class,
            thrown -> assertThat(thrown.reason()).isEqualTo(Reason.BAD_BASELINE));
  }

  @Test
  void aBaselineOnRowsMeasuredByBuildToolsFailsTheLoad(@TempDir Path directory) {
    String yaml = ROW.formatted("count", "max").replace("engine: fake", "engine: tool");

    assertThatThrownBy(() -> loader.parse(yaml, directory))
        .isInstanceOfSatisfying(
            FitnessConfigException.class,
            thrown -> assertThat(thrown.reason()).isEqualTo(Reason.BAD_BASELINE));
  }
}
