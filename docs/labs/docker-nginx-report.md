# گزارش آزمایش Docker و Nginx

- **درس:** آزمایشگاه مهندسی نرم‌افزار (دانشگاه صنعتی شریف)
- **شاخه (branch):** `experiment/docker-nginx` (منشعب از `main` روی commit `8fadadd`)
- **وضعیت تست‌ها و محافظ تغییرات:** هیچ فایل سورس یا تست ردیابی‌شده (tracked) در ریپو تغییر نکرده است (`git diff --stat` خالی). تنها فایل کد اضافه‌شده به بک‌اند `backend/src/main/java/ir/ac/sharif/selab/web/WhoamiController.java` است و هر ۳۱ تست Maven پس از این تغییر سبز باقی ماندند.
- **محیط اجرا:**

| ابزار | نسخه |
| --- | --- |
| Docker | `27.5.1` (`27.5.1-0ubuntu3~24.10.1`) |
| Docker Compose | `v2.33.0` (`2.33.0+ds1-0ubuntu1~24.10.1`) |
| `hey` | `0.1.4` |
| JDK | OpenJDK `17.0.18` (Corretto LTS) |
| Nginx (در کانتینر) | `1.27.5` (`nginxinc/nginx-unprivileged:1.27-alpine`) |
| PostgreSQL (در کانتینر) | `16-alpine` |

---

## بخش ۱: راه‌اندازی و بررسی وضعیت پایه

در اجرای پایه (بدون Docker)، بک‌اند با دیتابیس حافظه‌ای `H2` اجرا می‌شود و فایل‌های استاتیک `frontend/` هنگام build داخل `target/classes/static` بسته‌بندی می‌شوند. از آن‌جا که فایل `backend/mvnw` روی دیسک مجوز اجرا نداشت، بدون تغییر permission آن با `sh ./mvnw` اجرا شد.

### اجرای تست‌های پایه

```bash
$ JAVA_HOME=/home/ubuntu/.jdks/corretto-17.0.18 PATH="$JAVA_HOME/bin:$PATH" bash -c 'cd backend && sh ./mvnw test'
```

```text
[INFO] Running ir.ac.sharif.selab.FrontendPackagingTest
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.168 s -- in ir.ac.sharif.selab.FrontendPackagingTest
[INFO] Running ir.ac.sharif.selab.regression.AnnouncementFanoutRegressionTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 6.649 s -- in ir.ac.sharif.selab.regression.AnnouncementFanoutRegressionTest
[INFO] Running ir.ac.sharif.selab.regression.EnrollmentRegressionTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.113 s -- in ir.ac.sharif.selab.regression.EnrollmentRegressionTest
[INFO] Running ir.ac.sharif.selab.regression.AssignmentVisibilityRegressionTest
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.175 s -- in ir.ac.sharif.selab.regression.AssignmentVisibilityRegressionTest
[INFO] Running ir.ac.sharif.selab.regression.GradeScaleRegressionTest
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.023 s -- in ir.ac.sharif.selab.regression.GradeScaleRegressionTest
[INFO] Running ir.ac.sharif.selab.regression.SubmissionValidationRegressionTest
[INFO] Tests run: 9, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.176 s -- in ir.ac.sharif.selab.regression.SubmissionValidationRegressionTest
[INFO] Running ir.ac.sharif.selab.StarterContextTest
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.016 s -- in ir.ac.sharif.selab.StarterContextTest
[INFO] Running ir.ac.sharif.selab.DemoDataSmokeTest
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.083 s -- in ir.ac.sharif.selab.DemoDataSmokeTest
[INFO] Results:
[INFO] Tests run: 31, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
[INFO] Total time:  13.675 s
[INFO] Finished at: 2026-12-20T08:11:50-06:00
```

ساخت JAR با دستور `sh ./mvnw -DskipTests package` در `24.414 s` انجام شد و فایل `backend/target/selab-0.1.0.jar` را تولید کرد.

### سناریوی کوتاه README روی JAR مستقل (H2)

پس از اجرای `java -jar backend/target/selab-0.1.0.jar` (در اجرای اول: `PID=40675`)، سلامت سرویس بررسی شد و چرخه‌ی کامل ایجاد درس، تکلیف، ثبت‌نام، ارسال پاسخ و نمره‌دهی اجرا شد (در تست اولیه ارسال هم‌زمان `content` و `url` طبق قاعده‌ی `SubmissionService` رد شد و در اجرای زیر فقط `content` ارسال شده است):

```bash
$ curl -sf http://localhost:8080/actuator/health
{"groups":["liveness","readiness"],"status":"UP"}

$ curl -sf http://localhost:8080/api/users
[
  {"id": 1, "fullName": "دکتر رضایی", "role": "INSTRUCTOR"},
  {"id": 2, "fullName": "دکتر محمدی", "role": "INSTRUCTOR"},
  {"id": 3, "fullName": "سارا احمدی", "role": "STUDENT"},
  {"id": 4, "fullName": "علی کریمی", "role": "STUDENT"},
  {"id": 5, "fullName": "مریم حسینی", "role": "STUDENT"},
  {"id": 6, "fullName": "رضا نوری", "role": "STUDENT"}
]
```

ایجاد و انتشار درس `CS999` با کاربر استاد (`X-Demo-User-Id: 1`):

```bash
$ curl -sf -X POST http://localhost:8080/api/courses -H 'X-Demo-User-Id: 1' -H 'Content-Type: application/json' -d '{"code":"CS999","title":"آزمایش زیرساخت بدون داکر"}'
{
  "id": 6,
  "code": "CS999",
  "title": "آزمایش زیرساخت بدون داکر",
  "instructorName": "دکتر رضایی",
  "status": "DRAFT",
  "enrollmentCount": 0,
  "enrolled": false
}
$ curl -sf -X POST http://localhost:8080/api/courses/6/publish -H 'X-Demo-User-Id: 1'
{
  "id": 6,
  "code": "CS999",
  "title": "آزمایش زیرساخت بدون داکر",
  "instructorName": "دکتر رضایی",
  "status": "PUBLISHED",
  "enrollmentCount": 0,
  "enrolled": false
}
```

ایجاد و انتشار تکلیف، ثبت‌نام دانشجو (`X-Demo-User-Id: 3`)، ارسال پاسخ و نمره‌دهی توسط استاد:

```bash
$ curl -sf -X POST http://localhost:8080/api/courses/6/assignments -H 'X-Demo-User-Id: 1' -H 'Content-Type: application/json' -d '{"title":"تکلیف آزمایشی خط پایه","description":"بررسی سناریوی کامل روی H2","dueAt":"2026-12-31T23:59:00Z"}'
{
  "id": 9,
  "courseId": 6,
  "courseTitle": "آزمایش زیرساخت بدون داکر",
  "title": "تکلیف آزمایشی خط پایه",
  "description": "بررسی سناریوی کامل روی H2",
  "dueAt": "2026-12-31T23:59:00Z",
  "status": "DRAFT",
  "submitted": false,
  "submissionCount": 0
}
$ curl -sf -X POST http://localhost:8080/api/assignments/9/publish -H 'X-Demo-User-Id: 1'
{
  "id": 9,
  "courseId": 6,
  "courseTitle": "آزمایش زیرساخت بدون داکر",
  "title": "تکلیف آزمایشی خط پایه",
  "description": "بررسی سناریوی کامل روی H2",
  "dueAt": "2026-12-31T23:59:00Z",
  "status": "PUBLISHED",
  "submitted": false,
  "submissionCount": 0
}
$ curl -sf -X POST http://localhost:8080/api/courses/6/enrollments -H 'X-Demo-User-Id: 3'
{
  "id": 6,
  "code": "CS999",
  "title": "آزمایش زیرساخت بدون داکر",
  "instructorName": "دکتر رضایی",
  "status": "PUBLISHED",
  "enrollmentCount": 1,
  "enrolled": true
}
$ curl -sf -X POST http://localhost:8080/api/assignments/9/submissions -H 'X-Demo-User-Id: 3' -H 'Content-Type: application/json' -d '{"content":"پاسخ آزمایشی دانشجو برای تکلیف خط پایه"}'
{
  "id": 7,
  "assignmentId": 9,
  "assignmentTitle": "تکلیف آزمایشی خط پایه",
  "studentName": "سارا احمدی",
  "content": "پاسخ آزمایشی دانشجو برای تکلیف خط پایه",
  "url": null,
  "submittedAt": "2026-12-20T14:13:21.263576790Z",
  "grade": null,
  "letter": null,
  "feedback": null,
  "reviewedAt": null
}
$ curl -sf -X PATCH http://localhost:8080/api/submissions/7/grade -H 'X-Demo-User-Id: 1' -H 'Content-Type: application/json' -d '{"grade":19,"feedback":"پاسخ کامل و دقیق است."}'
{
  "id": 7,
  "assignmentId": 9,
  "assignmentTitle": "تکلیف آزمایشی خط پایه",
  "studentName": "سارا احمدی",
  "content": "پاسخ آزمایشی دانشجو برای تکلیف خط پایه",
  "url": null,
  "submittedAt": "2026-12-20T14:13:21.263577Z",
  "grade": 19,
  "letter": "الف",
  "feedback": "پاسخ کامل و دقیق است.",
  "reviewedAt": "2026-12-20T14:13:21.348767439Z"
}
```

