package dev.jagt.orchestrator.board;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.InstanceOfAssertFactories.DOUBLE;
import static org.assertj.core.api.InstanceOfAssertFactories.INTEGER;

import com.microsoft.playwright.Page;
import dev.jagt.orchestrator.service.StateService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;

class DesignRulesMeasuredTest extends BoardPageContext {

  private static final String MEASURE =
      """
      ([selector, pseudo, property, expected]) => {
        const frame = document.querySelector('.theme[data-theme=light]');
        const element = frame.querySelector(selector) ?? document.querySelector(selector);
        if (!element) return `no element ${selector}`;
        const probe = document.createElement('span');
        frame.append(probe);
        const wanted = expected.startsWith('token:')
          ? (probe.style.color = `var(--${expected.slice(6)})`, getComputedStyle(probe).color)
          : expected;
        probe.remove();
        const actual = getComputedStyle(element, pseudo |''| null)[property];
        return actual === wanted ? 'ok' : `${selector} ${pseudo} ${property}: ${actual}, wanted ${wanted}`;
      }
      """;
  private static final String GLYPH =
      """
      ([selector, glyph]) => {
        const element = document.querySelector(`.theme[data-theme=light] ${selector}`);
        const actual = element ? getComputedStyle(element, '::before').content : 'no element';
        return actual === `"${glyph} "` ? 'ok' : `${selector}: ${actual}`;
      }
      """;
  private static final String CONTRAST =
      """
      token => ['light', 'dark'].map(theme => {
        const frame = document.querySelector(`.theme[data-theme=${theme}]`);
        const probe = document.createElement('span');
        frame.append(probe);
        const rgb = value => {
          probe.style.color = value;
          return getComputedStyle(probe).color.match(/[\\d.]+/g).slice(0, 3).map(Number);
        };
        const luminance = ([r, g, b]) => [r, g, b]
          .map(c => c / 255)
          .map(c => (c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4))
          .reduce((sum, c, i) => sum + c * [0.2126, 0.7152, 0.0722][i], 0);
        const text = luminance(rgb(`var(--${token})`));
        const panel = luminance(rgb('var(--panel)'));
        probe.remove();
        return (Math.max(text, panel) + 0.05) / (Math.min(text, panel) + 0.05);
      }).reduce((low, ratio) => Math.min(low, ratio))
      """;
  private static final String TALLER_CARDS =
      """
      () => [...document.querySelectorAll('.theme[data-theme=light] figure.state')]
        .filter(figure => !['a pasted paragraph', 'your move: a question'].includes(figure.dataset.state))
        .flatMap(figure => [...figure.querySelectorAll(':scope > article')].map(card => {
          return [figure.dataset.state, Math.round(card.getBoundingClientRect().height)];
        }))
        .filter(([, height]) => height > 190)
        .map(card => card.join(':'))
      """;
  private static final String CROWDED_ROWS =
      """
      () => ['.row-line', '.row-facts', '.card-top', '.meta']
        .flatMap(selector => [...document.querySelectorAll(`.theme[data-theme=light] ${selector}`)]
          .filter(row => row.children.length > 4).map(() => selector))
      """;
  private static final String MOVE_NOT_FIRST =
      """
      () => [...document.querySelectorAll('.theme[data-theme=light] article .actions[data-group=flow]')]
        .filter(verbs => verbs.querySelector('.primary') && !verbs.children[0].classList.contains('primary'))
        .map(verbs => verbs.textContent.trim())
      """;
  private static final String BARE_LEGEND_KEYS =
      """
      () => [...document.querySelectorAll('.theme[data-theme=light] .legend-key')]
        .filter(key => key.children.length === 0
          |''| !key.nextElementSibling?.classList.contains('legend-says')
          |''| key.nextElementSibling.textContent.trim() === '')
        .map(key => key.textContent.trim())
      """;
  private static final String LEGEND_ROWS =
      "() => document.querySelectorAll('.theme[data-theme=light] .legend-key').length";
  private static final String HANGING_INDENT =
      """
      () => [...document.querySelectorAll('.theme[data-theme=light] .log-line')]
        .filter(line => parseFloat(getComputedStyle(line).textIndent)
          + parseFloat(getComputedStyle(line).paddingLeft) !== 0)
        .length
      """;

  @Autowired
  DesignRulesMeasuredTest(FakeBreakableJob breakable, StateService state) {
    super(breakable, state);
  }

