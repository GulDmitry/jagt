import { api, refusal } from "../core/api.js";
import { paintJobs } from "./jobspaint.js";
import { toast } from "./toast.js";

export const node = () => {
  const holder = Object.assign(document.createElement("div"), {
    className: "jobs-table",
  });
  const paint = () =>
    api("/api/jobs")
      .then((jobs) => paintJobs(holder, jobs))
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
