import { broken, read } from "../core/logline.js";
import { href, label } from "../core/tasklink.js";
import { html, when } from "./html.js";

/** @param {{ about: import("../core/tasklink.js").About }} props */
const TaskLink = ({ about }) =>
  html`<a class="task-link" href=${href(about.task)} target="_blank"
      >${label(about)}</a
    >${" "}`;

/** @param {{ said: string, rows?: import("../core/logline.js").Row[], empty?: string }} props */
export const LogLines = ({ said, rows, empty }) => {
  const { head, entries } = read({ rows, said });
  const lead = when(said, head.join("\n"), empty);
  return html`<div class="log-lines">
    ${when(lead, html`<p class="log-head">${lead}</p>`, null)}
    ${entries.map(
      ({ seq, time, level, text, about }) =>
        html`<p
          key=${seq}
          class=${when(broken(level), "log-line danger", "log-line")}
        >
          <span class="log-time">${time}</span
          ><span class="log-level">${level}</span
          >${when(about?.task, html`<${TaskLink} about=${about} />`, null)}${text.join("\n")}
        </p>`,
    )}
  </div>`;
};