مشاهده‌ی وضعیت ارسال‌ها توسط دانشجو و گزارش کلی استاد پیش از ری‌استارت:

```bash
$ curl -sf -H 'X-Demo-User-Id: 3' http://localhost:8080/api/me/submissions
[
  {
    "id": 7,
    "assignmentId": 9,
    "assignmentTitle": "تکلیف آزمایشی خط پایه",
    "studentName": "سارا احمدی",
    "content": "پاسخ آزمایشی دانشجو برای تکلیف خط پایه",
    "url": null,
    "submittedAt": "2026-12-20T14:13:21.263577Z",
    "grade": 19,
    "letter": "الف",
    "feedback": "پاسخ کامل و دقیق است.",
    "reviewedAt": "2026-12-20T14:13:21.348767Z"
  },
  {
    "id": 2,
    "assignmentId": 2,
    "assignmentTitle": "تمرین ۲: حلقه‌ها",
    "studentName": "سارا احمدی",
    "content": null,
    "url": "https://example.com/homeworks/loops",
    "submittedAt": "2026-12-20T14:13:19.679353Z",
    "grade": null,
    "letter": null,
    "feedback": null,
    "reviewedAt": null
  },
  {
    "id": 1,
    "assignmentId": 1,
    "assignmentTitle": "تمرین ۱: متغیرها و انواع داده",
    "studentName": "سارا احمدی",
    "content": "متغیرها ظرف نگهداری داده هستند و نوع آن‌ها مشخص می‌کند چه عملیاتی مجاز است.",
    "url": null,
    "submittedAt": "2026-12-20T14:13:19.676353Z",
    "grade": 18,
    "letter": "الف",
    "feedback": "پاسخ کامل و دقیق بود.",
    "reviewedAt": "2026-12-20T14:13:19.662117Z"
  }
]
```

```bash
$ curl -sf -H 'X-Demo-User-Id: 1' http://localhost:8080/api/reports/overview
[
  {
    "courseId": 1,
    "code": "CS101",
    "title": "مبانی برنامه‌نویسی",
    "enrollmentCount": 3,
    "assignments": [
      {"assignmentId": 1, "title": "تمرین ۱: متغیرها و انواع داده", "submissionCount": 2, "ratePercent": 66.67},
      {"assignmentId": 2, "title": "تمرین ۲: حلقه‌ها", "submissionCount": 1, "ratePercent": 33.33}
    ]
  },
  {
    "courseId": 2,
    "code": "CS201",
    "title": "ساختمان داده‌ها",
    "enrollmentCount": 2,
    "assignments": [
      {"assignmentId": 3, "title": "تمرین ۱: آرایه‌ها", "submissionCount": 2, "ratePercent": 100.0},
      {"assignmentId": 4, "title": "تمرین ۲: پشته", "submissionCount": 0, "ratePercent": 0.0}
    ]
  },
  {
    "courseId": 5,
    "code": "CS501",
    "title": "هوش مصنوعی",
    "enrollmentCount": 0,
    "assignments": [
      {"assignmentId": 8, "title": "تمرین ۱: جست‌وجوی هوشمند", "submissionCount": 0, "ratePercent": 0.0}
    ]
  },
  {
    "courseId": 6,
    "code": "CS999",
    "title": "آزمایش زیرساخت بدون داکر",
    "enrollmentCount": 1,
    "assignments": [
      {"assignmentId": 9, "title": "تکلیف آزمایشی خط پایه", "submissionCount": 1, "ratePercent": 100.0}
    ]
  }
]
```

### اتصال فرانت‌اند به بک‌اند (`frontend/src/api.js`)

```javascript
const API_BASE = '/api';
const USER_STORAGE_KEY = 'selab.demoUserId';
...
async function request(path, options = {}) {
  const { method = 'GET', body } = options;
  const headers = {};
  const userId = storedUserId();
  if (userId !== null) {
    headers['X-Demo-User-Id'] = String(userId);
  }
  if (body !== undefined) {
    headers['Content-Type'] = 'application/json';
  }
  let response;
  try {
    response = await fetch(`${API_BASE}${path}`, {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
    });
  } catch (error) {
    throw new Error('ارتباط با سرور برقرار نشد');
  }
  ...
```

استفاده از مسیر نسبی `/api` باعث می‌شود مرورگر همه‌ی درخواست‌ها را به همان origin اصلی بفرستد، بنابراین با قرار دادن Nginx روی همان مبدأ برای سرو فایل‌های استاتیک و proxy کردن `/api/`، نیازی به هاردکد کردن آدرس بک‌اند، تنظیم `CORS` یا بازساخت فرانت‌اند در محیط‌های مختلف نیست.

### آزمون ری‌استارت و از دست رفتن داده‌ی H2

پس از توقف اجرای اول (`PID=40675`) و بالا آوردن مجدد JAR روی پورت `8080` (`PID=40874`)، خروجی `GET /api/courses` و `GET /api/reports/overview` فقط شامل ۳ درس seedشده بود و `CS999` به‌همراه تکلیف و نمره‌ی ثبت‌شده‌اش کاملاً ناپدید شد:

```bash
$ curl -sf -H 'X-Demo-User-Id: 1' http://localhost:8080/api/courses
[
  {"id": 1, "code": "CS101", "title": "مبانی برنامه‌نویسی", "instructorName": "دکتر رضایی", "status": "PUBLISHED", "enrollmentCount": 3, "enrolled": false},
  {"id": 2, "code": "CS201", "title": "ساختمان داده‌ها", "instructorName": "دکتر رضایی", "status": "PUBLISHED", "enrollmentCount": 2, "enrolled": false},
  {"id": 5, "code": "CS501", "title": "هوش مصنوعی", "instructorName": "دکتر رضایی", "status": "DRAFT", "enrollmentCount": 0, "enrolled": false}
]
```

دلیل این رفتار حافظه‌ای بودن (`in-memory`) دیتابیس `H2` است: داده‌ها صرفاً در فضای حافظه‌ی همان پروسه‌ی JVM نگه‌داری می‌شوند، با بسته شدن پروسه آزاد می‌شوند و در اجرای بعدی اسکیما از نو ساخته شده و فقط داده‌های اولیه توسط seeder درج می‌شوند.

---

## بخش ۲: Dockerfile بک‌اند

برای مقایسه‌ی اثر `multi-stage build` و کش لایه‌ها، دو Dockerfile در پوشه‌ی `backend/` (با build context ریشه‌ی ریپو) نوشته شد:

- **`backend/Dockerfile.single`:** تک‌مرحله‌ای روی `eclipse-temurin:17-jdk`؛ کل `backend/` و `frontend/` را کپی می‌کند، JAR را می‌سازد و با همان JDK سنگین و کاربر پیش‌فرض `root` و بدون `HEALTHCHECK` اجرا می‌کند.
- **`backend/Dockerfile`:** دو مرحله‌ای (`multi-stage`):
  - مرحله‌ی `builder` روی `eclipse-temurin:17-jdk`: ابتدا `mvnw`، `pom.xml` و `.mvn` کپی و دستور `./mvnw -B -DskipTests dependency:go-offline` اجرا می‌شود تا کش وابستگی‌های Maven با تغییر سورس‌کد باطل نشود؛ سپس `backend/src` و `frontend/` کپی و بسته‌بندی انجام می‌شود.
  - مرحله‌ی نهایی روی `eclipse-temurin:17-jre-alpine`: کاربر غیرممتاز `app` ساخته می‌شود، فقط فایل `selab-0.1.0.jar` با مالکیت `app:app` کپی می‌شود، `USER app` فعال است، `JAVA_TOOL_OPTIONS="-XX:InitialRAMPercentage=25.0 -XX:MaxRAMPercentage=70.0 -XX:+ExitOnOutOfMemoryError"` تنظیم شده تا مصرف heap با محدودیت `512m` کانتینر هماهنگ بماند و `HEALTHCHECK` روی `http://127.0.0.1:8080/actuator/health` (`--interval=10s --timeout=3s --start-period=45s --retries=3`) تعریف شده است.
- **`.dockerignore`:** با حذف `.git`، `.env`، `.env.*`، `backend/target`، `docs`، `scripts`، `docker-compose.yml` و فایل‌های غیرمرتبط با اجرا (`*.mkv`, `*.zip`, `*.txt`, `*.md`) حجم `build context` ارسالی به Docker daemon در بیلد دستی به `293.4kB` (حدود `293 KB`) رسید (در BuildKit هنگام `docker compose up --build` به `190.62kB` / `152.19kB`).

### مقایسه‌ی حجم و زمان ساخت imageها

```bash
$ sg docker -c "docker images selab-backend"
REPOSITORY      TAG       IMAGE ID       CREATED         SIZE
selab-backend   multi     ad70cc98d01c   6 seconds ago   248MB
selab-backend   single    424a38d788be   6 minutes ago   616MB

$ sg docker -c "docker image inspect selab-backend:single selab-backend:multi --format '{{.RepoTags}} {{.Size}}'"
[selab-backend:single] 616437529
[selab-backend:multi] 248336881
```

| Image | Image ID | حجم (bytes) | حجم (MB / MiB) | زمان cold build |
| --- | --- | ---: | ---: | ---: |
| `selab-backend:single` | `424a38d788be` | `616,437,529` | `616.44 MB` / `587.88 MiB` | `4m53.828s` |
| `selab-backend:multi` | `ad70cc98d01c` | `248,336,881` | `248.34 MB` / `236.83 MiB` | `6m44.294s` |
| **صرفه‌جویی** | — | **`368,100,648`** | **`368.10 MB` / `351.05 MiB` (`59.71%`)** | — |

