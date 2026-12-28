# گزارش آزمایش ششم: CI/CD با GitHub Actions و استقرار خودکار

- **مخزن اصلی:** `https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project`
- **شاخه‌ی آزمایش:** `experiment/ci-cd` (ساخته‌شده از `experiment/docker-nginx` در کامیت `c7a32ce`)
- **مخزن وب‌سایت ایستا (بخش ۶):** `https://github.com/alirezaAalaie/selab-lab6-pages`
- **نشانی وب‌سایت منتشرشده روی GitHub Pages:** `https://alirezaaalaie.github.io/selab-lab6-pages/`
- **توضیح امنیتی:** هیچ رمز عبور، توکن یا فایل `.env` در مخزن، فایل‌های workflow یا این گزارش قرار داده نشده است؛ تنها `.env.example` در مخزن نگهداری می‌شود و احراز هویت GHCR صرفاً از طریق `GITHUB_TOKEN` داخلی GitHub Actions انجام شده است.

---

## ۱. راه‌اندازی و بررسی وضعیت پایه

### ۱.۱ ایجاد شاخه و اجرای تست‌های پایه و رگرسیون
شاخه‌ی `experiment/ci-cd` از روی `experiment/docker-nginx` ساخته شد و تمام تست‌های پایه و رگرسیون پروژه بدون هیچ تغییر یا حذفی با JDK 17 (`corretto-17.0.18`) اجرا شدند:

```text
$ cd backend && JAVA_HOME=/home/ubuntu/.jdks/corretto-17.0.18 sh ./mvnw -B test
[INFO] Tests run: 31, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
[INFO] Total time:  12.733 s
```

تعداد تست‌های محافظت‌شده‌ی پایه و رگرسیون (`regression/` به همراه `StarterContextTest`، `DemoDataSmokeTest` و `FrontendPackagingTest`) **۳۱ تست** است و در تمام طول آزمایش دست‌نخورده و سبز باقی ماندند.

### ۱.۲ اجرای پروژه‌ی آزمایش پنجم با سه نمونه‌ی بک‌اند
پروژه‌ی آزمایش پنجم با `docker compose up -d --scale backend=3` اجرا شد و وضعیت تمام سرویس‌ها `healthy` بود:

```text
NAME            IMAGE                STATUS                        PORTS
az2-backend-1   az2-backend          Up 4 days (healthy)           8080/tcp
az2-backend-2   az2-backend          Up 4 days (healthy)           8080/tcp
az2-backend-3   az2-backend          Up About a minute (healthy)   8080/tcp
az2-db-1        postgres:16-alpine   Up 4 days (healthy)
az2-nginx-1     az2-nginx            Up 4 days (healthy)           0.0.0.0:8080->8080/tcp
```

بررسی توزیع بار بین هر سه نمونه با ۱۲ درخواست متوالی به `/api/whoami` از طریق Nginx (توزیع دقیق Round-Robin ۴-۴-۴):

```text
{'7f75df448b4a': 4, 'aec5c51e9f22': 4, '1a47ea14b1c2': 4}
```

### ۱.۳ مقایسه مراحل دستی آزمایش پنجم و خودکارسازی در آزمایش ششم
در آزمایش پنجم، ساخت imageهای Docker، اجرای تست‌های واحد و رگرسیون با Maven، بررسی سلامت سرویس‌ها پس از اجرا، تأیید توزیع بار بین نمونه‌های بک‌اند و به‌روزرسانی محیط استقرار همگی به‌صورت دستی روی ماشین محلی انجام می‌شدند و هیچ بررسی خودکار کیفیت کد (lint)، تست یکپارچگی با PostgreSQL واقعی، تست سرتاسری (E2E) با مرورگر یا انتشار نسخه‌بندی‌شده در رجیستری وجود نداشت. در آزمایش ششم، تمام این مراحل در یک پایپ‌لاین GitHub Actions خودکار شده‌اند: اجرای موازی `lint`، تست‌های بک‌اند (واحد، رگرسیون و یکپارچگی PostgreSQL واقعی) و تست‌های فرانت‌اند (واحد و Playwright E2E واقعی)، ساخت cacheدار با Buildx، انتقال بدون بازسازی imageها و انتشار دو تگ (`latest` و SHA کامیت) در GHCR با حداقل سطح دسترسی، استقرار کنترل‌شده از روی GHCR، آزمون اولیه و سلامت هر سه نمونه، اندازه‌گیری قطعی، بازگشت خودکار در صورت شکست و انتشار خودکار وب‌سایت ایستا روی GitHub Pages.

---

## ۲. طراحی پایپ‌لاین Continuous Integration (`.github/workflows/ci.yml`)

فایل [`.github/workflows/ci.yml`](../../.github/workflows/ci.yml) با رویدادهای `push` و `pull_request` روی شاخه‌ی `experiment/ci-cd` (و همچنین `workflow_dispatch` برای اجرای آزمایش‌های کنترل‌شده‌ی کش و شبیه‌سازی شکست استقرار) تعریف شده است.

