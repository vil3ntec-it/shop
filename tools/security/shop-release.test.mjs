import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { checkBatch } from './shop-release.mjs';

const sha = 'a'.repeat(40);
const version = '3.2.267';
const names = ['tohid-native','tohid-native-preview','tohid-desktop','ios-spike'];
const marker = 'KARMOD3 coordinated beta';
function fixture() {
  const runs = names.map((name, id) => ({
    path: '.github/workflows/' + name + '.yml', id, head_branch: 'main', event: 'push',
    head_sha: sha, conclusion: id === 3 ? 'success' : null,
  }));
  const steps = runs.map(() => ({ name: marker, status: 'in_progress' }));
  const artifact = { name: 'KARMOD3-iPhone-simulator-' + version, expired: false, size_in_bytes: 1 };
  const api = async path => {
    if (path.startsWith('/actions/runs?')) return { workflow_runs: runs };
    if (path === '/commits/main') return { sha };
    if (path === '/actions/runs/3/artifacts') return { artifacts: [artifact] };
    const job = path.match(/^\/actions\/runs\/(\d+)\/jobs\?/);
    assert.ok(job, path);
    return { jobs: [{ steps: [steps[job[1]]] }] };
  };
  return { runs, steps, artifact, api };
}

test('every main push builds all platforms using the shared public version', () => {
  for (const name of names) {
    const file = readFileSync('.github/workflows/' + name + '.yml', 'utf8').replaceAll('\r','');
    const push = file.split('\n  push:\n')[1].split(/\n  \w+:/)[0];
    assert.match(push, /\bmain\b/);
    assert.doesNotMatch(push, /paths(-ignore)?:/);
    assert.match(file, /bash core\/shop-version\.sh/);
    if (name === 'ios-spike') {
      assert.ok(file.includes('KARMOD3-iPhone-simulator-${{ env.SHOP_VERSION }}'));
      assert.ok(file.includes('MARKETING_VERSION="$SHOP_VERSION"'));
      assert.ok(file.includes('CURRENT_PROJECT_VERSION="$GITHUB_RUN_NUMBER"'));
    } else {
      assert.match(file, /actions: read/);
      assert.ok(file.includes('node ') && file.includes('tools/security/shop-release.mjs'));
      assert.ok(file.indexOf(marker) > 0 && file.indexOf(marker) < file.indexOf('/git/refs/tags/'), name);
      if (name.startsWith('tohid-native')) assert.match(file, /steps\.signing\.outputs\.distribution != 'true'/);
    }
  }
});

test('allow one revision, including publishers already through the gate', async () => {
  const { runs, steps, api } = fixture();
  runs[0].conclusion = 'success';
  steps[0] = { name: marker, status: 'completed', conclusion: 'success' };
  assert.equal((await checkBatch(api, sha, version)).ready, true);
});
test('do not release when a platform is queued, skipped, from a PR or from another revision', async () => {
  for (const patch of [{head_sha:'old'}, {head_branch:'other'}, {event:'pull_request'}]) {
    const { runs, api } = fixture();
    Object.assign(runs[0], patch);
    assert.equal((await checkBatch(api,sha,version)).ready,false);
  }
  const { steps, runs, api } = fixture();
  steps[1].status = 'queued';
  assert.equal((await checkBatch(api,sha,version)).ready,false);
  steps[1] = {name:marker, status:'completed',conclusion:'skipped'};
  runs[1].conclusion = 'success';
  await assert.rejects(checkBatch(api,sha,version),/skipped/);
});
test('fail closed on cancelled or failed runs; allow a successful retry', async () => {
  const { runs, api } = fixture();
  for (const outcome of ['cancelled','failure','timed_out']) {
    runs[2].conclusion = outcome;
    await assert.rejects(checkBatch(api,sha,version),/tohid-desktop/);
  }
  runs[2].conclusion = null;
  assert.equal((await checkBatch(api,sha,version)).ready,true);
});
test('require an actual matching simulator artifact and reject stale reruns', async () => {
  const { runs, api, artifact } = fixture();
  runs[3].conclusion = 'cancelled';
  assert.equal((await checkBatch(api,sha,version)).ready,false);
  runs[3].conclusion = null;
  assert.equal((await checkBatch(api,sha,version)).ready,false);
  runs[3].conclusion = 'success';
  await assert.rejects(checkBatch(api,sha,'3.2.266'), /simulator/);
  artifact.expired = true;
  await assert.rejects(checkBatch(api,sha,version), /simulator/);
  artifact.expired = false;
  await assert.rejects(checkBatch(p => p === '/commits/main' ? {sha:'new'} : api(p),sha,version), /Superseded/);
});

test('a cancelled Mac can fail the workflow while the gate waits for an actual success', async () => {
  const { runs, api } = fixture();
  runs[3].conclusion = 'failure';
  const jobs = [{ conclusion: 'cancelled' }, { conclusion: 'skipped' }];
  const retry = path => path.startsWith('/actions/runs/3/jobs?') ? { jobs } : api(path);
  assert.equal((await checkBatch(retry, sha, version)).ready, false);
  jobs.push({ conclusion: 'failure' });
  await assert.rejects(checkBatch(retry, sha, version), /ios-spike ended with failure/);
  runs[3].conclusion = 'success';
  assert.equal((await checkBatch(retry, sha, version)).ready, true);
});
