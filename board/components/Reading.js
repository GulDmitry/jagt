import { diffLineClass, switchLines } from "../core/format.js";
import { html, when } from "./html.js";
import { Report } from "./Report.js";
import { reportParts } from "../core/reportparts.js";
import { t } from "../core/i18n.js";

/**
 * @typedef {import("../core/store.js").Task} CardTask
 * @typedef {{ names: string[], name?: string, html: string }} Doc
 * @typedef {{ project: string, base: string, diff?: string, cut?: boolean }} DiffRepo
 */

const Loading = () => html`<p class="muted">${t("reading")}</p>`;

/** @param {{ shown: string | null, offered: boolean }} props */
const RoundBody = ({ shown, offered }) => {
  if (!offered) {
    return html`<p class="muted">${t("pane.nothing-drafted")}</p>`;
  }
  if (shown === null) {
    return html`<pre class="screen">${t("reading")}</pre>`;
  }
  return html`<pre
    class="screen"
  ><${Report} parts=${reportParts(shown)}/></pre>`;
};

/** @param {{ shown: string | null, offered: boolean }} props */
export const Round = ({ shown, offered }) =>
  html`<section
    class="round"
    role="tabpanel"
    id="panel-round"
    aria-labelledby="tab-round"
  >
    <${RoundBody} shown=${shown} offered=${offered} />
  </section>`;

/** @param {{ task: CardTask, shown: Doc | null }} props */
const ArtifactBody = ({ task, shown }) => {
  if (shown === null) {
    return html`<${Loading} />`;
  }
  if (!shown.names.length) {
    return html`<p class="muted">${t("pane.no-doc")}</p>`;
  }
  return html`<div class="doc-names">
      ${shown.names.map(
        (name) =>
          html`<button
            data-file=${name}
            data-task=${task.id}
            aria-pressed=${String(name === shown.name)}
          >
            ${name}
          </button>`,
      )}
    </div>
    <div class="doc" dangerouslySetInnerHTML=${{ __html: shown.html }}></div>`;
};

/** @param {{ task: CardTask }} props */
const Switches = ({ task }) =>
  html`<p class="muted switches">
    ${switchLines(task).map(
      (line, at) => html`${when(at, html`<br />`)}${line}`,
    )}
  </p>`;

/** @param {{ task: CardTask, shown: Doc | null }} props */
export const Artifacts = ({ task, shown }) =>
  html`<section
    class="artifacts"
    role="tabpanel"
    id="panel-artifacts"
    aria-labelledby="tab-artifacts"
  >
    ${when(switchLines(task).length, html`<${Switches} task=${task} />`)}
    <${ArtifactBody} task=${task} shown=${shown} />
  </section>`;

/** @param {{ repo: DiffRepo }} props */
const RepoDiff = ({ repo }) => {
  const body = when(
    repo.diff,
    (repo.diff || "")
      .split("\n")
      .map((line) => html`<span class=${diffLineClass(line)}>${line} </span>`),
    t("pane.no-diff"),
  );
  return html`<h2 class="group-head">${repo.project} · ${repo.base}</h2>
    <pre class="screen">${body}</pre>
    ${when(repo.cut, html`<p class="muted">${t("pane.diff-cut")}</p>`)}`;
};

/** @param {{ shown: string | DiffRepo[] | null }} props */
const DiffBody = ({ shown }) => {
  if (shown === null) {
    return html`<${Loading} />`;
  }
  if (typeof shown === "string" || !shown.length) {
    return html`<p class="muted">${shown || t("pane.no-diff")}</p>`;
  }
  return shown.map((repo) => html`<${RepoDiff} repo=${repo} />`);
};

/** @param {{ shown: string | DiffRepo[] | null }} props */
export const Diff = ({ shown }) =>
  html`<section
    class="diff"
    role="tabpanel"
    id="panel-diff"
    aria-labelledby="tab-diff"
  >
    <${DiffBody} shown=${shown} />
  </section>`;
