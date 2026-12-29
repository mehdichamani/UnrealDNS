# AGENTS.md — قوانین پروژه UnrealDNS

این فایل برای هر توسعه‌دهنده و هر ایجنت هوش مصنوعی که در این مخزن کار می‌کند الزامی است. قبل از هر تغییری آن را کامل بخوان و رعایت کن.

## ۱. هویت پروژه (تغییرناپذیر بدون اجازه صریح کاربر)

- نام پروژه و برنامه: **UnrealDNS**
- Package ID: `io.github.mehdichamani.unrealdns`
- مخزن عمومی گیت‌هاب: `https://github.com/mehdichamani/UnrealDNS`
- توسعه‌دهنده: **Mehdi Chamani** (`@mehdichamani`)
- مجوز: **MIT** (`LICENSE`)
- برچسب تایل Quick Settings: **`DoT`** (کوتاه و ثابت)
- امضا: همان keystore پروژه (`~/.ssh/secrets/android-release.p12`)؛ هرگز keystore، Package ID یا امضا را عوض نکن مگر کاربر صریحاً بخواهد. تغییر Package ID یعنی نصب به‌عنوان اپ جدید و از دست رفتن داده‌ها/مجوز Shizuku.

## ۲. معماری توسعه و بیلد

- **کامپیوتر (`home`) منبع اصلی توسعه است:** مسیر `~/projects/UnrealDNS`.
- **گوشی (Termux) فقط بیلد و نصب می‌کند:** مسیر `~/projects/UnrealDNS` (`/data/data/com.termux/files/home/projects/UnrealDNS`).
- روی کامپیوتر JDK، Android SDK، `aapt2`، `d8` و `android.jar` نصب نیستند و نباید بدون اجازه کاربر نصب شوند.
- روی گوشی همهٔ ابزارهای بیلد، `build/android.jar` (API 28)، کتابخانه‌های `libs/` و کلید امضا موجودند. `build/android.jar` فقط روی گوشی می‌ماند و در گیت نیست.
- ارتباط از کامپیوتر به گوشی از طریق دو هاست SSH انجام می‌شود: **`s24-home`** (شبکه محلی) و **`s24-vpn`** (WireGuard). ممکن است هر کدام موقتاً قطع باشد؛ اسکریپت `build-remote.sh` هر دو را به ترتیب امتحان می‌کند. هیچ‌وقت فرض نکن فقط یکی در دسترس است.
- جریان کار: ویرایش روی کامپیوتر → `./build-remote.sh` (همگام‌سازی سورس با `rsync`، بیلد روی گوشی، دریافت APK به `dist/`) → انتشار با تگ.

### دستورهای مجاز

```sh
# روی کامپیوتر:
./build-remote.sh              # sync + build روی گوشی + دریافت APK در dist/
./build-remote.sh --install    # همان + نصب/آپدیت روی گوشی با rish
./build-remote.sh --host s24-vpn
UNREALDNS_HOSTS="s24-home s24-vpn" ./build-remote.sh

# فقط روی گوشی (Termux):
cd ~/projects/UnrealDNS && ./build.sh
```

- `build-remote.sh` پوشه‌های `build/`، `dist/` و `.git/` را همگام نمی‌کند تا `build/android.jar` گوشی دست‌نخورده بماند.
- خروجی بیلد: `build/UnrealDNS.apk` روی گوشی و `dist/UnrealDNS-vX.Y.Z.apk` روی کامپیوتر.

## ۳. شبکه، داده و امنیت

- مسیر VPN (حتی با IP شبیه LAN) از لینک خانه رد می‌شود و **متراژ** است. انتقال‌های بزرگ (بیش از ۱۰۰ مگابایت در مجموع مسیر) بدون اجازه صریح کاربر ممنوع است.
- هیچ دانلود، نصب، ارتقا یا حذف بسته/ابزار/وابستگی بدون اجازه صریح کاربر انجام نشود. اول وجود ابزار را بررسی کن.
- فایل‌های `~/.ssh/secrets/android.env`، `~/.ssh/secrets/android-release.p12` و مقادیر آن‌ها **راز** هستند: هرگز محتوایشان را چاپ، کپی، کامیت یا در لاگ/گفتگو افشا نکن. فقط نام متغیرها را می‌توانی ببینی.
- کلیدها فقط در GitHub Secrets ذخیره می‌شوند: `KEYSTORE_BASE64`، `KEYSTORE_PASSWORD`، `KEY_ALIAS`، `KEY_PASSWORD`. تنظیم آن‌ها فقط از طریق `gh secret set` و بدون چاپ مقدار انجام شود.
- هیچ فایل راز، keystore، `local.properties`، `build/` یا `dist/` کامیت نشود (`.gitignore` را حفظ کن).

## ۴. رفتار ایمن با دستگاه

