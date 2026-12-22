package ir.vil3ntec.tohid.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 *  مدل‌های API — شکلِ چیزی که با سرور رد و بدل می‌شود.
 *
 *  تا دیروز هر پاسخ یک `JsonObject` خام بود که تا داخلِ صفحه‌ها می‌رفت و
 *  همان‌جا با رشته‌های کلید («`accessToken`»، «`maxUses`») باز می‌شد. دو
 *  عیب داشت: غلطِ املاییِ یک کلید تا زمانِ اجرا معلوم نمی‌شد، و صفحه
 *  مجبور بود شکلِ API را بداند.
 *
 *  هر میدان مقدارِ پیش‌فرض دارد. سرورِ کمی قدیمی‌تر که میدانی را
 *  نمی‌فرستد نباید صفحه را بشکند — همان چیزی که قابلیتِ «کدِ ثابتِ دکان»
 *  را روی سرورهای قدیمی زمین می‌زد.
 */

/* ------------------------------ حساب و نشست ------------------------------ */

@Serializable
data class UserDto(
  val id: String = "",
  val name: String = "",
  val email: String? = null,
  val phone: String? = null,
  val createdAt: Long = 0,
  val hasPassword: Boolean = false,
) {
  /** چیزی که در صفحه کنارِ نام نشان داده می‌شود */
  val contact: String get() = phone?.takeIf { it.isNotBlank() } ?: email?.takeIf { it.isNotBlank() } ?: ""
}

@Serializable
data class ShopRefDto(
  val id: String = "",
  val name: String = "",
  val role: String = "staff",
  /**
   *  نقشِ واقعی (A16). سرور در `role` برای چهار نقشِ تازه «staff» می‌فرستد تا
   *  نسخهٔ قدیمِ برنامه دست‌کم مثلِ شاگرد ببندد؛ این نسخه نقشِ واقعی را از این‌جا می‌خواند.
   */
  val actualRole: String = "",
) {
  /** نقشی که برنامه به‌کار می‌برد — سرورِ قدیم `actualRole` ندارد */
  val effectiveRole: String get() = actualRole.ifBlank { role }
}

/**
 *  پاسخِ همهٔ راه‌های ورود — رمز، کد یک‌بارمصرف، گوگل، و رمزِ تازه.
 *  هر چهار مسیر دقیقاً همین شکل را برمی‌گردانند.
 */
@Serializable
data class SessionDto(
  val accessToken: String = "",
  val accessExpiresAt: Long = 0,
  val refreshToken: String? = null,
  val refreshExpiresAt: Long = 0,
  val deviceId: String? = null,
  val user: UserDto = UserDto(),
  val shop: ShopRefDto? = null,
  /** فقط در ورود با کد و گوگل می‌آید: حساب همین حالا ساخته شد یا نه */
  val created: Boolean = false,
) {
  val isValid: Boolean get() = accessToken.isNotBlank()
}

/**
 *  پاسخِ `GET /me` — حسابِ همین کاربر و دکانش.
 *
 *  ورودِ برنامه از `SessionDto` می‌آید، ولی آن یک عکسِ لحظهٔ ورود است.
 *  اگر روی گوشیِ دیگری نام یا شماره عوض شده باشد، فقط این می‌داند.
 */
@Serializable
data class MeDto(
  val user: UserDto = UserDto(),
  val shop: ShopRefDto? = null,
  val serverTime: Long = 0,
)

/** پاسخِ مسیرهایی که فقط حساب را برمی‌گردانند — مثل ویرایشِ پروفایل */
@Serializable
data class UserWrapDto(val user: UserDto = UserDto())

/**
 *  «حذفِ حساب» به دستِ خودِ کاربر — پیش‌نمایشِ بی نوشتنِ `GET /api/me/account/deletion`
 *  (`server/src/routes/account-deletion.js`؛ مرحله‌ها و سنجشِ نشانی: `AccountDeletion` ِ core).
 */