زمان بالاتر در cold build نسخه‌ی multi-stage به‌دلیل اجرای جداگانه‌ی `dependency:go-offline` و دانلود یک‌باره‌ی تعدادی پلاگین بیشتر (و نوسان سرعت دانلود از Maven Central) است. در مقابل، image نهایی با حذف JDK، سورس‌کد و کش `.m2` و استفاده از `jre-alpine` دقیقاً **`59.71%`** کوچک‌تر شده است.

بررسی کاربر اجرایی داخل image نهایی:

```bash
$ sg docker -c "docker run --rm --entrypoint id selab-backend:multi"
uid=100(app) gid=101(app) groups=101(app)
```

### آزمون کش لایه‌ها (layer caching)

برای بررسی عملکرد کش، خط `// cache-check` به انتهای `WhoamiController.java` اضافه شد و image دوباره بیلد گرفته شد (خطوط تکراری دانلود در بیلد سرد قبل وجود ندارند و اینجا کل لایه‌ی وابستگی از کش خوانده می‌شود):

```text
Sending build context to Docker daemon  293.4kB

Step 1/17 : FROM eclipse-temurin:17-jdk AS builder
 ---> 162f67124a23
Step 2/17 : WORKDIR /workspace/backend
 ---> Using cache
 ---> eb18bc28a093
Step 3/17 : COPY backend/mvnw backend/pom.xml ./
 ---> Using cache
 ---> c2d3afba189a
Step 4/17 : COPY backend/.mvn ./.mvn
 ---> Using cache
 ---> 1c5d437264f4
Step 5/17 : RUN chmod +x mvnw && ./mvnw -B -DskipTests dependency:go-offline
 ---> Using cache
 ---> 2c095cde272f
Step 6/17 : COPY backend/src ./src
 ---> 8680707ae540
Step 7/17 : COPY frontend /workspace/frontend
 ---> 0032ca36dae0
Step 8/17 : RUN ./mvnw -B -DskipTests package
...
[INFO] BUILD SUCCESS
[INFO] Total time:  5.616 s
...
Step 12/17 : COPY --from=builder --chown=app:app /workspace/backend/target/selab-0.1.0.jar /app/app.jar
 ---> 736796da5688
...
Successfully built be199a81c957
Successfully tagged selab-backend:multi

real	0m9.992s
```

زمان rebuild پس از تغییر سورس از `6m44.294s` به **`9.992s`** کاهش یافت چون لایه‌ی `dependency:go-offline` از کش استفاده کرد. بلافاصله خط تستی از `WhoamiController.java` حذف شد (`git diff` خالی) و بیلد تمیز با کش کامل در `0m0.098s` تمام شد.

---

## بخش ۳: Docker Compose و PostgreSQL

فایل `docker-compose.yml` سه سرویس را بدون `container_name` (برای پشتیبانی از `--scale`) روی دو شبکه‌ی جداگانه بالا می‌آورد:

| سرویس | Image / Build | شبکه‌ها | محدودیت و تنظیمات کلیدی |
| --- | --- | --- | --- |
| `db` | `postgres:16-alpine` | `data` | volume نام‌دار `pgdata` روی `/var/lib/postgresql/data`، `pg_isready` healthcheck، بدون انتشار پورت روی میزبان |
| `backend` | `backend/Dockerfile` | `edge`, `data` | `depends_on: db (service_healthy)`، `mem_limit: 512m`، `cpus: 1.0`، اتصال JDBC به `jdbc:postgresql://db:5432/${POSTGRES_DB}` |
| `nginx` | `nginx/Dockerfile` | `edge` | `depends_on: backend (service_healthy)`، انتشار `${NGINX_PORT:-8080}:8080` |

- شبکه‌ی `edge` از نوع `bridge` (`internal: false`) فقط بین `nginx` و `backend` مشترک است.
- شبکه‌ی `data` با `internal: true` تعریف شده و فقط بین `backend` و `db` مشترک است.
- مقادیر محیطی از `.env` خوانده می‌شوند و در Compose با نحو `${VAR:?...}` اجباری شده‌اند؛ فایل الگو در `.env.example` نگهداری می‌شود.

### اتصال بک‌اند به PostgreSQL

خروجی `/actuator/health` از داخل کانتینر `backend` تأیید می‌کند که دیتابیس فعال برنامه `PostgreSQL` است:

```bash
$ sg docker -c "docker compose exec -T backend wget -qO- http://127.0.0.1:8080/actuator/health"
{"components":{"db":{"details":{"database":"PostgreSQL","validationQuery":"isValid()"},"status":"UP"},"diskSpace":{"details":{"total":1005867986944,"free":534416785408,"threshold":10485760,"path":"/app/.","exists":true},"status":"UP"},"livenessState":{"status":"UP"},"ping":{"status":"UP"},"readinessState":{"status":"UP"},"ssl":{"details":{"expiringChains":[],"invalidChains":[],"validChains":[]},"status":"UP"}},"groups":["liveness","readiness"],"status":"UP"}
```

### اثبات پایداری داده با volume

درس `CS777` ایجاد شد:

```bash
$ curl -sS -i -X POST http://localhost:8080/api/courses -H "Content-Type: application/json" -H "X-Demo-User-Id: 1" -d '{"code":"CS777","title":"آزمایش پایداری دیتابیس"}'
HTTP/1.1 200 
Server: nginx
Date: Sun, 20 Dec 2026 14:43:39 GMT
Content-Type: application/json
Content-Length: 169
Connection: keep-alive
X-Content-Type-Options: nosniff
X-Frame-Options: DENY

{"id":6,"code":"CS777","title":"آزمایش پایداری دیتابیس","instructorName":"دکتر رضایی","status":"DRAFT","enrollmentCount":0,"enrolled":false}
```

۱. پس از `docker compose down && docker compose up -d` (بدون حذف volume)، داده‌ی `CS777` همچنان وجود داشت (برخلاف H2 در بخش ۱ که با ری‌استارت از بین می‌رفت):

```json
[{"id":1,"code":"CS101","title":"مبانی برنامه‌نویسی","instructorName":"دکتر رضایی","status":"PUBLISHED","enrollmentCount":3,"enrolled":false},{"id":2,"code":"CS201","title":"ساختمان داده‌ها","instructorName":"دکتر رضایی","status":"PUBLISHED","enrollmentCount":2,"enrolled":false},{"id":5,"code":"CS501","title":"هوش مصنوعی","instructorName":"دکتر رضایی","status":"DRAFT","enrollmentCount":0,"enrolled":false},{"id":6,"code":"CS777","title":"آزمایش پایداری دیتابیس","instructorName":"دکتر رضایی","status":"DRAFT","enrollmentCount":0,"enrolled":false}]
```

۲. پس از `docker compose down -v && docker compose up -d` (حذف volume `az2_pgdata`)، `CS777` پاک شد و فقط ۳ درس پیش‌فرض باقی ماندند:

```json
[{"id":1,"code":"CS101","title":"مبانی برنامه‌نویسی","instructorName":"دکتر رضایی","status":"PUBLISHED","enrollmentCount":3,"enrolled":false},{"id":2,"code":"CS201","title":"ساختمان داده‌ها","instructorName":"دکتر رضایی","status":"PUBLISHED","enrollmentCount":2,"enrolled":false},{"id":5,"code":"CS501","title":"هوش مصنوعی","instructorName":"دکتر رضایی","status":"DRAFT","enrollmentCount":0,"enrolled":false}]
```

### اثبات ایزوله‌سازی دیتابیس

- از روی میزبان، اتصال TCP به `127.0.0.1:5432` رد می‌شود:
  ```text
  EXPECTED FAILURE: ConnectionRefusedError: [Errno 111] Connection refused
  ```
- از داخل کانتینر `nginx` (که فقط عضو `az2_edge` است)، نام `db` اصلاً resolve نمی‌شود:
  ```bash
  $ sg docker -c "docker compose exec -T nginx nc -zv -w 2 db 5432"
  nc: bad address 'db'
  exit=1

  $ sg docker -c "docker compose exec -T nginx wget --spider -T 2 http://db:5432"
  wget: bad address 'db:5432'
  exit=1
  ```

### خروجی `docker inspect`، شبکه‌ها و volume

```text
--- docker network ls (az2) ---
NETWORK ID     NAME       DRIVER    SCOPE
2fd573e4afbd   az2_data   bridge    local
8bba487fa6da   az2_edge   bridge    local

--- docker network inspect az2_edge az2_data ---
az2_edge internal=false driver=bridge containers=az2-nginx-1(172.20.0.3/16) az2-backend-1(172.20.0.2/16)
az2_data internal=true  driver=bridge containers=az2-db-1(172.19.0.2/16)    az2-backend-1(172.19.0.3/16)

--- docker volume ls (az2) ---
DRIVER    VOLUME NAME
local     az2_pgdata
```

خلاصه‌ی فیلدهای کلیدی `docker inspect` برای هر سه کانتینر:

