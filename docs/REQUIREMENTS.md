# Requirements Checklist: Organ Donation Android Application

Source of truth: the attached project document `A148` ("Organ Donation Android Application").
Each requirement has an ID, the implementation location, and how it is verified. The status
column is updated in `docs/CHECKLIST.md` once implementation and verification are complete.

## 1. Project objective

Connect organ donors, recipients (users) and doctors through an Android application.
Two entities: **Admin** and **User**. The system must allow admins to manage doctors, process
organ requests (assigning a doctor, a donor and meeting notes), chat with users, and view
donations and users. Users must register, manage their profile and requests, browse doctors,
manage donors and donations, contact the admin, and receive notifications.

## 2. Functional requirements

### User module

| ID | Requirement (from spec) | Platform |
|----|-------------------------|----------|
| FR-U-01 | Register: user can register and obtain credentials | Backend + Android |
| FR-U-02 | Login: user can log in using credentials | Backend + Android |
| FR-U-03 | Forgot password: send an email with an OTP | Backend (SMTP) + Android |
| FR-U-04 | Reset password using the OTP | Backend + Android |
| FR-U-05 | Home screen with three slots: Recipient, Doctors, Donor | Android |
| FR-U-06 | Profile: view and update own profile | Backend + Android |
| FR-U-07 | Change password (for security) | Backend + Android |
| FR-U-08 | Recipient: add and update organ requests | Backend + Android |
| FR-U-09 | Recipient: see the assigned doctor and donor for a request | Backend + Android |
| FR-U-10 | Recipient: chat with the admin | Backend + Android |
| FR-U-11 | Doctors: select and view the doctors list and doctor details | Backend + Android |
| FR-U-12 | Donor: manage donors; view and manage previous donations | Backend + Android |
| FR-U-13 | Contact us: user can write an email to the admin | Backend (SMTP) + Android |
| FR-U-14 | Notifications when admin assigns doctor/donor to a request, and for new chat messages | Backend + Android |

### Admin module

| ID | Requirement (from spec) | Platform |
|----|-------------------------|----------|
| FR-A-01 | Admin login using credentials | Backend + Android |
| FR-A-02 | Manage doctors: view, add, update, delete | Backend (+ admin screens in Android) |
| FR-A-03 | View organ requests; assign doctor and donor; record meeting details and notes | Backend (+ admin screens) |
| FR-A-04 | Chat with users | Backend (+ admin screens) |
| FR-A-05 | View list of donations | Backend (+ admin screens) |
| FR-A-06 | View list of users | Backend (+ admin screens) |

## 3. Non-functional requirements

| ID | Requirement | How addressed |
|----|-------------|---------------|
| NFR-01 | Android 5.0 (API 21) or higher | `minSdk 21` in `android/app/build.gradle` |
| NFR-02 | Java for the application; Android Studio project | Android client written in Java |
| NFR-03 | Secure credential handling | scrypt password hashing, hashed opaque session tokens, hashed OTPs with expiry and attempt limits |
| NFR-04 | Input validation with meaningful errors | `backend/src/utils/validation.js`, consistent error envelope |
| NFR-05 | Configuration through environment variables; no secrets in code | `backend/src/config.js`, `.env.example` |
| NFR-06 | Role-based access control | `createAuthenticate` and `requireAdmin` in `backend/src/middleware/auth.js`; RBAC tests in `backend/test` |
| NFR-07 | Logging and exception handling | `backend/src/utils/logger.js`, central error handler |
| NFR-08 | Minimal dependencies | Backend: `express`, `nodemailer`. Android: AndroidX AppCompat and RecyclerView only |
| NFR-09 | Reproducible setup | README instructions and `backend/package-lock.json`. The Gradle wrapper is not committed yet (see README, Building) |

## 4. Gaps, ambiguities and decisions

The spec is short. Items below were not defined in the source and have been decided as follows.
Decisions marked **(confirmed)** were chosen by the project owner.

| # | Gap | Decision |
|---|-----|----------|
| G1 | No backend, database or API specified, yet admin and user must share data | **(confirmed)** Node.js + Express REST API with SQLite (`node:sqlite`). Android client stays in Java as specified. |
| G2 | "Donor" entity is not defined | Users create donor profiles (name, age, blood group, organ, contact). An admin assigns one donor profile per request. |
| G3 | "Donations" are not defined | A donation is a record linked to a donor profile (organ, date, status, notes). Users manage their own donations; admins can list all. |
| G4 | Push notification technology not specified | In-app notifications stored in the backend and fetched by the app. No FCM (it would need a Firebase project). |
| G5 | How an admin account is created is not specified | Admin accounts are created by the `npm run create-admin` script. Public registration always creates a User. |
| G6 | Chat model not specified | One conversation thread per user with the admin. |
| G7 | "Contact us: write an email" - recipient not specified | Message is stored in the backend and emailed to `ADMIN_EMAIL` when SMTP is configured. |
| G8 | Email for OTP needs a sender | **(confirmed)** SMTP via environment variables. Dev mode (`MAIL_TRANSPORT=log`) logs the OTP to the console so no mail account is needed. |
| G9 | Document text contains copy-paste from another project ("Councilor", "counselling sessions", "university") | Treated as not applicable. The application is implemented for organ donation as the title and module list state. |
| G10 | Java and build tool versions not specified | Java 17 and Android Gradle Plugin 8.x. Minimum runtime Android 5.0. |
| G11 | Medical validity of data | Out of scope. Records are administrative; no clinical decision logic is implemented. |
| G12 | Android build cannot be verified in this environment | **(confirmed)** Android SDK, Google Maven and Maven Central are blocked here. The Android app is written and statically checked only, and is marked UNVERIFIED in the report. |
| G13 | GitHub upload | **(confirmed)** Private repository under the owner's personal account. Blocked until GitHub is reconnected and the username is provided. |

## 5. Dependencies between modules

- Chat, notifications, assignments, and requests depend on users and doctors.
- Assignments reference doctors, donor profiles and requests.
- Donations reference donor profiles.
- Password reset depends on the mail service (or log transport in dev).
- Contact messages depend on the mail service but are stored regardless of mail delivery.
