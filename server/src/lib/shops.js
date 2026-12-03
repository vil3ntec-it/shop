'use strict';
/**
 * دکان‌ها و اعضا.
 *
 * قاعده‌ی کلیدی: shop_id هرگز از بدنه‌ی درخواست خوانده نمی‌شود.
 * سرور خودش از روی کاربرِ توکن، عضویت او را پیدا می‌کند. به همین دلیل
 * کسی نمی‌تواند با فرستادن shop_id دیگری به اطلاعات دکان دیگر برسد.
 */
const { one, many, tx, newId, now } = require('../db');
const { forbidden, notFound, conflict, badRequest } = require('../middleware/errors');
const { can } = require('./permissions');

/**
 * عضویتِ فعالِ کاربر.
 *
 * ── دکانِ فعالِ نشست (بندِ ۲۹.۲ قاعدهٔ ۱، مهاجرتِ ۰۹۷) ────────────────
 * بی `shopId`: همان قاعدهٔ همیشگی — اول دکانی که صاحبش است، بعد قدیمی‌ترین.
 * با `shopId` (از `tokens.shop_id`ِ نشست، **هرگز** از بدنه/سرآیندِ
 * درخواست): فقط عضویتِ فعال در **همان** دکان، وگرنه null — هیچ‌وقت
 * بی‌صدا به دکانِ دیگر نمی‌افتد.
 */
// An invited employee can have an additional workspace as their only membership.
// Owners and users with several memberships still need to select additional workspaces explicitly.
async function membershipOf(userId, { shopId = null } = {}) {
  return one(
    `SELECT m.*, s.name AS shop_name, s.status AS shop_status, s.owner_user_id, s.business_type, s.workspace_request_id
       FROM shop_members m
       JOIN shops s ON s.id = m.shop_id
      WHERE m.user_id = $1 AND m.status = 'active' AND s.status = 'active'
        AND (m.shop_id = $2::text OR ($2::text IS NULL AND (
          s.workspace_request_id IS NULL OR (
            m.role <> 'owner' AND NOT EXISTS (
              SELECT 1 FROM shop_members other
               WHERE other.user_id = m.user_id AND other.status = 'active' AND other.shop_id <> m.shop_id
            )
          )
        )))
      ORDER BY (m.role = 'owner') DESC, m.created_at ASC
      LIMIT 1`,
    [userId, shopId || null]
  );
}

/** دکانی که این نشست برگزیده — فقط از ردیفِ خودِ توکن. */
function sessionShopOf(tokenRow) {
  return (tokenRow && tokenRow.shop_id) || null;
}

/** همهٔ دکان‌هایی که کاربر عضوِ فعالشان است — برای «انتخابِ دکان». */
async function membershipsOf(userId) {
  return many(
    `SELECT m.shop_id, m.role, s.name AS shop_name, s.business_type
       FROM shop_members m
       JOIN shops s ON s.id = m.shop_id
      WHERE m.user_id = $1 AND m.status = 'active' AND s.status = 'active'
      ORDER BY (m.role = 'owner') DESC, m.created_at ASC`,
    [userId]
  );
}

/** عضویت لازم است؛ اگر نبود خطای روشن می‌دهد. */
async function requireMembership(userId) {
  const m = await membershipOf(userId);
  if (!m) throw notFound('برای این حساب دکانی ثبت نشده است', 'no_shop');
  return m;
}

function assertWorkspace(header, shopId, explicit) {
  if ((header !== undefined || explicit) && header !== shopId) {
    throw conflict('محیط کاری درخواست با نشست هماهنگ نیست؛ دفتر را دوباره باز کنید', 'workspace_mismatch');
  }
}

function assertCan(member, permission) {
  if (!can(member.role, permission)) {
    throw forbidden('این کار در حد دسترسی شما نیست', 'permission_denied');
  }
}