| سرویس | `User` | `Memory` / `NanoCpus` | `PortBindings` | `Health.Status` | شبکه‌ها و IP |
| --- | --- | --- | --- | --- | --- |
| `az2-backend-1` | `app` | `536870912` (`512m`) / `1000000000` (`1.0`) | — | `healthy` | `az2_data` (`172.19.0.3`), `az2_edge` (`172.20.0.2`) |
| `az2-db-1` | پیش‌فرض image | نامحدود | `{}` | `healthy` (`/run/postgresql:5432 - accepting connections`) | `az2_data` (`172.19.0.2`)، mount: `az2_pgdata` → `/var/lib/postgresql/data` |
| `az2-nginx-1` | `101` | نامحدود | `8080/tcp` → host `8080` | `healthy` | `az2_edge` (`172.20.0.3`) |

در لاگ `Health` کانتینر `az2-backend-1`، سه بررسی اول حین استارتاپ JVM با `Connection refused` fail شدند و پس از بالا آمدن Tomcat (`ExitCode: 0`) وضعیت به `healthy` تغییر کرد.

---

## بخش ۴: Nginx به‌عنوان Reverse Proxy

ساختار پیکربندی در پوشه‌ی `nginx/`:

- **`nginx/Dockerfile`:** بر پایه‌ی `nginxinc/nginx-unprivileged:1.27-alpine` (Nginx `1.27.5`، اجرا با UID `101` روی پورت `8080`) که فایل‌های `frontend/` را داخل `/usr/share/nginx/html/` کپی می‌کند.
- **`nginx/nginx.conf`:** `server_tokens off` برای مخفی‌سازی نسخه، مسیرهای موقت زیر `/tmp/`، فرمت لاگ `detailed` شامل `upstream`، `u_status`، `req_time` و `u_time`، و فشرده‌سازی `gzip` (`gzip_comp_level 5`, `gzip_min_length 256`, `gzip_vary on`, `gzip_proxied any`).
- **`nginx/default.conf`:**
  - محدودیت نرخ `limit_req_zone $binary_remote_addr zone=api_limit:10m rate=10r/s;` و `limit_req_status 429;` و اعمال `limit_req zone=api_limit burst=20 nodelay;` روی `/api/`.
  - `resolver 127.0.0.11 valid=5s ipv6=off;` و `upstream backend_pool` با `zone backend_pool 64k;` و `server backend:8080 resolve;` برای کشف پویای همه‌ی replicaهای `backend`.
  - تایم‌اوت‌های `proxy_connect_timeout 3s;` و `proxy_read_timeout 30s;` به همراه `proxy_next_upstream error timeout http_502 http_503 http_504;`.
  - مسدودسازی `/actuator` با پاسخ `403`.
  - `Cache-Control: public, max-age=604800` (۷ روز) برای فایل‌های استاتیک و `no-cache` برای HTML.
- **`nginx/security-headers.conf`:** اسنیپت مشترک `X-Content-Type-Options: nosniff` و `X-Frame-Options: DENY` (با `always`) که در هر بلوک `location` با `include` وارد شده است تا به‌خاطر رفتار ارث‌بری `add_header` در Nginx حذف نشوند.

### بررسی هدرهای پاسخ، کش و `gzip`

```bash
$ curl -sD - -o /dev/null -H "Accept-Encoding: gzip" http://localhost:8080/
HTTP/1.1 200 OK
Server: nginx
Date: Sun, 20 Dec 2026 14:45:41 GMT
Content-Type: text/html
Last-Modified: Sun, 29 Nov 2026 18:24:16 GMT
Transfer-Encoding: chunked
Connection: keep-alive
Vary: Accept-Encoding
ETag: W/"6b0c6dd0-3ca"
X-Content-Type-Options: nosniff
X-Frame-Options: DENY
Cache-Control: no-cache
Content-Encoding: gzip
# uncompressed_bytes=970

$ curl -sD - -o /dev/null -H "Accept-Encoding: gzip" http://localhost:8080/assets/styles.css
HTTP/1.1 200 OK
Server: nginx
Date: Sun, 20 Dec 2026 14:45:41 GMT
Content-Type: text/css
Last-Modified: Sun, 29 Nov 2026 18:24:16 GMT
Transfer-Encoding: chunked
Connection: keep-alive
Vary: Accept-Encoding
ETag: W/"6b0c6dd0-178c"
X-Content-Type-Options: nosniff
X-Frame-Options: DENY
Cache-Control: public, max-age=604800
Content-Encoding: gzip
# uncompressed_bytes=6028

$ curl -sD - -o /dev/null -H "Accept-Encoding: gzip" http://localhost:8080/api/users
HTTP/1.1 200 
Server: nginx
Date: Sun, 20 Dec 2026 14:45:41 GMT
Content-Type: application/json
Transfer-Encoding: chunked
Connection: keep-alive
Vary: Accept-Encoding
X-Content-Type-Options: nosniff
X-Frame-Options: DENY
Content-Encoding: gzip
# uncompressed_bytes=355

$ curl -sD - -o /dev/null -H "Accept-Encoding: gzip" http://localhost:8080/actuator/health
HTTP/1.1 403 Forbidden
Server: nginx
Date: Sun, 20 Dec 2026 14:45:41 GMT
Content-Type: text/html
Content-Length: 146
Connection: keep-alive
X-Content-Type-Options: nosniff
X-Frame-Options: DENY

$ curl -sD - -o /dev/null -H "Accept-Encoding: gzip" http://localhost:8080/actuator/info
HTTP/1.1 403 Forbidden
Server: nginx
Date: Sun, 20 Dec 2026 14:45:41 GMT
Content-Type: text/html
Content-Length: 146
Connection: keep-alive
X-Content-Type-Options: nosniff
X-Frame-Options: DENY
```

نمونه‌ی هدر پاسخ `429 Too Many Requests` بلافاصله پس از تست بار:

```text
HTTP/1.1 429 Too Many Requests
Server: nginx
Date: Sun, 20 Dec 2026 14:45:44 GMT
Content-Type: text/html
Content-Length: 162
Connection: keep-alive
X-Content-Type-Options: nosniff
X-Frame-Options: DENY
```

### آزمون `rate limiting` با `hey`

```bash
$ hey -n 100 -c 20 http://localhost:8080/api/whoami

Summary:
  Total:	0.0454 secs
  Slowest:	0.0442 secs
  Fastest:	0.0002 secs
  Average:	0.0063 secs
  Requests/sec:	2203.4495
  
  Total data:	14562 bytes
  Size/request:	145 bytes

Response time histogram:
  0.000 [1]	|■
  0.005 [77]	|■■■■■■■■■■■■■■■■■■■■■■■■■■■■■■■■■■■■■■■■
  0.009 [0]	|
  0.013 [0]	|
  0.018 [7]	|■■■■
  0.022 [5]	|■■■
  0.027 [0]	|
  0.031 [2]	|■
  0.035 [0]	|
  0.040 [2]	|■
  0.044 [6]	|■■■


Latency distribution:
  10% in 0.0003 secs
  25% in 0.0004 secs
  50% in 0.0005 secs
  75% in 0.0007 secs
  90% in 0.0269 secs
  95% in 0.0410 secs
  99% in 0.0442 secs

Status code distribution:
  [200]	21 responses
  [429]	79 responses
```

با `rate=10r/s` و `burst=20 nodelay`، درخواست اول به‌همراه ۲۰ اسلات burst بلافاصله عبور کردند (`21 × 200`) و ۷۹ درخواست باقی‌مانده در همان پنجره‌ی `0.0454s` بلافاصله با `429` رد شدند.

### نمونه‌ی لاگ‌های Nginx

```bash
$ sg docker -c "docker compose logs --tail=25 nginx"
```

```text
nginx-1  | 172.20.0.1 - [20/Dec/2026:14:45:44 +0000] "GET /api/whoami HTTP/1.1" status=429 bytes=162 upstream="-" u_status="-" req_time=0.000s u_time="-s"
nginx-1  | 2026/12/20 14:45:44 [error] 22#22: *31 limiting requests, excess: 20.580 by zone "api_limit", client: 172.20.0.1, server: _, request: "GET /api/whoami HTTP/1.1", host: "localhost:8080"
nginx-1  | 172.20.0.1 - [20/Dec/2026:14:45:44 +0000] "GET /api/whoami HTTP/1.1" status=200 bytes=84 upstream="172.20.0.2:8080" u_status="200" req_time=0.028s u_time="0.028s"
nginx-1  | 2026/12/20 14:45:44 [error] 36#36: *22 limiting requests, excess: 20.580 by zone "api_limit", client: 172.20.0.1, server: _, request: "GET /api/whoami HTTP/1.1", host: "localhost:8080"
nginx-1  | 172.20.0.1 - [20/Dec/2026:14:45:44 +0000] "GET /api/whoami HTTP/1.1" status=200 bytes=84 upstream="172.20.0.2:8080" u_status="200" req_time=0.029s u_time="0.028s"
nginx-1  | 2026/12/20 14:45:44 [error] 21#21: *58 limiting requests, excess: 20.340 by zone "api_limit", client: 172.20.0.1, server: _, request: "GET /api/whoami HTTP/1.1", host: "localhost:8080"
nginx-1  | 172.20.0.1 - [20/Dec/2026:14:45:44 +0000] "GET /api/whoami HTTP/1.1" status=429 bytes=162 upstream="-" u_status="-" req_time=0.000s u_time="-s"
```

### چرا پورت PostgreSQL روی میزبان منتشر نشد؟

