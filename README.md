# Organ Donation App

An Android application and its REST backend for organ donation. Users can register, manage a recipient request, browse doctors, manage donors and donation records, chat with administrators, and contact the team. Administrators manage doctors, assign requests to a doctor and a donor, record meeting notes, view users, donors and donations, and reply to chats.

> **Android status:** The Android sources are complete, but they have not been compiled with the Android SDK or run on an emulator or device. In this environment the Android SDK and Maven repositories were not reachable. The sources were type-checked with `javac` against hand-written stubs for the Android and `org.json` APIs, which confirms internal consistency but is not a build. Run `./gradlew assembleDebug` on a machine with the SDK before relying on the app. See [docs/REQUIREMENTS.md](docs/REQUIREMENTS.md) for the decision log.

## How this was built

This project was built with AI assistance (Claude). The author set the requirements, made the design decisions and reviewed the work.

## Repository layout

```
.
├── android/              Android app (Java 17, AppCompat, RecyclerView, HttpURLConnection)
├── backend/              REST API (Node.js 22, Express, built-in node:sqlite)
│   ├── src/              application code (routes, services, middleware, db, utils)
│   ├── scripts/          create-admin.js
│   ├── test/             node:test suites (unit, auth, API)
│   └── .env.example      every environment variable the backend reads
└── docs/
    ├── REQUIREMENTS.md   requirements, assumptions and decisions
    └── CHECKLIST.md      requirement-to-implementation checklist with verification evidence
```

## Backend

### Stack

- Node.js 22.13 or newer (uses the built-in `node:sqlite` module, which is experimental in Node 22)
- Express 4 and nodemailer
- Passwords hashed with `crypto.scrypt`. Session tokens are 256-bit random values stored only as SHA-256 hashes. OTP codes are keyed HMAC-SHA256 values.
- Data is stored in a single SQLite file. No external database is needed.

### Setup

```bash
cd backend
cp .env.example .env          # then edit the values; never commit .env
npm install
npm test                      # runs the node:test suites
npm start                     # listens on PORT (default 3000)
```

Health check: `GET http://localhost:3000/api/v1/health`

### Creating the first administrator

Public registration always creates regular users. Create an admin from the command line:

```bash
ADMIN_PASSWORD='choose-a-strong-password' npm run create-admin -- --email admin@example.org --name "Site Admin"
# To promote an existing account instead:
ADMIN_PASSWORD='...' npm run create-admin -- --email existing@example.org --promote
```

The password is read from the environment so it does not appear in shell history or the process list. Weak passwords are rejected.

### Configuration

All settings come from environment variables. See [backend/.env.example](backend/.env.example) for the full list with comments. The important ones:

| Variable | Purpose |
| --- | --- |
| `NODE_ENV` | `production` turns on strict checks |
| `APP_SECRET` | Keys the OTP hashes. Required in production, at least 32 characters |
| `MAIL_TRANSPORT` | `smtp` (required in production), `log` (development: prints OTP codes), or `none` |
| `SMTP_HOST`, `SMTP_PORT`, `SMTP_SECURE`, `SMTP_USER`, `SMTP_PASS` | SMTP settings when `MAIL_TRANSPORT=smtp` |
| `ADMIN_EMAIL` | Receives "Contact us" messages |
| `DATABASE_PATH` | SQLite file. Defaults to `backend/data/organ-donation.db` |

In production the server refuses to start if `APP_SECRET` is short, `MAIL_TRANSPORT` is not `smtp`, or `SMTP_HOST` is missing. This prevents OTP codes from being written to logs.

### Password reset

1. `POST /auth/forgot-password` with an email address. The response is always the same, so it does not reveal which addresses are registered.
2. The user receives a 6-digit code by email. Codes expire after `OTP_TTL_MINUTES`, allow `OTP_MAX_ATTEMPTS` wrong guesses, and can be requested again after `OTP_RESEND_SECONDS`.
3. `POST /auth/reset-password` with the code and a new password. All existing sessions for that user are revoked.

### API

All endpoints are under `/api/v1`. Successful responses are `{ "data": ... }`. Errors are `{ "error": { "code", "message", "details?" } }`. Send `Authorization: Bearer <token>` for every endpoint except the public ones.

**Public and auth**

| Method and path | Purpose |
| --- | --- |
| `POST /auth/register` | Create a user account |
| `POST /auth/login` | Returns a bearer token |
| `POST /auth/forgot-password` | Emails a reset code (always returns 202) |
| `POST /auth/reset-password` | Sets a new password using the code |
| `POST /auth/logout` | Revokes the current session |
| `POST /auth/change-password` | Changes the password and keeps the current session |
| `GET /health` | Health check |

**User (authenticated)**

