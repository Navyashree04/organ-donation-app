# Implementation Checklist and Verification Evidence

This checklist maps each requirement in [REQUIREMENTS.md](REQUIREMENTS.md) to its implementation and the evidence for it.

**Status key**

- **Backend: verified** means covered by the automated backend suite (`npm test`, 66 tests, all passing).
- **Android: UNVERIFIED** means the code exists and compiles with `javac` against stubs, but has not been built with the Android SDK or run on a device.
- **Gap** means the requirement is only partly met. Each gap is explained in the notes.

## Evidence summary

| Check | Result |
| --- | --- |
| Backend automated tests (`cd backend && npm test`) | 66 tests, 14 suites, 66 passing, 0 failing |
| Backend start (`npm start`) | Server starts; `GET /api/v1/health` returns ok |
| Admin creation (`npm run create-admin`) | Creates an admin; rejects a weak password |
| Android static check | 50 Java files compile with `javac -Xlint:all` against stubs of the Android and `org.json` APIs. 0 errors. Unused imports removed. One deprecation warning remains (`new URL(String)` in `ApiClient.java`), which is harmless on Android |
| Android Gradle build (`assembleDebug`) | **Not run.** Android SDK and Maven repositories were not reachable from the build environment |
| Android unit or instrumented tests | **None written** |

## User module

| ID | Implementation | Status | Notes |
| --- | --- | --- | --- |
| FR-U-01 Register | `POST /auth/register`; `RegisterActivity` | Backend: verified. Android: UNVERIFIED | Public registration always creates a `user` role |
| FR-U-02 Login | `POST /auth/login` (dummy hash for unknown emails to keep timing similar); `LoginActivity`, `AccountRepository` | Backend: verified. Android: UNVERIFIED | Returns a bearer token and expiry |
| FR-U-03 Forgot password (OTP email) | `POST /auth/forgot-password` returns 202 for all addresses; `authService.forgotPassword`; `mailer.js`; `ForgotPasswordActivity` step 1 | Backend: verified. Android: UNVERIFIED | Resend cooldown `OTP_RESEND_SECONDS`. Sends through SMTP, or logs the code when `MAIL_TRANSPORT=log` |
| FR-U-04 Reset password with OTP | `POST /auth/reset-password`; HMAC-keyed OTP with expiry; `INVALID_OTP`; `OTP_ATTEMPTS_EXCEEDED` (429); revokes all sessions | Backend: verified. Android: UNVERIFIED | `ForgotPasswordActivity` step 2 |
| FR-U-05 Home with three slots (Recipient, Doctors, Donor) | `HomeActivity` (with notification badge) | Android: UNVERIFIED | Backend endpoints used by the slots are verified |
| FR-U-06 View and update profile | `GET /me`, `PUT /me`; `ProfileActivity` | Backend: verified. Android: UNVERIFIED | |
| FR-U-07 Change password | `POST /auth/change-password` requires the current password; keeps the current session and revokes the others; `ProfileActivity` change-password dialog | Backend: verified. Android: UNVERIFIED | |
| FR-U-08 Add and update requests | `POST /requests`, `PUT /requests/:id`; `RequestsActivity`, `RequestDetailActivity` | Backend: verified. Android: UNVERIFIED | Details can be edited only while pending. Cancel is allowed only while pending or assigned; completed and cancelled requests are locked (`REQUEST_LOCKED`) |
| FR-U-09 See assigned doctor and donor | `requestService.toRequest` shows the doctor and limited donor fields to recipients | Backend: verified. Android: UNVERIFIED | Donor contact details and requester details are hidden from recipients and shown to admins only |
| FR-U-10 Chat with admin | `GET /chat`, `POST /chat`; one thread per user; `ChatActivity` | Backend: verified. Android: UNVERIFIED | Each user message notifies all admins |
| FR-U-11 Doctors list and details | `GET /doctors` (with `?q=`), `GET /doctors/:id`; `DoctorsActivity` and detail view | Backend: verified. Android: UNVERIFIED | |
| FR-U-12 Donors and donations | `/donors` and `/donations` CRUD scoped to the owner; `DonorsActivity`, `DonationsActivity` | Backend: verified. Android: UNVERIFIED | A donor with donations cannot be deleted (`DONOR_HAS_DONATIONS`). A donor assigned to a request cannot be deleted (`DONOR_IN_USE`) |
| FR-U-13 Contact us (email to admin) | `POST /contact` stores the message and emails `ADMIN_EMAIL`; `emailStatus` is `sent`, `skipped` or `failed`; `ContactActivity` | Backend: verified. Android: UNVERIFIED | The message is stored even if email delivery fails (tested with a failing mailer) |
| FR-U-14 Notifications (assignment and chat) | `notificationService`; types include `doctor_assigned`, `donor_assigned`, `meeting_updated`, `request_status`, and chat messages; `GET /notifications`, read endpoints; `NotificationsActivity` | Backend: verified. Android: UNVERIFIED | In-app only. The app polls; there is no push (decision G4) |

