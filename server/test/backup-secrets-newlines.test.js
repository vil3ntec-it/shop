'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const { Readable } = require('node:stream');
const { pipeline } = require('node:stream/promises');
const secrets = require('../src/lib/backup-secrets');
const key = secrets.keyStateFor('a'.repeat(64));

for (const nl of ['\n', '\r\n']) {
  test(`pg_dump ${nl === '\n' ? 'LF' : 'CRLF'}: seal and restore secrets while preserving unrelated bytes`, async () => {
    const prefix = `-- dump${nl}${nl}COPY public.app_config (key, value, updated_at) FROM stdin;${nl}`;
    const publicRow = `site_title\tخانه\t123${nl}`;
    const suffix = `\\.${nl}${nl}COPY public.other_table (value) FROM stdin;${nl}untouched${nl}\\.${nl}`;
    const input = Buffer.from(prefix + publicRow + `email_pass\tprivate-test-value\\r\\nline\t123${nl}` + suffix);
    for (const size of [1, 2, 3, 7, 64, input.length]) {
      const chunks = [];
      for (let i = 0; i < input.length; i += size) chunks.push(input.subarray(i, i + size));
      const transform = secrets.sealStream(key);
      const output = [];
      await pipeline(Readable.from(chunks), transform, async (stream) => {
        for await (const chunk of stream) output.push(chunk);
      });
      const text = Buffer.concat(output).toString('utf8');
      assert.ok(text.startsWith(prefix + publicRow));
      assert.ok(text.endsWith(suffix));
      assert.equal(text.includes('private-test-value'), false);
      assert.equal(transform.report.sealed, 1);
      const row = text.split(nl).find((line) => line.startsWith('sealed:email_pass\t')).split('\t');
      assert.equal(row[2], '123');
      assert.equal(secrets.openValue(key, 'email_pass', row[1]), 'private-test-value\r\nline');
    }
  });
}