@Serializable
data class AccountDeletionDto(
  /** پرچمِ سراسریِ `account.self_delete` (پیش‌فرض خاموش ⇒ راهِ پشتیبانی) */
  val enabled: Boolean = false,
  /** مقدار غیرخالی ⇒ درخواست از پشتیبانی؛ null یعنی می‌شود */
  val blocked: String? = null,
  /** `email`، `phone` یا `id` — کدام نشانیِ حساب باید نوشته شود */
  val confirmWith: String = "email",
  val confirmValue: String = "",
  /** دکان‌هایی که با حساب می‌روند */
  val shops: List<Shop> = emptyList(),
) {
  @Serializable
  data class Shop(val name: String = "", val otherMembers: Int = 0)
}

/* ------------------------------ کد یک‌بارمصرف ------------------------------ */

@Serializable
data class OtpChallengeDto(
  val sent: Boolean = false,
  val destination: String = "",
  val expiresAt: Long = 0,
  /**
   *  ثانیه تا اجازهٔ درخواستِ دوباره.
   *
   *  ثانیه می‌آید نه ساعتِ مطلق، چون ساعتِ گوشی ممکن است با سرور جور
   *  نباشد. سرورِ قدیمی که این را نمی‌دهد، دو دقیقه فرض می‌شود.
   */
  val resendSeconds: Int = 120,
  /** فقط در سرورِ آزمایشی و وقتی هیچ راهِ ارسالی تنظیم نشده */
  val devCode: String? = null,
)

/* ------------------------------ ثبت‌نامِ سه‌مرحله‌ای ------------------------------ */

/**
 *  «بلیتِ ثبت‌نام» — پاسخِ پلهٔ دوم.
 *
 *  کد که درست بود، سرور به‌جای ساختنِ حساب یک بلیتِ کوتاه‌عمر می‌دهد که
 *  ایمیلِ تأییدشده را نگه می‌دارد. حساب در پلهٔ سوم — بعد از پذیرشِ
 *  شرایط — ساخته می‌شود.
 *
 *  چرا این‌طور: اگر حساب در پلهٔ دوم ساخته می‌شد، هر کس که وسطِ راه
 *  بیرون می‌رفت یک حسابِ نیم‌بند جا می‌گذاشت و ایمیلش هم «قبلاً ثبت شده»
 *  می‌شد — یعنی دفعهٔ بعد اصلاً نمی‌توانست ثبت‌نام کند.
 */
@Serializable
data class RegisterTicketDto(
  val ok: Boolean = false,
  val email: String = "",
  val ticket: String = "",
  val ticketExpiresAt: Long = 0,
)

/* ------------------------------ تنظیماتِ سرور ------------------------------ */

/**
 *  آنچه سرور دربارهٔ خودش می‌گوید.
 *
 *  با همین، روشن و خاموش کردنِ «ورود با گوگل» یا «ثبت‌نامِ باز» کارِ
 *  مدیرِ سرور است، نه دلیلی برای ساختنِ نسخهٔ تازهٔ برنامه.
 */
@Serializable
data class ServerConfigDto(
  val serverTime: Long = 0,
  val registrationOpen: Boolean = true,
  val googleClientId: String = "",
  //  ورود با اپل روی این سرور باز است (`APPLE_CLIENT_IDS`) — فقط برنامهٔ آیفون دکمه‌اش را دارد
  val appleLogin: Boolean = false,
  val otpEnabled: Boolean = true,
  val trialDays: Int = 0,
  val minAppVersion: String = "",
  //  آیا این سرور ثبت‌نامِ سه‌مرحله‌ایِ ایمیلی را دارد
  //  (`/auth/register/start` و دو پلهٔ بعدش)
  val emailSignup: Boolean = false,
  val termsVersion: String = "",
)

