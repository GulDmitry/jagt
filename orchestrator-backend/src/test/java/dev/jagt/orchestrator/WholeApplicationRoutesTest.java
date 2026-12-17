package dev.jagt.orchestrator;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.ApplicationContext;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.yaml.snakeyaml.Yaml;

class WholeApplicationRoutesTest extends WholeApplication {

  private final RequestMappingHandlerMapping mappings;

  @Autowired
  WholeApplicationRoutesTest(
      ApplicationContext context,
      @Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping mappings) {
    super(context);
    this.mappings = mappings;
  }

  @Test
  void everyApiRouteTheBackendMapsIsInTheContract() throws IOException {
    Map<String, Object> documented =
        new Yaml().load(Files.readString(Path.of("../contracts/openapi.yaml")));
    Map<?, ?> paths = (Map<?, ?>) Objects.requireNonNull(documented.get("paths"));
    Set<String> contract =
        paths.entrySet().stream()
            .flatMap(path ->
                Stream.of("get", "post", "put", "delete", "patch")
                    .filter(((Map<?, ?>) path.getValue())::containsKey)
                    .map(method ->
                        (method.toUpperCase(Locale.ROOT) + " " + path.getKey())
                            .replaceAll("\\{[^}]+}", "{}")))
            .collect(Collectors.toSet());

    List<String> missing =
        mappings.getHandlerMethods().keySet().stream()
            .flatMap(info ->
                Objects.requireNonNull(info.getPathPatternsCondition()).getPatternValues().stream()
                    .filter(pattern -> pattern.startsWith("/api/"))
                    .filter(pattern -> !pattern.startsWith("/api/agent/"))
                    .flatMap(pattern ->
                        info.getMethodsCondition().getMethods().stream()
                            .map(method ->
                                (method.name() + " " + pattern).replaceAll("\\{[^}]+}", "{}"))))
            .filter(route -> !contract.contains(route))
            .sorted()
            .toList();

    assertThat(missing).as("routes missing from contracts/openapi.yaml").isEmpty();
  }

  @Test
  void everyApiRouteNamesItsHttpMethod() {
    List<String> methodless =
        mappings.getHandlerMethods().keySet().stream()
            .filter(info -> info.getMethodsCondition().isEmpty())
            .flatMap(info ->
                Objects.requireNonNull(info.getPathPatternsCondition()).getPatternValues().stream())
            .filter(pattern -> pattern.startsWith("/api/"))
            .filter(pattern -> !pattern.startsWith("/api/agent/"))
            .toList();

    assertThat(methodless).as("routes the contract cannot list by method").isEmpty();
  }
}
