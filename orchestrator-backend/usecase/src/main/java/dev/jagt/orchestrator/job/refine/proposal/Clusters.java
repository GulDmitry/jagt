package dev.jagt.orchestrator.job.refine.proposal;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * The classes past the threshold: {@code requests} different tasks inside {@code days}, or at once
 * for the kinds {@code security} and {@code data}. Security and data come first.
 */
@Component
@RequiredArgsConstructor
public class Clusters {

  private final Clock clock;

  public List<Cluster> past(
      List<ClassedItem> all, List<ClassEvent> events, int requests, int days) {
    long from = clock.millis() - Duration.ofDays(days).toMillis();
    Map<String, ClassEvent> last = newest(events);
    Map<String, List<ClassedItem>> byClass = new LinkedHashMap<>();
    all.stream()
        .filter(item -> item.at() >= from)
        .sorted(Comparator.comparingLong(ClassedItem::at))
        .forEach(item -> byClass.computeIfAbsent(item.key(), _ -> new ArrayList<>()).add(item));
    return byClass.entrySet().stream()
        .flatMap(entry ->
            cluster(entry.getKey(), entry.getValue(), last.get(entry.getKey()), requests).stream())
        .sorted(Comparator.comparing(cluster -> !urgent(cluster)))
        .toList();
  }

  /**
   * The accepted classes no item matched since {@code days} ago, though their fix is older than
   * that.
   */
  public List<Removal> unmatched(List<ClassedItem> all, List<ClassEvent> events, int days) {
    long from = clock.millis() - Duration.ofDays(days).toMillis();
    Map<String, ClassEvent> last = newest(events);
    return last.values().stream()
        .filter(event -> event.kind() == ClassEvent.Kind.ACCEPTED && event.at() <= from)
        .filter(event ->
            all.stream().noneMatch(item -> item.key().equals(event.key()) && item.at() >= from))
        .map(event -> new Removal(event.key(), event.detail()))
        .sorted(Comparator.comparing(Removal::key))
        .toList();
  }

  /**
   * The classes whose newest event is a proposal or a removal: the requests the host has not yet
   * answered.
   */
  public List<ClassEvent> awaiting(List<ClassEvent> events) {
    return newest(events).values().stream()
        .filter(event ->
            event.kind() == ClassEvent.Kind.PROPOSED || event.kind() == ClassEvent.Kind.REMOVAL)
        .sorted(Comparator.comparing(ClassEvent::key))
        .toList();
  }

  private static Map<String, ClassEvent> newest(List<ClassEvent> events) {
    Map<String, ClassEvent> last = new HashMap<>();
    events.stream()
        .sorted(Comparator.comparingLong(ClassEvent::at))
        .forEach(event -> last.put(event.key(), event));
    return last;
  }

  private static Optional<Cluster> cluster(
      String key, List<ClassedItem> items, @Nullable ClassEvent last, int requests) {
    if (last == null) {
      return due(new Cluster(key, kindOf(items), items, false, ""), requests, true);
    }
    List<ClassedItem> after = items.stream().filter(item -> item.at() > last.at()).toList();
    return switch (last.kind()) {
      case PROPOSED -> Optional.empty();
      case ACCEPTED, REMOVAL, KEPT ->
          after.isEmpty()
              ? Optional.empty()
              : due(new Cluster(key, kindOf(after), after, true, ""), requests, true);
      case REMOVED -> due(new Cluster(key, kindOf(after), after, false, ""), requests, true);
      case REJECTED ->
          due(new Cluster(key, kindOf(after), after, false, last.reason()), requests * 2, false);
    };
  }

  private static Optional<Cluster> due(Cluster cluster, int requests, boolean mayBeUrgent) {
    boolean at = (mayBeUrgent && urgent(cluster)) || tasks(cluster) >= requests;
    return at ? Optional.of(cluster) : Optional.empty();
  }

  private static boolean urgent(Cluster cluster) {
    return !ItemClasses.OTHER.equals(cluster.kind());
  }

  private static long tasks(Cluster cluster) {
    return cluster.items().stream()
        .map(item -> item.task().isBlank() ? String.valueOf(item.at()) : item.task())
        .collect(Collectors.toSet())
        .size();
  }

  private static String kindOf(List<ClassedItem> items) {
    return items.stream()
        .map(ClassedItem::kind)
        .filter(kind -> !ItemClasses.OTHER.equals(kind))
        .findFirst()
        .orElse(ItemClasses.OTHER);
  }
}