پورت `5432` دیتابیس فقط داخل شبکه‌ی ایزوله‌ی `az2_data` در دسترس بک‌اند است و هیچ `ports:` mapping روی میزبان ندارد. باز کردن مستقیم پورت دیتابیس سطح حمله را بدون نیاز عملی افزایش می‌دهد: مهاجم یا ابزارهای اسکن خودکار می‌توانند حملات `brute-force` و `credential stuffing` را مستقیماً روی پورت `5432` اجرا کنند، از آسیب‌پذیری‌های پچ‌نشده‌ی خود PostgreSQL یا افزونه‌هایش (تا حد اجرای کد از راه دور `RCE`) بهره ببرند، و با اتصال مستقیم به دیتابیس همه‌ی کنترل‌های لایه‌ی برنامه (احراز هویت، مجوزدهی، `rate limiting`، اعتبارسنجی و `audit logging`) را دور بزنند. افزون بر این، Docker به‌طور پیش‌فرض با دست‌کاری مستقیم قوانین `iptables` فایروال میزبان مثل `UFW` را دور می‌زند؛ بنابراین اگر پورت صراحتاً به `127.0.0.1` محدود نشود، روی `0.0.0.0` در دسترس کل شبکه قرار می‌گیرد.

---

## بخش ۵: Scaling و توزیع بار

برای مشاهده‌ی پاسخ‌دهنده‌ی واقعی در تست‌های توزیع بار، کنترلر `backend/src/main/java/ir/ac/sharif/selab/web/WhoamiController.java` اضافه شد که endpoint زیر را ارائه می‌دهد:

- `GET /api/whoami?delayMs=<long, default 0>`
- مقدار منفی با `BadRequestException` (کد `400`) رد می‌شود و مقادیر بزرگ‌تر از `10_000` روی `10_000 ms` سقف‌گذاری می‌شوند.
- مقدار `instance` به ترتیب از متغیر محیطی `HOSTNAME`، سپس `InetAddress.getLocalHost().getHostName()` و در نهایت `"unknown"` خوانده می‌شود و خروجی `{ "instance", "delayMs", "timestamp" }` برمی‌گردد.

### اجرای تست‌ها پس از افزودن `WhoamiController.java`

```bash
$ JAVA_HOME=/home/ubuntu/.jdks/corretto-17.0.18 PATH="$JAVA_HOME/bin:$PATH" bash -c 'cd backend && sh ./mvnw test'
```

```text
[INFO] Compiling 50 source files with javac [debug parameters release 17] to target/classes
[INFO] Compiling 9 source files with javac [debug parameters release 17] to target/test-classes
[INFO] Tests run: 31, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
[INFO] Total time:  12.378 s
[INFO] Finished at: 2026-12-20T08:14:19-06:00
```

### مقیاس‌دهی به ۳ نمونه (`--scale backend=3`)

```bash
$ sg docker -c "docker compose up -d --scale backend=3"
$ sg docker -c "docker compose ps"
NAME            IMAGE                COMMAND                  SERVICE   CREATED          STATUS                        PORTS
az2-backend-1   az2-backend          "java -jar /app/app.…"   backend   2 minutes ago    Up 2 minutes (healthy)        8080/tcp
az2-backend-2   az2-backend          "java -jar /app/app.…"   backend   45 seconds ago   Up 44 seconds (healthy)       8080/tcp
az2-backend-3   az2-backend          "java -jar /app/app.…"   backend   45 seconds ago   Up 44 seconds (healthy)       8080/tcp
az2-db-1        postgres:16-alpine   "docker-entrypoint.s…"   db        2 minutes ago    Up 2 minutes (healthy)        
az2-nginx-1     az2-nginx            "/docker-entrypoint.…"   nginx     2 minutes ago    Up About a minute (healthy)   0.0.0.0:8080->8080/tcp, :::8080->8080/tcp
```

نگاشت سه نمونه‌ی بک‌اند روی شبکه‌ی `az2_edge`:

| کانتینر | `instance` (`HOSTNAME`) | IP در `az2_edge` |
| --- | --- | --- |
| `az2-backend-1` | `81aeda28f10a` | `172.20.0.2` |
| `az2-backend-2` | `04e34ee69b30` | `172.20.0.4` |
| `az2-backend-3` | `5c620c4d083d` | `172.20.0.5` |

### توزیع ۳۰ درخواست با `round-robin`

پس از ۶ ثانیه صبر (بیشتر از `valid=5s` در DNS resolver)، ۳۰ درخواست با فاصله‌ی `0.15s` به `/api/whoami` ارسال شد:

```text
req  1: status=200 instance=81aeda28f10a latency=31.9ms
req  2: status=200 instance=04e34ee69b30 latency=26.9ms
req  3: status=200 instance=5c620c4d083d latency=26.2ms
req  4: status=200 instance=81aeda28f10a latency=7.6ms
req  5: status=200 instance=04e34ee69b30 latency=8.7ms
req  6: status=200 instance=5c620c4d083d latency=8.3ms
...
req 28: status=200 instance=81aeda28f10a latency=7.4ms
req 29: status=200 instance=04e34ee69b30 latency=7.8ms
req 30: status=200 instance=5c620c4d083d latency=7.9ms
STATUS_COUNTS: {200: 30}
INSTANCE_COUNTS: {'81aeda28f10a': 10, '04e34ee69b30': 10, '5c620c4d083d': 10}
```

توزیع کاملاً یکنواخت و چرخشی (`10 / 10 / 10`) بود.

### مقایسه‌ی `round-robin` و `least_conn`

در سناریوی طراحی‌شده، ابتدا ۲ درخواست کند (`delayMs=1500`) هم‌زمان ارسال شد که دو نمونه را درگیر کرد (`04e34ee69b30` و `81aeda28f10a`، و نمونه‌ی `5c620c4d083d` آزاد ماند) و هم‌زمان ۱۲ درخواست سریع (`delayMs=20`) فرستاده شد. پس از ثبت نتایج `round-robin`، directive `least_conn;` در `upstream backend_pool` فعال، کانتینر `nginx` بازساخت و همان سناریو تکرار شد:

| الگوریتم | توزیع ۱۲ درخواست سریع (`81aeda28f10a` / `04e34ee69b30` / `5c620c4d083d`) | ارسال به نمونه‌ی مشغول (`BUSY`) | ارسال به نمونه‌ی آزاد (`IDLE`) | تاخیر (`avg` / `min` / `max`) |
| --- | --- | ---: | ---: | --- |
| `round-robin` | `4 / 4 / 4` | **`8`** | `4` | `29.0ms` / `27.9ms` / `30.6ms` |
| `least_conn` | `0 / 0 / 12` | **`0`** | `12` | `28.8ms` / `28.3ms` / `29.3ms` |

*نکته‌ی فنی:* چون thread pool پیش‌فرض Tomcat در Spring Boot تعداد بالایی درخواست هم‌زمان را بدون صف شدن قبول می‌کند، یک `Thread.sleep(1500)` ساده CPU یا ظرفیت threadها را اشباع نمی‌کند؛ به همین دلیل میانگین latency درخواست‌های سریع در هر دو حالت حدود `29 ms` ماند. با این حال، جدول توزیع به‌وضوح نشان می‌دهد `least_conn` تا زمان باز بودن اتصال روی دو نمونه‌ی مشغول هیچ درخواست جدیدی به آن‌ها نمی‌فرستد و در بارهای سنگین واقعی (عملیات CPU-bound یا اشباع connection pool دیتابیس) از افت کارایی جلوگیری می‌کند. پس از اتمام آزمون، `nginx/default.conf` به حالت `round-robin` برگردانده و کانتینر `nginx` دوباره ساخته شد.

### اثبات وضعیت مشترک (shared state)

یک درس جدید (`CS888`) از طریق `POST /api/courses` ایجاد و سپس ۶ درخواست `GET /api/courses` با فاصله‌ی `0.2s` ارسال شد. در هر ۶ پاسخ، `CS888` وجود داشت (`GET #1` تا `GET #6`: `YES`). لاگ Nginx تأیید می‌کند `POST` روی یک نمونه و `GET`ها روی هر سه نمونه سرویس داده شده‌اند:

```text
nginx-1  | 172.20.0.1 - [20/Dec/2026:14:47:44 +0000] "POST /api/courses HTTP/1.1" status=200 bytes=155 upstream="172.20.0.5:8080" u_status="200" req_time=0.996s u_time="0.995s"
nginx-1  | 172.20.0.1 - [20/Dec/2026:14:47:45 +0000] "GET /api/courses HTTP/1.1" status=200 bytes=634 upstream="172.20.0.4:8080" u_status="200" req_time=0.597s u_time="0.598s"
nginx-1  | 172.20.0.1 - [20/Dec/2026:14:47:45 +0000] "GET /api/courses HTTP/1.1" status=200 bytes=634 upstream="172.20.0.2:8080" u_status="200" req_time=0.023s u_time="0.022s"
nginx-1  | 172.20.0.1 - [20/Dec/2026:14:47:46 +0000] "GET /api/courses HTTP/1.1" status=200 bytes=634 upstream="172.20.0.5:8080" u_status="200" req_time=0.097s u_time="0.097s"
nginx-1  | 172.20.0.1 - [20/Dec/2026:14:47:46 +0000] "GET /api/courses HTTP/1.1" status=200 bytes=634 upstream="172.20.0.4:8080" u_status="200" req_time=0.023s u_time="0.022s"
nginx-1  | 172.20.0.1 - [20/Dec/2026:14:47:46 +0000] "GET /api/courses HTTP/1.1" status=200 bytes=634 upstream="172.20.0.2:8080" u_status="200" req_time=0.022s u_time="0.021s"
nginx-1  | 172.20.0.1 - [20/Dec/2026:14:47:47 +0000] "GET /api/courses HTTP/1.1" status=200 bytes=634 upstream="172.20.0.5:8080" u_status="200" req_time=0.018s u_time="0.019s"
```

