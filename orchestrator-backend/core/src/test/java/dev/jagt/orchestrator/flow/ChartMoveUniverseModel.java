package dev.jagt.orchestrator.flow;

import java.lang.reflect.Constructor;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

final class ChartMoveUniverseModel {

  private static final int PRODUCT_LIMIT = 120;

  private static final Map<Class<?>, List<Object>> SCALARS =
      Map.ofEntries(
          Map.entry(boolean.class, List.<Object>of(false, true)),
          Map.entry(Boolean.class, List.<Object>of(false, true)),
          Map.entry(long.class, List.<Object>of(1L)),
          Map.entry(Long.class, List.<Object>of(1L)),
          Map.entry(int.class, List.<Object>of(1, 2)),
          Map.entry(Integer.class, List.<Object>of(1, 2)),
          Map.entry(double.class, List.<Object>of(1.0)),
          Map.entry(Double.class, List.<Object>of(1.0)),
          Map.entry(Map.class, List.<Object>of(Map.of())),
          Map.entry(List.class, List.<Object>of(List.of())),
          Map.entry(Set.class, List.<Object>of(Set.of())));

  private final List<String> roles;
  private final List<String> steps;

  ChartMoveUniverseModel(List<String> roles, List<String> steps) {
    this.roles = roles;
    this.steps = steps;
  }

  List<TaskMove> moves() {
    return leaves(TaskMove.class).stream()
        .flatMap(leaf -> candidates(leaf, false, "").stream())
        .map(TaskMove.class::cast)
        .distinct()
        .toList();
  }

  static Set<Class<?>> leaves(Class<?> type) {
    if (!type.isSealed()) {
      return Set.of(type);
    }
    return Arrays.stream(type.getPermittedSubclasses())
        .flatMap(permitted -> leaves(permitted).stream())
        .collect(Collectors.toSet());
  }

  private List<Object> candidates(Class<?> type, boolean nullable, String name) {
    List<Object> values = new ArrayList<>();
    if (nullable) {
      values.add(null);
    }
    values.addAll(nonNull(type, name));
    return values;
  }

  private List<Object> nonNull(Class<?> type, String name) {
    if (type == String.class) {
      return new ArrayList<>(strings(name));
    }
    if (type.isEnum()) {
      return Arrays.asList((Object[]) type.getEnumConstants());
    }
    if (type.isSealed()) {
      return Arrays.stream(type.getPermittedSubclasses())
          .flatMap(permitted -> candidates(permitted, false, name).stream())
          .toList();
    }
    if (type.isRecord()) {
      return records(type);
    }
    return SCALARS.getOrDefault(type, List.of());
  }

  private List<String> strings(String name) {
    return switch (name) {
      case "role" -> roles;
      case "step" -> steps;
      case "digest" -> List.of("x", "");
      case null, default -> List.of("x");
    };
  }

  private List<Object> records(Class<?> type) {
    RecordComponent[] components = type.getRecordComponents();
    List<List<Object>> values = new ArrayList<>();
    for (RecordComponent component : components) {
      values.add(
          candidates(
              component.getType(),
              component.getAnnotatedType().isAnnotationPresent(Nullable.class),
              component.getName()));
    }
    if (values.stream().anyMatch(List::isEmpty)) {
      return List.of();
    }
    Class<?>[] types =
        Arrays.stream(components).map(RecordComponent::getType).toArray(Class<?>[]::new);
    return rows(values).stream()
        .flatMap(row -> construct(type, types, row).stream())
        .distinct()
        .toList();
  }

  private static List<@Nullable Object[]> rows(List<List<Object>> values) {
    long product = values.stream().mapToLong(List::size).reduce(1, (a, b) -> a * b);
    List<@Nullable Object[]> rows = new ArrayList<>();
    if (product <= PRODUCT_LIMIT) {
      rows.add(new Object[0]);
      for (List<Object> column : values) {
        rows = widened(rows, column);
      }
      return rows;
    }
    @Nullable Object[] base = values.stream().map(ChartMoveUniverseModel::preferred).toArray();
    rows.add(base);
    for (int at = 0; at < base.length; at++) {
      for (Object value : values.get(at)) {
        @Nullable Object[] varied = base.clone();
        varied[at] = value;
        rows.add(varied);
      }
    }
    return rows;
  }

  private static List<@Nullable Object[]> widened(
      List<@Nullable Object[]> rows, List<Object> column) {
    return rows.stream()
        .flatMap(row ->
            column.stream()
                .<@Nullable Object[]>map(value -> {
                  @Nullable Object[] longer = Arrays.copyOf(row, row.length + 1);
                  longer[row.length] = value;
                  return longer;
                }))
        .toList();
  }

  private static @Nullable Object preferred(List<Object> values) {
    return values.stream().filter(Objects::nonNull).findFirst().orElse(null);
  }

  private static Optional<Object> construct(
      Class<?> type, Class<?>[] types, @Nullable Object... row) {
    try {
      Constructor<?> constructor = type.getDeclaredConstructor(types);
      return Optional.of(constructor.newInstance(row));
    } catch (ReflectiveOperationException _) {
      return Optional.empty();
    }
  }
}
