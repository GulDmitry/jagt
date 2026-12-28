package dev.jagt.orchestrator;

import dev.jagt.orchestrator.flow.ConfiguredReach;
import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.task.instruction.Delivery;
import dev.jagt.orchestrator.task.review.RoundKey;
import java.lang.invoke.MethodHandleProxies;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.IntFunction;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

public final class RecordSamples {

  private static final Map<Class<?>, IntFunction<Object>> SAMPLES =
      Map.ofEntries(
          Map.entry(String.class, variant -> "v" + variant),
          Map.entry(boolean.class, variant -> variant == 1),
          Map.entry(Boolean.class, variant -> variant == 1),
          Map.entry(int.class, variant -> variant + 1),
          Map.entry(Integer.class, variant -> variant + 1),
          Map.entry(long.class, variant -> variant + 1L),
          Map.entry(Long.class, variant -> variant + 1L),
          Map.entry(double.class, variant -> variant + 1.0),
          Map.entry(Double.class, variant -> variant + 1.0),
          Map.entry(Instant.class, variant -> Instant.ofEpochSecond(variant + 1L)),
          Map.entry(Duration.class, variant -> Duration.ofMinutes(variant + 1L)),
          Map.entry(LocalDate.class, variant -> LocalDate.of(2026, 1, variant + 1)),
          Map.entry(Path.class, variant -> Path.of("/v" + variant)),
          Map.entry(URI.class, variant -> URI.create("https://example.com/v" + variant)),
          Map.entry(OptionalLong.class, variant -> OptionalLong.of(variant + 1L)),
          Map.entry(OptionalInt.class, variant -> OptionalInt.of(variant + 1)),
          Map.entry(BooleanSupplier.class, variant -> (BooleanSupplier) () -> variant == 0),
          Map.entry(
              ConfiguredReach.class,
              variant -> (ConfiguredReach) _ -> Facts.Reach.defaults().withScenarios(variant == 1)),
          Map.entry(List.class, variant -> List.of("v" + variant)),
          Map.entry(Set.class, variant -> Set.of("v" + variant)),
          Map.entry(Delivery.class, variant -> new Delivery.Written(variant + 1L)),
          Map.entry(
              RoundKey.class, variant -> RoundKey.stored("thread t" + variant + " n" + variant)),
          Map.entry(Map.class, variant -> Map.of("v" + variant, "v" + variant)));

  private RecordSamples() {}

  static Object build(Class<?> type, int variant) throws ReflectiveOperationException {
    RecordComponent[] components = type.getRecordComponents();
    Object[] values = new Object[components.length];
    for (int i = 0; i < components.length; i++) {
      values[i] = sample(components[i].getGenericType(), variant);
    }
    Class<?>[] types =
        Arrays.stream(components).map(RecordComponent::getType).toArray(Class<?>[]::new);
    return MethodHandleProxies.asInterfaceInstance(
            Construction.class,
            MethodHandles.privateLookupIn(type, MethodHandles.lookup())
                .findConstructor(type, MethodType.methodType(void.class, types))
                .asSpreader(Object[].class, values.length))
        .of(values);
  }

  static Object sample(Type type, int variant) throws ReflectiveOperationException {
    if (type instanceof ParameterizedType parameterized) {
      return sampleOfGeneric(parameterized, variant);
    }
    Class<?> raw = (Class<?>) type;
    IntFunction<Object> known = SAMPLES.getOrDefault(raw, PortSamples.SAMPLES.get(raw));
    if (known != null) {
      return known.apply(variant);
    }
    if (raw.isEnum()) {
      Object[] constants = raw.getEnumConstants();
      return constants[variant % constants.length];
    }
    if (raw.isRecord()) {
      return build(raw, variant);
    }
    throw new IllegalArgumentException("no sample of " + raw.getName());
  }

  private static Object sampleOfGeneric(ParameterizedType parameterized, int variant)
      throws ReflectiveOperationException {
    Class<?> raw = (Class<?>) parameterized.getRawType();
    Type[] arguments = parameterized.getActualTypeArguments();
    if (raw == List.class) {
      return List.of(sample(arguments[0], variant));
    }
    if (raw == Set.class) {
      return Set.of(sample(arguments[0], variant));
    }
    if (raw == Map.class) {
      return Map.of(sample(arguments[0], variant), sample(arguments[1], variant));
    }
    if (raw == Optional.class) {
      return Optional.of(sample(arguments[0], variant));
    }
    if (raw == Supplier.class) {
      Object value = sample(arguments[0], variant);
      return (Supplier<Object>) () -> value;
    }
    if (raw == UnaryOperator.class) {
      return (UnaryOperator<Object>) value -> value;
    }
    return sample(raw, variant);
  }

  @FunctionalInterface
  public interface Construction {

    Object of(Object... values);
  }
}
