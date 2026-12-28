package technical.maintainability.modularity;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import com.tngtech.archunit.core.domain.JavaClass;
import dev.jagt.orchestrator.MainClasses;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.startup.config.BadValue;
import dev.jagt.orchestrator.startup.config.ConfigSchema;
import dev.jagt.orchestrator.startup.config.ConfigSchemas;
import fitness.core.Fitness;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

public final class ConfigEnumStrictFitness implements Fitness {

  private static final String ROOT = "orchestrator";
  private static final String ELEMENT = "[0]";
  private static final String ANY_NAME = "any";

  @Override
  public Measurement measure(FitnessFunction function, Project project) {
    Map<List<String>, Type> roots = new LinkedHashMap<>();
    roots.put(List.of(), ConfigFile.class);
    MainClasses.CODE.stream()
        .filter(type -> type.isAnnotatedWith(ConfigurationProperties.class))
        .map(JavaClass::reflect)
        .forEach(type -> roots.put(below(type), type));
    return Measurement.of(unrefused(ConfigSchemas.ofClasspath(), roots));
  }

  static List<String> unrefused(ConfigSchema schema, Map<List<String>, Type> roots) {
    List<List<String>> keys = new ArrayList<>();
    roots.forEach((path, type) -> collect(path, type, new HashSet<>(), keys));
    return keys.stream()
        .filter(key -> refusals(schema, key).stream().noneMatch(path(key)::equals))
        .map(ConfigEnumStrictFitness::path)
        .distinct()
        .toList();
  }

  private static List<String> refusals(ConfigSchema schema, List<String> key) {
    Object section = "";
    for (String segment : key.reversed()) {
      section = ELEMENT.equals(segment) ? List.of(section) : Map.of(segment, section);
    }
    return schema.badValues(section).stream().map(BadValue::path).toList();
  }

  private static String path(List<String> key) {
    StringBuilder path = new StringBuilder(ROOT);
    key.forEach(segment -> path.append(ELEMENT.equals(segment) ? "" : ".").append(segment));
    return path.toString();
  }

  private static void collect(
      List<String> path, Type type, Set<Class<?>> open, List<List<String>> keys) {
    Class<?> raw = raw(type);
    if (raw.isEnum()) {
      keys.add(path);
    } else if (Collection.class.isAssignableFrom(raw)) {
      collect(joined(path, ELEMENT), argument(type, 0), open, keys);
    } else if (Map.class.isAssignableFrom(raw)) {
      collect(joined(path, ANY_NAME), argument(type, 1), open, keys);
    } else if (raw.isRecord() && open.add(raw)) {
      for (RecordComponent component : raw.getRecordComponents()) {
        collect(componentPath(path, component), component.getGenericType(), open, keys);
      }
      open.remove(raw);
    }
  }

  private static List<String> componentPath(List<String> path, RecordComponent component) {
    if (component.getAccessor().isAnnotationPresent(JsonUnwrapped.class)) {
      return path;
    }
    JsonProperty named = component.getAccessor().getAnnotation(JsonProperty.class);
    return joined(
        path, named == null || named.value().isEmpty() ? component.getName() : named.value());
  }

  private static List<String> joined(List<String> path, String segment) {
    List<String> longer = new ArrayList<>(path);
    longer.add(segment);
    return longer;
  }

  private static List<String> below(Class<?> type) {
    String prefix = type.getAnnotation(ConfigurationProperties.class).prefix();
    return Arrays.stream(prefix.split("\\."))
        .skip(1)
        .map(kebab ->
            StringUtils.uncapitalize(
                Arrays.stream(kebab.split("-"))
                    .map(StringUtils::capitalize)
                    .reduce("", String::concat)))
        .toList();
  }

  private static Class<?> raw(Type type) {
    if (type instanceof ParameterizedType generic
        && generic.getRawType() instanceof Class<?> rawClass) {
      return rawClass;
    }
    return type instanceof Class<?> plain ? plain : Object.class;
  }

  private static Type argument(Type type, int index) {
    return type instanceof ParameterizedType generic
        ? generic.getActualTypeArguments()[index]
        : Object.class;
  }
}
