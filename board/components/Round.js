import { html, when } from "./html.js";
import { Report } from "./Report.js";
import { reportParts } from "../core/reportparts.js";
import { t } from "../core/i18n.js";

/** @typedef {ReturnType<typeof import("../ui/picks.js").model>} Drafts */

/** @param {{ drafts: Drafts, box: Drafts["boxes"][number] }} props */
const Box = ({ box, drafts }) => {
  const who = box.author || `#${box.note}`;
  return html`<label class="draft">
    ${when(
      box.pickable,
      html`<input
        type="checkbox"
        checked=${box.ticked}
        onchange=${drafts.tick(box)}
      />`,
    )}
    <span class="muted">${who}</span>
    <textarea
      rows="3"
      value=${box.text}
      aria-label=${t("drafts.box", { who })}
      oninput=${drafts.edit(box)}
    ></textarea>
  </label>`;
};

/** @param {{ drafts?: Drafts }} props */
export const DraftBoxes = ({ drafts }) => {
  if (!drafts?.boxes.length) {
    return null;
  }
  return html`<div class="drafts">
    <label>
      <input type="checkbox" checked=${drafts.all} onchange=${drafts.tickAll} />
      ${t("drafts.all")}
    </label>
    ${drafts.boxes.map((box) => html`<${Box} box=${box} drafts=${drafts} />`)}
    <button
      type="button"
      class="primary"
      disabled=${!drafts.some}
      onclick=${drafts.post}
    >
      ${t("drafts.post")}
    </button>
  </div>`;
};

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

/** @param {{ shown: string | null, offered: boolean, drafts?: Drafts }} props */
export const Round = ({ shown, offered, drafts }) =>
  html`<section
    class="round"
    role="tabpanel"
    id="panel-round"
    aria-labelledby="tab-round"
  >
    ${when(offered, html`<${DraftBoxes} drafts=${drafts} />`)}
    <${RoundBody} shown=${shown} offered=${offered} />
  </section>`;
