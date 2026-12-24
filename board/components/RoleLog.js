import { html, when } from "./html.js";
import { LogLines } from "./LogLines.js";
import { t } from "../core/i18n.js";

/** @param {{ role: string, lines: string[], filter: string, onfilter?: (typed: any) => void }} props */
export const RoleLog = ({ role, lines, filter, onfilter }) =>
  html`<section
    id="pane"
    class="role-log"
    aria-label=${t("rolelog.label", { role })}
  >
    <button class="back" data-back="">${t("rolelog.back", { role })}</button>
    <input
      class="log-filter"
      value=${filter}
      oninput=${onfilter}
      aria-label=${t("rolelog.filter.label", { role })}
      placeholder=${t("rolelog.filter.hint")}
    />
    <div class="log-scroll">
      <${LogLines}
        said=${lines.join("\n")}
        empty=${t(when(filter.trim(), "rolelog.nomatch", "rolelog.empty"), {
          role,
        })}
      />
    </div>
  </section>`;