### ۲.۱ بررسی کیفیت کد (`lint`)
- **بک‌اند:** `maven-checkstyle-plugin:3.6.0` با تنظیمات [`backend/checkstyle.xml`](../../backend/checkstyle.xml) روی کد اصلی و تست (`checkstyle:check`).
- **فرانت‌اند:** ESLint v9 (پیکربندی در `frontend-tests/eslint.config.mjs`) روی `frontend/src/**/*.js`. برای اینکه `backend/pom.xml` فایل‌های تست یا `node_modules` را داخل `static/` کپی نکند، کل ابزارهای تست فرانت‌اند در دایرکتوری مجزای `frontend-tests/` قرار گرفتند.
- **آزمایش شکست عمدی lint:** در کامیت [`0cea57d`](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/commit/0cea57d06566667a2c2e54ca75040b95687a3d55) یک `import java.util.UUID;` استفاده‌نشده به `WhoamiController.java` اضافه شد. در اجرای [51974968020](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/actions/runs/51974968020)، کار `lint` با خطای زیر شکست خورد و کارهای `build`، `push` و `deploy` همگی `skipped` شدند (در حالی که `test-backend` و `test-frontend` به‌صورت موازی اجرا و سبز شدند):

```text
[ERROR] /home/runner/work/SELab-Fall-2026-Base-Project/SELab-Fall-2026-Base-Project/backend/src/main/java/ir/ac/sharif/selab/web/WhoamiController.java:11:8: Unused import - java.util.UUID. [UnusedImports]
```

پس از حذف import استفاده‌نشده، کار `lint` دوباره سبز شد (`0 Checkstyle violations` و `0 ESLint errors`).

### ۲.۲ تست بک‌اند (`test-backend`)
- سرویس واقعی `postgres:16-alpine` از طریق `services:` با `health-cmd: pg_isready -U selab_user -d selab` راه‌اندازی و پیش از تست‌ها آمادگی TCP/پورت بررسی می‌شود.
- ابتدا ۳۳ تست واحد و رگرسیون (۳۱ تست پایه‌ی دست‌نخورده + ۲ تست جدید `WhoamiControllerTest`) اجرا می‌شوند.
- سپس تست یکپارچگی جدید [`PostgresPersistenceIT.java`](../../backend/src/test/java/ir/ac/sharif/selab/integration/PostgresPersistenceIT.java) با پروفایل `-Ppostgres-it` (با `maven-failsafe-plugin` و `failIfNoTests=true`) مستقیماً به PostgreSQL واقعی متصل می‌شود، از `DatabaseMetaData.getDatabaseProductName()` مقدار `"PostgreSQL"` را assert می‌کند (تا روی H2 هرگز پاس نشود)، عملیات کامل ایجاد، خواندن، ویرایش و حذف واقعی را انجام می‌دهد و داده‌ی موقت را پاک می‌کند.

خروجی واقعی اجرای [51975631356](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/actions/runs/51975631356):

```text
[INFO] Tests run: 33, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
[INFO] Running ir.ac.sharif.selab.integration.PostgresPersistenceIT
...
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 6.902 s -- in ir.ac.sharif.selab.integration.PostgresPersistenceIT
[INFO] BUILD SUCCESS
```

**مثال خطایی که تست واحد/H2 نمی‌بیند ولی PostgreSQL واقعی آشکار می‌کند:**
در PostgreSQL واقعی، نوع ستون `TIMESTAMP` دقت میکروثانیه دارد (نه نانوثانیه مثل JVM/H2) و محدودیت‌هایی مانند `UNIQUE`، `NOT NULL`، طول دقیق `VARCHAR(n)`، کلمات کلیدی رزروشده و رفتار قفل/تراکنش یا `lower/case-sensitivity` سخت‌گیرانه‌تر از H2 (حتی با `MODE=PostgreSQL`) اعمال می‌شوند. در همین آزمایش نیز هنگام راه‌اندازی هم‌زمان ۳ نمونه‌ی بک‌اند روی PostgreSQL خالی، شرایط مسابقه‌ی DDL/seed رخ داد که در تست واحد تک‌نخی با H2 هرگز دیده نمی‌شد؛ همچنین در `PostgresPersistenceIT` برای جلوگیری از عدم تطابق نانوثانیه/میکروثانیه در مقایسه `createdAt`، مقدار برگشتی از PostgreSQL واقعی ملاک قرار گرفت.

### ۲.۳ تست فرانت‌اند (`test-frontend`)
- **تست‌های واحد (Vitest + jsdom):** ۲۵ تست مستقل روی دو ماژول `frontend/src/format.js` (۱۴ تست) و `frontend/src/dom.js` (۱۱ تست) در `frontend-tests/unit/`.
- **تست End-to-End واقعی (Playwright):** کل پشته شامل PostgreSQL واقعی، بک‌اند Spring Boot، Nginx و فرانت‌اند واقعی با `docker compose up -d --build` بالا آورده می‌شود (هیچ `page.route` یا شبیه‌سازی API وجود ندارد).
- **نکته درباره CRUD کامل:** پروژه‌ی پایه هیچ endpoint از نوع `DELETE` نداشت و تنها `PATCH /api/submissions/{id}/grade` برای ویرایش موجود بود. برای پوشش واقعی تمام چهار عملیات CRUD در UI بدون تغییر در رفتار endpointهای قبلی، دو endpoint حداقلی `PATCH` و `DELETE` برای اعلان‌ها (`Announcement`) به همراه دکمه‌های ویرایش/حذف در `course.js` اضافه شد.
- سناریوی `frontend-tests/e2e/announcement-crud.spec.js` عملیات **ایجاد → مشاهده + `reload` → ویرایش + `reload` → حذف + `reload`** را از طریق رابط کاربری و روی دیتابیس واقعی بررسی می‌کند.

خروجی واقعی اجرای [51975631356](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/actions/runs/51975631356):

```text
Test Files  2 passed (2)
1 passed (2.0s)
```

