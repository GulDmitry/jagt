import * as store from "../core/store.js";
import { render } from "./render.js";

/** @param {any} data */
export const paintBoard = (data) => {
  store.set({
    autoReview: { enabled: data.autoReviewEnabled, summary: data.autoReview },
    branchStrategies: data.branchStrategies || [],
    chips: data.chips || [],
    jobs: data.jobs,
    offers: data.offers || {},
    phases: data.phases || [],
    projects: data.projects || [],
    reach: data.reach || [],
    roleLogs: data.roleLogs || [],
    tasks: data.tasks,
  });
  render();
};