### تحمل خطا با متوقف کردن یک نمونه

کانتینر `az2-backend-3` (`5c620c4d083d` / `172.20.0.5`) متوقف شد و ۲۴ درخواست (۱۲ درخواست بلافاصله + ۱۲ درخواست بعد از ۶ ثانیه انتظار برای انقضای کش DNS با `valid=5s`) ارسال شد. هر **۲۴ از ۲۴** درخواست با کد `200` پاسخ گرفتند:

- **۱۲ درخواست فوری:** `IMMEDIATE_STATUS_COUNTS: {200: 12}`، `IMMEDIATE_INSTANCE_COUNTS: {'04e34ee69b30': 6, '81aeda28f10a': 6}`
  - درخواست شماره ۳ (`imm 3`) در `3012.7ms` پاسخ گرفت: Nginx ابتدا به `172.20.0.5:8080` وصل شد، پس از `proxy_connect_timeout 3s` خطای `Operation timed out` گرفت، آن upstream را موقتاً غیرفعال کرد و به‌کمک `proxy_next_upstream` درخواست را به `172.20.0.4:8080` منتقل کرد.
- **۱۲ درخواست پس از ۶ ثانیه:** `AFTER6S_STATUS_COUNTS: {200: 12}`، `AFTER6S_INSTANCE_COUNTS: {'04e34ee69b30': 6, '81aeda28f10a': 6}` (همه بین `5.9ms` تا `30.0ms` در اولین اتصال).

لاگ failover در Nginx:

```text
nginx-1  | 2026/12/20 14:47:54 [warn] 33#33: *23 upstream server temporarily disabled while connecting to upstream, client: 172.20.0.1, server: _, request: "GET /api/whoami HTTP/1.1", upstream: "http://172.20.0.5:8080/api/whoami", host: "localhost:8080"
nginx-1  | 2026/12/20 14:47:54 [error] 33#33: *23 upstream timed out (110: Operation timed out) while connecting to upstream, client: 172.20.0.1, server: _, request: "GET /api/whoami HTTP/1.1", upstream: "http://172.20.0.5:8080/api/whoami", host: "localhost:8080"
nginx-1  | 172.20.0.1 - [20/Dec/2026:14:47:54 +0000] "GET /api/whoami HTTP/1.1" status=200 bytes=84 upstream="172.20.0.5:8080, 172.20.0.4:8080" u_status="504, 200" req_time=3.010s u_time="3.003, 0.007s"
nginx-1  | 172.20.0.1 - [20/Dec/2026:14:47:54 +0000] "GET /api/whoami HTTP/1.1" status=200 bytes=84 upstream="172.20.0.2:8080" u_status="200" req_time=0.005s u_time="0.005s"
nginx-1  | 172.20.0.1 - [20/Dec/2026:14:47:54 +0000] "GET /api/whoami HTTP/1.1" status=200 bytes=84 upstream="172.20.0.4:8080" u_status="200" req_time=0.005s u_time="0.005s"
```

---

## بخش ۶: سوالات تئوری

### الف) صحیح / غلط

1. **حذف فایل‌های موقت (مثل کش Maven) با یک دستور `RUN rm` در لایه‌ای بعد از لایه‌ای که آن‌ها را ساخته، حجم image نهایی را کم می‌کند.**
   **غلط.** لایه‌های Docker در union filesystem به‌صورت immutable و `copy-on-write` ذخیره می‌شوند؛ دستور `RUN rm` در لایه‌ی بعدی فقط یک `whiteout` marker اضافه می‌کند تا فایل‌ها در کانتینر نهایی دیده نشوند، اما داده‌ی اصلی همچنان در لایه‌ی قبلی می‌ماند و هنگام `pull`/`push` منتقل می‌شود. برای کاهش واقعی حجم باید پاک‌سازی در همان دستور `RUN` انجام شود یا از `multi-stage build` استفاده کرد.

2. **`depends_on` با `condition: service_healthy` تضمین می‌کند دیتابیس تا پایان عمر بک‌اند در دسترس بماند.**
   **غلط.** Compose این شرط را فقط زمان بالا آمدن سرویس‌ها برای ترتیب استارتاپ بررسی می‌کند. اگر دیتابیس بعد از اجرای بک‌اند قطع یا کرش کند، `depends_on` هیچ نقشی در نگه داشتن یا ری‌استارت کردن بک‌اند ندارد و خود برنامه باید خطاهای موقت و `reconnect` را مدیریت کند.

3. **دستور `EXPOSE` در Dockerfile فقط جنبه‌ی مستندسازی دارد و به‌تنهایی پورت را روی میزبان باز نمی‌کند.**
   **صحیح.** `EXPOSE` صرفاً metadata روی image ثبت می‌کند و هیچ port mapping روی host نمی‌سازد. انتشار پورت روی میزبان فقط با `-p`/`--publish` یا بخش `ports:` در Compose اتفاق می‌افتد (حتی `-P` هم به‌دلیل فلگ خودِ `docker run` پورت‌های `EXPOSE`شده را به پورت‌های تصادفی میزبان وصل می‌کند، نه خودِ دستور `EXPOSE`).

4. **در Nginx، با `limit_req` و `burst=20` بدون `nodelay`، درخواست‌های مازاد تا سقف `burst` در صف می‌مانند و با تأخیر پردازش می‌شوند، نه این‌که فوراً رد شوند.**
   **صحیح.** الگوریتم `leaky bucket` در Nginx بدون `nodelay` ترافیک را هموار (smooth) می‌کند: تا ۲۰ درخواست مازاد در صف قرار می‌گیرند و با نرخ تعریف‌شده (`rate`) یکی‌یکی به upstream می‌رسند؛ فقط درخواست‌هایی که از ظرفیت صف هم فراتر بروند بلافاصله با کد `503` (یا `429` در صورت تنظیم `limit_req_status 429` مثل تنظیمات این پروژه) رد می‌شوند.

---

### ب) تحلیلی

#### ۱. محدودیت کاربر غیر `root` و لایه‌های دفاعی تکمیلی در مدل کرنل مشترک

از آن‌جا که کانتینرها همگی روی یک کرنل مشترک با میزبان اجرا می‌شوند، `namespace` و `cgroup` عایق‌سازی در سطح سیستم‌عامل ایجاد می‌کنند، نه مجازی‌سازی کامل مثل VM.

- **آنچه کاربر غیر `root` کاهش می‌دهد:** سطح دسترسی داخل کانتینر را محدود می‌کند؛ یعنی در صورت RCE، مهاجم به‌سادگی نمی‌تواند پکیج نصب کند، باینری‌های سیستمی و فایل‌های کانفیگ را تغییر دهد، به پورت‌های زیر `1024` یا مسیرهای حساس کانتینر دست بزند، یا برخی زنجیره‌های `container escape` که نیازمند `uid=0` داخل namespace هستند را اجرا کند. همچنین اگر یک مسیر میزبان به‌صورت bind-mount متصل شده باشد، دسترسی مستقیم به فایل‌های متعلق به `root` روی میزبان بسته می‌شود.
- **آنچه کاربر غیر `root` اصلاً کاهش نمی‌دهد:** آسیب‌پذیری‌های خود کرنل (kernel exploitهایی که از کاربران عادی هم قابل بهره‌برداری‌اند)، حملات DoS و مصرف بی‌رویه‌ی منابع (noisy neighbor روی CPU، حافظه، I/O یا دیسک اگر `cgroup` limit درست ست نشده باشد)، حملات side-channel بین کانتینرها، و آسیب‌پذیری‌های سطح برنامه یا شبکه (مثل SQL Injection یا حرکت جانبی در شبکه‌ی داخلی).

