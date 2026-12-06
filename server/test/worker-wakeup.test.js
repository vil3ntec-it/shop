'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const { setTimeout: delay } = require('node:timers/promises');
require('./helpers');
const db = require('../src/db');
const wakeup = require('../src/lib/worker-wakeup');

test.after(() => db.closeDb());

test('early poll has an independent transaction and read scope', async () => {
  let wake;
  const completed = new Promise((resolve, reject) => {
    wake = wakeup(async () => {
      try {
        assert.equal(db.inTransaction(), false);
        assert.equal(db.readScope.getStore(), undefined);
        resolve(await db.one('SELECT 17 AS value'));
      } catch (err) { reject(err); }
    }, 10);
  });
  await db.tx(async () => {
    db.readScope.run({ replica: true }, () => wake.schedule());
    assert.equal(db.inTransaction(), true);
  });
  // A worker's unref'ed timer alone should not keep a stopped service alive.
  const keepAlive = setTimeout(() => {}, 5000);
  try { assert.equal((await completed).value, 17); }
  finally { clearTimeout(keepAlive); wake.cancel(); }
});

test('a burst wakes once, stop cancels pending work, and restart can wake again', async () => {
  let calls = 0;
  const wake = wakeup(() => { calls++; }, 1);
  wake.schedule();
  wake.schedule();
  await delay(20);
  assert.equal(calls, 1);
  wake.schedule();
  wake.cancel();
  await delay(20);
  assert.equal(calls, 1);
  wake.schedule();
  await delay(20);
  assert.equal(calls, 2);
});
