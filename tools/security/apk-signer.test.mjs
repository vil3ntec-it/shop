import test from 'node:test';
import assert from 'node:assert/strict';
import { requireDistributionSigner } from './apk-signer.mjs';

const cert = 'ab'.repeat(32);
const report = (n, value) => `Signer #${n} certificate SHA-256 digest: ${value}\n`;
test('verifies a single certificate from apksigner', () => {
  requireDistributionSigner(cert.toUpperCase(), report(1, cert));
});
test('rejects development, missing, wrong and multiple signing identities', () => {
  const dev = 'e6f4df44b118356e63064bb4029e5c81f6f6ce6a02b77889d60f8c2f5dc1fe5f';
  for (const [expected, result] of [
    [dev, report(1, dev)], ['', report(1, cert)], [cert, ''],
    [cert, report(1, 'ef'.repeat(32))], [cert, report(1, cert) + report(2, cert)],
  ]) assert.throws(() => requireDistributionSigner(expected, result));
});

import { readFileSync } from 'node:fs';
import { walk } from './workflow-guard.mjs';

const workflow = readFileSync(new URL('../../.github/workflows/tohid-native.yml', import.meta.url), 'utf8');
const rows = walk(workflow);
const field = (job, key) => rows.find(row => row.path.join('/') === 'jobs/' + job && row.key === key)?.value;
test('candidate is artifact-only and production credentials are restricted to the main release job', () => {
  for (const job of ['build', 'play', 'customer', 'publish']) assert.match(field(job, 'if'), /inputs\.channel != 'bazaar-candidate'/);
  assert.match(field('bazaar', 'environment'), /workflow_dispatch.*refs\/heads\/main.*'stable'.*'bazaar-signing'.*'android-build-checks'/);
  for (const row of rows.filter(row => row.line.includes('secrets.BAZAAR_'))) {
    assert.equal(row.path[1], 'bazaar');
    assert.match(row.line, /env\.MARKET_SIGNING == 'true'/);
  }
  assert.match(field('publish','needs'), /build, bazaar/);
});
test('PR workflows mask direct and Play keystore secrets before passing them to build tools', () => {
  for (const name of ['tohid-admin', 'tohid-native', 'tohid-native-preview']) {
    const yml = readFileSync(new URL(`../../.github/workflows/${name}.yml`, import.meta.url), 'utf8');
    const refs = yml.split(/\r?\n/).filter(line => /secrets\.TOHID_(?:PLAY_)?KEY(?:STORE|_)/.test(line));
    assert.ok(refs.length, name);
    for (const line of refs) assert.match(line, /github\.event_name != 'pull_request' && secrets\./);
  }
});
test('locally held Bazaar keys do not block direct stable releases', () => {
  assert.match(field('bazaar', 'environment'), /vars\.BAZAAR_CI_SIGNING == 'true'/);
  assert.match(workflow, /MARKET_SIGNING: .*vars\.BAZAAR_CI_SIGNING == 'true'/);
  assert.match(workflow, /BAZAAR_SIGNED: .*needs\.bazaar\.outputs\.market_signed/);
  assert.equal(workflow.split("if: env.CHANNEL == 'stable' && env.BAZAAR_SIGNED == 'true'").length - 1, 2);
  assert.match(workflow, /if \[\[ "\$BAZAAR_SIGNED" == true \]\]; then up MyShop-Bazaar\.apk; fi/);
});

test('Build Tools 37 report verifies the same identity and rejects ambiguous certificates', () => {
  const modern = report(1, cert).replace('Signer #1', 'V3.0 Signer:');
  requireDistributionSigner(cert, 'V3.0 Signer: certificate DN: CN=KARMOD3\r\n' + modern.trim() + '\r\n');
  for (const invalid of [modern + report(1, cert), modern + modern, modern.replace(cert, 'de'.repeat(32)),
    modern.replace('V3.0', 'Unknown'), modern + report(2, 'unknown')]) {
    assert.throws(() => requireDistributionSigner(cert, invalid));
  }
});