## Admin module

| ID | Implementation | Status | Notes |
| --- | --- | --- | --- |
| FR-A-01 Admin login | Same login endpoint; `requireAdmin` middleware; `npm run create-admin` script; `AdminHomeActivity` | Backend: verified. Android: UNVERIFIED | Admins cannot be created by public registration (decision G5) |
| FR-A-02 Manage doctors | `POST /admin/doctors`, `PUT /admin/doctors/:id`, `DELETE /admin/doctors/:id`; `DOCTOR_IN_USE` guard on delete; `AdminDoctorsActivity` | Backend: verified. Android: UNVERIFIED | |
| FR-A-03 View requests, assign doctor and donor, record meetings | `GET /admin/requests` (`?status=`), `GET /admin/requests/:id`, `PUT /admin/requests/:id/assignment`, `PUT /admin/requests/:id/status`; `AdminRequestsActivity`, `AdminRequestDetailActivity` | Backend: verified. Android: UNVERIFIED | The assignment dialog selects the donor by ID (`donorId`), not by name. `GET /admin/donors` supplies the list |
| FR-A-04 Chat with users | `GET /admin/chats`, `GET /admin/chats/:userId`, `POST /admin/chats/:userId`; `AdminChatsActivity` | Backend: verified. Android: UNVERIFIED | |
| FR-A-05 View donations | `GET /admin/donations`; `AdminDonationsActivity` | Backend: verified. Android: UNVERIFIED | |
| FR-A-06 View users | `GET /admin/users` (no password hashes returned); `AdminUsersActivity` | Backend: verified. Android: UNVERIFIED | |

Gap: the admin contact-messages list is available through `GET /admin/contact-messages`, but no Android screen shows it. Admins read these messages through the API only.

## Non-functional requirements

| ID | Implementation | Status | Notes |
| --- | --- | --- | --- |
| NFR-01 Android 5.0 (API 21) or later | `minSdk 21` in `android/app/build.gradle` | Config: done. Android: UNVERIFIED | Not built against the SDK |
| NFR-02 Java Android client | All 50 app sources are Java 17 | Done | |
| NFR-03 Secure credential handling | scrypt hashes; session tokens stored as SHA-256 hashes; HMAC OTPs with expiry and attempt limits | Backend: verified (crypto and auth tests) | |
| NFR-04 Validation with clear errors | `backend/src/utils/validation.js`; error envelope `{ error: { code, message, details } }` | Backend: verified (validator unit tests) | |
| NFR-05 Configuration via environment; no secrets in code | `backend/src/config.js`; `backend/.env.example`; `.gitignore` excludes `.env` | Backend: verified (config tests). Production refuses to start with a short `APP_SECRET` or without SMTP | |
| NFR-06 Role-based access control | `createAuthenticate` and `requireAdmin` in `backend/src/middleware/auth.js` | Backend: verified (RBAC tests) | Non-admins receive 403 on `/admin` routes |
| NFR-07 Logging and error handling | JSON logger (`backend/src/utils/logger.js`); central error handler for invalid JSON, oversized payloads, `AppError` and unknown errors | Backend: verified (error-handling tests) | Unknown errors return a generic `INTERNAL_ERROR`; the stack trace is written to the server log, not to the client |
| NFR-08 Minimal dependencies | Backend: `express`, `nodemailer`. Android: AppCompat and RecyclerView only, with `HttpURLConnection` and `org.json` | Done | |
| NFR-09 Reproducible setup | README, `backend/package-lock.json`, `.env.example` | Gap: Gradle wrapper not committed | Run `gradle wrapper --gradle-version 8.7` or open in Android Studio. Required before the Android build can be reproduced from the repository |

## Known gaps and open items

1. **Android build not verified.** The Android app has not been compiled with the SDK or run. Run `./gradlew assembleDebug` and the emulator flow before relying on it.
2. **No Gradle wrapper committed** (NFR-09).
3. **No automated Android tests.**
4. **Admin contact-messages screen missing** in Android. The endpoint exists.
5. **Notifications are polled, not pushed** (decision G4).
6. **Repository push is pending.** It can only happen after GitHub is reconnected and verified.
