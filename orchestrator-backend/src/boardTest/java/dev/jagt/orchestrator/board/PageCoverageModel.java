package dev.jagt.orchestrator.board;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.CDPSession;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.PlaywrightException;
import com.microsoft.playwright.Request;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class PageCoverageModel {

  private static final Logger LOG = LoggerFactory.getLogger(PageCoverageModel.class);

  private static final String DIR_PROPERTY = "board.coverage.dir";

  private static final String SETTLED =
      "() => new Promise(done => {"
          + " const channel = new MessageChannel();"
          + " channel.port1.onmessage = () => done();"
          + " channel.port2.postMessage(0); })";

  private final Map<Page, Supplier<JsonArray>> takes = new ConcurrentHashMap<>();
  private final Path boardRoot = Path.of("..", "board").toAbsolutePath().normalize();
  private final JsonArray retired = new JsonArray();

  PageCoverageModel(BrowserContext context) {
    context.onPage(this::start);
  }

  void take(Page page) {
    Supplier<JsonArray> take = Objects.requireNonNull(takes.remove(page));
    for (JsonElement script : take.get()) {
      keepBoardScript(script.getAsJsonObject(), retired);
    }
  }

  private void start(Page page) {
    CDPSession cdp = page.context().newCDPSession(page);
    cdp.send("Profiler.enable");
    JsonObject options = new JsonObject();
    options.addProperty("callCount", true);
    options.addProperty("detailed", true);
    cdp.send("Profiler.startPreciseCoverage", options);
    AtomicInteger inFlight = new AtomicInteger();
    page.onRequest(request -> count(request, inFlight, 1));
    page.onRequestFinished(request -> count(request, inFlight, -1));
    page.onRequestFailed(request -> count(request, inFlight, -1));
    takes.put(
        page,
        () -> {
          settle(page, inFlight);
          return cdp.send("Profiler.takePreciseCoverage").getAsJsonArray("result");
        });
  }

  private static void count(Request request, AtomicInteger inFlight, int by) {
    if (!"eventsource".equals(request.resourceType())) {
      inFlight.addAndGet(by);
    }
  }

  private static void settle(Page page, AtomicInteger inFlight) {
    try {
      page.waitForCondition(
          () -> inFlight.get() <= 0, new Page.WaitForConditionOptions().setTimeout(2000));
      page.evaluate(SETTLED);
    } catch (PlaywrightException e) {
      LOG.debug("board page did not settle, taking what ran", e);
    }
  }

  void writeWhereAsked() {
    String directory = System.getProperty(DIR_PROPERTY);
    if (directory != null) {
      write(Path.of(directory));
    }
  }

  private void write(Path folder) {
    JsonArray scripts = retired.deepCopy();
    takes.forEach((page, take) -> {
      if (!page.isClosed()) {
        for (JsonElement script : take.get()) {
          keepBoardScript(script.getAsJsonObject(), scripts);
        }
      }
    });
    if (scripts.isEmpty()) {
      return;
    }
    JsonObject dump = new JsonObject();
    dump.add("result", scripts);
    try {
      Files.createDirectories(folder);
      Files.writeString(folder.resolve("coverage-" + UUID.randomUUID() + ".json"), dump.toString());
    } catch (IOException e) {
      throw new UncheckedIOException("cannot write coverage into " + folder, e);
    }
  }

  private void keepBoardScript(JsonObject script, JsonArray into) {
    String raw = script.get("url").getAsString();
    URI url = URI.create(raw);
    if ("localhost".equals(url.getHost())
        && raw.endsWith(".js")
        && !url.getPath().startsWith("/vendor/")) {
      script.addProperty("url", boardRoot.resolve(url.getPath().substring(1)).toUri().toString());
      into.add(script);
    }
  }
}
