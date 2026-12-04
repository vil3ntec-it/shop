import { execFileSync } from 'node:child_process';
import { pathToFileURL } from 'node:url';

const developmentCertificate = 'e6f4df44b118356e63064bb4029e5c81f6f6ce6a02b77889d60f8c2f5dc1fe5f';

export function requireDistributionSigner(expected, report) {
  const certificate = (expected || '').toLowerCase();
  if (!/^[0-9a-f]{64}$/.test(certificate) || certificate === developmentCertificate) {
    throw new Error('Configure an independent distribution certificate');
  }
  const signers = [...report.matchAll(/^Signer #\d+ certificate SHA-256 digest: ([\da-f]{64})\s*$/gim)];
  if (signers.length !== 1 || signers[0][1].toLowerCase() !== certificate) {
    throw new Error('Unexpected APK signing certificate');
  }
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const [tool, apk] = process.argv.slice(2);
  // A printed certificate is meaningful only when apksigner successfully verifies the APK.
  const report = execFileSync(tool, ['verify', '--print-certs', apk], { encoding: 'utf8' });
  requireDistributionSigner(process.env.EXPECTED_CERT, report);
}