/** `POST /auth/apple/nonce` — nonce ِ یک‌بارمصرف و ده‌دقیقه‌ایِ سرور برای «ورود با اپل» ِ آیفون */
@Serializable
data class AppleNonceDto(val nonce: String = "", val expiresIn: Int = 0)

/* ------------------------------ دکان ------------------------------ */

/**
 *  دکان — آن‌طور که سرور می‌شناسدش.
 *
 *  `role` و `permissions` هم از سرور می‌آید نه از حدسِ برنامه: اجازه را
 *  سرور می‌دهد، و پنهان کردنِ یک دکمه در گوشی هیچ‌وقت «کنترلِ دسترسی»
 *  نبوده.
 */
@Serializable
data class ShopDto(
  val id: String = "",
  val name: String = "",
  val status: String = "active",
  val ownerUserId: String = "",
  val createdAt: Long = 0,
  val maxMembers: Int = 0,
)

/** پاسخِ «دکانِ من» — دکان به‌همراه نقش و اجازه‌های همین کاربر */
@Serializable
data class ShopStateDto(
  val shop: ShopDto? = null,
  val role: String? = null,
  val isOwner: Boolean = false,
  val permissions: List<String> = emptyList(),
  /** STF-01..03: لایه‌های مجوز برای `PermCore` (`ShopRole.rememberPolicy`) */
  val policy: kotlinx.serialization.json.JsonObject? = null,
  val memberCount: Int = 0,
  val serverTime: Long = 0,
  /** نقشِ واقعی (A16) — `role` برای نقش‌های تازه «staff» است تا نسخهٔ قدیم ببندد */
  val actualRole: String? = null,
) {
  val hasShop: Boolean get() = shop != null && shop.id.isNotBlank()

  /** نقشی که برنامه به‌کار می‌برد — سرورِ قدیم `actualRole` ندارد */
  val effectiveRole: String? get() = actualRole?.takeIf { it.isNotBlank() } ?: role
}

@Serializable
data class MemberDto(
  val id: String = "",
  val userId: String = "",
  val name: String = "",
  val phone: String = "",
  val email: String = "",
  val role: String = "staff",
  val status: String = "active",
  val joinedAt: Long = 0,
  val lastLoginAt: Long? = null,
) {
  val contact: String get() = phone.ifBlank { email }
}

@Serializable
data class MembersPageDto(
  val members: List<MemberDto> = emptyList(),
  /** سقفِ اعضا بر اساسِ اشتراک؛ صفر یعنی سرور چیزی نگفته */
  val maxMembers: Int = 0,
)

@Serializable
data class StaffCodeDto(
  val id: String = "",
  /** نشانهٔ کد — متنِ کامل فقط یک بار، هنگامِ ساخت، برمی‌گردد */
  val hint: String = "",
  val role: String = "staff",
  val status: String = "active",
  val maxUses: Int = 0,
  val usedCount: Int = 0,
  val expiresAt: Long? = null,
)

@Serializable
data class StaffCodesDto(val codes: List<StaffCodeDto> = emptyList())

/**
 *  پاسخِ ساخت یا عوض کردنِ کد — تنها جایی که متنِ کد دیده می‌شود.
 *  بعد از این، فقط `hint` می‌ماند.
 */
@Serializable
data class IssuedCodeDto(
  val code: String = "",
  val id: String = "",
  val role: String = "staff",
  val maxUses: Int = 0,
  val expiresAt: Long? = null,
  /** کدِ ثابتِ دکان است یا یک کدِ یک‌بارمصرف */
  val standing: Boolean = false,
)

/* ------------------------------ دستگاه‌ها ------------------------------ */

