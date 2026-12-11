# XTM CS16

کلاینت اندرویدی Counter-Strike 1.6 بر پایه [Xash3D FWGS](https://github.com/FWGS/xash3d-fwgs) و [CS16Client](https://github.com/FWGS/cs16-client)، با کنترل لمسی و ویرایشگر HUD اختصاصی. موتور، کلاینت، سرور بازی و ربات‌ها همه داخل **یک APK** هستند.

> **وضعیت فعلی:** سورس کامل است، اما APK هنوز یک بار هم ساخته یا روی دستگاه اجرا نشده است. پیش از اتکا به هر قابلیت، [docs/STATUS.md](docs/STATUS.md) و [docs/TEST_REPORT.md](docs/TEST_REPORT.md) را بخوانید.

## ویژگی‌ها
- چندلمسی با pointer ID؛ آزادسازی امن ورودی‌ها هنگام وقفه، پس‌زمینه و باز شدن منو
- ویرایشگر HUD داخل منو و داخل بازی: جابه‌جایی، اندازه، چرخش، رنگ (RGB/HEX/Alpha)، Glow، قفل، کپی، حذف، دکمه سفارشی
- ۱۰ طرح آماده، پروفایل‌های JSON با Import/Export و نسخه پشتیبان
- وارد کردن فایل بازی از پوشه (SAF) یا ZIP همراه اعتبارسنجی
- بازی آفلاین با ربات YaPB، اتصال به سرور، سرورهای محبوب، نمایش نقشه/بازیکن/Ping

## ساخت APK با GitHub Actions (ساده‌ترین راه)
1. در GitHub یک مخزن **خالی** بسازید (مثلاً `XTM-CS16`).
2. ZIP را باز کنید و داخل پوشه `XTM-CS16`:
```sh
git init -b main
git add .
git update-index --chmod=+x android/gradlew android/app/run-python
git commit -m "XTM CS16"
git remote add origin https://github.com/<USER>/XTM-CS16.git
git push -u origin main
```
3. تب **Actions** ← اجرای «Build XTM CS16». در پایان، از بخش Artifacts فایل `xtm-cs16-debug` را دانلود و APK داخلش را نصب کنید.
4. اگر Build قرمز شد، متن خطای مرحله ناموفق را بفرستید. اولین اجرا آزمایش‌نشده است.

پوشه پنهان `.github` حتماً باید همراه بقیه فایل‌ها Push شود.

### APK نسخه Release (اختیاری)
```sh
keytool -genkeypair -v -keystore release.keystore -alias xtm -keyalg RSA -keysize 4096 -validity 10000
base64 -w0 release.keystore
```
در Settings ← Secrets and variables ← Actions این چهار مقدار را بسازید: `KEYSTORE_BASE64`، `KEYSTORE_PASSWORD`، `KEY_ALIAS`، `KEY_PASSWORD`. فایل keystore را هرگز در مخزن قرار ندهید.

## ساخت محلی
پیش‌نیازها: Linux یا macOS، JDK 21، Python 3 (فرمان `python`)، Ninja، git، curl، Android SDK 35، Build-Tools 36.0.0، CMake 3.22.1، NDK `29.0.14206865` (موتور) و `28.2.13676358` (کلاینت).
```sh
sh scripts/test.sh              # تست‌های واحد (فقط JDK)
sh scripts/fetch-upstream.sh    # دریافت سورس‌های pin شده + Patch + assets
cd android && ./gradlew :app:assembleDebug
```
فقط ARM64 (سریع‌تر): `./gradlew :app:assembleDebug -Pxtm.abis=arm64-v8a`

## نصب
APK را روی گوشی باز کنید و «نصب از منابع ناشناس» را برای مرورگر یا فایل‌منیجر اجازه دهید. در HyperOS ممکن است هشدار امنیتی جداگانه‌ای نمایش داده شود.

## اجرا
1. فایل‌های بازی را طبق [docs/GAME_FILES.md](docs/GAME_FILES.md) وارد کنید.
2. «کتابخانه بازی» ← یک نقشه (آفلاین)، یا «سرورها» ← IP:Port (آنلاین).

## HUD و پروفایل
- ویرایشگر: منوی «ویرایشگر HUD» یا دکمه **EDIT** داخل بازی. دکمه را لمس کنید تا انتخاب شود، بکشید تا جابه‌جا شود؛ تنظیمات در پنل کناری است. هر تغییر خودکار ذخیره می‌شود.
- پروفایل جدید: «پروفایل‌ها» ← «پروفایل جدید» ← انتخاب طرح. تغییر نام، کپی، حذف و فعال‌سازی در همان صفحه است.
- Export/Import: فایل JSON. تصویر پس‌زمینه دکمه‌ها داخل فایل خروجی قرار نمی‌گیرد.
- دستور سفارشی فقط از فهرست مجاز پذیرفته می‌شود؛ `quit`، `exec`، `bind`، `rcon` و `connect` رد می‌شوند.
- بخش آبی (حرکت) و نارنجی (نگاه) در ویرایشگر، ناحیه‌های لمس‌اند. اندازه‌شان در «کنترل‌ها» تنظیم می‌شود.

## مشکلات متداول
| نشانه | راه‌حل |
|---|---|
| «فایل‌های بازی کامل نیست» | صفحه «فایل‌های بازی» دقیقاً فایل ناقص را نشان می‌دهد |
| دکمه‌ها دیده نمی‌شوند | در منو و کنسول عمداً پنهان‌اند؛ ✕ ESC را بزنید |
| منوی متنی (رادیو/تیم) جواب نمی‌دهد | دکمه **0-9** |
| ربات حرکت نمی‌کند | نقشه غیررسمی فایل graph ندارد |
| سرور Steam اتصال را رد می‌کند | پروتکل GoldSrc و [steam-broker](https://github.com/FWGS/steam-broker)؛ برخی سرورها کلاینت Xash3D را kick می‌کنند |
| در حالت تماشاگر منوی لمسی نیست | با FIRE و JUMP بین بازیکنان/دوربین‌ها جابه‌جا شوید |

## گزارش خطا
منوی «گزارش خطا» ← «اشتراک‌گذاری گزارش» (انتهای `engine.log` و گزارش کرش). مدل گوشی، نسخه HyperOS و مراحل بروز خطا را هم بنویسید. برای کرش Native خروجی `adb logcat` مفید است.

## مجوزها
[LICENSES.md](LICENSES.md) — پروژه تحت GPL-3.0-or-later است. هیچ فایل بازی در آن نیست. وابسته به Valve نیست.
