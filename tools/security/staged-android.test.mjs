import test from 'node:test';
import assert from 'node:assert/strict';
import { createHash } from 'node:crypto';
import { readFileSync } from 'node:fs';
import { target, verifyLocal, verifyBetaContinuity } from './staged-android.mjs';

const sha = 'a'.repeat(40);
const env = { GITHUB_EVENT_NAME:'push', GITHUB_REF:'refs/heads/main', GITHUB_SHA:sha,
  GITHUB_RUN_NUMBER:'101', TAG:'tohid-native-beta' };

test('local fallback is scoped to the correct main push, variant and build', () => {
  assert.equal(target(env,'release').name,'pending-release-' + sha + '-101.signed');
  assert.equal(target({...env,TAG:'tohid-native-preview'},'preview').name,'pending-preview-' + sha + '-101.signed');
  for (const override of [{GITHUB_EVENT_NAME:'pull_request'}, {GITHUB_EVENT_NAME:'workflow_dispatch'},
    {TAG:'tohid-native'}, {TAG:'tohid-native-preview'}, {GITHUB_REF:'refs/heads/dev'},
    {GITHUB_RUN_NUMBER:'../'}, {GITHUB_SHA:'short'}]) {
    assert.throws(() => target({...env,...override},'release'));
  }
});
test('reject corrupted, disposable or multi-signer APKs', () => {
  const bytes = Buffer.from('fixture');
  const asset = { size:bytes.length, digest:'sha256:' + createHash('sha256').update(bytes).digest('hex') };
  const cert = 'Signer #1 certificate SHA-256 digest: 031ccac4ec8477c50ba3168b1c5e08f00557c2110f88cbec79ae5ecc74aa3c0c\n';
  verifyLocal(asset,bytes,cert);
  assert.throws(() => verifyLocal(asset,Buffer.from('changed'),cert));
  assert.throws(() => verifyLocal(asset,bytes,cert.replace('031c','dead')));
  assert.throws(() => verifyLocal(asset,bytes,cert+cert));
});
test('both variants validate locally signed packages before publication', () => {
  for (const variant of ['release','preview']) {
    const file = readFileSync('.github/workflows/tohid-native' + (variant==='preview'?'-preview':'') + '.yml','utf8');
    const stage = file.indexOf('staged-android.mjs ' + variant);
    assert.ok(stage>0 && stage<file.indexOf('artifact-gate.mjs') && stage<file.indexOf('KARMOD3 coordinated beta'));
    assert.match(file,/steps\.local_apk\.outputs\.distribution == 'true'/);
    assert.ok(file.includes('versionName='));
  }
});

test('beta continuity requires two pinned signatures and only the known retired stable key', () => {
  const main = {GITHUB_EVENT_NAME:'push', GITHUB_REF:'refs/heads/main', GITHUB_SHA:'1'.repeat(40),
    GITHUB_RUN_NUMBER:'270', TAG:'tohid-native-beta', CHANNEL:'beta', PUBLISH:'true'};
  const beta = 'V3.0 Signer: certificate SHA-256 digest: 031ccac4ec8477c50ba3168b1c5e08f00557c2110f88cbec79ae5ecc74aa3c0c\n';
  const old = 'Signer #1 certificate SHA-256 digest: e6f4df44b118356e63064bb4029e5c81f6f6ce6a02b77889d60f8c2f5dc1fe5f\n';
  verifyBetaContinuity(main, beta, beta, old);
  for (const override of [{CHANNEL:'stable'}, {TAG:'tohid-native'}, {GITHUB_EVENT_NAME:'pull_request'}, {VERIFY_ONLY_CERT:'check'}, {PUBLISH:'false'}])
    assert.throws(() => verifyBetaContinuity({...main,...override}, beta, beta, old));
  for (const reports of [[old,beta,old], [beta,old,old], [beta,beta,old+old], [beta,beta,old.replace('e6f4','dead')], [beta+old,beta,old]])
    assert.throws(() => verifyBetaContinuity(main, ...reports));
});