**لایه‌های دفاعی تکمیلی و trade-off هرکدام:**
- **حذف `Linux capabilities` (`cap_drop: ALL`):** حتی اگر پروسه‌ای به `root` برسد، بدون capabilityهایی مثل `NET_RAW`، `SYS_ADMIN` یا `DAC_OVERRIDE` نمی‌تواند mount بزند، ترافیک raw بسازد یا کنترل‌های دسترسی را دور بزند. *Trade-off:* ممکن است ابزارها یا سرورهایی که به capability خاصی نیاز دارند (مثلاً bind روی پورت زیر `1024` بدون `NET_BIND_SERVICE`) از کار بیفتند و باید با `cap_add` فقط موارد ضروری را برگرداند.
- **فایل‌سیستم فقط‌خواندنی (`read_only: true`):** امکان نوشتن باینری مخرب، دستکاری کد یا پایدارسازی (persistence) داخل لایه‌ی writable کانتینر را می‌بندد. *Trade-off:* برنامه‌هایی که به `/tmp`، کش یا فایل لاگ محلی نیاز دارند کرش می‌کنند؛ باید مسیرهای موقت را به‌صورت جداگانه با `tmpfs` (و حتی ترجیحاً با فلگ‌های `noexec,nosuid`) یا volume مشخص mount کرد.
- **پروفایل `seccomp`:** سطح حمله‌ی کرنل را با فیلتر کردن `syscall`های پرخطر و غیرضروری (مثل `ptrace`، `kexec_load` یا `keyctl`) کوچک می‌کند. *Trade-off:* نوشتن پروفایل سخت‌گیرانه نیازمند profiling دقیق رفتار برنامه است؛ با آپدیت JVM یا کتابخانه‌ها ممکن است syscall مجاز جدیدی بلاک شود و باگ‌های غیرمنتظره بدهد.
- **`user namespace` remapping:** `uid=0` داخل کانتینر را به یک UID غیرممتاز (مثلاً `100000`) روی میزبان نگاشت می‌کند؛ در نتیجه حتی اگر مهاجم از کانتینر خارج شود، روی میزبان `root` نیست. *Trade-off:* مدیریت مالکیت فایل‌ها روی bind-mountها و volumeهای مشترک بین میزبان و کانتینر پیچیده می‌شود و گاهی نیاز به تغییر UID/GID فایل‌ها یا استفاده از `idmap` دارد.

---

#### ۲. گلوگاه مقیاس‌پذیری افقی بک‌اند و مشکلات برنامه‌های stateful

**گلوگاه بعدی و اتفاقی که با ۳۰ replica می‌افتد:**
در این پروژه هر replica از بک‌اند یک pool پیش‌فرض `HikariCP` با اندازه‌ی `10` اتصال به PostgreSQL باز می‌کند. با ۳۰ replica تعداد کل اتصال‌ها به `30 × 10 = 300` می‌رسد، در حالی که مقدار پیش‌فرض `max_connections` در PostgreSQL برابر `100` است (که بخشی از آن، معمولاً ۳ اسلات، برای superuser رزرو می‌شود و عملاً حدود ۹۷ اتصال برای برنامه باقی می‌ماند). در نتیجه به محض بالا آمدن replicaهای اضافه یا اوج ترافیک، دیتابیس خطای `too many clients already` برمی‌گرداند و کل سرویس از کار می‌افتد. حتی اگر `max_connections` را به ۳۰۰ یا بالاتر ببریم، چون PostgreSQL برای هر اتصال یک process مجزا fork می‌کند (هر کدام چند مگابایت حافظه برای stack و کش داخلی + سربار `context switching` روی CPU)، رقابت روی قفل‌ها (lock contention)، حافظه و I/O باعث افت شدید throughput می‌شود.

**راه‌حل‌ها و trade-offها:**
- **Connection pooler میانی مثل `PgBouncer` در حالت `transaction`:** صدها اتصال اپلیکیشن را روی تعداد محدودی اتصال واقعی به PostgreSQL (مثلاً متناسب با تعداد هسته‌های CPU) multiplex می‌کند. *Trade-off:* قابلیت‌های وابسته به session مثل `prepared statements` سمت سرور (در نسخه‌های قدیمی‌تر یا بدون تنظیم)، جداول موقت (`TEMP TABLE`) و `LISTEN/NOTIFY` به‌درستی کار نمی‌کنند و یک نقطه‌ی عملیاتی جدید به مسیر اضافه می‌شود.
- **کوچک‌تر کردن `HikariCP` pool به ازای هر replica:** مثلاً تنظیم `maximum-pool-size` روی `2` یا `3` برای کنترل مجموع اتصال‌ها. *Trade-off:* در لحظات جهش ترافیک روی یک replica خاص، درخواست‌ها در صف pool منتظر می‌مانند و ممکن است latency بالا برود یا `connection timeout` بخورند.
- **افزودن read replica:** خواندن‌ها را از روی دیتابیس اصلی برمی‌دارد. *Trade-off:* وجود `replication lag` باعث `eventual consistency` می‌شود (ممکن است کاربر داده‌ای را که تازه ثبت کرده فوراً نبیند) و عملیات write همچنان به یک primary محدود است.
- **بهینه‌سازی کوئری، ایندکس‌گذاری، caching (مثل Redis) و partitioning/sharding:** فشار کلی روی دیتابیس را کم می‌کند. *Trade-off:* پیچیدگی invalidation در کش، سربار نگهداری ایندکس‌ها روی write و پیچیدگی عملیاتی زیاد در sharding.

**رفتارها و stateهایی که scale افقی را بدون تغییر برنامه ناامن می‌کنند:**
- **`session` در حافظه‌ی برنامه:** اگر کاربری روی replica شماره ۱ لاگین کند و درخواست بعدی به replica شماره ۲ برود، سشن او پیدا نمی‌شود و logout می‌شود (نیازمند `Redis` مشترک یا `sticky sessions` که خودش توزیع بار و fault tolerance را بدتر می‌کند).
- **`cache` محلی در حافظه (in-memory):** هر replica نسخه‌ی متفاوتی از داده دارد و با update روی یک نمونه، نمونه‌های دیگر داده‌ی قدیمی (`stale`) سرو می‌کنند.
- **کارهای زمان‌بندی‌شده (`@Scheduled` / cron):** بدون قفل توزیع‌شده (مثل `ShedLock` یا صف پیام)، یک job به‌صورت هم‌زمان روی هر ۳۰ replica اجرا می‌شود و باعث ارسال ایمیل تکراری، صورت‌حساب دوباره یا race condition روی دیتابیس می‌شود.
- **ذخیره‌سازی فایل روی دیسک محلی:** فایلی که روی یک replica آپلود شده از طریق replicaهای دیگر قابل دسترس نیست (نیازمند object storage مثل S3/MinIO).
- **راه‌اندازی و seeding هم‌زمان موقع startup:** برای نمونه در همین پروژه `DemoDataSeeder` بدون قفل توزیع‌شده شرط `users.count() > 0` را چک می‌کند؛ اگر چند replica هم‌زمان روی دیتابیس خالی بالا بیایند، هر کدام ممکن است شرط را false ببینند و داده‌های تکراری درج کنند.

---

#### ۳. وابستگی `healthcheck` به دیتابیس و تفاوت `liveness` با `readiness`

در Dockerfile فعلی، `HEALTHCHECK` روی `/actuator/health` می‌زند که در Spring Boot به‌طور پیش‌فرض وضعیت دیتابیس را هم بررسی می‌کند. اگر این منطق به‌عنوان معیار زنده بودن در ارکستراتوری مثل Kubernetes استفاده شود، یک قطعی کوتاه چندثانیه‌ای دیتابیس (یا حتی یک جهش latency موقت) به یک **طوفان ری‌استارت زنجیره‌ای (`cascading restart storm`)** تبدیل می‌شود:

1. همه‌ی replicaها هم‌زمان در بررسی سلامت fail می‌شوند.
2. ارکستراتور کل آن‌ها را متوقف و دوباره ری‌استارت می‌کند (در حالی که خودِ پروسه‌ی JVM سالم بوده و صرفاً منتظر دیتابیس بوده است).
3. استارتاپ هم‌زمانِ ده‌ها کانتینر JVM باعث مصرف شدید CPU و حافظه (`warmup` و کلاس‌لودینگ) می‌شود.
4. همه‌ی replicaها به‌طور هم‌زمان با پر کردن connection poolهایشان به دیتابیس نیمه‌برگشته حمله می‌کنند (`thundering herd`) و باعث می‌شوند دیتابیس دوباره زیر بار از پا دربیاید. این چرخه می‌تواند یک اختلال ۵ ثانیه‌ای را به چندین دقیقه قطعی کامل تبدیل کند.

**تفاوت `liveness` و `readiness`:**
- **`liveness` probe:** پاسخ به این سؤال که «آیا خودِ پروسه زنده است و قفل (`deadlock`) نکرده؟». اگر fail شود، ارکستراتور کانتینر را **kill و restart** می‌کند. بنابراین `liveness` **هرگز** نباید به سرویس‌های بیرونی مثل دیتابیس، Redis یا API ثالث وابسته باشد؛ فقط سلامت داخلی پروسه و پاسخ‌گویی پایه‌ی HTTP/event loop را چک می‌کند (در Spring Boot: `/actuator/health/liveness`).
- **`readiness` probe:** پاسخ به این سؤال که «آیا این نمونه همین الان آماده‌ی گرفتن ترافیک کاربر هست؟». اگر fail شود، کانتینر ری‌استارت **نمی‌شود**، فقط از لیست endpointهای سرویس/load balancer موقتاً خارج می‌شود. این‌جا بررسی وابستگی‌های حیاتی مثل دسترسی به دیتابیس منطقی است (در Spring Boot: `/actuator/health/readiness`). *Trade-off:* در یک قطعی سراسری دیتابیس، همه‌ی replicaها هم‌زمان unready می‌شوند و load balancer بلافاصله `503` برمی‌گرداند؛ این رفتار از بمباران شدن دیتابیس جلوگیری می‌کند، اما باید `failureThreshold`، `periodSeconds` و یک hysteresis مناسب تنظیم شود تا نوسان‌های گذرای شبکه باعث خارج‌شدن پی‌درپی replicaها و افت ناگهانی ظرفیت نشود.

---

#### ۴. سه ضعف `rate limiting` مبتنی بر `IP`، راه‌حل‌ها و هزینه‌ها

