package dev.jagt.orchestrator.surface.board.terminal;

import dev.jagt.orchestrator.port.terminal.WindowStream;
import dev.jagt.orchestrator.service.OneLine;
import dev.jagt.orchestrator.service.session.SessionStreams;
import dev.jagt.orchestrator.task.observe.Reading;
import java.io.IOException;
import java.net.URI;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.util.MultiValueMap;
import org.springframework.web.socket.BinaryMessage;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.SessionLimitExceededException;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * A human's live terminal on one window: output goes out as binary frames; text frames come in,
 * {@code {"type":"data","data":"…"}} to type and {@code {"type":"resize","cols":n,"rows":n}}.
 * Nothing the Master can reach calls this: typing here is the human's.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class SessionSocket extends TextWebSocketHandler {

  public static final String PATH = "/api/windows/stream";
  public static final CloseStatus NO_WINDOW = new CloseStatus(4404, "no window holds this session");

  private static final String VIEW = "view";
  private static final int SEND_MILLIS = 10_000;
  private static final int BUFFERED_BYTES = 4 * 1024 * 1024;
  private static final int FALLBACK_COLUMNS = 80;
  private static final int FALLBACK_ROWS = 24;
  private static final int REASON = 100;
  private static final int LEAST = 10;
  private static final int MOST = 1000;

  private final SessionStreams streams;
  private final JsonMapper json;

  @Override
  public void afterConnectionEstablished(WebSocketSession socket) throws IOException {
    MultiValueMap<String, String> query =
        UriComponentsBuilder.fromUri(socket.getUri() == null ? URI.create(PATH) : socket.getUri())
            .build()
            .getQueryParams();
    WebSocketSession sending =
        new ConcurrentWebSocketSessionDecorator(socket, SEND_MILLIS, BUFFERED_BYTES);
    int columns = queried(query.getFirst("cols"), FALLBACK_COLUMNS);
    int rows = queried(query.getFirst("rows"), FALLBACK_ROWS);
    try {
      Reading<WindowStream.WindowView> opened = open(query, columns, rows, new SocketSink(sending));
      if (opened instanceof Reading.Read<WindowStream.WindowView> read) {
        socket.getAttributes().put(VIEW, read.value());
      } else if (opened instanceof Reading.Gone<WindowStream.WindowView>) {
        socket.close(NO_WINDOW);
      } else {
        refused(socket, opened.words());
      }
    } catch (IllegalArgumentException | IllegalStateException unavailable) {
      refused(socket, unavailable.toString());
    }
  }

  private static void refused(WebSocketSession socket, String cause) throws IOException {
    log.atWarn()
        .setMessage("session stream refused")
        .addKeyValue("cause", OneLine.clipped(cause))
        .addKeyValue("effect", "the Session tab shows no live terminal")
        .log();
    socket.close(NO_WINDOW);
  }

  private Reading<WindowStream.WindowView> open(
      MultiValueMap<String, String> query, int columns, int rows, WindowStream.OutputSink sink) {
    String task = query.getFirst("task");
    return task != null
        ? streams.ofTask(task, columns, rows, sink)
        : streams.ofWindow(String.valueOf(query.getFirst("name")), columns, rows, sink);
  }

  private static String reasonOf(String cause) {
    return cause.substring(0, Math.min(cause.length(), REASON));
  }

  @Override
  protected void handleTextMessage(WebSocketSession socket, TextMessage message) {
    viewOf(socket.getAttributes().get(VIEW)).ifPresent(view -> apply(view, message));
  }

  private void apply(WindowStream.WindowView view, TextMessage message) {
    JsonNode frame = json.readTree(message.getPayload());
    switch (frame.path("type").asString("")) {
      case "data" -> view.type(frame.path("data").asString(""));
      case "resize" ->
          view.resize(
              size(frame.path("cols").asInt(0), FALLBACK_COLUMNS),
              size(frame.path("rows").asInt(0), FALLBACK_ROWS));
      case null, default ->
          log.atWarn()
              .setMessage("session stream frame ignored")
              .addKeyValue("cause", "unknown type")
              .log();
    }
  }

  @Override
  public void afterConnectionClosed(WebSocketSession socket, CloseStatus status) {
    viewOf(socket.getAttributes().remove(VIEW)).ifPresent(WindowStream.WindowView::close);
  }

  private static Optional<WindowStream.WindowView> viewOf(@Nullable Object held) {
    return Optional.ofNullable(held)
        .filter(WindowStream.WindowView.class::isInstance)
        .map(WindowStream.WindowView.class::cast);
  }

  static int queried(@Nullable String asked, int fallback) {
    try {
      return size(Integer.parseInt(asked), fallback);
    } catch (NumberFormatException _) {
      return fallback;
    }
  }

  static int size(int asked, int fallback) {
    return asked <= 0 ? fallback : Math.clamp(asked, LEAST, MOST);
  }

  private record SocketSink(WebSocketSession sending) implements WindowStream.OutputSink {

    @Override
    public void output(byte[] bytes) {
      try {
        sending.sendMessage(new BinaryMessage(bytes));
      } catch (IOException | IllegalStateException | SessionLimitExceededException _) {
        ended("the browser's connection is gone");
      }
    }

    @Override
    public void ended(String cause) {
      try {
        sending.close(CloseStatus.GOING_AWAY.withReason(reasonOf(cause)));
      } catch (IOException | IllegalStateException _) {
        log.atDebug().setMessage("session stream already closed").addKeyValue("cause", cause).log();
      }
    }
  }
}