  @ParameterizedTest(name = "{0}")
  @CsvSource(
      delimiter = '|',
      value = {
        "type-body-14|body|''|fontSize|14px",
        "type-h1-15|h1|''|fontSize|15px",
        "type-header-control-13|header .chip|''|fontSize|13px",
        "type-card-meta-12|.meta|''|fontSize|12px",
        "type-detail-12|.detail|''|fontSize|12px",
        "type-button-12|article .actions button|''|fontSize|12px",
        "type-badge-11|.badge|''|fontSize|11px",
        "type-status-11|.status|''|fontSize|11px",
        "type-mr-age-11|.mr-age|''|fontSize|11px",
        "type-legend-head-11|.legend-head|''|fontSize|11px",
        "radius-pill|.badge|''|borderRadius|999px",
        "radius-dot|.checks.green|''|borderRadius|50%",
        "radius-control|article .actions button|''|borderRadius|6px",
        "radius-card|article|''|borderRadius|8px",
        "radius-toast|.toast|''|borderRadius|8px",
        "space-grid-gap-12|main|''|columnGap|12px",
        "space-card-padding-10|article|''|paddingTop|10px",
        "space-card-padding-side-10|article|''|paddingLeft|10px",
        "space-meta-gap-8|.meta|''|columnGap|8px",
        "space-tool-overflow-0|article [data-group=tool] > .overflow|''|paddingTop|0px",
        "space-tool-overflow-summary-2|[data-group=tool] .overflow > summary|''|paddingTop|2px",
        "card-edge-3px-you|article.you|''|borderLeftWidth|3px",
        "card-edge-3px-agent|article.agent|''|borderLeftWidth|3px",
        "card-edge-3px-ci|article.ci|''|borderLeftWidth|3px",
        "card-edge-colour-you|article.you|''|borderLeftColor|token:you",
        "card-edge-colour-agent|article.agent|''|borderLeftColor|token:agent",
        "card-edge-colour-ci|article.ci|''|borderLeftColor|token:ci",
        "card-edge-quiet|article.optional|''|borderLeftColor|token:line",
        "row-edge-3px|.row|''|borderLeftWidth|3px",
        "row-edge-colour-you|.row.you|''|borderLeftColor|token:you",
        "checks-9px-wide|.checks.green|''|width|9px",
        "checks-9px-high|.checks.green|''|height|9px",
        "checks-green-filled-disc|.checks.green|''|backgroundColor|token:ok",
        "checks-red-filled-square|.checks.red|''|borderRadius|0px",
        "checks-red-colour|.checks.red|''|backgroundColor|token:danger",
        "checks-running-hollow|.checks.running|''|backgroundColor|rgba(0, 0, 0, 0)",
        "checks-running-ring-colour|.checks.running|''|borderTopColor|token:muted",
        "toast-3px|.toast|''|borderLeftWidth|3px",
        "toast-ok|.toast|''|borderLeftColor|token:ok",
        "toast-error|.toast.error|''|borderLeftColor|token:danger",
        "log-line-gap-6px|.log-line|''|marginBottom|6px",
        "log-time-muted|.log-time|''|color|token:muted",
        "log-warn-danger|.log-line.danger|''|color|token:danger",
        "tabs-open-underline-colour|.tabs [aria-selected=true]|''|borderBottomColor|token:accent",
        "tabs-open-underline-2px|.tabs [aria-selected=true]|''|borderBottomWidth|2px",
        "again-border-ok|.again|''|borderTopColor|token:ok",
        "paused-status-dashed|.status.paused|''|borderTopStyle|dashed",
        "paused-status-muted|.status.paused|''|borderTopColor|token:muted",
        "badge-problem-danger|.badge.problem|''|color|token:danger",
        "badge-required-you|.badge.required|''|color|token:you",
        "badge-required-ground|.badge.required|''|backgroundColor|token:you-bg",
        "badge-optional-ground|.badge.optional|''|backgroundColor|token:chip-bg",
        "id-link-dotted|a.id|''|textDecorationStyle|dotted",
        "mr-age-link-dotted|a.mr-age|''|textDecorationStyle|dotted",
        "plan-line-changed-bold|.doc .changed|''|fontWeight|700",
        "plan-line-removed-struck|.doc .removed|''|textDecorationLine|line-through",
        "verdict-fixed-ok|.verdict.ok|''|color|token:ok",
        "verdict-question-you|.verdict.you|''|color|token:you",
        "verdict-pushed-back-muted|.verdict.muted|''|color|token:muted",
        "result-passed-ok|.result.passed|''|color|token:ok",
        "result-not-met-muted|.result.not-met|''|color|token:muted",
        "result-asks-you|.result.asks|''|color|token:you",
        "result-failed-danger|.result.failed|''|color|token:danger",
        "detail-problem|.detail.problem|''|color|token:danger",
        "detail-you|.detail.you|''|color|token:you",
        "row-activity-muted|.row-activity|''|color|token:muted",
        "row-title-ellipsis|.row-title|''|textOverflow|ellipsis",
        "row-title-clips-last|.row-title|''|flexShrink|1",
        "row-badge-clips-first|.row-line .badge|''|flexShrink|100000",
        "row-badge-ellipsis|.row-line .badge|''|textOverflow|ellipsis",
        "primary-fill-accent|button.primary|''|backgroundColor|token:accent",
        "primary-label-on-accent|button.primary|''|color|token:on-accent",
        "quote-muted|.quote|''|color|token:muted",
        "status-live|.status.live|''|color|token:ok",
        "status-stalled-you-ring|.status.stalled|''|borderTopColor|token:you",
        "stalled-mr-age-you|.mr-age.stalled|''|borderTopColor|token:you",
        "quiet-dashed|button.quiet|''|borderTopStyle|dashed",
        "row-title-changed-bold|.row-title.changed|''|fontWeight|700",
        "waiting-pill-ground|.waiting|''|backgroundColor|token:you-bg",
        "chip-on|.chip.log.on|''|color|token:accent",
        "log-level-muted|.log-line:not(.danger) .log-level|''|color|token:muted",
        "job-failed-danger|td.last.failed|''|color|token:danger",
        "apart-muted|.apart|''|color|token:muted",
        "age-mono|.age|''|fontFamily|ui-monospace, sfmono-regular, menlo, monospace",
        "text-selectable|.log-line|''|userSelect|auto"
      })
  void everyMeasurableRuleHoldsOnTheStyleguide(
      String id, String selector, String pseudo, String property, String expected, Page page) {
    page.navigate("http://localhost:" + getPort() + "/styleguide.html");
    page.locator("figure.state").first().waitFor();

    Object verdict = page.evaluate(MEASURE, List.of(selector, pseudo, property, expected));

    assertThat(verdict).as(id).isEqualTo("ok");
  }