*(در نخستین اجرای `ee60aed` به نشانی [51969508100](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/actions/runs/51969508100)، تست E2E پس از کلیک روی دکمه‌ی ویرایش شکست خورد چون پس از تبدیل عنوان به `<input>` دیگر با `hasText` پیدا نمی‌شد؛ این locator در کامیت `e6f7749` اصلاح شد و تمام مراحل CRUD واقعی سبز شدند.)*

### ۲.۴ نمودار وابستگی کارها (`needs`)

```mermaid
flowchart LR
    lint["lint (Backend Checkstyle + Frontend ESLint)"]
    tb["test-backend (Unit/Regression + PostgreSQL IT)"]
    tf["test-frontend (Vitest + Playwright E2E)"]
    build["build (Buildx + GHA Cache + Save Tarballs)"]
    push["push (GHCR: latest + SHA, packages: write)"]
    deploy["deploy (Clean dir, GHCR pull, 3 replicas, Smoke + Rollback)"]

    lint --> build
    tb --> build
    tf --> build
    build --> push
    push --> deploy
```

- سه کار `lint`، `test-backend` و `test-frontend` مستقل از یکدیگرند و **به‌صورت موازی** اجرا می‌شوند.
- اگر حتی یکی از این سه کار شکست بخورد (مانند شکست `lint` در [51974968020](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/actions/runs/51974968020) یا شکست `test-backend` در [51975198407](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/actions/runs/51975198407))، دو کار موازی دیگر ممکن است ادامه پیدا کنند تا تمام بازخوردها در یک اجرا دیده شوند، اما کارهای `build`، `push` و `deploy` همگی **`skipped`** می‌شوند و هیچ نسخه‌ی جدیدی ساخته، منتشر یا مستقر نمی‌شود.

---

## ۳. ساخت و انتشار Docker Image در GHCR

### ۳.۱ ساخت خودکار و مقایسه‌ی واقعی اثر Cache
ساخت imageها با `docker/setup-buildx-action@v3` و `docker/build-push-action@v6` انجام می‌شود. در حالت عادی از `cache-from: type=gha` و `cache-to: type=gha,mode=max` استفاده می‌شود و با ورودی `disable_cache: true` در `workflow_dispatch`، ساخت کاملاً بدون cache (`no-cache: true`) انجام می‌شود.

**مقایسه‌ی هم‌کامیت (شرایط یکسان: کامیت `bb741a5`، runner نوع `ubuntu-latest`):**

| حالت | شناسه اجرا | زمان Backend (s) | زمان Nginx (s) | زمان کل ساخت (s) | درصد تغییر کل |
|---|---|---:|---:|---:|---:|
| بدون Cache (`disable_cache=true`) | [51972981163](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/actions/runs/51972981163) | `41.43` | `2.96` | `44.63` | مبنا (`0%`) |
| با Cache گرم (`type=gha,mode=max`) | [51972985736](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/actions/runs/51972985736) | `5.29` | `3.05` | `8.36` | **`-81.3%`** (`-87.2%` روی Backend) |

*(برای مقایسه، نخستین ساخت سرد تاریخچه در `e6f7749` [51970292464](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/actions/runs/51970292464) برابر `118.14s` بود که `106.12s` آن مربوط به بک‌اند و دانلود وابستگی‌های Maven بود؛ در اجرای بعدی `aeffb62` [51971508935](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/actions/runs/51971508935) به `8.95s` کاهش یافت.)*

### ۳.۲ انتشار بدون بازسازی در GHCR و روش انتقال بین jobها
- کار `build` هر image را با `outputs: type=docker,dest=/tmp/images/{backend,nginx}.tar` خروجی می‌گیرد و با `actions/upload-artifact@v4` (با `retention-days: 1`) ذخیره می‌کند.
- کار `push` (که اصلاً `actions/checkout` ندارد و نمی‌تواند rebuild کند) همان فایل‌های tar را با `actions/download-artifact@v4` دانلود، با `docker load` بارگذاری، با دو تگ **`<SHA>`** و **`latest`** تگ‌گذاری و در GHCR منتشر می‌کند.
- نام مخزن برای سازگاری با GHCR به حروف کوچک تبدیل می‌شود:
  - `ghcr.io/alirezaaalaie/selab-fall-2026-base-project/backend`
  - `ghcr.io/alirezaaalaie/selab-fall-2026-base-project/nginx`

نمونه‌ی تگ‌ها و digestهای واقعی ثبت‌شده در GHCR:

| Image | تگ‌های منتشرشده | Digest |
|---|---|---|
| `backend` (`v1`) | `e6f7749fb27c64f6d15f4e328e64afae568992df` | `sha256:7d0c06520508c500f46c7d025560791d4be735b327103e23206658148d26b0a5` |
| `backend` (`v2`) | `bb741a5fb847dfde6b1c80fba1763bc5fc15c8a2` | `sha256:9a2ffc2b578eb974f2a59cbc5ff8464c544952b600210242c992ca81b855d9d0` |
| `backend` (`bbb6ef6`) | `bbb6ef64f0abd97923a351262b1f4ff38c53b2f1` | `sha256:44018dbcb13ef093c20bfa10022bf22a2f89855fdce6277da828c3483a308fe1` |
| `backend` (`d37e025`, نهایی) | `d37e025fbffb63b3f3f083193690f3a01dcf1ca0`, `latest` | `sha256:8b5fef7a65d4fe085ee03ddaa9c18edcba448c96c283357b85e797c21c50f6d3` |
| `nginx` (نهایی) | `d37e025...`, `bbb6ef6...`, `aeffb62...`, `e6f7749...`, `latest` | `sha256:7062d46b80f250606bd66334ccb44b8e7524d4759e359f2d2643ece931e25633` |

![لیست پکیج‌های منتشرشده در GHCR](assets/ghcr-packages.png)

