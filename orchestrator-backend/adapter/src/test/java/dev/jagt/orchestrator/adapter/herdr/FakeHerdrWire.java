package dev.jagt.orchestrator.adapter.herdr;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Predicate;
import lombok.Getter;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * A herdr server answering the way herdr 0.9.5 does where that was observed, and refusing any
 * request {@code herdr-request-schema.json} (the real schema) does not allow.
 */
public final class FakeHerdrWire implements HerdrWire {

  private final JsonMapper json = JsonMapper.builder().build();
  private final HerdrSchemaModel schema = new HerdrSchemaModel();
  @Getter private final HerdrLayoutModel layout = new HerdrLayoutModel();
  private final Map<String, BiFunction<JsonNode, ObjectNode, Optional<String>>> calls =
      new HashMap<>();
  private final List<Request> requests = new ArrayList<>();
  private final Map<String, String> refusals = new HashMap<>();
  private boolean listening = true;
  private @Nullable String downAfter;
  private @Nullable Path lastSocket;

  public FakeHerdrWire() throws IOException {
    calls.putAll(new HerdrTabCallsModel(layout).calls());
    calls.putAll(new HerdrPaneListingModel(layout).calls());
    calls.putAll(new HerdrPaneCallsModel(layout).calls());
    calls.put(
        "events.subscribe",
        (_, result) -> {
          result.put("type", "subscription_started");
          return Optional.empty();
        });
  }

  @Override
  public Optional<String> exchange(Path socket, String request) {
    lastSocket = socket;
    if (!listening) {
      return Optional.empty();
    }
    String answer = answer(json.readTree(request));
    if (requests.getLast().method().equals(downAfter)) {
      listening = false;
    }
    return Optional.of(answer);
  }

  @Override
  public boolean listen(Path socket, String request, Predicate<String> listener) {
    lastSocket = socket;
    if (!listening) {
      return false;
    }
    boolean open = listener.test(answer(json.readTree(request)));
    for (int pushed = 0; open && pushed < layout.getPushed().size(); pushed++) {
      open = listener.test(layout.getPushed().get(pushed));
    }
    return true;
  }

  @Nullable Path lastSocket() {
    return lastSocket;
  }

  public List<Request> requests() {
    return List.copyOf(requests);
  }

  public FakeHerdrWire down() {
    listening = false;
    return this;
  }

  public FakeHerdrWire up() {
    listening = true;
    return this;
  }

  public FakeHerdrWire downAfter(String method) {
    downAfter = method;
    return this;
  }

  public FakeHerdrWire refusing(String method, String code) {
    refusals.put(method, code);
    return this;
  }

  private String answer(JsonNode request) {
    String method = request.path("method").asString("");
    JsonNode params = request.path("params");
    requests.add(new Request(method, params));
    String invalid = schema.invalid(method, params);
    if (invalid != null) {
      return error("invalid_request", invalid);
    }
    if (refusals.containsKey(method)) {
      return error(refusals.get(method), method + " refused");
    }
    ObjectNode result = json.createObjectNode().put("type", "ok");
    BiFunction<JsonNode, ObjectNode, Optional<String>> call = calls.get(method);
    Optional<String> failure =
        call == null ? Optional.of("unhandled_method") : call.apply(params, result);
    return failure.isEmpty()
        ? json.createObjectNode().put("id", "jagt").set("result", result).toString()
        : error(failure.get(), failure.get());
  }

  private String error(String code, String message) {
    ObjectNode body = json.createObjectNode().put("code", code).put("message", message);
    return json.createObjectNode().put("id", "jagt").set("error", body).toString();
  }

  public record Request(String method, JsonNode params) {}
}