/**
 *  یک دستگاهِ واردشده به این حساب.
 *
 *  ── چرا نام‌ها `@SerialName` دارند ────────────────────────────────
 *  مسیر `/me/devices` سطرِ خامِ دیتابیس را برمی‌گرداند، پس نامِ ستون‌ها
 *  با `_` است نه camelCase — برخلافِ بقیهٔ مسیرها که پاسخ را می‌سازند.
 *
 *  صفحهٔ تنظیمات دنبالِ `uid` و `deviceUid` می‌گشت و هیچ‌کدام وجود
 *  نداشت. نتیجه‌اش این بود که «همین گوشی» هیچ‌وقت شناخته نمی‌شد و
 *  دکمهٔ «ببند» کنارِ نشستِ خودِ کاربر هم می‌آمد؛ کسی که آن را می‌زد،
 *  خودش را بیرون می‌کرد.
 *  ──────────────────────────────────────────────────────────────────
 */
@Serializable
data class DeviceDto(
  val id: String = "",
  @SerialName("device_uid") val deviceUid: String = "",
  val name: String = "",
  val platform: String = "",
  val status: String = "active",
  @SerialName("created_at") val createdAt: Long = 0,
  @SerialName("last_seen_at") val lastSeenAt: Long? = null,
) {
  val label: String get() = name.ifBlank { platform.ifBlank { "دستگاه" } }
}

@Serializable
data class DevicesDto(val devices: List<DeviceDto> = emptyList())

/* ------------------------------ اشتراک ------------------------------ */

/**
 *  یک پلنِ اشتراک، همان‌طور که سرور می‌دهد.
 *
 *  ── چرا این کلاس عوض شد ──────────────────────────────────────────
 *  نام‌های اینجا (`name`، `months`) هیچ‌وقت با آنچه سرور می‌فرستاد
 *  (`title`، `amount`، `unit`، `days`) جور نبودند. یعنی هر پلنی که از
 *  سرور می‌آمد بی‌نام و صفرروزه خوانده می‌شد — و به همین دلیل صفحهٔ
 *  اشتراک هرگز از سرور نخواند و قیمت‌ها را در خودِ کد نگه داشت. نتیجه:
 *  عوض کردنِ قیمت در پنل مدیریت هیچ اثری روی گوشیِ کسی نداشت.
 *
 *  ── تخفیف ─────────────────────────────────────────────────────────
 *  `price` همان چیزی است که باید پرداخت شود؛ `fullPrice` قیمتِ پیش از
 *  تخفیف. اگر برابر باشند تخفیفی در کار نیست. این‌طور نسخه‌های قدیمِ
 *  برنامه هم عددِ درست را نشان می‌دهند، نه قیمتِ گران‌ترِ بی‌تخفیف.
 */
@Serializable
data class PlanDiscountDto(
  val percent: Int = 0,
  val savings: Long = 0,
  val label: String = "",
  val until: Long? = null,
)

@Serializable
data class PlanDto(
  val code: String = "",
  val title: String = "",
  val price: Long,
  /** قیمت پیش از تخفیف — اگر با `price` یکی بود، تخفیفی نیست */
  val fullPrice: Long = 0,
  val discount: PlanDiscountDto? = null,
  /** مثلاً ۶ به‌همراه unit = "month" */
  val amount: Int = 0,
  val unit: String = "",
  val days: Int = 0,
  val badge: String = "",
  val negotiable: Boolean = false,
  val active: Boolean = true,
  val features: List<String> = emptyList(),
)

@Serializable
data class PlansDto(
  val plans: List<PlanDto> = emptyList(),
  val currency: String = "افغانی",
  val trialDays: Int = 0,
  /** F0-24: شمارهٔ فروش از `app_config.whatsapp_number` (سرورِ قدیمی ⇒ خالی) */
  val whatsapp: SalesWhatsAppDto = SalesWhatsAppDto(),
)

@Serializable
data class SalesWhatsAppDto(
  val number: String = "",
  val message: String = "",
)

/* ============================== کد اشتراک ============================== */

/** پاسخِ خرج کردنِ کدِ شش‌رقمی */
@Serializable
data class VipGrantDto(val active: Boolean = false, val status: String = "")

