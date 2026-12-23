// Only main beta builds can accept a locally signed APK. The private key stays
// with the owner. Pending assets are never advertised as installable updates.
import { execFileSync } from 'node:child_process';
import { createHash } from 'node:crypto';
import { appendFileSync, readFileSync, renameSync } from 'node:fs';
import { setTimeout as sleep } from 'node:timers/promises';
import { pathToFileURL } from 'node:url';
import { developmentCertificate, requireCertificate, requireDistributionSigner } from './apk-signer.mjs';

const fingerprint = '031ccac4ec8477c50ba3168b1c5e08f00557c2110f88cbec79ae5ecc74aa3c0c';

export function target(env, variant) {
  const { GITHUB_SHA: sha, GITHUB_RUN_NUMBER: run, GITHUB_EVENT_NAME, GITHUB_REF, TAG } = env;
  const tag = { release: 'tohid-native-beta', preview: 'tohid-native-preview' }[variant];
  if (!tag || tag !== TAG || GITHUB_EVENT_NAME !== 'push' || GITHUB_REF !== 'refs/heads/main' ||
      !/^[a-f0-9]{40}$/.test(sha) || !/^[1-9]\d*$/.test(run)) throw Error('Invalid local signing target');
  return { tag, name: 'pending-' + variant + '-' + sha + '-' + run + '.signed',
    apk: 'android-native/app/build/outputs/apk/' + variant + '/app-' + variant + '.apk' };
}

export function verifyLocal(asset, bytes, report) {
  if (asset.size !== bytes.length || asset.digest !== 'sha256:' + createHash('sha256').update(bytes).digest('hex')) {
    throw Error('Local APK download integrity check failed');
  }
  requireDistributionSigner(fingerprint, report);
}

// Only the existing KARMOD3 beta can be updated under this key. The old stable
// has a retired development signer and cannot be upgraded with this beta.
export function verifyBetaContinuity(env, candidate, previous, stable) {
  target(env, 'release');
  if (env.CHANNEL !== 'beta' || env.PUBLISH !== 'true' || env.VERIFY_ONLY_CERT || env.PR_NUMBER) {
    throw Error('Expected a main beta publication');
  }
  requireDistributionSigner(fingerprint, candidate);
  requireDistributionSigner(fingerprint, previous);
  requireCertificate(developmentCertificate, stable);
}

async function main() {
  const [variant, signer] = process.argv.slice(2);
  if (variant === 'verify-beta-continuity') {
    const reports = process.argv.slice(4).map(file => execFileSync(signer, ['verify', '--print-certs', file], { encoding: 'utf8' }));
    verifyBetaContinuity(process.env, ...reports);
    return;
  }
  const { tag, name, apk } = target(process.env, variant);
  const { GITHUB_REPOSITORY: repo, GITHUB_SHA, GITHUB_ENV, GITHUB_OUTPUT } = process.env;
  const gh = (...args) => execFileSync('gh', args, { encoding: 'utf8', timeout: 120000 });
  const until = Date.now() + 105 * 60000;
  console.log('Waiting for local KARMOD3 signature: ' + name);
  while (Date.now() < until) {
    if (gh('api', 'repos/' + repo + '/commits/main', '--jq', '.sha').trim() !== GITHUB_SHA) {
      throw Error('Superseded by a newer main commit');
    }
    const release = JSON.parse(gh('api', 'repos/' + repo + '/releases/tags/' + tag));
    const asset = release.assets.find(a => a.name === name && a.state === 'uploaded');
    if (asset) {
      const tmp = apk + '.pending';
      gh('release', 'download', tag, '--repo', repo, '--pattern', name, '--output', tmp);
      const report = execFileSync(signer, ['verify', '--print-certs', tmp], { encoding: 'utf8' });
      verifyLocal(asset, readFileSync(tmp), report);
      // Package, version, code, license/update pins and content gates run next.
      renameSync(tmp, apk);
      appendFileSync(GITHUB_ENV, 'VERIFY_ONLY_CERT=\nPUBLISH=true\n');
      appendFileSync(GITHUB_OUTPUT, 'distribution=true\n');
      return;
    }
    await sleep(45000);
  }
  throw Error('No matching locally signed APK. Do not publish the disposable verification build.');
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  main().catch(e => { console.error('::error::' + e.message); process.exitCode = 1; });
}
