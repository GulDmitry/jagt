package dev.jagt.orchestrator.notify.delivery;

import dev.jagt.orchestrator.notify.point.PointCatalogue.Standing;
import dev.jagt.orchestrator.notify.route.Messages;
import dev.jagt.orchestrator.notify.route.Routes;
import dev.jagt.orchestrator.notify.route.Routes.Routed;
import dev.jagt.orchestrator.notify.template.RouteWhen;
import dev.jagt.orchestrator.notify.template.sphere.Values;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.turn.ToldOnce;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Makes a standing point due for each routed channel whose {@code when:} holds, once per channel.
 * The point is told once no routed channel waits on a condition.
 */
@Component
public class PointAdmission {

  private final Routes routes;
  private final Messages messages;
  private final DeliveryLedger ledger;

  public PointAdmission(Routes routes, Messages messages, DeliveryLedger ledger) {
    this.routes = routes;
    this.messages = messages;
    this.ledger = ledger;
  }

  public List<DeliveryRef> admit(String taskId, TaskState task, Standing standing) {
    String id = standing.point().id();
    ToldOnce told = task.round().toldOrNone();
    List<Routed> pending =
        routes.of(id).stream()
            .filter(routed -> !told.recorded(id, routed.channel().name(), standing.key()))
            .toList();
    Values values =
        messages.valuesOf(
            messages.notificationOf(taskId, task, id, standing.key()), Optional.of(task));
    List<String> waiting = names(pending);
    List<String> ready =
        names(pending.stream().filter(routed -> RouteWhen.holds(routed.when(), values)).toList());
    return ledger.admit(taskId, standing, ready, ready.size() == waiting.size()).stream()
        .map(due -> DeliveryRef.of(taskId, due))
        .toList();
  }

  private static List<String> names(List<Routed> routed) {
    return routed.stream().map(found -> found.channel().name()).distinct().toList();
  }
}