- در تست‌های خودکار، تنظیمات Private DNS گوشی یا مجوزهای Shizuku را تغییر نده مگر کاربر صریحاً بخواهد.
- نصب اپ با `rish` فقط وقتی کاربر خواسته یا با فلگ `--install` انجام شود.
- حذف اپ، پاک کردن داده‌ها یا حذف فایل‌های خارج از پروژه بدون اجازه صریح ممنوع است.
- اگر صفحه گوشی قفل است، برای اسکرین‌شات اصرار نکن؛ سلامت اپ را با `logcat`، `dumpsys package` و `am start` بررسی کن.

## ۵. قوانین کدنویسی

- **Java خالص** بدون Gradle، Kotlin، AndroidX یا کتابخانه جدید؛ کتابخانه‌های موجود در `libs/` (Shizuku و annotation) کافی‌اند. Android SDK در `build/android.jar` (API 28) است.
- `minSdkVersion 24` و `targetSdkVersion 28` را بدون دلیل و بدون هماهنگی تغییر نده.
- **هر رشتهٔ رابط کاربری باید در هر دو فایل** `res/values/strings.xml` (انگلیسی) و `res/values-fa/strings.xml` (فارسی) وجود داشته باشد. رشتهٔ hardcode شده در Java یا layout ممنوع است.
- خطاهای کاربر باید با `LocalizedException` و `AppLocale.message(...)` نمایش داده شوند.
- هر Activity/Service جدید باید `attachBaseContext` را با `AppLocale.wrap(base)` override کند و در `onResume` زبان را با `AppLocale.matchesCurrent(this)` بررسی کند.
- چیدمان‌ها باید RTL-safe باشند: از `layout_marginStart/End`، `paddingStart/End` و `start/end` استفاده کن.
- تم رنگی پروژه: سرمه‌ای (`#070C1B` / `#0F1A36` / `#18284E`)، آبی (`#3B82F6`) و نارنجی (`#F97316`). استایل‌ها و drawableهای موجود را دوباره استفاده کن.
- رفت‌وبرگشت‌های اصلی UI را حفظ کن: بدون اولویت‌بندی/دکمه‌های بالا و پایین، انتخاب پیش‌فرض با دکمه تیک هر کارت، کلید بزرگ روشن/خاموش، پینگ و گواهی کنار هم با دکمه رفرش، دکمه رعد و برق «تست همه» بدون اعمال تنظیمات، صفحه تنظیمات با زبان/اعمال دستی/راهنما، و صفحه برندینگ.
- آیکون‌ها: منبع SVG در `branding/` است؛ آیکون اپ در `res/mipmap/` و `res/mipmap-anydpi-v26/` و آیکون تایل در `res/drawable/ic_tile.xml`. ظاهر برند ثابت بماند مگر درخواست تغییر باشد.
- هر تغییر رفتار باید در `README.md` به‌روزرسانی شود.

## ۶. نسخه‌گذاری، گیت و انتشار

- قبل از هر انتشار، `android:versionCode` را یک واحد و `android:versionName` را مطابق SemVer (`X.Y.Z`) افزایش بده.
- `main` شاخهٔ اصلی است. کامیت‌ها واضح و محدود به همان تغییر باشند.
- کامیت، پوش یا ساخت تگ فقط در حد درخواست کاربر انجام شود. هرگز force-push یا بازنویسی تاریخچه نکن.
- انتشار عمومی:
  1. نسخه را در `AndroidManifest.xml` بالا ببر و README را به‌روز کن.
  2. روی `main` کامیت و پوش کن.
  3. تگ بزن و پوش کن: `git tag -a vX.Y.Z -m "UnrealDNS vX.Y.Z" && git push origin main --tags`.
  4. ورک‌فلو `.github/workflows/release.yml` روی تگ‌های `v*` بیلد می‌گیرد و GitHub Release عمومی با فایل `UnrealDNS-vX.Y.Z.apk` و `SHA256SUMS` می‌سازد.
  5. نتیجه را با `gh run list` / `gh release view vX.Y.Z` بررسی کن و لینک انتشار را به کاربر بده.
- بیلد دستی ورک‌فلو (`workflow_dispatch`) فقط artifact می‌سازد و Release منتشر نمی‌کند.
- قبل از تگ زدن، حداقل یک بار `./build-remote.sh` موفق و در صورت امکان تست نصب/اجرا روی گوشی انجام شود.

## ۷. پاسخ‌گویی

- با کاربر به فارسی و مختصر و دقیق صحبت کن.
- تغییرات انجام‌شده، مسیر فایل‌ها، خروجی بیلد و هر خطای باقی‌مانده را صادقانه گزارش کن.
- اگر کاری نیاز به اجازه دارد، قبل از انجام بپرس و منتظر تأیید بمان.
