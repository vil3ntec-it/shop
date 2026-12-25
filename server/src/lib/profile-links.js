'use strict';

// Only publish profile destinations. No redirects, userinfo, ports or custom schemes.
const paths = {
  youtube: /^(?:www\.|m\.)?youtube\.com\/(?:@[^/]+|(?:channel|c|user)\/[^/]+)$/i,
  tiktok: /^(?:www\.)?tiktok\.com\/@[^/]+$/i,
  telegram: /^(?:t\.me|telegram\.me)\/(?:\+?[a-z0-9_\-]+|joinchat\/[a-z0-9_\-]+)$/i,
  instagram: /^(?:www\.)?instagram\.com\/[a-z0-9_.]+$/i,
};
function profileLinks(raw) {
  if (!raw || typeof raw !== 'object' || Array.isArray(raw)) throw Error('invalid_links');
  const clean = {};
  for (const [key, value] of Object.entries(raw)) {
    if (!Object.hasOwn(paths, key) || typeof value !== 'string') throw Error('invalid_links');
    const s = value.trim();
    if (!s) continue;
    if (s.length > 512 || /[\s\\]/.test(s)) throw Error('invalid_links');
    const u = new URL(s);
    const path = u.pathname.replace(/\/$/, '');
    if (u.protocol !== 'https:' || u.username || u.password || u.port || !paths[key].test(u.hostname + path) ||
        /%2f|%5c|%00|%0[ad]/i.test(path)) throw Error('invalid_links');
    clean[key] = u.origin + path;
  }
  return clean;
}
module.exports = { profileLinks };
