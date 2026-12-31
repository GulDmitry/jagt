package fitness.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import fitness.core.Project.Context;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ProjectContextTest {

  @ParameterizedTest
  @ValueSource(strings = {"core", "supporting", "generic", "layer", "family", "kernel"})
  void acceptsEachOfTheSixKinds(String kind) {
    Context context = new Context(kind, List.of("a.b"), List.of("c"));

    assertThat(context.kind()).isEqualTo(kind);
  }

  @Test
  void refusesKindOutsideTheSix() {
    assertThatThrownBy(() -> new Context("shared", List.of(), List.of()))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void refusesBlankPackagePattern() {
    assertThatThrownBy(() -> new Context("core", List.of(" "), List.of()))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void refusesBlankCapability() {
    assertThatThrownBy(() -> new Context("core", List.of("a"), List.of("")))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void keepsItsListsWhenTheCallersListsChange() {
    List<String> packages = new ArrayList<>(List.of("a.b"));
    List<String> capabilities = new ArrayList<>(List.of("c"));
    Context context = new Context("core", packages, capabilities);

    packages.add("x");
    capabilities.add("y");

    assertThat(context.packages()).containsExactly("a.b");
    assertThat(context.capabilities()).containsExactly("c");
  }
}
