package dev.jagt.orchestrator.notify;

import dev.jagt.orchestrator.notify.delivery.DeliveryLedger;
import dev.jagt.orchestrator.notify.delivery.DeliveryRef;
import dev.jagt.orchestrator.notify.delivery.Outbox;
import dev.jagt.orchestrator.notify.delivery.PointAdmission;
import dev.jagt.orchestrator.notify.point.PointCatalogue.Standing;
import dev.jagt.orchestrator.notify.point.PointStands;
import dev.jagt.orchestrator.port.StateEvents.StateWritten;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Makes each point a persisted task stands at due once per key, and takes every delivery on record
 * as due into the outbox. What stands when the first read comes, a restart included, is recorded
 * without telling; a delivery due then is still sent.
 */
@Component
public class PointWatch {

  private final StateService state;
  private final PointStands stands;
  private final PointAdmission admission;
  private final DeliveryLedger ledger;
  private final Outbox outbox;
  private final AtomicBoolean primed = new AtomicBoolean();

  public PointWatch(
      StateService state,
      PointStands stands,
      PointAdmission admission,
      DeliveryLedger ledger,
      Outbox outbox) {
    this.state = state;
    this.stands = stands;
    this.admission = admission;
    this.ledger = ledger;
    this.outbox = outbox;
  }

  @EventListener
  void observe(StateWritten written) {
    scan(written.tasks());
  }

  public void sweep() {
    scan(state.tasks());
  }

  private synchronized void scan(Map<String, TaskState> tasks) {
    boolean silent = !primed.getAndSet(true);
    tasks.forEach((taskId, task) -> {
      for (Standing standing : stands.of(task)) {
        if (!task.round().toldOrNone().saidPoint(standing.point().id(), standing.key())) {
          tell(taskId, task, standing, silent);
        }
      }
      task.round().toldOrNone().due().forEach(due -> outbox.resume(DeliveryRef.of(taskId, due)));
    });
  }

  private void tell(String taskId, TaskState task, Standing standing, boolean silent) {
    if (silent) {
      ledger.told(taskId, standing);
      return;
    }
    admission.admit(taskId, task, standing).forEach(outbox::resume);
  }
}
