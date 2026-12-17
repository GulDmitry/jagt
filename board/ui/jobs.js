import { api, refusal } from "../core/api.js";
import { JobsTable } from "../components/JobsTable.js";
import { html } from "../components/html.js";
import { render } from "preact";
import { toast } from "./toast.js";

export const node = () => {
  const holder = Object.assign(document.createElement("div"), {
    className: "jobs-table",
  });
  const paint = () =>
    api("/api/jobs")
      .then((jobs) =>
        render(html`<${JobsTable} jobs=${jobs} now=${Date.now()} />`, holder),
      )
      .catch((error) => toast(refusal(error), true));
  holder.addEventListener("reread", paint);
  holder.onclick = async (event) => {
    let button = null;
    if (event.target instanceof Element) {
      button = event.target.closest("button[data-job]");
    }
    if (!(button instanceof HTMLElement)) {
      return;
    }
    try {
      toast(
        (
          await api(
            `/api/commands/run?about=${encodeURIComponent(button.dataset.job ?? "")}`,
            { method: "POST" },
          )
        ).message,
      );
    } catch (error) {
      toast(refusal(error), true);
    }
    paint();
  };
  paint();
  return holder;
};
