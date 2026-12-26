package dev.jagt.orchestrator.adapter.tmux;

import dev.jagt.orchestrator.adapter.process.WindowReads;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.terminal.WindowStream;
import dev.jagt.orchestrator.task.observe.Reading;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/** Views of a tmux window, each read through a control-mode client of its own. */
@Service
@ConditionalOnProperty(
    name = "orchestrator.multiplexer",
    havingValue = "tmux",
    matchIfMissing = true)
@RequiredArgsConstructor
public class TmuxWindowStream implements WindowStream {

  private final Processes processes;
  private final TmuxReads reads;
  private final ResizedWindows sizes;

  @Override
  public Reading<WindowView> open(
      String session, String window, int columns, int rows, OutputSink sink) {
    return WindowReads.of("open", () -> opened(session, window, columns, rows, sink));
  }

  private Optional<WindowView> opened(
      String session, String window, int columns, int rows, OutputSink sink) {
    Optional<String> id =
        reads.windows(session).stream()
            .filter(listed -> listed.name().equals(window))
            .map(TmuxReads.Window::id)
            .findFirst();
    if (id.isEmpty()) {
      return Optional.empty();
    }
    sizes.claim(id.get(), columns, rows);
    ControlView view = null;
    boolean opened = false;
    try {
      view =
          new ControlView(
              processes.start(null, reads.argv("-C", "attach", "-t", "=" + session)),
              id.get(),
              sizes,
              sink);
      view.begin();
      opened = true;
      return Optional.of(view);
    } finally {
      if (!opened) {
        abandon(view, id.get());
      }
    }
  }

  private void abandon(@Nullable ControlView view, String id) {
    if (view != null) {
      view.close();
    } else {
      sizes.release(id);
    }
  }
}