> **توضیح:** تصویر بالا فهرست هر دو پکیج (`backend` و `nginx`) را در GHCR نشان می‌دهد. برای مشاهده‌ی تگ‌های `latest` و SHA هر ایمیج نیز می‌توان مستقیماً وارد صفحه‌ی هر پکیج شد:
> - Backend: `https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/pkgs/container/selab-fall-2026-base-project%2Fbackend`
> - Nginx: `https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/pkgs/container/selab-fall-2026-base-project%2Fnginx`

### ۳.۳ مدیریت دسترسی‌ها و `GITHUB_TOKEN` (Least Privilege)
- دسترسی پیش‌فرض مخزن `default_workflow_permissions: read` است و در بالای `ci.yml` نیز `permissions: contents: read` تنظیم شده است.
- **فقط** کار `push` مجوز `packages: write` دارد و کار `deploy` فقط `packages: read` می‌گیرد.
- **چرا نباید به تمام کارها `packages: write` داد؟** کارهای `lint`، `test-backend` و `test-frontend` کدهای جدید (از جمله PRها) و وابستگی‌های شخص ثالث (Maven، npm، اکشن‌ها) را اجرا می‌کنند. در صورت وجود آسیب‌پذیری زنجیره‌ی تأمین یا کد مخرب در یک PR یا ابزار تست، اعطای `packages: write` به این کارها امکان بازنویسی یا مسموم‌سازی imageهای تولیدی در GHCR را فراهم می‌کند. محدودکردن این مجوز فقط به کار `push` (که حتی کد را checkout نمی‌کند و صرفاً پس از موفقیت تمام تست‌ها اجرا می‌شود) سطح حمله را به حداقل می‌رساند.

---

## ۴. استقرار خودکار و بازگشت به آخرین نسخه‌ی سالم (Rollback)

### ۴.۱ محیط استقرار (`docker-compose.prod.yml`) و نمایش نسخه
- فایل [`docker-compose.prod.yml`](../../docker-compose.prod.yml) فاقد هرگونه `build:` یا Dockerfile است و imageهای `backend` و `nginx` را مستقیماً از GHCR با متغیرهای `BACKEND_IMAGE`، `NGINX_IMAGE` و `IMAGE_TAG` دریافت می‌کند، شبکه‌های ایزوله‌ی آزمایش پنجم (`edge` و `data` با `internal: true`) و حجم پایدار `pgdata` را حفظ می‌کند و اجازه اجرای ≥۳ نمونه‌ی بک‌اند را می‌دهد.
- `WhoamiController` به‌گونه‌ای به‌روزرسانی شد که فیلد `version` (از متغیر محیطی/build-arg `APP_VERSION` با مقدار پیش‌فرض `"dev"`) را در پاسخ `/api/whoami` برگرداند و رفتار `delayMs` کاملاً حفظ شود:

```json
{"instance":"55726459bf5a","version":"e6f7749fb27c64f6d15f4e328e64afae568992df","delayMs":0,"timestamp":"..."}
```

- **اجرا در محیط بدون کد منبع:** کار `deploy` فقط فایل `docker-compose.prod.yml` و یک `.env` موقت تولیدشده را داخل `${RUNNER_TEMP}/prod-deploy` (بدون هیچ فایل کد منبع!) کپی می‌کند و از GHCR بالا می‌آورد. همچنین روی یک سیستم تمیز می‌توان پس از تنظیم متغیرها و در صورت نیاز `docker login ghcr.io`، دقیقاً با همین فایل و بدون هیچ کد منبعی پروژه را اجرا کرد:

```bash
docker compose -f docker-compose.prod.yml --env-file .env up -d --scale backend=3
```

### ۴.۲ استقرار موفق (`v1 → v2`) و کنترل هم‌زمانی
- کار `deploy` فقط روی `push` (یا `workflow_dispatch`) به `experiment/ci-cd` اجرا می‌شود، imageها را **صریحاً با تگ SHA کامیت** (نه `latest`) pull می‌کند و با `concurrency: { group: prod-deploy, cancel-in-progress: false }` از اجرای هم‌زمان دو استقرار و نیمه‌کاره‌ماندن استقرار جاری جلوگیری می‌کند (در اجراهای هم‌زمان `51973993321` و `51973994434`، استقرار دوم دقیقاً تا پایان استقرار اول در ساعت `16:21:25Z` صبر کرد).
- **نکته‌ی کشف‌شده هنگام استقرار ۳ نمونه:** در اجرای `51971508935` هنگام استارت هم‌زمان ۳ نمونه‌ی بک‌اند روی دیتابیس خالی، یکی از نمونه‌ها به‌دلیل مسابقه‌ی Hibernate DDL/`DemoDataSeeder` با `exit (1)` خارج شد. با اصلاح ترتیب راه‌اندازی اولیه در کامیت `bb741a5` (ابتدا `db` + ۱ نمونه‌ی بک‌اند تا `healthy` و سپس `--scale backend=3`) بدون تغییر در منطق برنامه، مشکل کاملاً برطرف شد.

خروجی واقعی ارتقای موفق `v1 (e6f7749) → v2 (bb741a5)` در اجرای [51972301602](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/actions/runs/51972301602):

