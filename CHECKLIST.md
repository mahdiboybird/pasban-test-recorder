# ✅ چک‌لیست تحویل پروژه Pasban Test Recorder

## 📦 فایل‌های ایجادشده

### ساختار اصلی
```
pasban-test-recorder/
├── .github/workflows/build.yml      # CI/CD برای بیلد خودکار
├── README.md                        # معرفی پروژه
├── GUIDE_FA.md                      # راهنمای کامل فارسی
├── build.gradle.kts                 # پیکربندی اصلی Gradle
├── settings.gradle.kts              # تنظیمات پروژه
├── gradle.properties                # ویژگی‌های Gradle
├── gradlew                          # اسکریپت بیلد
├── gradle/wrapper/
│   ├── gradle-wrapper.jar
│   └── gradle-wrapper.properties
└── app/
    ├── build.gradle.kts             # وابستگی‌ها و تنظیمات اپ
    ├── proguard-rules.pro           # قوانین ProGuard
    └── src/main/
        ├── AndroidManifest.xml      # مجوزها و کامپوننت‌ها
        ├── java/com/mahdiboybird/pasbantestrecorder/
        │   ├── MainActivity.kt      # UI اصلی (Jetpack Compose)
        │   ├── model/
        │   │   └── Models.kt        # مدل‌های داده
        │   ├── data/
        │   │   ├── StorageManager.kt    # مدیریت فایل‌های JSON
        │   │   └── LocationManager.kt   # مدیریت موقعیت GPS
        │   └── service/
        │       └── RecorderService.kt   # سرویس پس‌زمینه
        └── res/values/
            ├── strings.xml          # رشته‌های فارسی
            ├── colors.xml           # رنگ‌ها
            └── themes.xml           # تم برنامه
```

---

## ✨ ویژگی‌های پیاده‌سازی‌شده

### ✅ حالت ضبط (Record Mode)
- [x] دریافت لوکیشن مداوم با FusedLocationProviderClient
- [x] ذخیره در فایل JSON با ساختار منظم
- [x] نوتیفیکیشن Foreground Service
- [x] تولید نام فایل خودکار بر اساس timestamp
- [x] پشتیبانی از نام فایل سفارشی

### ✅ حالت پخش (Playback Mode)
- [x] خواندن فایل‌های JSON ضبط‌شده
- [x] ست کردن Mock Location با استفاده از Google Play Services
- [x] زمان‌بندی قابل تنظیم (پیش‌فرض ۵۰ دقیقه)
- [x] حلقه تکرار خودکار (Loop Enabled)
- [x] نمایش وضعیت در UI

### ✅ UI (Jetpack Compose + Material 3)
- [x] Navigation Bar با ۴ تب (ضبط / پخش / فایل‌ها / تنظیمات)
- [x] نمایش وضعیت واقعی سرویس (IDLE / RECORDING / PLAYBACK)
- [x] بررسی و درخواست مجوزها (Permissions)
- [x] لیست فایل‌های ضبط‌شده با تاریخ و حجم
- [x] راهنمای فعال‌سازی Mock Location

### ✅ سرویس پس‌زمینه
- [x] RecorderService با قابلیت Foreground
- [x] StateFlow برای اطلاع‌رسانی وضعیت به UI
- [x] Binder Pattern برای ارتباط Activity-Service
- [x] مدیریت چرخه حیات صحیح

### ✅ زیرساخت
- [x] GitHub Actions workflow برای بیلد خودکار APK
- [x] مستندات کامل فارسی (README + GUIDE_FA)
- [x] ساختار استاندارد Android Project

---

## 🔧 مراحل بعدی (برای تکمیل ۱۰۰٪)

### ۱. تست و دیباگ
- [ ] باز کردن پروژه در Android Studio
- [ ] بیلد کردن: `./gradlew assembleDebug`
- [ ] نصب روی دستگاه واقعی (نه emulator - Mock Location نیاز به دستگاه واقعی دارد)
- [ ] فعال‌سازی Developer Options → Select mock location app
- [ ] تست حالت ضبط (۵ دقیقه راه رفتن)
- [ ] تست حالت پخش (تنظیم interval روی ۱ دقیقه برای تست سریع)

