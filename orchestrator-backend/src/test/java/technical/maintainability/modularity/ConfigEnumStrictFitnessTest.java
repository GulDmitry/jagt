package technical.maintainability.modularity;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.config.LocalModelProperties;
import dev.jagt.orchestrator.startup.config.ConfigSchemas;
import java.lang.reflect.Type;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ConfigEnumStrictFitnessTest {

  @Test
  @Tag("scenario:config-keys/an-enum-key-the-check-cannot-reach")
  void countsEnumKeyOfRecordMountedWhereTheSchemaDoesNotWalk() {
    Map<List<String>, Type> roots = Map.of(List.of("elsewhere"), LocalModelProperties.class);

    assertThat(ConfigEnumStrictFitness.unrefused(ConfigSchemas.ofClasspath(), roots))
        .containsExactly("orchestrator.elsewhere.kinds[0]");
  }

  @Test
  void countsNoEnumKeyTheSchemaRefusesWrittenEmpty() {
    Map<List<String>, Type> roots =
        Map.of(List.of("assistant", "local"), LocalModelProperties.class);

    assertThat(ConfigEnumStrictFitness.unrefused(ConfigSchemas.ofClasspath(), roots)).isEmpty();
  }
}
