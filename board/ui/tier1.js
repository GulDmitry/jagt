import { execute } from "./execute.js";
import { judge } from "./verdict.js";
import { refresh } from "./refresh.js";
import { refusal } from "../core/api.js";
import { toast } from "./toast.js";

/**
 * @param {import("./execute.js").Parsed} parsed
 * @param {{ form: HTMLFormElement, partFor: (part?: string) => import("./execute.js").Part, clear: () => void }} wiring
 */
export const tier1 = async (parsed, { form, partFor, clear }) => {
  const button = /** @type {HTMLButtonElement} */ (
    form.querySelector("button[type=submit]")
  );
  button.disabled = true;
  try {
    const answered = await execute(parsed, partFor);
    if (answered.clear) {
      clear();
    }
  } catch (error) {
    // A line that reached the backend and was refused is not tier 2's to retry
    toast(refusal(error), true);
  } finally {
    button.disabled = false;
    judge();
    await refresh();
  }
};