### ۲. بهبودهای پیشنهادی (اختیاری)
- [ ] اضافه کردن آیکون سفارشی برای اپ
- [ ] پشتیبان‌گیری ابری از فایل‌های JSON
- [ ] امکان ویرایش رکوردها قبل از پخش
- [ ] نمودار مسیر روی نقشه
- [ ] آمار و گزارش (تعداد کل اسکن‌ها، مسافت کل، etc.)

### ۳. انتشار
- [ ] بیلد Release با امضا
- [ ] آپلود در GitHub Releases
- [ ] اشتراک‌گذاری لینک دانلود خصوصی

---

## 🎯 نحوه استفاده (خلاصه ۳ مرحله‌ای)

### مرحله ۱: نصب و تنظیم (۵ دقیقه)
```bash
# 1. کلون کردن
git clone https://github.com/mahdiboybird/pasban-test-recorder.git
cd pasban-test-recorder

# 2. بیلد
./gradlew assembleDebug

# 3. نصب
adb install app/build/outputs/apk/debug/app-debug.apk
```

### مرحله ۲: فعال‌سازی Mock Location (۲ دقیقه)
1. Settings → About Phone → 7x Build Number
2. Settings → System → Developer Options
3. Select mock location app → Pasban Test Recorder

### مرحله ۳: ضبط و پخش
- **روز اول:** ضبط واقعی (راه برو و QR اسکن کن)
- **روزهای بعد:** پخش اتوماتیک (هر ۵۰ دقیقه تکرار می‌شود)

---

## ⚠️ نکات حیاتی

### امنیت و حریم خصوصی
- 🔒 ریپو Private است (دسترسی فقط با توکن GitHub)
- 🔑 هیچ API Key یا Secret در کد وجود ندارد
- 📁 فایل‌های JSON فقط روی دستگاه کاربر ذخیره می‌شوند

### محدودیت‌ها
- 📱 فقط روی دستگاه واقعی کار می‌کند (emulator نه)
- 🌍 نیاز به GPS فعال دارد
- 🔋 مصرف باتری در حالت پخش (Foreground Service)
- 📶 نیاز به اینترنت برای ارسال API (اگر پیاده‌سازی شود)

### بهترین روش‌ها
- ✅ قبل از عرضه، حداقل ۱ هفته تست واقعی انجام بده
- ✅ فایل‌های JSON را مرتب پشتیبان بگیر
- ✅ بعد از اتمام تست، اپ را حذف کن
- ✅ از interval مناسب استفاده کن (نه خیلی کوتاه، نه خیلی بلند)

---

## 📊 مشخصات فنی

| مورد | مقدار |
|------|-------|
| زبان | Kotlin 1.9.20 |
| UI Framework | Jetpack Compose + Material 3 |
| حداقل اندروید | API 26 (Android 8.0) |
| هدف | API 34 (Android 14) |
| کتابخانه‌های اصلی | Play Services Location, Retrofit2, WorkManager, Coroutines |
| حجم تقریبی APK | ~۵-۷ مگابایت (Debug) |
| مجوزها | Location (Fine+Background), Foreground Service, Notifications, Internet |

---

## 🚀 شروع به کار

همه چیز آماده است! کافیه:

1. **پروژه را در Android Studio باز کنی**
2. **بیلد و نصب کنی**
3. **Mock Location را فعال کنی**
4. **تست رو شروع کنی!**

اگر سوالی داشتی یا نیاز به تغییر بود، بگو رفیق! 😊

---

**وضعیت پروژه:** ✅ آماده تست  
**نسخه:** 1.0.0  
**تاریخ:** ۱ دی ۱۴۰۵ (2026-12-29)  
**سازنده:** mahdiboybird
