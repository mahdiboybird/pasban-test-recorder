# دستورالعمل راه‌اندازی ریپو در GitHub

## ۱. ایجاد ریپوی Private

```bash
# لاگین به GitHub
# New Repository → 
# Name: pasban-test-recorder
# Description: "اپلیکیشن کمکی برای تست اپ پاسبان بدون نیاز به طی کردن مسیرهای واقعی"
# Visibility: Private (مهم!)
# Initialize with README: No (ما داریم)
# Add .gitignore: Android
# License: None
```

## ۲. پوش کردن کد به گیت‌هاب

```bash
cd /var/minis/shared/pasban-test-recorder

# مقداردهی اولیه Git
git init

# اضافه کردن همه فایل‌ها
git add .

# کامیت اول
git commit -m "Initial commit: Pasban Test Recorder v1.0.0

- حالت ضبط: ثبت لوکیشن و QR کدها در فایل JSON
- حالت پخش: ارسال اتوماتیک داده‌های ضبط‌شده هر ۵۰ دقیقه
- UI با Jetpack Compose + Material 3
- سرویس پس‌زمینه با Foreground Service
- مستندات کامل فارسی

سازنده: mahdiboybird"

# اتصال به ریپوی GitHub
# (لینک ریپو را از GitHub کپی کن)
git remote add origin https://github.com/mahdiboybird/pasban-test-recorder.git

# پوش به گیت‌هاب
# (نیاز به توکن GitHub دارد که قبلاً دادی)
git push -u origin main
```

## ۳. تنظیمات GitHub Actions

بعد از پوش، به صورت خودکار:
- Workflow بیلد فعال می‌شود
- اولین بیلد اجرا می‌شود
- APK در بخش Actions قابل دانلود است

برای بررسی:
- برو به https://github.com/mahdiboybird/pasban-test-recorder/actions
- باید ببینی "Build APK" در حال اجراست
- بعد از اتمام، APK در بخش Artifacts قابل دانلود است

## ۴. ساخت اولین Release (اختیاری)

```bash
# تگ زدن نسخه
git tag v1.0.0
git push origin v1.0.0

# این کار باعث می‌شود GitHub Actions یک Release بسازد
# و APK را به آن ضمیمه کند
```

## ۵. دعوت از همکاران (اگر لازم است)

```
Settings → Collaborators → Add people
# ایمیل شخص را وارد کن و دسترسی بده
```

## ۶. امنیت بیشتر (توصیه‌ها)

### الف) محدود کردن دسترسی به ریپو
- فقط افراد مورد اعتماد را اضافه کن
- دو مرحله‌ای (2FA) را برای همه الزامی کن

### ب) محافظت از شاخه main
```
Settings → Branches → Add branch protection rule
Branch: main
✓ Require pull request reviews before merging
✓ Require status checks to pass before passing
✓ Include administrators
```

### ج) مدیریت Secretها
اگر در آینده نیاز به API Key داشتی:
```
Settings → Secrets and variables → Actions → New repository secret
# نام: مثلاً MAPBOX_TOKEN
# مقدار: کلید واقعی
# استفاده در workflow: ${{ secrets.MAPBOX_TOKEN }}
```

## ۷. لینک‌های مفید

- **ریپو:** https://github.com/mahdiboybird/pasban-test-recorder
- **Actions:** https://github.com/mahdiboybird/pasban-test-recorder/actions
- **Releases:** https://github.com/mahdiboybird/pasban-test-recorder/releases
- **Settings:** https://github.com/mahdiboybird/pasban-test-recorder/settings

---

## 🎯 خلاصه دستورات Git

```bash
# شروع کار
cd /var/minis/shared/pasban-test-recorder
git init
git add .
git commit -m "Initial commit"
git remote add origin https://github.com/mahdiboybird/pasban-test-recorder.git
git push -u origin main

# آپدیت‌های بعدی
git add .
git commit -m "توضیح تغییرات"
git push

# تگ نسخه جدید
git tag v1.0.1
git push origin v1.0.1
```

---

**نکته مهم:** چون ریپو Private است، فقط خودت و کسانی که دعوت کنی می‌تونید ببینید.
