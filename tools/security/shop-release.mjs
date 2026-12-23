// Main builds run in parallel. Stop before touching any rolling tag unless
// the three publishers have reached this step on the very same revision.
// The iPhone job verifies an unsigned simulator build, never a TestFlight upload.
import { readFileSync } from 'node:fs';
import { setTimeout as sleep } from 'node:timers/promises';
import { pathToFileURL } from 'node:url';

const publishers = ['tohid-native', 'tohid-native-preview', 'tohid-desktop'];
const ios = 'ios-spike';
const marker = 'KARMOD3 coordinated beta';
const waiting = message => ({ ready: false, message });

export async function checkBatch(api, sha, version) {
  if (!/^\d+\.\d+\.\d+$/.test(version)) throw Error('Missing or invalid public version');
  const { workflow_runs: runs } = await api(
    '/actions/runs?event=push&branch=main&head_sha=' + sha + '&per_page=100');
  const pending = [];
  for (const name of [...publishers, ios]) {
    const run = runs.find(r => r.path === '.github/workflows/' + name + '.yml' &&
      r.head_sha === sha && r.head_branch === 'main' && r.event === 'push');
    if (!run) { pending.push(name); continue; }
    // A hosted Mac can lose its slot before starting. Keep peers behind the gate
    // during a capacity retry, without ever treating cancellation as success.
    if (name === ios && run.conclusion === 'cancelled') { pending.push(name); continue; }
    // A cancelled hosted Mac job can also produce a failed workflow. Only
    // wait for retry if no job failed. A successful build and its actual
    // versioned simulator artifact are still required below.
    if (name === ios && run.conclusion === 'failure') {
      const { jobs } = await api('/actions/runs/' + run.id + '/jobs?filter=latest&per_page=100');
      if (jobs.some(j => j.conclusion === 'cancelled') &&
          jobs.every(j => ['success', 'cancelled', 'skipped'].includes(j.conclusion))) {
        pending.push(name);
        continue;
      }
    }
    if (run.conclusion && run.conclusion !== 'success') {
      throw Error(name + ' ended with ' + run.conclusion + ': ' + run.html_url);
    }
    if (name === ios) {
      if (run.conclusion !== 'success') { pending.push(name); continue; }
      const { artifacts } = await api('/actions/runs/' + run.id + '/artifacts');
      if (!artifacts.some(a => a.name === 'KARMOD3-iPhone-simulator-' + version && !a.expired && a.size_in_bytes > 0)) {
        throw Error('No verified iPhone simulator artifact for ' + version);
      }
    } else {
      const { jobs } = await api('/actions/runs/' + run.id + '/jobs?filter=latest&per_page=100');
      const atGate = jobs.some(job => job.steps?.some(s => s.name === marker &&
        (s.status === 'in_progress' || s.conclusion === 'success')));
      if (!atGate && run.conclusion === 'success') throw Error(name + ' skipped release preparation');
      if (!atGate) pending.push(name);
    }
  }
  // A delayed rerun must never replace a newer batch.
  if ((await api('/commits/main')).sha !== sha) throw Error('Superseded by a newer main commit');
  return pending.length ? waiting('Waiting for ' + pending.join(', ')) : { ready: true };
}

async function github(path) {
  const { GITHUB_API_URL, GITHUB_REPOSITORY, GH_TOKEN } = process.env;
  for (let attempt = 0; ; attempt++) {
    const response = await fetch(GITHUB_API_URL + '/repos/' + GITHUB_REPOSITORY + path, {
      headers: { Authorization: 'Bearer ' + GH_TOKEN, Accept: 'application/vnd.github+json' },
      signal: AbortSignal.timeout(30000),
    }).catch(e => { if (attempt >= 3) throw e; });
    if (response?.ok) return response.json();
    if (response && (response.status < 500 || attempt >= 3)) throw Error(path + ' HTTP ' + response.status);
    await sleep(2000 * (attempt + 1));
  }
}

async function main() {
  const { GITHUB_SHA, SHOP_VERSION, GITHUB_EVENT_NAME, GITHUB_REF } = process.env;
  if (GITHUB_EVENT_NAME !== 'push' || GITHUB_REF !== 'refs/heads/main') throw Error('Expected main push');
  const version = SHOP_VERSION || readFileSync('out/version.txt', 'utf8').trim();
  const deadline = Date.now() + 140 * 60_000;
  let previous;
  while (Date.now() < deadline) {
    const result = await checkBatch(github, GITHUB_SHA, version);
    if (result.ready) {
      console.log('Coordinated beta ready: ' + version + ' ' + GITHUB_SHA);
      return;
    }
    if (previous !== result.message) console.log(result.message);
    previous = result.message;
    await sleep(45000);
  }
  throw Error('Timed out. No publication. ' + previous);
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  main().catch(e => { console.error('::error::' + e.message); process.exitCode = 1; });
}
