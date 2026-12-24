import { t } from "./i18n.js";

/** @param {Response} response @param {{ error?: string, code?: string }} refused */
const failed = (response, refused) => {
  /** @type {Error & { code?: string }} */
  const failure = new Error(
    refused.error || `${response.status} ${response.statusText}`,
  );
  failure.code = refused.code;
  return failure;
};

/** @param {string} said */
const parsed = (said) => {
  try {
    const refused = JSON.parse(said);
    if (refused?.error) {
      return refused;
    }
  } catch {
    // Not JSON: the text itself is the error
  }
  return { error: said };
};

/** @param {string} path @param {RequestInit} [options] */
export const api = async (path, options) => {
  const response = await fetch(path, options);
  const body = await response.json().catch(() => ({}));
  if (!response.ok) {
    throw failed(response, body);
  }
  return body;
};

/** @param {string} path @param {RequestInit} [options] */
export const text = async (path, options) => {
  const response = await fetch(path, options);
  const body = await response.text();
  if (!response.ok) {
    throw failed(response, parsed(body));
  }
  return body;
};

/** @param {string} path @param {string} param @param {string} id @param {object} body */
const post = (path, param, id, body) =>
  api(`/api/${path}?${param}=${encodeURIComponent(id)}`, {
    body: JSON.stringify(body),
    headers: { "Content-Type": "application/json" },
    method: "POST",
  });

/** @param {string} taskId @param {string} line */
export const sayTo = (taskId, line) =>
  post("tasks/say", "task", taskId, { line });
/** @param {string} name @param {string} line */
export const sayToWindow = (name, line) =>
  post("windows/say", "name", name, { line });
/** @param {string} taskId @param {string} line */
export const runTo = (taskId, line) =>
  post("tasks/run", "task", taskId, { line });
/** @param {string} taskId @param {Record<string, string>} texts */
export const postReplies = (taskId, texts) =>
  post("commands/replies", "about", taskId, texts);
/** @param {string} taskId @param {string} key */
export const pressKey = (taskId, key) =>
  post("tasks/key", "task", taskId, { key });

const STALE_VIEW = ["NO_SUCH_TASK", "ACTION_NOT_AVAILABLE"];

/** @param {unknown} thrown */
const asError = (thrown) => {
  if (thrown instanceof Error) {
    return thrown;
  }
  return new Error(String(thrown));
};

/** @param {Error} failure */
const codeOf = (failure) => {
  if ("code" in failure && typeof failure.code === "string") {
    return failure.code;
  }
  return "";
};

/** @param {unknown} thrown */
export const refusal = (thrown) => {
  const failure = asError(thrown);
  if (STALE_VIEW.includes(codeOf(failure))) {
    return `${failure.message}\n\n${t("refusal.current")}`;
  }
  return failure.message;
};

/** @param {unknown} thrown */
export const cause = (thrown) => asError(thrown).message;