/** ساخت دکان — سازنده مالک می‌شود. هر کاربر یک دکان می‌سازد. */
async function createShop(userId, name, installUid, workspace = null) {
  const existing = await membershipOf(userId);
  if (existing && !workspace) throw conflict('این حساب از قبل عضو یک دکان است', 'already_member');
  //  فاز ۳: عضوِ دکانی که مدیر بسته (تعلیق، بایگانی، درخواستِ حذف) با ساختنِ دکانِ تازه دورش نمی‌زند
  //  (دورهٔ آزمایشیِ تازه). همان قاعدهٔ «هر کاربر یک دکان».
  const holds = require('./shop-holds');
  const block = await holds.blockFor(userId);
  if (block) throw holds.blockError(block);

  return tx(async (c) => {
    //  ⛔ ممیزیِ ۳۵ (B8): «هر کاربر یک دکان» بشمار-بعد-بنویس بود — هشت POST ِ هم‌زمان هشت دکان (و هشت دورهٔ
    //  آزمایشیِ تازه) می‌ساخت (PostgreSQL). همان قفلِ حسابِ پیوستن با کد (`staff-codes.js`) ⇒ ساختن و پیوستن هم پشتِ هم.
    await c.query('SELECT pg_advisory_xact_lock(hashtext($1))', [`staff-join-user:${userId}`]);
    if (workspace) {
      const owner = (await c.query(
        "SELECT 1 FROM shops s JOIN shop_members m ON s.id=m.shop_id WHERE s.id=$1 AND s.owner_user_id=$2 AND m.user_id=$2 AND m.role='owner' AND m.status='active' AND s.status='active' FOR SHARE OF s,m",
        [workspace.fromShopId, userId]
      )).rows[0];
      if (!owner) throw forbidden('ساخت محیط تازه فقط برای صاحب دکان است', 'owner_required');
      await require('./business-catalog').requireType(c, workspace.type, workspace.audience);
      const prior = (await c.query('SELECT * FROM shops WHERE owner_user_id=$1 AND workspace_request_id=$2', [userId, workspace.requestId])).rows[0];
      if (prior) {
        if (prior.business_type !== workspace.type || prior.status !== 'active') throw conflict('درخواست ساخت قبلاً استفاده شده است', 'workspace_request_conflict');
        return prior;
      }
    }
    const taken = (await c.query(
      `SELECT 1 FROM shop_members m JOIN shops s ON s.id = m.shop_id
        WHERE m.user_id = $1 AND m.status = 'active' AND s.status = 'active' LIMIT 1`, [userId]
    )).rows[0];
    if (taken && !workspace) throw conflict('این حساب از قبل عضو یک دکان است', 'already_member');
    const t = now();
    const shopId = newId(workspace ? 'shp_w' : 'shp');
    await c.query(
      `INSERT INTO shops (id, owner_user_id, name, status, created_at, updated_at, business_type, workspace_request_id)
       VALUES ($1,$2,$3,'active',$4,$4,$5,$6)`,
      [shopId, userId, name || 'دکان من', t, workspace?.type || 'retail', workspace?.requestId || null]
    );
    if (workspace || installUid === null) {
      await c.query('UPDATE shops SET trial_started_at=0 WHERE id=$1', [shopId]);
    } else if (installUid) {
      // Only the installation on the authenticated session can claim the introductory offer.
      const claim = await c.query(
        `INSERT INTO shop_trial_install(install_key,identity_key)
         SELECT sha256(convert_to(salt.value::text || ':install:' || $2,'UTF8')), s.trial_identity_key
           FROM shops s CROSS JOIN shop_trial_salt salt WHERE s.id=$1
         ON CONFLICT(install_key) DO UPDATE SET identity_key=shop_trial_install.identity_key
         RETURNING identity_key`, [shopId, installUid]);
      await c.query(
        'UPDATE shops SET trial_started_at=0 WHERE id=$1 AND trial_identity_key <> $2',
        [shopId, claim.rows[0].identity_key]);
    }
    await c.query(
      `INSERT INTO shop_members (id, shop_id, user_id, role, status, created_at, updated_at)
       VALUES ($1,$2,$3,'owner','active',$4,$4)`,
      [newId('mem'), shopId, userId, t]
    );
    await c.query('INSERT INTO shop_rev (shop_id, last_rev) VALUES ($1, 0)', [shopId]);
    await c.query(
      'INSERT INTO shop_settings (shop_id, data, rev, updated_at) VALUES ($1, $2, 0, $3)',
      [shopId, '{}', t]
    );
    return c.query('SELECT * FROM shops WHERE id=$1', [shopId]).then(r => r.rows[0]);
  });
}

async function getShop(shopId) {
  const s = await one('SELECT * FROM shops WHERE id=$1', [shopId]);
  if (!s) throw notFound('دکان پیدا نشد', 'shop_not_found');
  return s;
}

async function updateShop(shopId, patch) {
  const t = now();
  const s = await one(
    'UPDATE shops SET name = COALESCE($2, name), updated_at = $3 WHERE id = $1 RETURNING *',
    [shopId, patch.name ?? null, t]
  );
  if (!s) throw notFound('دکان پیدا نشد', 'shop_not_found');
  return s;
}

