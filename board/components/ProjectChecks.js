import { html, when } from "./html.js";
import { t } from "../core/i18n.js";

/** @param {{ lines: { ok: boolean, text: string }[] }} props */
export const ProjectChecks = ({ lines }) =>
  html`${lines.map(
    (line) =>
      html`<li class=${when(line.ok, "ok", "bad")}>
        <span
          class=${`checks ${when(line.ok, "green", "red")}`}
          role="img"
          aria-label=${t(when(line.ok, "checks.fine", "checks.not-fine"))}
        ></span>
        ${line.text}
      </li>`,
  )}`;
