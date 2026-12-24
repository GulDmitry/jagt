package dev.jagt.orchestrator.job.telemetry;

import dev.jagt.orchestrator.port.telemetry.TelemetryField;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Where jagt reports its tasks and which facts an event may hold; unset sends nothing and lists no
 * field. A field outside the closed set is refused when the properties bind, so the start stops.
 */
@ConfigurationProperties(prefix = "orchestrator.telemetry")
public record TelemetryProperties(String kind, List<String> fields) {

  public static final String FIELDS_KEY = "orchestrator.telemetry.fields";

  public TelemetryProperties {
    kind = kind == null || kind.isBlank() ? "none" : kind;
    fields = fields == null ? List.of() : List.copyOf(fields);
    List<String> unknown =
        fields.stream().filter(name -> TelemetryField.named(name).isEmpty()).toList();
    if (!unknown.isEmpty()) {
      throw new IllegalArgumentException(
          FIELDS_KEY
              + " lists "
              + unknown
              + ": it names "
              + TelemetryField.keys()
              + " alone. Fix the name or remove it.");
    }
  }

  public Set<TelemetryField> allowed() {
    return fields.stream()
        .map(TelemetryField::named)
        .flatMap(Optional::stream)
        .collect(Collectors.toUnmodifiableSet());
  }
}