| Method and path | Purpose |
| --- | --- |
| `GET /me`, `PUT /me` | View and update the profile |
| `GET /doctors` (`?q=`), `GET /doctors/:id` | Browse doctors |
| `GET /requests`, `POST /requests` | List own requests, create a request |
| `GET /requests/:id`, `PUT /requests/:id` | View a request, edit it while pending, or cancel it |
| `GET /donors`, `POST /donors` | List and create donors |
| `PUT /donors/:id`, `DELETE /donors/:id` | Update or delete a donor |
| `GET /donations` (`?donorId=`), `POST /donations` | Donation records |
| `PUT /donations/:id`, `DELETE /donations/:id` | Update or delete a donation |
| `GET /chat`, `POST /chat` | The user's chat thread with administrators |
| `GET /notifications` (`?unread=true`) | Notifications |
| `POST /notifications/read-all`, `POST /notifications/:id/read` | Mark notifications as read |
| `POST /contact` | Send a "Contact us" message |

**Administrator (`/admin`, requires the admin role)**

| Method and path | Purpose |
| --- | --- |
| `POST /admin/doctors`, `PUT /admin/doctors/:id`, `DELETE /admin/doctors/:id` | Manage doctors |
| `GET /admin/requests` (`?status=`), `GET /admin/requests/:id` | View requests |
| `PUT /admin/requests/:id/assignment` | Assign a doctor and donor, set meeting time and notes |
| `PUT /admin/requests/:id/status` | Change request status |
| `GET /admin/donors`, `GET /admin/donations`, `GET /admin/users` | Overview lists |
| `GET /admin/chats`, `GET /admin/chats/:userId`, `POST /admin/chats/:userId` | Read and reply to user chats |
| `GET /admin/contact-messages` | Contact messages (API only; not shown in the Android app) |

Privacy rules: a recipient sees a donor's limited fields only. Donor contact details and the requester's details are shown to administrators only. Assigning or reassigning a request creates notifications for the affected users.

## Android app

### Stack

Java 17, minSdk 21, targetSdk 34, Android Gradle Plugin 8.5.2, AppCompat 1.7.0, RecyclerView 1.3.2. Networking uses `HttpURLConnection` and `org.json` with no third-party HTTP library. Background work runs on a small thread pool (`AppExecutors`) with results posted to the main thread. The session token is stored in `SharedPreferences`.

### Screens

- **Public:** Login, Register, Forgot password (two steps: request code, then set a new password)
- **User:** Home (three slots: Recipient, Doctors, Donor, with a notification badge), Profile (edit details, change password), Requests (add and update, with assigned doctor and donor shown), Doctors list and details, Donors, Donations, Chat with admin, Notifications, Contact us
- **Admin:** Admin home, Doctors (create, edit, delete), Requests (view, assign doctor and donor, set meeting time and notes, change status), Donations, Users, Chats

### Configuring the backend address

The default base URL is `http://10.0.2.2:3000/api/v1`. The address `10.0.2.2` is how an Android emulator reaches the host machine. Cleartext HTTP is allowed only for `10.0.2.2` and `localhost` (see `network_security_config.xml`). For a real device or a hosted backend, override the URL at build time:

```bash
cd android
./gradlew assembleDebug -PAPI_BASE_URL=https://your-host.example.com/api/v1
```

Use HTTPS for any non-local backend.

### Building

Requirements: JDK 17 and an Android SDK with platform 34 and build tools.

The repository does not include the Gradle wrapper (`gradlew`) yet. Either open the `android/` folder in Android Studio, which creates the wrapper on first sync, or install Gradle 8.7 or newer and generate it once:

```bash
cd android
gradle wrapper --gradle-version 8.7   # creates gradlew and gradle/wrapper
./gradlew assembleDebug               # builds app/build/outputs/apk/debug/
./gradlew testDebugUnitTest           # no Android unit tests are included yet
```

To try the full flow: start the backend (`npm start`), create an admin, then run the app on an emulator. With `MAIL_TRANSPORT=log`, the password reset code is printed in the backend log.

## Notifications

Notifications are delivered in-app. The app polls the notifications endpoint. There is no push delivery (Firebase Cloud Messaging is not included).

## Known limitations

- The Android app has not been compiled with the Android SDK or run on a device (see the status note above).
- There are no automated UI tests for the Android app.
- Notifications are polled, not pushed.
- Password reset relies on email delivery. Use `MAIL_TRANSPORT=smtp` in production.
- Node's `node:sqlite` module is experimental in Node 22. The test runner suppresses its warning.
- Only one chat thread exists per user.

## Verification summary

- Backend: 66 automated tests in `node:test`, all passing (`npm test` in `backend/`). They cover validation, cryptography, configuration rules, authentication and OTP flows, role-based access, doctors, requests and assignment, donors and donations, chat, notifications, contact messages and error handling.
- Android: all 50 Java files were compiled with `javac` against stub declarations of the Android and `org.json` APIs. No errors remain. This does not replace a real Gradle build.

## License

This project is licensed under the [MIT License](LICENSE).
