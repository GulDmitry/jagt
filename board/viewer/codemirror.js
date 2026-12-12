/** @typedef {Record<string, any>} Module */

/** @type {{ loading: Promise<Record<string, Module>> | null }} */
const held = {
  loading: null,
};

/** @type {Record<string, [string, string]>} */
const GRAMMARS = {
  css: ["@codemirror/lang-css", "css"],
  html: ["@codemirror/lang-html", "html"],
  java: ["@codemirror/lang-java", "java"],
  js: ["@codemirror/lang-javascript", "javascript"],
  json: ["@codemirror/lang-json", "json"],
  md: ["@codemirror/lang-markdown", "markdown"],
  mjs: ["@codemirror/lang-javascript", "javascript"],
  py: ["@codemirror/lang-python", "python"],
  yaml: ["@codemirror/lang-yaml", "yaml"],
  yml: ["@codemirror/lang-yaml", "yaml"],
};

/**
 * @param {Record<string, Module>} modules
 * @param {unknown[]} grammar
 */
const readOnly = ({ view, state, language, highlight, search }, grammar) => [
  view.lineNumbers(),
  state.EditorState.readOnly.of(true),
  search.search({ top: true }),
  view.keymap.of(search.searchKeymap),
  language.syntaxHighlighting(highlight.classHighlighter),
  ...grammar,
];

const load = () => {
  held.loading ??= (async () => {
    const map = document.createElement("script");
    map.type = "importmap";
    map.textContent = await (
      await fetch("./vendor/codemirror/importmap.json")
    ).text();
    document.head.append(map);
    const [view, state, language, highlight, search, merge] = await Promise.all(
      [
        "@codemirror/view",
        "@codemirror/state",
        "@codemirror/language",
        "@lezer/highlight",
        "@codemirror/search",
        "@codemirror/merge",
      ].map((name) => import(name)),
    );
    return { highlight, language, merge, search, state, view };
  })().catch((error) => {
    held.loading = null;
    throw error;
  });
  return held.loading;
};

/**
 * @param {string} path
 * @returns {Promise<unknown[]>}
 */
const grammarOf = async (path) => {
  const known = GRAMMARS[(path.split(".").pop() ?? "").toLowerCase()];
  if (!known) {
    return [];
  }
  const [specifier, name] = known;
  const module = await import(specifier);
  return [module[name]()];
};

const BEFORE = "a";
const AFTER = "b";
const AXIS = "y";

// A read-only view of one file; the returned function removes it.
/**
 * @param {HTMLElement} parent
 * @param {string} text
 * @param {string} path
 */
export const show = async (parent, text, path) => {
  const { view, state, language, highlight, search } = await load();
  const grammar = await grammarOf(path);
  const editor = new view.EditorView({
    parent,
    state: state.EditorState.create({
      doc: text,
      extensions: readOnly(
        { highlight, language, search, state, view },
        grammar,
      ),
    }),
  });
  return () => editor.destroy();
};

// The file before and after its change, side by side; the returned function removes it.
/**
 * @param {HTMLElement} parent
 * @param {string} before
 * @param {string} after
 * @param {string} path
 */
export const showChange = async (parent, before, after, path) => {
  const { view, state, language, highlight, search, merge } = await load();
  const extensions = readOnly(
    { highlight, language, search, state, view },
    await grammarOf(path),
  );
  const pair = new merge.MergeView({
    [AFTER]: { doc: after, extensions },
    [BEFORE]: { doc: before, extensions },
    parent,
  });
  return () => pair.destroy();
};

/**
 * @param {HTMLElement} parent
 * @param {number} line
 */
export const reveal = async (parent, line) => {
  const { view } = await load();
  const editor = view.EditorView.findFromDOM(parent);
  if (!editor || line > editor.state.doc.lines) {
    return;
  }
  const at = editor.state.doc.line(line);
  editor.dispatch({
    effects: view.EditorView.scrollIntoView(at.from, { [AXIS]: "center" }),
    selection: { anchor: at.from },
  });
};
