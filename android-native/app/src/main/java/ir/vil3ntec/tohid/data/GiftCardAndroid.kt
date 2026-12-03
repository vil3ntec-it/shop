package ir.vil3ntec.tohid.data

import android.content.Context
import ir.vil3ntec.tohid.core.ledger.AppendOnce

/**
 *  PAY-24 — «کارتِ هدیه و اعتبارِ فروشگاه» در صندوقِ **همین دستگاه** (پروندهٔ `tohid-policy`، کلیدِ `gift_cards`، کنارِ
 *  `SpecialOrderPref`). پیش‌فرض **خاموش**: نه دکمه‌ای، نه روشِ پرداختی — صندوق، فاکتور، برگشت و همگام‌سازی همان امروز
 *  (`GiftCardOffTest`). خواندنِ کارت‌ها و اثرشان در دخل و برگشت به این تنظیم بسته نیست (داده است؛ `GiftCards`).
 */
object GiftCardPref {

  private const val KEY = "gift_cards"

  private fun prefs(context: Context) = context.applicationContext.getSharedPreferences("tohid-policy", Context.MODE_PRIVATE)

  fun on(context: Context): Boolean = runCatching { prefs(context).let { if (it.contains(KEY)) it.getBoolean(KEY, false) else BusinessDesks.defaultPolicy(context, KEY) } }.getOrDefault(false)

  fun set(context: Context, on: Boolean) {
    prefs(context).edit().putBoolean(KEY, on).apply()
  }

  sealed interface Saved {
    /** نوشته شد؛ [again] ⇒ همین کلید پیش‌تر نشسته بود و چیزی نوشته نشد */
    data class Ok(val again: Boolean, val code: String?) : Saved
    data class Bad(val code: String) : Saved
    /** قفلِ نرم یا دیسک — پیامش از `AppRoot` (`ShopStore.blocked`/`diskError`) */
    data object NotSaved : Saved
  }

  /**
   *  ⛔ فروشِ کارت فقط این‌جا: زیرِ قفلِ موتور روی دفترِ همین لحظهٔ **دیسک** (`DebtEntry.ledgerNow`، همان راهِ
   *  `SpecialOrderPref.record`)، تا کدی که دستگاهِ دیگر همین حالا فروخت دوباره ثبت نشود. [key] شناسهٔ رویداد است که
   *  پنجره هنگامِ باز شدن می‌سازد ⇒ دو ضربه یک ثبت.
   */
  suspend fun issue(store: ShopStore, key: String, code: String, amountMinor: Long, today: String, now: Long, by: String?): Saved =
    append(store, key) { cur, k -> GiftCards.issue(cur, k, code, amountMinor, today, now, by) }

  /** PRM-14 — شارژِ دوباره، همان راهِ [issue] (دفترِ همین لحظهٔ دیسک، کلیدِ پنجره ⇒ دو ضربه یک شارژ) */
  suspend fun recharge(store: ShopStore, key: String, code: String, amountMinor: Long, today: String, now: Long, by: String?): Saved =
    append(store, key) { cur, k -> GiftCards.recharge(cur, k, code, amountMinor, today, now, by) }

  /** باطل کردن با دلیل؛ [allowed] از `ShopRole.canCancelSale` (همان `sales.cancel`) — بی اجازه هیچ چیز نوشته نمی‌شود */
  suspend fun void(store: ShopStore, key: String, code: String, reason: String, allowed: Boolean, today: String, now: Long, by: String?): Saved {
    if (!allowed) return Saved.Bad(GiftCards.NOT_ALLOWED)
    return append(store, key) { cur, k -> GiftCards.void(cur, k, code, reason, allowed, today, now, by) }
  }

  /**
   *  PRM-15 — اعطای دستیِ اعتبار (`GiftCards.grantCredit`)، همان راهِ [issue]: زیرِ قفلِ موتور روی دفترِ همین لحظهٔ دیسک و
   *  با کلیدِ پنجره ⇒ دو ضربه یک ردیف. [decision] تصمیمِ `sales.discount` برای همین مبلغ (`ShopRole.decide`)؛ «مجاز»
   *  بی‌واسطه، «نیازمندِ تأیید» فقط با [approval] ِ مدیر/صاحبِ دیگر (`StoreCredit.approves`)؛ جز این هیچ چیز نوشته نمی‌شود.
   */
  suspend fun grant(
    store: ShopStore, key: String, debtorId: String, amountMinor: Long, reason: String, decision: String,
    today: String, now: Long, by: String?, approval: ir.vil3ntec.tohid.core.pay.StoreCredit.Approval? = null,
  ): Saved {
    var bad: String? = null
    var again = false
    val out = AppendOnce.append<ShopData>(
      key, GiftCards::hasGrant,
      { cur, k ->
        when (val g = GiftCards.grantCredit(cur, k, debtorId, amountMinor, reason, decision, today, now, by, approval)) {
          is GiftCards.Granted.Ok -> { again = g.again; g.data.takeUnless { g.again } }
          is GiftCards.Granted.Bad -> { bad = g.code; null }
        }
      },
    ) { t -> store.update { mem -> t(DebtEntry.ledgerNow(store, mem)) } }
    return when (out) {
      is AppendOnce.Outcome.Wrote -> Saved.Ok(again = false, code = null)
      AppendOnce.Outcome.Already -> Saved.Ok(again = true, code = null)
      AppendOnce.Outcome.Skipped -> bad?.let { Saved.Bad(it) } ?: if (again) Saved.Ok(again = true, code = null) else Saved.NotSaved
      AppendOnce.Outcome.Unread -> Saved.Bad("UNREAD")
      AppendOnce.Outcome.Unsaved -> Saved.NotSaved
    }
  }

  private suspend fun append(store: ShopStore, key: String, op: (ShopData, String) -> GiftCards.Issued): Saved {
    var bad: String? = null
    var made: String? = null
    val out = AppendOnce.append<ShopData>(
      key, GiftCards::hasRow,
      { cur, k ->
        when (val b = op(cur, k)) {
          is GiftCards.Issued.Ok -> { made = b.event.code; b.data.takeUnless { b.again } }
          is GiftCards.Issued.Bad -> { bad = b.code; null }
        }
      },
    ) { t -> store.update { mem -> t(DebtEntry.ledgerNow(store, mem)) } }
    return when (out) {
      is AppendOnce.Outcome.Wrote -> Saved.Ok(again = false, code = made)
      AppendOnce.Outcome.Already -> Saved.Ok(again = true, code = null)
      AppendOnce.Outcome.Skipped -> bad?.let { Saved.Bad(it) } ?: if (made != null) Saved.Ok(again = true, code = null) else Saved.NotSaved
      AppendOnce.Outcome.Unread -> Saved.Bad("UNREAD")
      AppendOnce.Outcome.Unsaved -> Saved.NotSaved
    }
  }
}
