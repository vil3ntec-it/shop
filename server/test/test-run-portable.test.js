'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const { spawnSync } = require('node:child_process');

test('test runner loads all reporters from paths containing spaces on every platform', () => {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'runner portable '));
  try {
    const fixture = path.join(dir, 'sample tests.js');
    const output = path.join(dir, 'evidence.jsonl');
    fs.writeFileSync(fixture, "const t=require('node:test'); const a=require('node:assert/strict');\nt('portable pass',()=>{});\nt('portable fail',()=>a.fail('expected fixture failure'));\n");
    const env = { ...process.env, TEST_EVIDENCE_FILE: output, TEST_WATCHDOG_SECONDS: '30' };
    delete env.NODE_TEST_CONTEXT;
    delete env.TEST_POSTGRES_SHARD;
    const r = spawnSync(process.execPath, [path.join(__dirname, '../scripts/test-run.js'), '--test-concurrency=1', fixture],
      { encoding: 'utf8', env, timeout: 60_000 });
    assert.equal(r.status, 1, r.stdout + r.stderr);
    assert.match(r.stdout, /ok \d+ - portable pass/);
    assert.match(r.stdout, /not ok \d+ - portable fail/);
    assert.match(r.stdout, /expected fixture failure/);
    assert.doesNotMatch(r.stderr, /ERR_UNSUPPORTED_ESM_URL_SCHEME/);
    const rows = fs.readFileSync(output, 'utf8').trim().split('\n').map(JSON.parse);
    assert.ok(rows.some((x) => x.name === 'portable pass' && x.result === 'pass'));
    assert.ok(rows.some((x) => x.name === 'portable fail' && x.result === 'fail'));
  } finally { fs.rmSync(dir, { recursive: true, force: true }); }
});
