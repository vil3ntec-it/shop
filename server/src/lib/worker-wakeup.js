'use strict';

const { outsideRequestScope } = require('../db');

// A burst of writes only needs one early poll. Start its timer outside the
// writer's transaction so it can claim committed rows on its own connection.
module.exports = function workerWakeup(run, delayMs) {
  let pending = null;
  return {
    schedule() {
      if (pending) return;
      pending = outsideRequestScope(() => setTimeout(() => {
        pending = null;
        run();
      }, delayMs));
      pending.unref();
    },
    cancel() {
      clearTimeout(pending);
      pending = null;
    },
  };
};