/** اعضای دکان همراه نام و شماره — برای صفحه‌ی «شاگردها». */
async function members(shopId) {
  return many(
    `SELECT m.id, m.user_id, m.role, m.status, m.created_at,
            u.name, u.phone, u.email, u.last_login_at
       FROM shop_members m
       JOIN users u ON u.id = m.user_id
      WHERE m.shop_id = $1 AND m.status <> 'removed'
      ORDER BY (m.role='owner') DESC, (m.role='manager') DESC, m.created_at ASC`,
    [shopId]
  );
}

async function memberCount(shopId) {
  const r = await one(
    `SELECT COUNT(*)::int AS n FROM shop_members WHERE shop_id=$1 AND status='active'`, [shopId]
  );
  return r.n;
}

/** تغییر وضعیت یا نقش یک عضو — مالک را نمی‌توان حذف یا کم‌دسترسی کرد. */
/**
 * عضو را با شناسه‌ی **عضویت** یا شناسه‌ی **کاربر** پیدا می‌کند.
 *
 * ⛔ تا امروز فقط شناسه‌ی عضویت را می‌پذیرفت — در حالی که فهرستِ
 * `‎/shop/members‎` هر دو را می‌دهد و نسخه‌ی وب دکمه‌ی «حذف» را به
 * `userId` می‌بندد. یعنی هر حذفی از سایت «این عضو در دکان شما نیست»
 * می‌گرفت، بی آن‌که هیچ‌کدامشان اشتباه کرده باشند.
 */
async function findMember(shopId, idOrUserId) {
  return one(
    'SELECT * FROM shop_members WHERE shop_id=$2 AND (id=$1 OR user_id=$1)',
    [idOrUserId, shopId]
  );
}

/**
 * @param {{by?: string, ip?: string}} [actor] چه کسی (برای سابقهٔ باطل شدنِ رازِ دستگاه)
 */
async function updateMember(shopId, memberId, patch, { by = '', ip = '' } = {}) {
  const m = await findMember(shopId, memberId);
  if (!m) throw notFound('این عضو در دکان شما نیست', 'member_not_found');
  memberId = m.id;
  if (m.role === 'owner') throw badRequest('صاحب دکان را نمی‌توان تغییر داد', 'owner_immutable');

  const role = patch.role && require('./permissions').STAFF_ROLES.includes(patch.role) ? patch.role : m.role;
  const status = patch.status && ['active', 'suspended', 'removed'].includes(patch.status)
    ? patch.status : m.status;

  const deviceKeys = require('./staff-device-keys');
  //  ⛔ با حذف یا تعلیق، نشست‌های آن شخص و رازهای دستگاهش در همین دکان در **همان تراکنش** باطل می‌شوند: پس از
  //  برگشتن (یا دوباره فعال شدن) دستگاهش فقط با کدِ تازهٔ صاحب برمی‌گردد. فروش و سابقه‌اش دست نمی‌خورد.
  const { row, keys } = await tx(async (c) => {
    const updated = (await c.query(
      'UPDATE shop_members SET role=$3, status=$4, updated_at=$5 WHERE id=$1 AND shop_id=$2 RETURNING *',
      [memberId, shopId, role, status, now()]
    )).rows[0];
    if (status === 'active') return { row: updated, keys: deviceKeys.NONE };
    await c.query('UPDATE tokens SET revoked_at=$1 WHERE subject_id=$2 AND revoked_at IS NULL', [now(), m.user_id]);
    //  SR45-3: PIN ِ صندوقِ او هم و نوبتِ بازش (STF-04) — «پشتِ دستگاه» پس از رفتن او نیست
    await require('./till-pin').memberGone(c, shopId, memberId);
    return {
      row: updated,
      keys: await deviceKeys.revokeIn(c, {
        shopId, userIds: [m.user_id], reason: status === 'suspended' ? 'member_suspended' : 'member_removed', by, ip,
      }),
    };
  });
  await keys.afterCommit();
  if (status !== 'active') {
    //  O-01: گوشیِ او دیگر هیچ پوشی از این دکان نمی‌گیرد (کالا تمام شد، سفارشِ تازه…) — توکن کهنه با دلیل
    await require('./push').revokeMember(shopId, m.user_id, status === 'suspended' ? 'member_suspended' : 'member_removed');
  }
  //  ⛔ S78: سوکتِ زندهٔ او هم در همین درخواست — برداشتن/تعلیق (نشست رفت) و
  //  تغییرِ نقش (دسترسی عوض شد) هر دو؛ دکان‌های دیگرش با همان نقش دست نمی‌خورند
  await require('./sync-v1-live').accessChanged({ userId: m.user_id });
  return row;
}

module.exports = {
  assertWorkspace, membershipOf, membershipsOf, sessionShopOf, requireMembership, assertCan, createShop, getShop, updateShop,
  members, memberCount, updateMember, findMember,
};
