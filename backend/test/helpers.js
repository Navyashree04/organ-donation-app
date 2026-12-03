'use strict';

const { once } = require('node:events');
const { createApp } = require('../src/app');
const { loadConfig } = require('../src/config');
const { createLogger } = require('../src/utils/logger');
const { openDatabase, nowIso } = require('../src/db/database');
const { hashPassword } = require('../src/utils/crypto');

const TEST_SECRET = 'test-secret-that-is-long-enough-0123456789';

/**
 * Starts the real Express app on an ephemeral port with an in-memory database.
 * Outgoing mail is captured in `sent` instead of being delivered.
 */
async function startTestServer(envOverrides = {}) {
  const sent = [];
  const mailer = {
    async send(message) {
      sent.push(message);
      return 'sent';
    },
  };
  const config = loadConfig({
    NODE_ENV: 'test',
    APP_SECRET: TEST_SECRET,
    ADMIN_EMAIL: 'admin-inbox@example.org',
    MAIL_TRANSPORT: 'log',
    OTP_RESEND_SECONDS: '0',
    ...envOverrides,
  });
  const db = openDatabase(':memory:');
  const { app } = createApp({ config, logger: createLogger('silent'), db, mailer });
  const server = app.listen(0, '127.0.0.1');
  await once(server, 'listening');
  const base = `http://127.0.0.1:${server.address().port}/api/v1`;

  async function request(method, path, { token, body, headers = {}, rawBody } = {}) {
    const finalHeaders = { ...headers };
    if (token) finalHeaders.authorization = `Bearer ${token}`;
    let payload;
    if (rawBody !== undefined) {
      finalHeaders['content-type'] = 'application/json';
      payload = rawBody;
    } else if (body !== undefined) {
      finalHeaders['content-type'] = 'application/json';
      payload = JSON.stringify(body);
    }
    const res = await fetch(base + path, { method, headers: finalHeaders, body: payload });
    const text = await res.text();
    let json = null;
    try {
      json = text ? JSON.parse(text) : null;
    } catch {
      json = null;
    }
    return { status: res.status, body: json };
  }

  async function close() {
    server.closeAllConnections();
    await new Promise((resolve) => server.close(resolve));
    db.close();
  }

  return { request, sent, db, config, close };
}

let counter = 0;
function uniqueEmail(prefix = 'user') {
  counter += 1;
  return `${prefix}${counter}_${Date.now()}@example.org`;
}

/** Registers a user through the API and logs in. Returns { token, user, email, password }. */
async function createUser(ctx, { name = 'Test User', email = uniqueEmail(), password = 'Passw0rd!' } = {}) {
  const reg = await ctx.request('POST', '/auth/register', { body: { name, email, password } });
  if (reg.status !== 201) throw new Error(`register failed: ${JSON.stringify(reg.body)}`);
  const login = await ctx.request('POST', '/auth/login', { body: { email, password } });
  if (login.status !== 200) throw new Error(`login failed: ${JSON.stringify(login.body)}`);
  return { token: login.body.data.token, user: login.body.data.user, email, password };
}

/** Admins cannot self-register, so the test inserts one directly, then logs in through the API. */
async function createAdmin(ctx, { email = uniqueEmail('admin'), password = 'AdminPass1' } = {}) {
  const now = nowIso();
  ctx.db
    .prepare(
      `INSERT INTO users (name, email, phone, password_hash, role, created_at, updated_at)
       VALUES ('Site Admin', ?, NULL, ?, 'admin', ?, ?)`,
    )
    .run(email, hashPassword(password), now, now);
  const login = await ctx.request('POST', '/auth/login', { body: { email, password } });
  if (login.status !== 200) throw new Error(`admin login failed: ${JSON.stringify(login.body)}`);
  return { token: login.body.data.token, user: login.body.data.user, email, password };
}

/** Extracts the six-digit OTP from the most recent reset email captured by the test mailer. */
function lastOtpFrom(sent) {
  const message = [...sent].reverse().find((m) => /one-time code is \d{6}/.test(m.text));
  if (!message) return null;
  return /one-time code is (\d{6})/.exec(message.text)[1];
}

module.exports = { startTestServer, createUser, createAdmin, uniqueEmail, lastOtpFrom, TEST_SECRET };