  @ParameterizedTest(name = "{0}")
  @CsvSource(
      delimiter = '|',
      value = {
        "badge-problem-glyph|article .badge.problem|!",
        "badge-stop-glyph|article .badge.stop|■",
        "badge-paused-glyph|article .badge.paused|‖"
      })
  void stopKindGlyphs(String id, String selector, String glyph, Page page) {
    page.navigate("http://localhost:" + getPort() + "/styleguide.html");
    page.locator("figure.state").first().waitFor();

    assertThat(page.evaluate(GLYPH, List.of(selector, glyph))).as(id).isEqualTo("ok");
  }

  @ParameterizedTest
  @ValueSource(strings = {"you", "agent", "ci", "ok", "danger", "accent", "muted", "text"})
  void textClearsFourPointFiveOnThePanel(String token, Page page) {
    page.navigate("http://localhost:" + getPort() + "/styleguide.html");
    page.locator("figure.state").first().waitFor();

    assertThat(page.evaluate(CONTRAST, token))
        .as("--%s on --panel", token)
        .asInstanceOf(DOUBLE)
        .isGreaterThanOrEqualTo(4.5);
  }

  @Test
  void cardsNeverGrowTaller(Page page) {
    page.navigate("http://localhost:" + getPort() + "/styleguide.html");
    page.locator("figure.state").first().waitFor();

    assertThat((List<?>) page.evaluate(TALLER_CARDS)).isEmpty();
  }

  @Test
  void rowsHoldFourThingsAtMost(Page page) {
    page.navigate("http://localhost:" + getPort() + "/styleguide.html");
    page.locator("figure.state").first().waitFor();

    assertThat((List<?>) page.evaluate(CROWDED_ROWS)).isEmpty();
  }

  @Test
  void moveLeadsTheVerbs(Page page) {
    page.navigate("http://localhost:" + getPort() + "/styleguide.html");
    page.locator("figure.state").first().waitFor();

    assertThat((List<?>) page.evaluate(MOVE_NOT_FIRST)).isEmpty();
  }

  @Test
  void legendRowsDrawAndSayTheirMark(Page page) {
    page.navigate("http://localhost:" + getPort() + "/styleguide.html");
    page.locator("figure.state").first().waitFor();

    assertThat(page.evaluate(LEGEND_ROWS)).asInstanceOf(INTEGER).isGreaterThan(30);
    assertThat((List<?>) page.evaluate(BARE_LEGEND_KEYS)).isEmpty();
  }

  @Test
  void logLineHangs(Page page) {
    page.navigate("http://localhost:" + getPort() + "/styleguide.html");
    page.locator("figure.state").first().waitFor();

    assertThat(page.evaluate(HANGING_INDENT)).isEqualTo(0);
  }
}
