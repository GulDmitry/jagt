package dev.jagt.orchestrator.startup.config;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * The keys one level of {@code jagt.yml} may name, read off the record types that hold them. A type
 * that is neither a record nor a map accepts any key below it.
 */
record KeyShape(List<Type> types, Map<String, KeyShape> mounted) {

  static final KeyShape EMPTY = new KeyShape(List.of(), Map.of());

  static KeyShape of(Type type) {
    return EMPTY.mountedAt(List.of(), type);
  }

  KeyShape mountedAt(List<String> path, Type type) {
    if (path.isEmpty()) {
      List<Type> joined = new ArrayList<>(types);
      joined.add(type);
      return new KeyShape(joined, mounted);
    }
    KeyShape below =
        mounted.getOrDefault(path.getFirst(), EMPTY).mountedAt(path.subList(1, path.size()), type);
    Map<String, KeyShape> copy = new LinkedHashMap<>(mounted);
    copy.put(path.getFirst(), below);
    return new KeyShape(types, copy);
  }

  Set<String> names() {
    Set<String> names = new TreeSet<>(mounted.keySet());
    types.forEach(type -> names.addAll(fields(type).keySet()));
    return names;
  }

  Optional<KeyShape> child(String key) {
    KeyShape named = mounted.get(key);
    KeyShape found = EMPTY;
    for (Type type : types) {
      Type field = fields(type).get(key);
      if (field != null) {
        found = found.mountedAt(List.of(), field);
      }
    }
    if (named != null) {
      return Optional.of(merged(found, named));
    }
    if (!found.types.isEmpty()) {
      return Optional.of(found);
    }
    return types.stream().flatMap(type -> anyKey(type).stream()).findFirst();
  }

  /** The enum a value here names, where a record types this key as one. */
  Optional<Class<?>> enumType() {
    return types.stream().<Class<?>>map(KeyShape::raw).filter(Class::isEnum).findFirst();
  }

  KeyShape element() {
    for (Type type : types) {
      Class<?> raw = raw(type);
      if (Collection.class.isAssignableFrom(raw)) {
        return of(argument(type, 0));
      }
    }
    return of(Object.class);
  }

  private static KeyShape merged(KeyShape first, KeyShape second) {
    List<Type> joined = new ArrayList<>(first.types);
    joined.addAll(second.types);
    Map<String, KeyShape> copy = new LinkedHashMap<>(first.mounted);
    second.mounted.forEach((name, shape) -> copy.merge(name, shape, KeyShape::merged));
    return new KeyShape(joined, copy);
  }

  private static Optional<KeyShape> anyKey(Type type) {
    Class<?> raw = raw(type);
    if (Map.class.isAssignableFrom(raw)) {
      return Optional.of(of(argument(type, 1)));
    }
    return raw.isRecord() ? Optional.empty() : Optional.of(of(Object.class));
  }

  private static Map<String, Type> fields(Type type) {
    Class<?> raw = raw(type);
    Map<String, Type> fields = new LinkedHashMap<>();
    if (!raw.isRecord()) {
      return fields;
    }
    for (RecordComponent component : raw.getRecordComponents()) {
      if (component.getAccessor().isAnnotationPresent(JsonUnwrapped.class)) {
        fields.putAll(fields(component.getGenericType()));
        continue;
      }
      JsonProperty named = component.getAccessor().getAnnotation(JsonProperty.class);
      fields.put(
          named == null || named.value().isEmpty() ? component.getName() : named.value(),
          component.getGenericType());
    }
    return fields;
  }

  private static Class<?> raw(Type type) {
    if (type instanceof Class<?> plain) {
      return plain;
    }
    return type instanceof ParameterizedType generic && generic.getRawType() instanceof Class<?> raw
        ? raw
        : Object.class;
  }

  private static Type argument(Type type, int index) {
    return type instanceof ParameterizedType generic
        ? generic.getActualTypeArguments()[index]
        : Object.class;
  }
}
