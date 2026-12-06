package dev.jagt.orchestrator.stand;

import java.net.URI;
import java.net.http.HttpRequest;
import java.util.Map;
import org.jspecify.annotations.Nullable;

public final class BoardProbe {

  private final BoardSession session;

  BoardProbe(BoardSession session) {
    this.session = session;
  }

  public String command(String path) {
    return session.postText(path, "{}", BoardSession.READING);
  }

  public int status(String path) {
    return session
        .send(
            HttpRequest.newBuilder(URI.create(session.base() + path))
                .timeout(BoardSession.READING)
                .GET())
        .statusCode();
  }

  public String text(String path) {
    return session
        .send(
            HttpRequest.newBuilder(URI.create(session.base() + path))
                .timeout(BoardSession.READING)
                .GET())
        .body();
  }

  public int anonymously(String path, Map<String, String> headers, @Nullable String body) {
    HttpRequest.Builder request =
        HttpRequest.newBuilder(URI.create(session.base() + path))
            .header("Origin", session.base())
            .timeout(BoardSession.READING);
    headers.forEach(request::header);
    HttpRequest.BodyPublisher sent =
        body == null
            ? HttpRequest.BodyPublishers.noBody()
            : HttpRequest.BodyPublishers.ofString(body);
    return session.anonymously(request.method(body == null ? "GET" : "POST", sent)).statusCode();
  }
}
