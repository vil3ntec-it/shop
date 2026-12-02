// The shipped updater accepts an X.509 SPKI public key and a P-256 ECDSA signature.
import { createPrivateKey, createPublicKey, sign, verify } from 'node:crypto';

try {
  const publicKey = createPublicKey({
    key: Buffer.from(process.env.TOHID_UPDATE_PUBLIC_KEY || '', 'base64'),
    format: 'der', type: 'spki',
  });
  const privateKey = createPrivateKey(process.env.UPDATE_SIGNING_KEY || '');
  const input = Buffer.from('Daily Shop stable release preflight');
  if (publicKey.asymmetricKeyType !== 'ec' || publicKey.asymmetricKeyDetails.namedCurve !== 'prime256v1'
      || !verify('sha256', input, publicKey, sign('sha256', input, privateKey))) {
    throw new Error();
  }
} catch {
  console.error('Stable delivery requires a matching P-256 update signing key and pinned public key.');
  process.exitCode = 1;
}
