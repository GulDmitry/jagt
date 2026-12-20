package dev.jagt.orchestrator;

import com.tngtech.archunit.core.domain.JavaClass;
import java.lang.reflect.Method;
import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

public final class RecordWithers {

  private static final List<Class<?>> RECORDS =
      SourceRoots.ALL.stream()
          .filter(JavaClass::isRecord)
          .<Class<?>>map(RecordWithers::load)
          .toList();

  private RecordWithers() {}

  private static Class<?> load(JavaClass type) {
    try {
      return Class.forName(type.getName(), false, SourceRoots.LOADER);
    } catch (ClassNotFoundException e) {
      throw new IllegalStateException("cannot load " + type, e);
    }
  }

  public static Stream<Wither> all() {
    return RECORDS.stream()
        .flatMap(type ->
            Arrays.stream(type.getRecordComponents())
                .flatMap(component ->
                    witherOf(type, component).stream()
                        .map(method -> new Wither(type, component, method))));
  }

  private static Optional<Method> witherOf(Class<?> type, RecordComponent component) {
    String name =
        "with"
            + Character.toUpperCase(component.getName().charAt(0))
            + component.getName().substring(1);
    try {
      Method method = type.getMethod(name, component.getType());
      return method.getReturnType() == type ? Optional.of(method) : Optional.empty();
    } catch (NoSuchMethodException _) {
      return Optional.empty();
    }
  }

  public static String defect(Wither wither) {
    String at = wither.type().getName() + "." + wither.method().getName();
    try {
      Object before = RecordSamples.build(wither.type(), 0);
      Object changed = RecordSamples.sample(wither.component().getGenericType(), 1);
      Object after = wither.method().invoke(before, changed);
      return Arrays.stream(wither.type().getRecordComponents())
          .filter(other ->
              !equal(
                  value(other, after),
                  other.getName().equals(wither.component().getName())
                      ? changed
                      : value(other, before)))
          .map(other -> at + " left " + other.getName() + " wrong")
          .findFirst()
          .orElse("");
    } catch (ReflectiveOperationException | IllegalArgumentException | IllegalStateException e) {
      return at + " could not be exercised: " + e;
    }
  }

  private static boolean equal(Object actual, Object expected) {
    return actual == null ? expected == null : actual.equals(expected);
  }

  private static Object value(RecordComponent component, Object of) {
    try {
      return component.getAccessor().invoke(of);
    } catch (ReflectiveOperationException e) {
      throw new IllegalStateException("cannot read " + component, e);
    }
  }

  public record Wither(Class<?> type, RecordComponent component, Method method) {}
}
