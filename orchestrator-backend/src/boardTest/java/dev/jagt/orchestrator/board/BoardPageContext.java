package dev.jagt.orchestrator.board;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import dev.jagt.orchestrator.e2e.FakeRefusingProcesses;
import dev.jagt.orchestrator.port.channel.UserNotifier;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.review.ReviewSweepService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.io.IOException;
import java.util.List;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import lombok.AccessLevel;
import lombok.Getter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      "spring.config.import=",
      "orchestrator.terminal=none",
      "orchestrator.startup-checks=false",
      "orchestrator.usage-limits.enabled=false"
    })
@Import({
  FakeBreakableJob.class,
  FakeBreakableJob.OnlyThisJob.class,
  FakeRefusingProcesses.Wiring.class
})
@ExtendWith({BoardBrowser.class, FakeRefusingProcesses.Check.class})
class BoardPageContext extends BoardInputModel {

  @MockitoBean private UserNotifier userNotifier;

  @Getter(AccessLevel.PACKAGE)
  private final FakeBreakableJob breakable;

  @Getter(AccessLevel.PACKAGE)
  private final StateService state;

  @Getter(AccessLevel.PACKAGE)
  @LocalServerPort
  private int port;

  @Getter(AccessLevel.PACKAGE)
  private BrowserContext session;

  @Getter(AccessLevel.PACKAGE)
  private Page page;

  @Getter(AccessLevel.PACKAGE)
  private CoveredPagesModel pages;

  @Autowired
  BoardPageContext(FakeBreakableJob breakable, StateService state) {
    super();
    this.breakable = breakable;
    this.state = state;
  }

  @DynamicPropertySource
  static void keepConfigAndStateOutOfTheDevelopersOwnFiles(DynamicPropertyRegistry registry) {
    registry.add("orchestrator.root", BoardRootModel.ROOT::toString);
    registry.add("orchestrator.data", BoardRootModel.ROOT::toString);
    registry.add(
        "orchestrator.config-file", () -> BoardRootModel.ROOT.resolve("jagt.yml").toString());
    registry.add(
        "orchestrator.state-file", () -> BoardRootModel.ROOT.resolve("state.json").toString());
    registry.add("logging.file.name", () -> BoardRootModel.ROOT.resolve("jagt.log").toString());
  }

  TaskStateBuilder alphaTask(String key, TaskStatus status) {
    return TaskStateBuilder.of(
            "alpha", BoardRootModel.ROOT.resolve(key + "-alpha").toString(), status)
        .standing(sb -> sb.lastActiveAt(breakable.nowMillis()))
        .ticket(tb -> tb.alias("a" + key.substring("ABC-".length())));
  }

  TaskRepo alphaRepo(String key) {
    return TaskRepo.of("alpha", BoardRootModel.ROOT.resolve(key + "-alpha").toString());
  }

  void putReviewTask(String key) {
    state.putTask(
        key,
        alphaTask(key, TaskStatus.REVIEW_PENDING)
            .repos(List.of(alphaRepo(key).withMrUrl("https://host.example/mr/7")))
            .build());
  }

  Page openLiveBoard() {
    openBoard();
    assertThat(page.locator("body")).not().hasClass(Pattern.compile("\\bstale\\b"));
    return page;
  }

  Page openBoard() {
    return openBoard(_ -> {});
  }

  Page openBoard(Consumer<Page> beforeLoad) {
    page = session.newPage();
    beforeLoad.accept(page);
    page.navigate("http://localhost:" + port + "/");
    return page;
  }

  @BeforeEach
  void emptyTheBoard(BrowserContext context, CoveredPagesModel covered, @Autowired Reach reach)
      throws IOException {
    pages = covered;
    session = context;
    page = context.newPage();
    when(getReviewSweep().sweep(anyString()))
        .thenReturn(
            new ReviewSweepService.SweepResult(ReviewSweepService.SweepResult.Kind.UNCHANGED, ""));
    when(getTerminal().present()).thenReturn(true);
    when(getEditor().present()).thenReturn(true);
    reach
        .standing()
        .forEach(lost -> reach.reached(lost.scope().project(), lost.driver(), lost.host()));
    state.tasks().keySet().forEach(state::removeTask);
    BoardRootModel.reset();
  }

  @AfterEach
  void closeTheTab() {
    if (breakable.repair()) {
      session.newPage().waitForCondition(() -> !breakable.failing());
    }
  }
}