```text
All 3 backend replicas are healthy.
Verified /api/whoami version=e6f7749fb27c64f6d15f4e328e64afae568992df across instances: 130e92809c0c 34e27b152a29 5b044c8e99e3
Created sentinel course: {"id": 6, "code": "CI-E6F7749", "title": "Deploy Sentinel e6f7749", "instructor_id": "1"}
All 3 backend replicas are healthy.
Verified /api/whoami version=bb741a5fb847dfde6b1c80fba1763bc5fc15c8a2 across instances: 6c6f3757069f ab6cc8d37e35 ddd7651ca63d
Verified sentinel course persisted: id=6 code=CI-E6F7749 title=Deploy Sentinel e6f7749
DEPLOY_STATUS=SUCCEEDED
LAST_HEALTHY_TAG=bb741a5fb847dfde6b1c80fba1763bc5fc15c8a2
```

### ۴.۳ بازگشت خودکار (Rollback) در صورت شکست استقرار
در اجرای [51973994434](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/actions/runs/51973994434) روی کامیت `bbb6ef6` با `simulate_deploy_failure=true` و `bootstrap_prev_tag=e6f7749...`، تمام تست‌ها، ساخت و انتشار GHCR سبز شدند اما صرفاً در محیط استقرار یک `SPRING_DATASOURCE_URL` نادرست (`jdbc:postgresql://nonexistent-db-host:5432/selab`) به بک‌اند تزریق شد.

*(در نخستین آزمایش rollback در اجرای `51972985736`، هر سه نمونه پس از بازگشت healthy شدند اما اولین درخواست `/api/whoami` ۱۳ میلی‌ثانیه بعد به‌دلیل کش DNS با `valid=5s` در Nginx پاسخ `502` گرفت؛ با افزودن انتظار حداکثر ۱۵ ثانیه‌ای برای به‌روزرسانی DNS در `verify_whoami` بدون هیچ گذشتی روی عدم تطابق `version`، در اجرای `51973994434` بازگشت کاملاً تأیید شد.)*

```text
All 3 backend replicas are healthy.
Verified /api/whoami version=e6f7749fb27c64f6d15f4e328e64afae568992df across instances: 5069b9349248 ab2980f3ff1c c6eed5291995
Created sentinel course: {"id": 6, "code": "CI-E6F7749", "title": "Deploy Sentinel e6f7749", "instructor_id": "1"}
WARNING: simulate_deploy_failure=true -> injecting invalid SPRING_DATASOURCE_URL for backend only.
ERROR: 1 backend replica(s) exited unexpectedly.
=== DEPLOYMENT FAILED — STARTING ROLLBACK LOGIC ===
=== Rolling back backend replicas to e6f7749fb27c64f6d15f4e328e64afae568992df (keeping db and pgdata intact) ===
All 3 backend replicas are healthy.
Verified /api/whoami version=e6f7749fb27c64f6d15f4e328e64afae568992df across instances: 5b6e3398feb2 7894bc23752c f07555fcacb8
Verified sentinel course persisted: id=6 code=CI-E6F7749 title=Deploy Sentinel e6f7749
DEPLOY_STATUS=FAILED
ROLLBACK_STATUS=SUCCEEDED
```

کار `deploy` با وجود موفقیت بازگشت، به‌عمد با کد خروج `1` (**قرمز**) پایان یافت تا شکست استقرار نسخه جدید در تاریخچه‌ی GitHub Actions کاملاً مشخص بماند.

### ۴.۴ اندازه‌گیری قطعی (Downtime) و تحلیل نتیجه
اسکریپت [`scripts/measure_downtime.py`](../../scripts/measure_downtime.py) پیش از توقف نمونه‌های `v1` در اجرای [51972301602](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/actions/runs/51972301602) شروع به ارسال درخواست با نرخ ثابت **۴ درخواست بر ثانیه** (زیر سقف `10r/s` تعریف‌شده در Nginx) کرد و تا آماده شدن `v2` فعال ماند:

| شاخص | مقدار واقعی |
|---|---:|
| نرخ درخواست | `4.0 req/s` (فاصله نمونه‌برداری `0.25s`) |
| مهلت انتظار هر پاسخ | `2.0 s` |
| تعداد کل درخواست‌ها | `107` |
| درخواست‌های موفق (`200`) | `21` |
| شکست‌ها (`502 Bad Gateway`) | `86` (**`80.37%`**) |
| کل بازه‌ی اندازه‌گیری | `27.618 s` (`16:07:39.278Z` → `16:08:06.896Z`) |
| اولین شکست | `2026-12-26T16:07:41.528Z` |
| اولین پاسخ موفق پس از بازیابی | `2026-12-26T16:08:04.043Z` |
| **قطعی تخمینی** | **`22.515 s`** |
| میانگین / بیشینه تأخیر | `11.8 ms` / `1014.56 ms` |
| نسخه‌های مشاهده‌شده | `e6f7749...` و `bb741a5...` |

**تحلیل و کاهش قطعی:** دلیل قطعی حدود `22.5` ثانیه‌ای، متوقف‌کردن کامل هر سه نمونه‌ی `v1` پیش از بالاآوردن و `healthy` شدن نمونه‌های `v2` است. از آنجا که فاصله‌ی نمونه‌برداری `0.25s` است، دقت تخمین زمان قطعی حدود `±0.25s` خواهد بود. در روش‌هایی مانند Rolling Update در Kubernetes (یا Blue-Green)، ابتدا نمونه‌های نسخه‌ی جدید راه‌اندازی می‌شوند و تنها پس از گذراندن Readiness Probe وارد چرخه‌ی توزیع ترافیک می‌شوند و سپس نمونه‌های قدیمی با Graceful Shutdown متوقف می‌گردند؛ با این ترتیب، پنجره‌ی بدون backend سالم از بین می‌رود و نرخ خطای ۵۰۲ نزدیک به صفر می‌شود.

---

## ۵. جلوگیری از انتشار نسخه‌ی معیوب در CI