##### الف) کلاینت‌های پشت `NAT` مشترک (دانشگاه، شرکت یا `CGNAT` موبایل)
صدها کاربر واقعی ممکن است با یک IP عمومی یکسان بیرون بیایند و همگی در یک سطل محدودیت (`$binary_remote_addr`) قرار بگیرند؛ در نتیجه ترافیک عادی بقیه باعث بلاک شدن کاربر بی‌تقصیر می‌شود.
- **راه‌حل پیشنهادی:** محدودسازی مبتنی بر هویت کاربر (user ID، `API key` یا توکن JWT/session) روی مسیرهای احراز هویت‌شده، همراه با یک سقف IP بسیار بالاتر برای محافظت از مسیرهای عمومی/پیش از لاگین (رویکرد ترکیبی).
- **هزینه و trade-off:** سربار پردازشی برای استخراج و بررسی توکن/کلید در edge یا gateway؛ عدم پوشش کامل درخواست‌های ناشناس (مثل `/login` یا `/register` که همچنان نیازمند سیگنال‌های دیگری مثل IP، fingerprint یا CAPTCHA هستند)؛ و افزایش پیچیدگی نگهداری و همگام‌سازی policyها.

##### ب) چندنسخه‌ای شدن خود Nginx
در پیکربندی فعلی، `limit_req_zone` داخل حافظه‌ی محلی همان یک پروسه‌ی Nginx ذخیره می‌شود. اگر `N` نمونه Nginx پشت load balancer داشته باشیم و ترافیک بین آن‌ها پخش شود، سقف مؤثر برای هر مهاجم به `N × rate` افزایش پیدا می‌کند.
- **راه‌حل پیشنهادی:** انتقال شمارنده‌ها به یک store متمرکز و مشترک (مثل `Redis` با اسکریپت اتمیک `Lua`/token bucket در OpenResty یا یک API gateway توزیع‌شده مثل Envoy با سرویس rate limit مرکزی).
- **هزینه و trade-off:**
  - **تأخیر (`latency`):** هر درخواست یک network hop اضافه به Redis می‌زند (معمولاً چند دهم تا چند میلی‌ثانیه، اما روی ترافیک سنگین و پلتفرم‌های حساس به tail latency محسوس است).
  - **وابستگی به store مشترک:** خود Redis به یک گلوگاه و `SPOF` تبدیل می‌شود و نیازمند replication/clustering و مانیتورینگ جداگانه است.
  - **رفتار هنگام خرابی (`fail-open` vs `fail-closed`):** اگر Redis از دسترس خارج شود، در حالت `fail-open` درخواست‌ها بدون محدودیت عبور می‌کنند (ریسک سوءاستفاده و فشار روی بک‌اند)، و در حالت `fail-closed` تمام کاربران واقعی هم بلاک می‌شوند (قطعی کامل سرویس). معمولاً در عمل یک fallback محلیِ موقت روی هر نود با `fail-open` ترجیح داده می‌شود تا در از دست رفتن موقت Redis، سرویس کاملاً متوقف نشود.

##### ج) جعل `IP` واقعی کلاینت پشت `CDN` یا `load balancer`
پشت پروکسی/CDN، `$remote_addr` آدرس خودِ پروکسی است نه کلاینت. اگر برای گرفتن IP واقعی بدون اعتبارسنجی به هدر `X-Forwarded-For` اعتماد کنیم، مهاجم می‌تواند در هر درخواست یک IP جعلی در ابتدای این هدر بگذارد و rate limit را کاملاً دور بزند.
- **راه‌حل پیشنهادی:** استفاده از ماژول `real_ip` در Nginx (`set_real_ip_from` فقط برای رنج‌های CIDR شناخته‌شده‌ی CDN/LB به همراه `real_ip_header X-Forwarded-For` و `real_ip_recursive on`) تا آدرس پروکسی‌های مورد اعتماد از سمت راست هدر حذف شوند و آخرین IP غیرمعتمد (یعنی آدرسی که خودِ اولین پروکسی مورد اعتماد ثبت کرده، نه بخش‌های قابل جعل سمت چپ) ملاک قرار بگیرد؛ در سطح زیرساختی‌تر می‌توان از `PROXY protocol`، `mTLS` بین CDN و origin (و بستن دسترسی مستقیم به origin) یا اعمال rate limit مستقیم روی edge/WAF خود CDN استفاده کرد.
- **هزینه و trade-off:** سربار عملیاتی نگه‌داری و به‌روزرسانی مداوم لیست CIDRهای معتبر (اگر قدیمی شود، همه‌ی کاربران روی IP جدید load balancer تجمیع و محدود می‌شوند)؛ ریسک خطای پیکربندی (اگر اشتباهاً `0.0.0.0/0` در `set_real_ip_from` باشد، جعل دوباره ممکن می‌شود)؛ و در صورت تکیه بر WAF/CDN، هزینه‌ی مالی بیشتر و وابستگی (`vendor lock-in`) به سرویس‌دهنده‌ی خارجی.

---

## بخش ۷: راه‌اندازی تمیز از صفر و موارد تحویل

برای اطمینان از تکرارپذیری محیط روی سیستم تمیز، کل استک با `docker compose down -v` پاک شد، `.env` از روی `.env.example` ساخته شد و استک با `docker compose up -d --build` (با کد خروج `0` در `0m45.598s`) بالا آمد. پس از ۴ چرخه‌ی بررسی، هر سه سرویس به وضعیت `healthy` رسیدند:

```bash
$ sg docker -c "docker compose ps"
NAME            IMAGE                COMMAND                  SERVICE   CREATED          STATUS                    PORTS
az2-backend-1   az2-backend          "java -jar /app/app.…"   backend   51 seconds ago   Up 45 seconds (healthy)   8080/tcp
az2-db-1        postgres:16-alpine   "docker-entrypoint.s…"   db        51 seconds ago   Up 51 seconds (healthy)   
az2-nginx-1     az2-nginx            "/docker-entrypoint.…"   nginx     51 seconds ago   Up 7 seconds (healthy)    0.0.0.0:8080->8080/tcp, :::8080->8080/tcp

$ curl -sI http://localhost:8080/
HTTP/1.1 200 OK
Server: nginx
Date: Sun, 20 Dec 2026 14:49:05 GMT
Content-Type: text/html
Content-Length: 970
Last-Modified: Sun, 29 Nov 2026 18:24:16 GMT
Connection: keep-alive
Vary: Accept-Encoding
ETag: "6b0c6dd0-3ca"
X-Content-Type-Options: nosniff
X-Frame-Options: DENY
Cache-Control: no-cache
Accept-Ranges: bytes

$ curl -s http://localhost:8080/api/users | head -c 500
[{"id":1,"fullName":"دکتر رضایی","role":"INSTRUCTOR"},{"id":2,"fullName":"دکتر محمدی","role":"INSTRUCTOR"},{"id":3,"fullName":"سارا احمدی","role":"STUDENT"},{"id":4,"fullName":"علی کریمی","role":"STUDENT"},{"id":5,"fullName":"مریم حسینی","role":"STUDENT"},{"id":6,"fullName":"رضا نوری","role":"STUDENT"}]

$ curl -s -o /dev/null -w "%{http_code}\n" http://localhost:8080/actuator/health
403
```

مصرف منابع در حالت پایه:

```bash
$ sg docker -c "docker stats --no-stream"
CONTAINER ID   NAME            CPU %     MEM USAGE / LIMIT     MEM %     NET I/O           BLOCK I/O         PIDS
23d950a6daed   az2-nginx-1     0.00%     12.29MiB / 14.35GiB   0.08%     18.3kB / 2.75kB   0B / 4.1kB        17
d4d7597c41a1   az2-backend-1   0.21%     237.4MiB / 512MiB     46.38%    103kB / 45.1kB    852kB / 164kB     32
8ab9b31d6034   az2-db-1        0.05%     40.67MiB / 14.35GiB   0.28%     78.5kB / 33.4kB   1.29MB / 53.8MB   16
```

فایل `.env` در `.gitignore` و `.dockerignore` قرار دارد و داخل گیت track نمی‌شود؛ تنها فایل `.env.example` در ریپو ثبت شده است.

### طرح ویدیوی دمو (۱۰ دقیقه)

- **دقیقه ۰ تا ۳ (ساخت و Compose):** نمایش مقایسه‌ی حجم `single` و `multi-stage` (`59.71%` کاهش)، کاربر غیر `root`، بالا آوردن استک با `docker compose up -d --build` و نمایش اتصال به PostgreSQL و پایداری/حذف داده با `down` در برابر `down -v`.
- **دقیقه ۳ تا ۶ (امنیت و Nginx):** اثبات ایزوله‌بودن `db` از host و `nginx`، بررسی هدرهای `gzip`، `Cache-Control` و security headers روی `/`، CSS و `/api/users`، پاسخ `403` روی `/actuator` و اجرای `hey -n 100 -c 20` برای نمایش `429` در لاگ Nginx.
- **دقیقه ۶ تا ۱۰ (Scaling و تحمل خطا):** اجرای `--scale backend=3`، نمایش توزیع `10/10/10` روی `/api/whoami`، مقایسه‌ی `round-robin` با `least_conn` در سناریوی درخواست‌های کند/سریع، اثبات shared state با `CS888`، متوقف‌کردن یک replica و مشاهده‌ی failover بدون خطا (`u_status="504, 200"`).
