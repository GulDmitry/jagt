package dev.jagt.orchestrator.startup.config;

import dev.jagt.orchestrator.config.review.ArbiterConfig;
import dev.jagt.orchestrator.config.source.keys.RetiredKeys;
import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.service.ConfigFile;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ListableBeanFactory;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * The keys {@code jagt.yml} may write under {@code orchestrator}: {@link ConfigFile} and every
 * {@code @ConfigurationProperties} record at its prefix.
 */
@Component
@RequiredArgsConstructor
public class ConfigSchema {

  private static final String ROOT = "orchestrator";

  private final ListableBeanFactory beans;

  /**
   * Each key {@code section} writes that no record reads, a written null and a retired key
   * excepted: a retired key has its own reason.
   */
  public List<UnknownKey> unknown(@Nullable Object section) {
    return walked(section).unknown().stream().filter(key -> !retired(key.path())).toList();
  }

  /**
   * Each value an enum key holds that names none of its constants, an empty or null one included: a
   * binder reads a blank enum as unset and runs the default in silence.
   */
  public List<BadValue> badValues(@Nullable Object section) {
    return List.copyOf(walked(section).bad());
  }

  private Found walked(@Nullable Object section) {
    Found found = new Found(new ArrayList<>(), new ArrayList<>());
    walk(ROOT, section, shape(), found);
    return found;
  }

  private static boolean retired(String path) {
    return RetiredKeys.reasons().containsKey(path.substring(ROOT.length() + 1));
  }

  private static void walk(String path, @Nullable Object written, KeyShape shape, Found found) {
    if (written instanceof Map<?, ?> keys) {
      keys.forEach((name, value) -> walkKey(path, String.valueOf(name), value, shape, found));
    } else if (written instanceof List<?> items) {
      for (int index = 0; index < items.size(); index++) {
        walk(path + "[" + index + "]", items.get(index), shape.element(), found);
      }
    } else {
      shape
          .enumType()
          .flatMap(type -> BadValue.of(path, written, type))
          .ifPresent(found.bad()::add);
    }
  }

  private static void walkKey(
      String path, String key, @Nullable Object value, KeyShape shape, Found found) {
    Optional<KeyShape> below = shape.child(key);
    if (below.isPresent()) {
      walk(path + "." + key, value, below.get(), found);
    } else if (value != null) {
      String nearest =
          NearestKey.among(key, shape.names()).map(near -> path + "." + near).orElse(null);
      found.unknown().add(new UnknownKey(path + "." + key, nearest));
    }
  }

  private KeyShape shape() {
    KeyShape shape =
        KeyShape.of(ConfigFile.class).mountedAt(List.of("roles", Arbiter.ID), ArbiterConfig.class);
    for (String bean : beans.getBeanNamesForAnnotation(ConfigurationProperties.class)) {
      ConfigurationProperties bound =
          beans.findAnnotationOnBean(bean, ConfigurationProperties.class);
      Type type = beans.getType(bean);
      if (bound != null && type != null) {
        shape = shape.mountedAt(below(bound.prefix()), type);
      }
    }
    return shape;
  }

  private static List<String> below(String prefix) {
    return Arrays.stream(prefix.split("\\.")).skip(1).map(ConfigSchema::camelCase).toList();
  }

  private static String camelCase(String kebab) {
    String[] words = kebab.split("-", -1);
    StringBuilder camel = new StringBuilder(words[0]);
    for (int index = 1; index < words.length; index++) {
      camel.append(StringUtils.capitalize(words[index]));
    }
    return camel.toString();
  }

  private record Found(List<UnknownKey> unknown, List<BadValue> bad) {}
}
