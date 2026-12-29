<div dir="rtl" align="right">

# گزارش آزمایش ششم: CI/CD با GitHub Actions و استقرار خودکار

## خلاصه تحویل

| مورد | مقدار |
|---|---|
| مخزن اصلی | https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project |
| شاخه آزمایش | `experiment/ci-cd` (ساخته‌شده از `experiment/docker-nginx` در کامیت `c7a32ce`) |
| مخزن وب‌سایت ایستا (بخش ۶) | https://github.com/alirezaAalaie/selab-lab6-pages |
| وب‌سایت منتشرشده روی GitHub Pages | https://alirezaaalaie.github.io/selab-lab6-pages/ |
| آخرین اجرای سبز کامل (۶/۶) | [Run 51975631356 (`d37e025`)](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/actions/runs/51975631356) |

> **نکته امنیتی:** هیچ رمز عبور، توکن یا فایل `.env` در کد، workflowها یا این گزارش قرار داده نشده است. فقط `.env.example` در مخزن وجود دارد و احراز هویت GHCR صرفاً با `GITHUB_TOKEN` داخلی GitHub Actions انجام می‌شود.

---

## فهرست مطالب

1. [راه‌اندازی و بررسی وضعیت پایه](#۱-راهاندازی-و-بررسی-وضعیت-پایه)
2. [طراحی پایپ‌لاین Continuous Integration](#۲-طراحی-پایپلاین-continuous-integration)
3. [ساخت و انتشار Docker Image در GHCR](#۳-ساخت-و-انتشار-docker-image-در-ghcr)
4. [استقرار خودکار، اندازه‌گیری قطعی و Rollback](#۴-استقرار-خودکار-اندازهگیری-قطعی-و-rollback)
5. [جلوگیری از انتشار نسخه معیوب در CI](#۵-جلوگیری-از-انتشار-نسخه-معیوب-در-ci)
6. [استقرار وب‌سایت ایستا با GitHub Pages](#۶-استقرار-وبسایت-ایستا-با-github-pages)
7. [پاسخ سؤالات تئوری](#۷-پاسخ-سؤالات-تئوری)
8. [مرجع سریع نمایش در ویدیوی ۱۰ دقیقه‌ای](#۸-مرجع-سریع-نمایش-در-ویدیوی-۱۰-دقیقهای)

---

## ۱. راه‌اندازی و بررسی وضعیت پایه

### ۱.۱ تست‌های پایه و رگرسیون

شاخه `experiment/ci-cd` از روی `experiment/docker-nginx` ایجاد شد. تمام تست‌های پایه و رگرسیون بدون هیچ تغییر یا حذفی با JDK 17 اجرا و سبز شدند:

<div dir="ltr" align="left">

```text
$ cd backend && JAVA_HOME=/home/ubuntu/.jdks/corretto-17.0.18 sh ./mvnw -B test
[INFO] Tests run: 31, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
[INFO] Total time:  12.733 s
```

</div>

تست‌های محافظت‌شده شامل ۶ فایل در `regression/` به همراه `StarterContextTest`، `DemoDataSmokeTest` و `FrontendPackagingTest` (جمعاً **۳۱ تست**) تا پایان آزمایش دست‌نخورده ماندند.

### ۱.۲ اجرای پروژه آزمایش پنجم با ۳ نمونه بک‌اند

<div dir="ltr" align="left">

```text
NAME            IMAGE                STATUS                        PORTS
az2-backend-1   az2-backend          Up 4 days (healthy)           8080/tcp
az2-backend-2   az2-backend          Up 4 days (healthy)           8080/tcp
az2-backend-3   az2-backend          Up About a minute (healthy)   8080/tcp
az2-db-1        postgres:16-alpine   Up 4 days (healthy)
az2-nginx-1     az2-nginx            Up 4 days (healthy)           0.0.0.0:8080->8080/tcp
```

</div>

توزیع ۱۲ درخواست متوالی به `/api/whoami` از طریق Nginx (توزیع دقیق Round-Robin ۴-۴-۴):

<div dir="ltr" align="left">

```text
{'7f75df448b4a': 4, 'aec5c51e9f22': 4, '1a47ea14b1c2': 4}
```

</div>

### ۱.۳ مقایسه مراحل دستی (آزمایش ۵) و خودکار (آزمایش ۶)

- **در آزمایش پنجم (دستی):** ساخت imageها، اجرای تست‌های Maven، بررسی سلامت سرویس‌ها، تست توزیع بار و استقرار همگی به‌صورت دستی روی ماشین محلی انجام می‌شدند و هیچ lint خودکار، تست یکپارچگی PostgreSQL واقعی، تست E2E یا انتشار در رجیستری وجود نداشت.
- **در آزمایش ششم (خودکار):** تمام مراحل در GitHub Actions خودکار شدند:
  - اجرای موازی `lint`، تست بک‌اند (واحد + رگرسیون + PostgreSQL واقعی) و تست فرانت‌اند (واحد + Playwright E2E واقعی).
  - ساخت لایه‌ای با Docker Buildx و کش `gha`.
  - انتقال بدون بازسازی و انتشار دو تگ (`SHA` و `latest`) در GHCR با حداقل سطح دسترسی.
  - استقرار کنترل‌شده، اندازه‌گیری قطعی، بازگشت خودکار (Rollback) و انتشار وب‌سایت ایستا در GitHub Pages.

---

## ۲. طراحی پایپ‌لاین Continuous Integration

فایل workflow: [`.github/workflows/ci.yml`](../../.github/workflows/ci.yml)

- روی رویدادهای `push` و `pull_request` به مقصد `experiment/ci-cd` اجرا می‌شود.
- همچنین `workflow_dispatch` با ورودی‌های اختیاری برای آزمایش‌های کنترل‌شده کش (`disable_cache`) و شبیه‌سازی شکست استقرار (`simulate_deploy_failure`) تعریف شده است.

### ۲.۱ بررسی کیفیت کد (`lint`)

- **بک‌اند:** `maven-checkstyle-plugin:3.6.0` با تنظیمات [`backend/checkstyle.xml`](../../backend/checkstyle.xml) روی کد اصلی و تست.
- **فرانت‌اند:** ESLint v9 روی `frontend/src/**/*.js`.
  - کل ابزارها و `node_modules` در دایرکتوری مجزای `frontend-tests/` قرار گرفتند تا `backend/pom.xml` فایل‌های تست را داخل `static/` در JAR کپی نکند.

**آزمایش شکست عمدی `lint`:**
- کامیت: [`0cea57d`](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/commit/0cea57d06566667a2c2e54ca75040b95687a3d55) (افزودن یک `import java.util.UUID;` استفاده‌نشده)
- اجرا: [Run 51974968020](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/actions/runs/51974968020)
- نتیجه: `lint` شکست خورد و کارهای `build`، `push` و `deploy` همگی `skipped` شدند (`test-backend` و `test-frontend` موازی سبز شدند).

<div dir="ltr" align="left">

```text
[ERROR] .../backend/src/main/java/ir/ac/sharif/selab/web/WhoamiController.java:11:8:
        Unused import - java.util.UUID. [UnusedImports]
```

</div>

پس از حذف import اضافی، کار `lint` با `0 Checkstyle violations` و `0 ESLint errors` سبز شد.

### ۲.۲ تست بک‌اند (`test-backend`)

- سرویس واقعی `postgres:16-alpine` با `services:` و `pg_isready` راه‌اندازی می‌شود و آمادگی آن پیش از تست بررسی می‌گردد.
- تمام **۳۳ تست واحد و رگرسیون** (۳۱ تست پایه + ۲ تست جدید `WhoamiControllerTest`) اجرا می‌شوند.
- تست یکپارچگی جدید [`PostgresPersistenceIT.java`](../../backend/src/test/java/ir/ac/sharif/selab/integration/PostgresPersistenceIT.java) با پروفایل `-Ppostgres-it`:
  - روی `DatabaseMetaData.getDatabaseProductName()` مقدار `"PostgreSQL"` را assert می‌کند (روی H2 عمداً شکست می‌خورد).
  - عملیات واقعی ایجاد، خواندن، ویرایش و حذف را بدون `@Transactional` rollback روی PostgreSQL انجام می‌دهد و در `finally` پاک‌سازی می‌کند.

خروجی واقعی [Run 51975631356](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/actions/runs/51975631356):

<div dir="ltr" align="left">

```text
[INFO] Tests run: 33, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
[INFO] Running ir.ac.sharif.selab.integration.PostgresPersistenceIT
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 6.902 s
[INFO] BUILD SUCCESS
```

</div>

**مثال خطایی که تست واحد/H2 نمی‌بیند ولی PostgreSQL واقعی آشکار می‌کند:**

- دقت ستون `TIMESTAMP` در PostgreSQL **میکروثانیه** است (در حالی که در JVM/H2 نانوثانیه است)؛ به همین دلیل در `PostgresPersistenceIT` مقدار `createdAt` برگشتی از PostgreSQL مبنای مقایسه قرار گرفت.
- سخت‌گیری PostgreSQL در `UNIQUE`، `NOT NULL`، طول `VARCHAR(n)` و قفل‌گذاری هم‌زمان باعث می‌شود مسابقه‌هایی مانند کرش هم‌زمان ۳ نمونه روی DB خالی (بخش ۴.۲) در تست‌های تک‌نخی H2 هرگز دیده نشوند.

### ۲.۳ تست فرانت‌اند (`test-frontend`)

- **تست واحد (Vitest + jsdom):** ۲۵ تست مستقل روی دو ماژول:
  - `frontend/src/format.js` — ۱۴ تست
  - `frontend/src/dom.js` — ۱۱ تست
- **تست سرتاسری (Playwright E2E واقعی):**
  - کل پشته واقعی (PostgreSQL + Spring Boot + Nginx + فرانت‌اند) با `docker compose up -d --build` اجرا می‌شود.
  - **هیچ پاسخ API شبیه‌سازی (mock) نمی‌شود.**
  - پروژه پایه هیچ endpoint از نوع `DELETE` نداشت؛ برای اجرای CRUD کامل بدون تغییر رفتار قبلی، دو endpoint حداقلی `PATCH` و `DELETE` برای اعلان‌ها (`Announcement`) و دکمه‌های ویرایش/حذف در `course.js` اضافه شد.
  - سناریوی `announcement-crud.spec.js`: **ایجاد → مشاهده + `reload` → ویرایش + `reload` → حذف + `reload`**.

خروجی واقعی [Run 51975631356](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/actions/runs/51975631356):

<div dir="ltr" align="left">

```text
Test Files  2 passed (2)
1 passed (2.0s)
```

</div>

*(در نخستین اجرای `ee60aed` به نشانی [Run 51969508100](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/actions/runs/51969508100)، تست ویرایش پس از تبدیل متن عنوان به `<input>` دیگر با `hasText` پیدا نمی‌شد؛ این locator در کامیت `e6f7749` اصلاح و کل CRUD سبز شد.)*

### ۲.۴ نمودار وابستگی کارها (`needs`)

![نمودار وابستگی کارهای پایپ‌لاین CI/CD](assets/pipeline-dag.png)

- سه کار `lint`، `test-backend` و `test-frontend` مستقل‌اند و **موازی** اجرا می‌شوند.
- شکست حتی یکی از آن‌ها مانع اجرای `build`، `push` و `deploy` می‌شود و هر سه مرحله بعدی **`skipped`** خواهند شد.

<details>
<summary>نمایش کد Mermaid نمودار</summary>

<div dir="ltr" align="left">

```mermaid
flowchart LR
    lint["lint (Checkstyle + ESLint)"]
    tb["test-backend (Unit + PostgreSQL IT)"]
    tf["test-frontend (Vitest + Playwright E2E)"]
    build["build (Buildx + GHA Cache + .tar)"]
    push["push (GHCR: SHA + latest)"]
    deploy["deploy (3 replicas + Smoke + Rollback)"]

    lint --> build
    tb --> build
    tf --> build
    build --> push
    push --> deploy
```

</div>

</details>

---

## ۳. ساخت و انتشار Docker Image در GHCR

### ۳.۱ ساخت خودکار و اثر واقعی Cache

ساخت با `docker/setup-buildx-action@v3` و `docker/build-push-action@v6` انجام می‌شود. در حالت عادی از `type=gha,mode=max` استفاده می‌شود و در حالت بنچمارک بدون کش (`disable_cache=true`)، `no-cache: true` فعال می‌گردد.

**مقایسه هم‌کامیت روی `bb741a5` و runner یکسان (`ubuntu-latest`):**

| حالت ساخت | اجرا | Backend (s) | Nginx (s) | زمان کل (s) | تغییر نسبت به بدون Cache |
|---|---|---:|---:|---:|---:|
| بدون Cache (`no-cache: true`) | [51972981163](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/actions/runs/51972981163) | `41.43` | `2.96` | `44.63` | مبنا (`0%`) |
| با Cache گرم (`type=gha,mode=max`) | [51972985736](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/actions/runs/51972985736) | `5.29` | `3.05` | `8.36` | **`-81.3%`** (`-87.2%` روی Backend) |

*(نخستین ساخت کاملاً سرد تاریخچه روی `e6f7749` در [51970292464](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/actions/runs/51970292464) برابر **`118.14s`** بود که `106.12s` آن دانلود وابستگی‌های Maven در بک‌اند بود؛ در اجرای بعدی `aeffb62` به **`8.95s`** کاهش یافت.)*

### ۳.۲ انتشار بدون بازسازی در GHCR

**روش انتقال بین `build` و `push` بدون rebuild:**

1. کار `build` هر دو image را با `outputs: type=docker,dest=/tmp/images/{backend,nginx}.tar` خروجی می‌گیرد و با `actions/upload-artifact@v4` آپلود می‌کند.
2. کار `push` حتی `actions/checkout` ندارد؛ همان فایل‌های tar را با `actions/download-artifact@v4` دانلود و با `docker load` بارگذاری می‌کند.
3. هر image با دو تگ **`<SHA>`** و **`latest`** در GHCR منتشر می‌شود.

**نام ایمیج‌ها (تبدیل‌شده به حروف کوچک):**

- `ghcr.io/alirezaaalaie/selab-fall-2026-base-project/backend`
- `ghcr.io/alirezaaalaie/selab-fall-2026-base-project/nginx`

**Digestها و تگ‌های واقعی منتشرشده:**

| ایمیج | نسخه / کامیت | تگ‌ها | Digest |
|---|---|---|---|
| `backend` | `v1` (`e6f7749`) | `e6f7749...` | `sha256:7d0c06520508c500f46c7d025560791d4be735b327103e23206658148d26b0a5` |
| `backend` | `v2` (`bb741a5`) | `bb741a5...` | `sha256:9a2ffc2b578eb974f2a59cbc5ff8464c544952b600210242c992ca81b855d9d0` |
| `backend` | `bbb6ef6` | `bbb6ef6...` | `sha256:44018dbcb13ef093c20bfa10022bf22a2f89855fdce6277da828c3483a308fe1` |
| `backend` | نهایی (`d37e025`) | `d37e025...`, `latest` | `sha256:8b5fef7a65d4fe085ee03ddaa9c18edcba448c96c283357b85e797c21c50f6d3` |
| `nginx` | نهایی (`d37e025`) | `d37e025...`, `bbb6ef6...`, `aeffb62...`, `e6f7749...`, `latest` | `sha256:7062d46b80f250606bd66334ccb44b8e7524d4759e359f2d2643ece931e25633` |

![لیست پکیج‌های منتشرشده در GHCR](assets/ghcr-packages.png)

لینک مستقیم صفحه تگ‌ها برای هر پکیج:
- Backend: https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/pkgs/container/selab-fall-2026-base-project%2Fbackend
- Nginx: https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/pkgs/container/selab-fall-2026-base-project%2Fnginx

### ۳.۳ مدیریت دسترسی‌ها و `GITHUB_TOKEN` (اصل حداقل دسترسی)

- سطح پیش‌فرض مخزن و بالای فایل `ci.yml`: `permissions: contents: read`.
- **فقط** کار `push` مجوز `packages: write` می‌گیرد و کار `deploy` فقط `packages: read` دارد.
- **چرا نباید به همه کارها `packages: write` داد؟** کارهای `lint` و تست روی کد PRها و وابستگی‌های شخص ثالث (Maven، npm، اکشن‌ها) اجرا می‌شوند؛ اگر یکی از آن‌ها آلوده یا آسیب‌پذیر باشد، با داشتن `packages: write` می‌تواند image تولیدی در GHCR را بازنویسی یا مسموم کند.

---

## ۴. استقرار خودکار، اندازه‌گیری قطعی و Rollback

### ۴.۱ محیط استقرار (`docker-compose.prod.yml`) و نمایش نسخه

- فایل [`docker-compose.prod.yml`](../../docker-compose.prod.yml) هیچ `build:` یا Dockerfile محلی ندارد و مستقیم از GHCR دریافت می‌کند.
- شبکه‌های ایزوله (`edge` و `data` داخلی) و volume پایدار `pgdata` دقیقاً مطابق آزمایش پنجم حفظ شده‌اند.
- `WhoamiController` اکنون فیلد `version` (از `APP_VERSION` با پیش‌فرض `"dev"`) را برمی‌گرداند و رفتار `delayMs` را حفظ می‌کند:

<div dir="ltr" align="left">

```json
{
  "instance": "55726459bf5a",
  "version": "e6f7749fb27c64f6d15f4e328e64afae568992df",
  "delayMs": 0,
  "timestamp": "..."
}
```

</div>

- **اجرا بدون کد منبع:** کار `deploy` فقط `docker-compose.prod.yml` و یک `.env` موقت را داخل `${RUNNER_TEMP}/prod-deploy` کپی می‌کند (هیچ فایل کد منبعی وجود ندارد) و سرویس را بالا می‌آورد:

<div dir="ltr" align="left">

```bash
docker compose -f docker-compose.prod.yml --env-file .env up -d --scale backend=3
```

</div>

### ۴.۲ استقرار موفق (`v1 → v2`) و کنترل هم‌زمانی

- imageها صریحاً با **تگ SHA کامیت** (نه `latest`) pull می‌شوند.
- با `concurrency: { group: prod-deploy, cancel-in-progress: false }` از تداخل دو استقرار هم‌زمان جلوگیری می‌شود (در اجراهای `51973993321` و `51973994434`، استقرار دوم دقیقاً تا پایان اولی صبر کرد).
- **راه‌حل مسابقه‌ی DDL/seed در راه‌اندازی اولیه:** وقتی ۳ نمونه هم‌زمان روی دیتابیس خالی بالا آمدند (`51971508935`)، یکی از آن‌ها با `exit 1` متوقف شد. راه‌حل بدون تغییر منطق برنامه: ابتدا `db` + ۱ نمونه بک‌اند تا `healthy` و سپس `--scale backend=3`.

خروجی واقعی ارتقای موفق `e6f7749 → bb741a5` در [Run 51972301602](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/actions/runs/51972301602):

<div dir="ltr" align="left">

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

</div>

### ۴.۳ بازگشت خودکار (Rollback) پس از شکست استقرار

- اجرا: [Run 51973994434](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/actions/runs/51973994434) روی کامیت `bbb6ef6` (`simulate_deploy_failure=true` و `bootstrap_prev_tag=e6f7749...`).
- علت شکست: تزریق عمدی آدرس دیتابیس نامعتبر فقط در محیط استقرار (`jdbc:postgresql://nonexistent-db-host:5432/selab`) در حالی که تمام تست‌ها و انتشار GHCR سبز بودند.
- *(نکته: در اجرای قبلی `51972985736`، اولین بررسی `/api/whoami` ۱۳ میلی‌ثانیه بعد از healthy شدن به‌دلیل کش DNS با `valid=5s` در Nginx پاسخ `502` گرفت؛ با افزودن انتظار حداکثر ۱۵ ثانیه‌ای برای به‌روزرسانی DNS در `verify_whoami` بدون گذشت روی تطابق `version`، rollback کاملاً تأیید شد.)*

<div dir="ltr" align="left">

```text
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

</div>

با وجود موفقیت بازگشت، کار `deploy` با `exit 1` (**قرمز**) پایان یافت تا شکست استقرار `v2` در تاریخچه مشخص بماند.

### ۴.۴ اندازه‌گیری قطعی (Downtime) و تحلیل

اسکریپت [`scripts/measure_downtime.py`](../../scripts/measure_downtime.py) پیش از توقف `v1` در اجرای [51972301602](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/actions/runs/51972301602) با نرخ ثابت **`4.0 req/s`** (زیر سقف `10r/s` Nginx) درخواست فرستاد:

| شاخص | مقدار واقعی |
|---|---:|
| نرخ ارسال / فاصله نمونه‌برداری | `4.0 req/s` (`0.25s`) |
| مهلت انتظار هر پاسخ | `2.0 s` |
| تعداد کل درخواست‌ها | `107` |
| موفق (`HTTP 200`) / ناموفق (`HTTP 502`) | `21` / `86` (**`80.37%`** شکست) |
| کل بازه اندازه‌گیری | `27.618 s` (`16:07:39.278Z` → `16:08:06.896Z`) |
| اولین شکست → اولین بازیابی | `16:07:41.528Z` → `16:08:04.043Z` |
| **قطعی تخمینی** | **`22.515 s`** |
| میانگین / بیشینه تأخیر | `11.8 ms` / `1014.56 ms` |
| نسخه‌های مشاهده‌شده | `e6f7749...` و `bb741a5...` |

**تحلیل و راه کاهش قطعی:** دلیل قطعی ۲۲.۵ ثانیه‌ای، توقف هم‌زمان تمام ۳ نمونه `v1` پیش از آماده شدن `v2` است (دقت تخمین برابر فاصله نمونه‌برداری `±0.25s`). در **Rolling Update در Kubernetes** (یا Blue-Green)، ابتدا نمونه‌های جدید راه‌اندازی و پس از پاس شدن Readiness Probe وارد سرویس می‌شوند و سپس نمونه‌های قدیمی با Graceful Shutdown متوقف می‌شوند تا پنجره بدون سرویس حذف شود.

---

## ۵. جلوگیری از انتشار نسخه معیوب در CI

### ۵.۱ ایجاد باگ منطقی و تست (قرمز)

- کامیت: [`fd6c906`](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/commit/fd6c906e3b77f2d14a5c34f614da0571a9ed7a21)
- باگ عمدی در `WhoamiController.java`: تغییر شرط `delayMs < 0` به `delayMs < -100` (پذیرش غیرمجاز `delayMs=-5`).
- تست جدید: [`WhoamiControllerTest.java`](../../backend/src/test/java/ir/ac/sharif/selab/web/WhoamiControllerTest.java).
- اجرا: [Run 51975198407](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/actions/runs/51975198407) — `lint` و `test-frontend` سبز، `test-backend` **قرمز**، و `build` / `push` / `deploy` همگی **`skipped`**.

<div dir="ltr" align="left">

```text
[ERROR] WhoamiControllerTest.negativeDelayIsRejectedWithBadRequest:14
Expecting code to raise a throwable.
[ERROR] Tests run: 33, Failures: 1, Errors: 0, Skipped: 0
[INFO] BUILD FAILURE
```

</div>

**مقایسه digest تگ `latest` بک‌اند در GHCR:**

| زمان | Digest |
|---|---|
| قبل از کامیت باگ (`fd6c906`) | `sha256:44018dbcb13ef093c20bfa10022bf22a2f89855fdce6277da828c3483a308fe1` |
| بعد از اجرای قرمز | `sha256:44018dbcb13ef093c20bfa10022bf22a2f89855fdce6277da828c3483a308fe1` (**بدون تغییر**) |

### ۵.۲ رفع باگ بدون تغییر تست (سبز)

- کامیت: [`d37e025`](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/commit/d37e025fbffb63b3f3f083193690f3a01dcf1ca0) (`WhoamiControllerTest.java` دست‌نخورده باقی ماند).
- اجرا: [Run 51975631356](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/actions/runs/51975631356) — **۶/۶ سبز** و تگ `latest` به `sha256:8b5fef7a65d4...` به‌روزرسانی شد.

### ۵.۳ مقایسه شکست بخش ۴ و بخش ۵

| معیار | شکست بخش ۴ (تنظیمات استقرار) | شکست بخش ۵ (باگ منطقی کد) |
|---|---|---|
| شناسه اجرا | [51973994434](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/actions/runs/51973994434) | [51975198407](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/actions/runs/51975198407) |
| آخرین مرحله اجراشده | `deploy` (پس از `push`) | `test-backend` |
| وضعیت `build` و `push` | اجرا و موفق شدند | `skipped` شدند |
| تغییر `latest` در GHCR | بله | خیر (ثابت ماند) |
| نیاز به Rollback | بله (`SUCCEEDED`) | خیر |

### ۵.۴ نقش تست و ارتباط با Red-Green در TDD

بدون وجود `WhoamiControllerTest`، هیچ‌یک از ۳۱ تست پایه این خطا را تشخیص نمی‌دادند و نسخه معیوب منتشر می‌شد. این فرایند معادل چرخه **Red-Green در TDD** در سطح پایپ‌لاین است: ابتدا با تست جدید باگ آشکار و متوقف می‌شود (**Red** در `fd6c906`) و سپس با حداقل اصلاح در کد بدون دستکاری تست، پایپ‌لاین سبز می‌شود (**Green** در `d37e025`).

---

## ۶. استقرار وب‌سایت ایستا با GitHub Pages

| مورد | مقدار |
|---|---|
| مخزن مجزا | https://github.com/alirezaAalaie/selab-lab6-pages |
| سایت زنده | https://alirezaaalaie.github.io/selab-lab6-pages/ |
| فناوری | React + Vite + `HashRouter` با `base: '/selab-lab6-pages/'` |
| ساختار | ۳ مسیر (`/`, `/pipeline`, `/about`) + ۲ کامپوننت (`Navbar`, `InfoCard`) |
| تست‌ها | ESLint + ۴ تست واحد Vitest/RTL + Playwright E2E روی خروجی واقعی `dist/` |
| پایپ‌لاین `.github/workflows/pages.yml` | `build` (`upload-pages-artifact@v3`) → `deploy` (`pages: write`, `id-token: write`, `deploy-pages@v4`) |
| اجرای نخست (`e9b580a`) | [Run 51969506788](https://github.com/alirezaAalaie/selab-lab6-pages/actions/runs/51969506788) (۲/۲ سبز، `HTTP/2 200`) |
| انتشار خودکار تغییر `v1.1` (`c3a3828`) | [Run 51969901523](https://github.com/alirezaAalaie/selab-lab6-pages/actions/runs/51969901523) (متن «نسخه ۱.۱ — انتشار خودکار» روی باندل زنده تأیید شد) |

![تنظیمات GitHub Pages روی منبع GitHub Actions](assets/github-pages-settings.png)

---

## ۷. پاسخ سؤالات تئوری

### ۷.۱ صحیح / غلط

1. **غلط.** در Continuous Delivery کد پس از عبور از تست‌ها *آماده انتشار* است اما استقرار در production معمولاً نیازمند تأیید انسانی است؛ استقرار کاملاً خودکار بدون تأیید انسانی **Continuous Deployment** است.
2. **صحیح.** `GITHUB_TOKEN` به‌صورت خودکار برای هر اجرای workflow تولید می‌شود و نیاز به ذخیره دستی در Secrets ندارد.
3. **غلط.** jobهای مستقل در GitHub Actions به‌صورت پیش‌فرض **موازی** اجرا می‌شوند؛ برای ترتیب‌دهی باید صریحاً از `needs` استفاده شود.
4. **غلط.** تگ `latest` متغیر (mutable) است؛ برای شناسایی دقیق نسخه و rollback مطمئن باید از تگ تغییرناپذیر مانند SHA یا digest استفاده کرد.
5. **غلط.** صرف زنده بودن پردازش (Liveness) برای ارسال ترافیک کافی نیست؛ نمونه باید Readiness Probe را پاس کند و آماده پاسخ‌گویی باشد.
6. **غلط.** Rolling Update بدون Readiness Probe، Graceful Shutdown، `maxUnavailable: 0` و سازگاری تغییرات دیتابیس می‌تواند همچنان خطا تولید کند.
7. **غلط.** GitHub Pages فقط فایل‌های استاتیک را سرو می‌کند و runtime سمت سرور برای API Routeهای Next.js ندارد.
8. **صحیح.** `id-token: write` توکن OIDC لازم را برای احراز هویت با `actions/deploy-pages` بدون تعریف secret دستی فراهم می‌کند.

### ۷.۲ سؤالات تحلیلی

**۱. مقایسه Rolling Update، Blue-Green و Canary Deployment**

| روش | مصرف منابع | سرعت استقرار و Rollback | ریسک نسخه معیوب | سناریوی مناسب |
|---|---|---|---|---|
| **Rolling Update** | کم (فقط به اندازه `maxSurge`) | متوسط / کندتر (تدریجی) | متوسط (بخشی از نمونه‌ها) | سرویس‌های stateless با بودجه محدود |
| **Blue-Green** | ۲ برابر در لحظه سوئیچ | بسیار سریع (سوئیچ آنی روتر) | بالا در لحظه سوئیچ (اما rollback فوری) | سیستم‌های حیاتی نیازمند بازگشت آنی |
| **Canary** | کم تا متوسط | تدریجی و کنترل‌شده | کمترین (درصد محدود ترافیک) | APIهای پرترافیک با مانیتورینگ بالغ |

**۲. حذف ستون دیتابیس در حین Rolling Update**

- نسخه‌های قدیم و جدید هم‌زمان به یک دیتابیس وصل‌اند؛ حذف ستون مورد نیاز نسخه قبلی فوراً باعث خطای SQL (`column does not exist`) می‌شود.
- **راه‌حل (Expand-and-Contract):** ابتدا ستون/طرح جدید اضافه می‌شود، سپس کد جدید بدون وابستگی به ستون قدیمی مستقر می‌شود و تنها بعد از خروج کامل نسخه قدیمی، ستون قدیمی حذف می‌گردد.
- **آیا rollback image کافی است؟** خیر؛ پس از حذف ستون، برگرداندن image قدیمی مشکل را حل نمی‌کند و باید schema/داده نیز بازیابی شود.

**۳. خطر حذف وابستگی `push`/`deploy` به تست‌ها در یک PR**

- باعث می‌شود کد معیوب یا آسیب‌پذیر بدون هیچ تستی منتشر و مستقر شود.
- **مکانیزم ۱ — Branch Protection / Rulesets + Required Status Checks:** merge فقط با سبز بودن چک‌های مشخص مجاز است. *محدودیت:* با تغییر نام jobها در workflow یا bypass ادمین ممکن است دور زده شود.
- **مکانیزم ۲ — `CODEOWNERS` روی `.github/workflows/` + Required Reviewers روی Environment:** تغییرات پایپ‌لاین نیازمند بازبینی maintainer است و استقرار production تأیید انسانی می‌خواهد. *محدودیت:* کندتر شدن چرخه تحویل و وابستگی به دقت بازبین.

**۴. GitHub Pages در مقابل کانتینر Nginx**

- **هزینه و نگهداری:** GitHub Pages برای مخازن عمومی رایگان است و TLS/CDN/آپتایم آن با GitHub است؛ Nginx هزینه زیرساخت، نگهداری سیستم‌عامل، تمدید گواهی و مانیتورینگ دارد.
- **کنترل و محدودیت:** Nginx کنترل کامل هدرها، rate limit، routing و reverse proxy می‌دهد؛ GitHub Pages فقط فایل ایستا سرو می‌کند و محدودیت حجم/پهنای باند و تنظیم هدر دارد.
- **معماری پیشنهادی برای احراز هویت و دیتابیس:** فرانت‌اند ایستا روی GitHub Pages/CDN + API بک‌اند جداگانه (مثلاً Spring Boot پشت Nginx با PostgreSQL و احراز هویت OAuth2/OIDC یا JWT در HttpOnly Cookie با CORS دقیق)، یا اجرای یکپارچه پشت یک reverse proxy واحد.

---

## ۸. مرجع سریع نمایش در ویدیوی ۱۰ دقیقه‌ای

- ساختار [`.github/workflows/ci.yml`](../../.github/workflows/ci.yml)، نمودار `needs` و `permissions` حداقلی.
- اجرای سبز نهایی ([51975631356](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/actions/runs/51975631356)) و پکیج‌ها/تگ‌های GHCR.
- شکست lint ([51974968020](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/actions/runs/51974968020)) و باگ عمدی بخش ۵ ([51975198407](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/actions/runs/51975198407)) + ثابت ماندن digest.
- شکست استقرار و rollback خودکار به `e6f7749` ([51973994434](https://github.com/alirezaAalaie/SELab-Fall-2026-Base-Project/actions/runs/51973994434)) + تأیید نسخه و داده `id=6`.
- سایت زنده `https://alirezaaalaie.github.io/selab-lab6-pages/` و اجرای [51969901523](https://github.com/alirezaAalaie/selab-lab6-pages/actions/runs/51969901523).

</div>