### ۵.۱ ایجاد باگ منطقی و تست کشف‌کننده (قرمز)
در کامیت [`fd6c906`](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/commit/fd6c906e3b77f2d14a5c34f614da0571a9ed7a21)، یک باگ اعتبارسنجی ورودی در `WhoamiController.java` ایجاد شد (`if (delayMs < -100)` به جای `if (delayMs < 0)`، که باعث می‌شد `delayMs=-5` بدون خطای `400 Bad Request` پذیرفته شود) و تست جدید [`WhoamiControllerTest.java`](../../backend/src/test/java/ir/ac/sharif/selab/web/WhoamiControllerTest.java) اضافه شد.

- **اجرای ناموفق (قرمز):** [51975198407](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/actions/runs/51975198407)
  - `Lint`: `success`
  - `Test Frontend`: `success`
  - `Test Backend`: **`failure`**
  - `Build` / `Push` / `Deploy`: همگی **`skipped`**

```text
[ERROR] Tests run: 2, Failures: 1, Errors: 0, Skipped: 0 -- in ir.ac.sharif.selab.web.WhoamiControllerTest
[ERROR]   WhoamiControllerTest.negativeDelayIsRejectedWithBadRequest:14
Expecting code to raise a throwable.
[ERROR] Tests run: 33, Failures: 1, Errors: 0, Skipped: 0
[INFO] BUILD FAILURE
```

- **مقایسه digest تگ `latest` در GHCR قبل و بعد از اجرای ناموفق:**
  - پیش از کامیت `fd6c906`: `sha256:44018dbcb13ef093c20bfa10022bf22a2f89855fdce6277da828c3483a308fe1`
  - پس از کامیت `fd6c906`: `sha256:44018dbcb13ef093c20bfa10022bf22a2f89855fdce6277da828c3483a308fe1` (**کاملاً بدون تغییر**)

### ۵.۲ رفع باگ بدون تغییر تست (سبز)
در کامیت [`d37e025`](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/commit/d37e025fbffb63b3f3f083193690f3a01dcf1ca0) بدون هیچ تغییر یا حذفی در `WhoamiControllerTest.java`، شرط به `if (delayMs < 0)` بازگردانده شد و اجرای [51975631356](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/actions/runs/51975631356) با موفقیت اجرا شد (تست بک‌اند ۳۳/۳۳ + IT 1/1، تست فرانت‌اند ۲۵/۲۵ + E2E 1/1، `build` و `push` به GHCR با digest جدید `sha256:8b5fef7a...`).

### ۵.۳ مقایسه‌ی دو شکست بخش ۴ و بخش ۵

| ویژگی | شکست بخش ۴ (تنظیمات استقرار) | شکست بخش ۵ (باگ منطقی کد) |
|---|---|---|
| شناسه‌ی اجرا | [51973994434](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/actions/runs/51973994434) | [51975198407](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/actions/runs/51975198407) |
| آخرین مرحله‌ی اجراشده | `deploy` (پس از `push`) | `test-backend` (موازی با `lint` و `test-frontend`) |
| وضعیت `build` و `push` | اجرا و موفق شدند | `skipped` شدند |
| تغییر تگ `latest` در GHCR | بله (نسخه‌ی معیوب منتشر شد) | خیر (digest ثابت ماند) |
| نیاز به Rollback | بله (`ROLLBACK_STATUS=SUCCEEDED`) | خیر (اصلاً مستقر نشد) |

### ۵.۴ نقش تست و ارتباط با چرخه‌ی Red-Green در TDD
اگر `WhoamiControllerTest` وجود نداشت، هیچ‌یک از ۳۱ تست پایه‌ی قبلی خطای `delayMs < -100` را بررسی نمی‌کردند؛ در نتیجه پایپ‌لاین کاملاً سبز می‌شد و نسخه‌ی معیوب تا GHCR و محیط استقرار پیش می‌رفت. این فرایند دقیقاً معادل چرخه‌ی **Red-Green در TDD** در مقیاس پایپ‌لاین CI است: ابتدا با یک تست مشخص، باگ را به‌شکل قطعی بازتولید می‌کنیم (**Red** — اجرای قرمز در `fd6c906`)، و سپس با حداقل تغییر در کد اصلی (بدون دستکاری تست)، سیستم را به وضعیت سبز برمی‌گردانیم (**Green** — اجرای سبز در `d37e025`).

---

## ۶. استقرار وب‌سایت ایستا با GitHub Pages

