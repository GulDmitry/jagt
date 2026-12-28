import { html, when } from "../components/html.js";
import { Names } from "./names.js";
import { editorVerb } from "../components/panefacts.js";
import { t } from "../core/i18n.js";
import { useCode } from "./useCode.js";

/** @type {Record<string, string>} */
const SAID = { BINARY: "code.binary", TOO_LARGE: "code.large" };

/** @param {ReturnType<typeof useCode>} props */
const Search = ({ mode, search, setFound, setMode }) =>
  html`<form class="code-search" onSubmit=${search}>
    <input
      name="q"
      aria-label=${t("code.search")}
      placeholder=${t("code.search")}
      autocomplete="off"
    />
    <span class="code-modes"
      >${["files", "changes"].map(
        (one) =>
          html`<button
            type="button"
            onClick=${() => {
              setMode(one);
              setFound(null);
            }}
            aria-pressed=${String(mode === one)}
          >
            ${t(`code.${one}`)}
          </button>`,
      )}</span
    >
  </form>`;

/** @param {{ task: import("../core/store.js").Task }} props */
const Editor = ({ task }) => {
  const action = editorVerb(task);
  return (
    action &&
    html`<button
      data-action=${action.id}
      data-task=${task.id}
      data-tip=${action.hint}
    >
      ${t("code.editor")}
    </button>`
  );
};

/** @param {{ task: import("../core/store.js").Task }} props */
export const Code = ({ task }) => {
  const code = useCode(task);
  const { failure, file, found, picked } = code;
  return html`<section
    class="code"
    role="tabpanel"
    id="panel-code"
    aria-labelledby="tab-code"
  >
    <${Editor} task=${task} />
    <${Search} ...${code} />
    ${when(failure, html`<p class="detail problem">${failure}</p>`)}
    <div class="code-body">
      <div class="code-names">
        <${Names}
          found=${found}
          changed=${code.mode === "changes"}
          changes=${code.changes}
          trees=${code.trees}
          picked=${picked}
          failure=${failure}
          pick=${code.setPicked}
        />
        ${when(found?.cut, html`<p class="muted">${t("code.cut")}</p>`)}
      </div>
      <div class="code-file">
        ${file && file.kind !== "TEXT" && html`<p class="muted">${t(SAID[file.kind])}</p>`}
        <div class="code-view" ref=${code.host}></div>
      </div>
    </div>
  </section>`;
};
