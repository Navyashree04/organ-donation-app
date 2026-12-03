'use strict';

const BLOOD_GROUPS = ['A+', 'A-', 'B+', 'B-', 'AB+', 'AB-', 'O+', 'O-'];
const ORGANS = ['kidney', 'liver', 'heart', 'lung', 'pancreas', 'intestine', 'cornea', 'bone marrow'];
const REQUEST_STATUSES = ['pending', 'assigned', 'completed', 'cancelled'];
const DONATION_STATUSES = ['planned', 'completed', 'cancelled'];

const bloodGroupCheck = `CHECK (blood_group IN (${BLOOD_GROUPS.map((b) => `'${b}'`).join(', ')}))`;

const SCHEMA_SQL = `
CREATE TABLE IF NOT EXISTS users (
  id            INTEGER PRIMARY KEY AUTOINCREMENT,
  name          TEXT    NOT NULL,
  email         TEXT    NOT NULL UNIQUE COLLATE NOCASE,
  phone         TEXT,
  password_hash TEXT    NOT NULL,
  role          TEXT    NOT NULL CHECK (role IN ('user', 'admin')),
  created_at    TEXT    NOT NULL,
  updated_at    TEXT    NOT NULL
);

CREATE TABLE IF NOT EXISTS sessions (
  token_hash TEXT    PRIMARY KEY,
  user_id    INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  expires_at TEXT    NOT NULL,
  created_at TEXT    NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_sessions_user ON sessions(user_id);

CREATE TABLE IF NOT EXISTS password_resets (
  id         INTEGER PRIMARY KEY AUTOINCREMENT,
  user_id    INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  otp_hash   TEXT    NOT NULL,
  expires_at TEXT    NOT NULL,
  attempts   INTEGER NOT NULL DEFAULT 0,
  used       INTEGER NOT NULL DEFAULT 0 CHECK (used IN (0, 1)),
  created_at TEXT    NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_password_resets_user ON password_resets(user_id);

CREATE TABLE IF NOT EXISTS doctors (
  id             INTEGER PRIMARY KEY AUTOINCREMENT,
  name           TEXT NOT NULL,
  specialization TEXT NOT NULL,
  hospital       TEXT,
  phone          TEXT,
  email          TEXT,
  created_at     TEXT NOT NULL,
  updated_at     TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS donors (
  id          INTEGER PRIMARY KEY AUTOINCREMENT,
  owner_id    INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  name        TEXT    NOT NULL,
  age         INTEGER CHECK (age IS NULL OR (age BETWEEN 1 AND 120)),
  blood_group TEXT    NOT NULL ${bloodGroupCheck},
  organ       TEXT    NOT NULL CHECK (organ IN (${ORGANS.map((o) => `'${o}'`).join(', ')})),
  contact     TEXT,
  notes       TEXT,
  created_at  TEXT    NOT NULL,
  updated_at  TEXT    NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_donors_owner ON donors(owner_id);

CREATE TABLE IF NOT EXISTS requests (
  id           INTEGER PRIMARY KEY AUTOINCREMENT,
  user_id      INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  organ        TEXT    NOT NULL CHECK (organ IN (${ORGANS.map((o) => `'${o}'`).join(', ')})),
  blood_group  TEXT    NOT NULL ${bloodGroupCheck},
  hospital     TEXT,
  notes        TEXT,
  status       TEXT    NOT NULL DEFAULT 'pending' CHECK (status IN (${REQUEST_STATUSES.map((s) => `'${s}'`).join(', ')})),
  doctor_id    INTEGER REFERENCES doctors(id) ON DELETE RESTRICT,
  donor_id     INTEGER REFERENCES donors(id) ON DELETE RESTRICT,
  meeting_at   TEXT,
  meeting_note TEXT,
  created_at   TEXT    NOT NULL,
  updated_at   TEXT    NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_requests_user ON requests(user_id);
CREATE INDEX IF NOT EXISTS idx_requests_doctor ON requests(doctor_id);
CREATE INDEX IF NOT EXISTS idx_requests_donor ON requests(donor_id);

CREATE TABLE IF NOT EXISTS donations (
  id         INTEGER PRIMARY KEY AUTOINCREMENT,
  donor_id   INTEGER NOT NULL REFERENCES donors(id) ON DELETE CASCADE,
  organ      TEXT    NOT NULL CHECK (organ IN (${ORGANS.map((o) => `'${o}'`).join(', ')})),
  donated_on TEXT    NOT NULL,
  status     TEXT    NOT NULL CHECK (status IN (${DONATION_STATUSES.map((s) => `'${s}'`).join(', ')})),
  notes      TEXT,
  created_at TEXT    NOT NULL,
  updated_at TEXT    NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_donations_donor ON donations(donor_id);

CREATE TABLE IF NOT EXISTS messages (
  id             INTEGER PRIMARY KEY AUTOINCREMENT,
  thread_user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  sender_id      INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  body           TEXT    NOT NULL,
  created_at     TEXT    NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_messages_thread ON messages(thread_user_id, id);

CREATE TABLE IF NOT EXISTS notifications (
  id         INTEGER PRIMARY KEY AUTOINCREMENT,
  user_id    INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  type       TEXT    NOT NULL,
  title      TEXT    NOT NULL,
  body       TEXT    NOT NULL,
  is_read    INTEGER NOT NULL DEFAULT 0 CHECK (is_read IN (0, 1)),
  created_at TEXT    NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_notifications_user ON notifications(user_id, is_read);

CREATE TABLE IF NOT EXISTS contact_messages (
  id           INTEGER PRIMARY KEY AUTOINCREMENT,
  user_id      INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  subject      TEXT    NOT NULL,
  message      TEXT    NOT NULL,
  email_status TEXT    NOT NULL,
  created_at   TEXT    NOT NULL
);
`;

module.exports = { SCHEMA_SQL, BLOOD_GROUPS, ORGANS, REQUEST_STATUSES, DONATION_STATUSES };