- **مخزن مجزا:** `https://github.com/alirezaAalaie/selab-lab6-pages`
- **وب‌سایت منتشرشده:** `https://alirezaaalaie.github.io/selab-lab6-pages/` (تنظیم‌شده با `build_type: workflow` / منبع `GitHub Actions`)
- **ساختار پروژه:** React + Vite + `react-router-dom` (`HashRouter`) با `base: '/selab-lab6-pages/'`، سه مسیر قابل پیمایش (`/`، `/pipeline`، `/about`) و دو کامپوننت قابل استفاده‌ی مجدد (`Navbar.jsx` و `InfoCard.jsx`).
- **تست‌ها:** ESLint، ۴ تست واحد کامپوننت با Vitest + React Testing Library (`Navbar.test.jsx` و `InfoCard.test.jsx`) و تست Playwright E2E روی خروجی واقعی ساخته‌شده (`dist/` سرو‌شده با `vite preview`).
- **پایپ‌لاین `.github/workflows/pages.yml`:** شامل دو job یعنی `build` (lint، تست واحد، build استاتیک، E2E روی `dist/`، `actions/upload-pages-artifact@v3`) و `deploy` (وابسته به `build`، محیط `github-pages`، مجوزهای `pages: write` و `id-token: write` و `actions/deploy-pages@v4`).
- **اجرای نخست (`e9b580a`):** [51969506788](https://github.com/alirezaAalaie/selab-lab6-pages/actions/runs/51969506788) — `build` و `deploy` هر دو موفق (`HTTP/2 200`).
- **اثبات انتشار خودکار با تغییر قابل مشاهده (`c3a3828`):** متن نشان صفحه اصلی به «نسخه ۱.۱ — انتشار خودکار» تغییر یافت و push شد؛ اجرای [51969901523](https://github.com/alirezaAalaie/selab-lab6-pages/actions/runs/51969901523) بدون هیچ دخالت دستی سایت را بازسازی و منتشر کرد و وجود رشته‌ی `نسخه ۱.۱ — انتشار خودکار` مستقیماً در باندل زنده‌ی `https://alirezaaalaie.github.io/selab-lab6-pages/assets/index-D8CTy4tw.js` تأیید شد.

![تنظیمات GitHub Pages روی منبع GitHub Actions](assets/github-pages-settings.png)

*(تصویر بالا از مسیر `Settings → Pages` مخزن `selab-lab6-pages` تأیید می‌کند که منبع انتشار روی `GitHub Actions` تنظیم شده و وب‌سایت روی `https://alirezaaalaie.github.io/selab-lab6-pages/` فعال است.)*

---

## ۷. پاسخ سؤالات تئوری

### ۷.۱ صحیح / غلط

1. **غلط.** در Continuous Delivery کد پس از عبور از تست‌ها *آماده‌ی انتشار* است اما استقرار در production معمولاً نیازمند تأیید انسانی است؛ استقرار کاملاً خودکار بدون تأیید انسانی تعریف **Continuous Deployment** است.
2. **صحیح.** GitHub به‌صورت خودکار برای هر اجرای workflow یک `GITHUB_TOKEN` موقت با عمر همان اجرا تولید می‌کند و نیازی به تعریف دستی آن در Secrets نیست.
3. **غلط.** GitHub Actions به‌صورت پیش‌فرض تمام jobهای مستقل داخل یک workflow را **به‌صورت موازی** اجرا می‌کند؛ برای ترتیب‌دهی باید صریحاً از `needs` استفاده شود.
4. **غلط.** تگ `latest` متغیر (mutable) است و با هر انتشار جدید جابه‌جا می‌شود؛ برای شناسایی دقیق نسخه‌ی مستقرشده و rollback مطمئن باید از تگ تغییرناپذیر مانند SHA کامیت یا digest (`@sha256:...`) استفاده کرد.
5. **غلط.** زنده بودن پردازش (Liveness) فقط نشان می‌دهد کانتینر اجرا شده است؛ تا زمانی که نمونه آماده پاسخ‌گویی واقعی و متصل به وابستگی‌ها (Readiness) نباشد، ارسال ترافیک باعث خطای ۵۰۲/۵۰۳ می‌شود.
6. **غلط.** Rolling Update بدون تنظیماتی مانند Readiness Probe، Graceful Shutdown، `maxUnavailable: 0` و سازگاری تغییرات دیتابیس همچنان می‌تواند در حین انتقال اتصالات باعث درخواست ناموفق شود.
7. **غلط.** GitHub Pages فقط فایل‌های استاتیک (HTML/CSS/JS/رسانه) را سرو می‌کند و هیچ runtime سمت سروری برای اجرای API Routeهای Next.js ندارد.
8. **صحیح.** مجوز `id-token: write` امکان دریافت توکن OIDC را برای تأیید هویت job نزد زیرساخت GitHub Pages فراهم می‌کند تا اکشن رسمی `actions/deploy-pages` بدون تعریف secret دستی کار کند.

### ۷.۲ سؤالات تحلیلی

#### ۱. مقایسه‌ی Rolling Update، Blue-Green و Canary Deployment
- **Rolling Update:** نمونه‌ها تدریجاً با نسخه‌ی جدید جایگزین می‌شوند. *مزیت:* مصرف منابع اضافی کم (فقط به اندازه‌ی `maxSurge`). *محدودیت:* هم‌زیستی موقت دو نسخه و rollback کندتر (نیاز به roll back تدریجی). *سناریوی مناسب:* سرویس‌های stateless عمومی با محدودیت بودجه/منابع زیرساخت.
- **Blue-Green Deployment:** یک محیط موازی کامل (Green) بالا می‌آید و ترافیک یکجا سوئیچ می‌شود. *مزیت:* استقرار و rollback تقریباً آنی با برگرداندن روتر به Blue. *محدودیت:* دو برابر شدن موقت مصرف منابع و نیاز به مدیریت جداگانه‌ی دیتابیس مشترک. *سناریوی مناسب:* سیستم‌های حیاتی بانکی یا تجاری که به سوئیچ فوری و تست کامل پیش از ترافیک واقعی نیاز دارند.
- **Canary Deployment:** نسخه‌ی جدید ابتدا فقط درصد کوچکی از ترافیک (مثلاً ۵٪) را می‌گیرد و با پایش خطا/تأخیر تدریجاً گسترش می‌یابد. *مزیت:* کمترین ریسک انتشار نسخه‌ی معیوب برای کل کاربران و rollback سریع فقط برای گروه کوچک. *محدودیت:* پیچیدگی بیشتر در load balancer، مشاهده‌پذیری و مدیریت نسخه. *سناریوی مناسب:* محصولات پرترافیک با ابزارهای مانیتورینگ بالغ (مثل APIهای عمومی با میلیون‌ها کاربر).

#### ۲. حذف ستون دیتابیس در حین Rolling Update
در حین Rolling Update نسخه‌های قدیم و جدید هم‌زمان به یک دیتابیس متصل‌اند؛ اگر نسخه‌ی جدید ستونی را که نسخه‌ی قدیم هنوز می‌خواند/می‌نویسد حذف کند، درخواست‌هایی که به نمونه‌های قدیمی می‌رسند فوراً با خطای SQL (مانند `column does not exist`) شکست می‌خورند.
- **راهکار:** الگوی **Expand-and-Contract** (تغییرات سازگار با عقب): ابتدا ستون/طرح جدید اضافه می‌شود و هر دو نسخه بدون تکیه به ستون قدیمی اجرا می‌شوند؛ سپس کد جدید که ستون قدیمی را استفاده نمی‌کند مستقر می‌شود؛ و تنها در انتشار بعدی (پس از خروج کامل نسخه‌ی قدیمی) ستون قدیمی حذف می‌شود.
- **آیا rollback image کافی است؟** خیر؛ اگر ستون قبلاً حذف شده باشد، برگرداندن image قدیمی مشکل را بدتر می‌کند چون نسخه‌ی قدیمی همچنان به ستون حذف‌شده وابسته است و باید schema/داده نیز بازیابی شود.

#### ۳. خطر حذف وابستگی `push`/`deploy` به تست‌ها در یک PR
اگر توسعه‌دهنده در یک PR فایل workflow را طوری تغییر دهد که `push`/`deploy` دیگر `needs` به تست‌ها نداشته باشد، هر کد معیوب، آسیب‌پذیر یا دارای باگ بدون بررسی کیفیت و تست مستقیماً منتشر و مستقر می‌شود.
- **مکانیزم ۱ — Branch Protection / Rulesets با Required Status Checks:** اجازه merge به شاخه‌ی محافظت‌شده را فقط در صورت سبز بودن چک‌های مشخص‌شده می‌دهد. *محدودیت:* اگر خود فایل workflow توسط PR تغییر کند و نام jobها عوض شود یا bypass ادمین فعال باشد، ممکن است دور زده شود؛ لذا باید با CODEOWNERS ترکیب شود.
- **مکانیزم ۲ — `CODEOWNERS` + Review الزامی روی `.github/workflows/` + GitHub Environments (Required Reviewers):** هر تغییر روی فایل‌های پایپ‌لاین نیازمند تأیید maintainer/DevOps است و محیط production قبل از اجرا تأیید انسانی می‌طلبد. *محدودیت:* سرعت تیم را کمی کاهش می‌دهد و به دقت انسانی بازبین وابسته است.

#### ۴. مقایسه‌ی میزبانی سایت ایستا روی GitHub Pages در مقابل کانتینر Nginx
- **هزینه و نگهداری:** GitHub Pages برای مخازن عمومی رایگان است و مدیریت سرور، TLS، CDN و آپتایم آن با GitHub است؛ میزبانی پشت Nginx نیازمند هزینه‌ی سرور/کانتینر، نگهداری سیستم‌عامل، تمدید گواهی و مانیتورینگ مداوم است.
- **کنترل زیرساخت و محدودیت‌های اجرایی:** در Nginx کنترل کامل روی هدرها، rate limiting، routing، reverse proxy و شبکه‌ی داخلی وجود دارد؛ در حالی که GitHub Pages فقط فایل ایستا سرو می‌کند، امکان تنظیم دلخواه هدرهای HTTP یا middleware ندارد و محدودیت حجم/پهنای باند دارد.
- **معماری پیشنهادی در صورت نیاز به احراز هویت و دیتابیس:** می‌توان فرانت‌اند ایستا را روی GitHub Pages/CDN نگه داشت و یک API جداگانه‌ی بک‌اند (مانند Spring Boot کانتینری پشت Nginx/Ingress یا سرویس managed) با دیتابیس PostgreSQL و احراز هویت استاندارد (مثلاً OAuth2/OIDC یا JWT در HttpOnly Cookie با تنظیمات دقیق CORS) مستقر کرد؛ یا کل برنامه را پشت یک reverse proxy واحد (مثل Nginx) به‌صورت یکپارچه اجرا کرد.

---

## ۸. راهنمای کوتاه ارائه و ویدیوی ۱۰ دقیقه‌ای
موارد قابل نمایش در ویدیوی تحویل:
1. ساختار [`.github/workflows/ci.yml`](../../.github/workflows/ci.yml) و نمودار `needs` و حداقل سطح دسترسی `permissions`.
2. اجرای موفق پایپ‌لاین ([51972301602](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/actions/runs/51972301602) / [51975631356](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/actions/runs/51975631356)) و نمایش پکیج‌ها و تگ‌های `latest` + SHA در GHCR.
3. اجرای ناموفق lint ([51974968020](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/actions/runs/51974968020)) و باگ عمدی بخش ۵ ([51975198407](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/actions/runs/51975198407)) و عدم تغییر digest در GHCR.
4. لاگ شکست استقرار و بازگشت خودکار به `e6f7749` ([51973994434](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/actions/runs/51973994434))، تأیید `version=e6f7749...` و داده‌ی پایدار `id=6 (CI-E6F7749)`.
5. وب‌سایت زنده‌ی `https://alirezaaalaie.github.io/selab-lab6-pages/` و پایپ‌لاین `pages.yml` ([51969901523](https://github.com/alirezaAalaie/selab-lab6-pages/actions/runs/51969901523)).
