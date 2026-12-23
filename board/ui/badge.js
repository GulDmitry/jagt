const refused = () => false;

const reachable = () => !document.body.classList.contains("stale");

/** @param {number} waiting */
const paint = (waiting) => {
  if (waiting && reachable()) {
    return navigator.setAppBadge(waiting);
  }
  return navigator.clearAppBadge?.();
};

/** @param {number} waiting */
export const show = (waiting) => {
  if (!navigator.setAppBadge) {
    return;
  }
  paint(waiting)?.catch(refused);
};