@Serializable
data class VipRedeemDto(
  val ok: Boolean = false,
  val message: String = "",
  val subscription: VipGrantDto? = null,
)

/* ============================== پشتیبانی ============================== */

@Serializable
data class SupportMessageDto(
  val id: String = "",
  /** user | admin | system */
  val sender: String = "user",
  val senderName: String = "",
  val body: String = "",
  val kind: String = "text",
  val createdAt: Long = 0,
)

@Serializable
data class SupportThreadDto(
  val id: String = "",
  val status: String = "open",
  val unreadUser: Int = 0,
  val lastMessage: String = "",
  val updatedAt: Long = 0,
)

@Serializable
data class SupportViewDto(
  val thread: SupportThreadDto = SupportThreadDto(),
  val messages: List<SupportMessageDto> = emptyList(),
  val greeting: String = "",
  val serverTime: Long = 0,
)

@Serializable
data class SupportSendDto(
  val message: SupportMessageDto = SupportMessageDto(),
)

/** «از پشتیبانی بخواه» — فقط کد و حال (`POST /api/support/requests`)؛ متنِ کاربر همان پیامِ رشته است */
@Serializable
data class SupportRequestDto(
  val id: String = "",
  val code: String = "",
  val status: String = "open",
  val createdAt: Long = 0,
)

@Serializable
data class SupportAskDto(
  val request: SupportRequestDto = SupportRequestDto(),
  /** false ⇒ همین درخواست پیش‌تر باز بود (لمسِ دوباره) */
  val created: Boolean = false,
  /** همکارِ همین دکان همین را خواسته (پیامش در رشتهٔ اوست) */
  val sameShop: Boolean = false,
)

/* ============================== تپشِ بازدید ============================== */

@Serializable
data class VisitDto(
  val ok: Boolean = true,
  val serverTime: Long = 0,
  /** چند پیامِ پشتیبانیِ خوانده‌نشده — برای نقطهٔ قرمز */
  val supportUnread: Int = 0,
)

/**
 *  پاسخِ `/health` — سرور و دیتابیس و **نسخه**.
 *
 *  نسخه را برای این می‌خواهیم که «سرورت قدیمی است» از حرفِ ما به چیزی
 *  تبدیل شود که خودِ برنامه نشان می‌دهد. سه گزارشِ جدا (کد شاگرد،
 *  ورود با گوگل، کدِ پیامکی) هر سه یک ریشه داشتند — ظرفِ سرور با
 *  ایمیجِ کهنه بالا آمده بود — و هیچ‌جا معلوم نبود.
 */
@Serializable
data class ServerHealthDto(
  val ok: Boolean = false,
  val server: String = "",
  val database: String = "",
  val version: String = "",
)

@Serializable
data class SubscriptionDto(
  val plan: String? = null,
  val status: String = "none",
  val endsAt: Long? = null,
  val daysLeft: Int = 0,
  val trial: Boolean = false,
  val features: List<String> = emptyList(),
  val serverTime: Long = 0,
)

/* ------------------------------ صفحه‌بندی ------------------------------ */

/**
 *  شکلِ عمومیِ فهرست‌های صفحه‌بندی‌شده.
 *
 *  همگام‌سازی صفحه‌بندیِ خودش را دارد (`rev` و `hasMore`)، ولی فهرست‌های
 *  معمولیِ سرور با `limit`/`offset`/`total` می‌آیند. تا صفحه‌ای در برنامه
 *  به فهرستِ بلند نیاز پیدا کند، شکلش همین است — نه اینکه هر جا از نو
 *  اختراع شود.
 */
@Serializable
data class PageDto<T>(
  val items: List<T> = emptyList(),
  val total: Int = 0,
  val limit: Int = 0,
  val offset: Int = 0,
) {
  val hasMore: Boolean get() = offset + items.size < total
  val nextOffset: Int get() = offset + items.size
}
