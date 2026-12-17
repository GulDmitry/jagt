import { api } from "../core/api.js";
import { sending } from "./submit.js";
import { t } from "../core/i18n.js";

/** @param {HTMLFormElement} form @param {string} text @param {() => void} done */
export const interpret = (form, text, done) =>
  sending(form, {
    // A model call: seconds
    done,
    send: () =>
      api("/api/interpret", {
        body: JSON.stringify({ text }),
        headers: { "Content-Type": "application/json" },
        method: "POST",
      }),
    waiting: t("palette.interpreting"),
  });
