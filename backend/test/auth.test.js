'use strict';

const { describe, test, before, after } = require('node:test');
const assert = require('node:assert/strict');
const { startTestServer, createUser, uniqueEmail, lastOtpFrom } = require('./helpers');

describe('registration and login', () => {
  let ctx;
  before(async () => {
    ctx = await startTestServer();
  });
  after(async () => ctx.close());

  test('register creates a user and never returns the password or its hash', async () => {
    const email = uniqueEmail('reg');
    const res = await ctx.request('POST', '/auth/register', {
      body: { name: 'Ravi Kumar', email, phone: '+91 98765 43210', password: 'Passw0rd!' },
    });
    assert.equal(res.status, 201);
    assert.equal(res.body.data.email, email);
    assert.equal(res.body.data.role, 'user');
    assert.equal(res.body.data.phone, '+91 98765 43210');
    assert.equal(res.body.data.password, undefined);
    assert.equal(res.body.data.password_hash, undefined);
  });

  test('a duplicate email is rejected with 409, regardless of letter case', async () => {
    const email = uniqueEmail('dup');
    await ctx.request('POST', '/auth/register', { body: { name: 'First', email, password: 'Passw0rd!' } });
    const res = await ctx.request('POST', '/auth/register', {
      body: { name: 'Second', email: email.toUpperCase(), password: 'Passw0rd!' },
    });
    assert.equal(res.status, 409);
    assert.equal(res.body.error.code, 'EMAIL_TAKEN');
  });

  test('invalid registration returns every field error', async () => {
    const res = await ctx.request('POST', '/auth/register', { body: { name: 'A', email: 'bad', password: 'short' } });
    assert.equal(res.status, 400);
    assert.equal(res.body.error.code, 'VALIDATION_ERROR');
    const fields = res.body.error.details.map((d) => d.field);
    assert.ok(fields.includes('name'));
    assert.ok(fields.includes('email'));
    assert.ok(fields.includes('password'));
  });

  test('a malformed JSON body returns INVALID_JSON', async () => {
    const res = await ctx.request('POST', '/auth/login', { rawBody: '{"email": ' });
    assert.equal(res.status, 400);
    assert.equal(res.body.error.code, 'INVALID_JSON');
  });

  test('login returns a bearer token and the public user', async () => {
    const u = await createUser(ctx);
    assert.equal(typeof u.token, 'string');
    assert.ok(u.token.length >= 40);
    assert.equal(u.user.email, u.email.toLowerCase());
  });

  test('wrong password and unknown email return the same error', async () => {
    const u = await createUser(ctx);
    const wrongPassword = await ctx.request('POST', '/auth/login', { body: { email: u.email, password: 'Wrong1pass' } });
    const unknownEmail = await ctx.request('POST', '/auth/login', {
      body: { email: uniqueEmail('ghost'), password: 'Wrong1pass' },
    });
    assert.equal(wrongPassword.status, 401);
    assert.equal(unknownEmail.status, 401);
    assert.equal(wrongPassword.body.error.code, 'INVALID_CREDENTIALS');
    assert.deepEqual(wrongPassword.body.error, unknownEmail.body.error);
  });

  test('protected endpoints require a valid bearer token', async () => {
    assert.equal((await ctx.request('GET', '/me')).status, 401);
    assert.equal((await ctx.request('GET', '/me', { token: 'not-a-real-token' })).status, 401);
  });

  test('logout revokes the session token', async () => {
    const u = await createUser(ctx);
    assert.equal((await ctx.request('GET', '/me', { token: u.token })).status, 200);
    assert.equal((await ctx.request('POST', '/auth/logout', { token: u.token })).status, 200);
    assert.equal((await ctx.request('GET', '/me', { token: u.token })).status, 401);
  });

  test('profile can be read and updated, and unset fields are kept', async () => {
    const u = await createUser(ctx, { name: 'Original Name' });
    const updated = await ctx.request('PUT', '/me', { token: u.token, body: { phone: '+919876543210' } });
    assert.equal(updated.status, 200);
    assert.equal(updated.body.data.name, 'Original Name');
    assert.equal(updated.body.data.phone, '+919876543210');

    const cleared = await ctx.request('PUT', '/me', { token: u.token, body: { phone: null } });
    assert.equal(cleared.body.data.phone, null);

    const badName = await ctx.request('PUT', '/me', { token: u.token, body: { name: null } });
    assert.equal(badName.status, 400);
    assert.equal(badName.body.error.details[0].field, 'name');
  });

  test('change-password needs the current password and keeps the current session only', async () => {
    const u = await createUser(ctx);
    const second = await ctx.request('POST', '/auth/login', { body: { email: u.email, password: u.password } });
    const otherToken = second.body.data.token;

    const wrong = await ctx.request('POST', '/auth/change-password', {
      token: u.token,
      body: { currentPassword: 'Nope1234', newPassword: 'NewPass123' },
    });
    assert.equal(wrong.status, 400);
    assert.equal(wrong.body.error.code, 'INVALID_CURRENT_PASSWORD');

    const same = await ctx.request('POST', '/auth/change-password', {
      token: u.token,
      body: { currentPassword: u.password, newPassword: u.password },
    });
    assert.equal(same.body.error.code, 'PASSWORD_UNCHANGED');

    const ok = await ctx.request('POST', '/auth/change-password', {
      token: u.token,
      body: { currentPassword: u.password, newPassword: 'NewPass123' },
    });
    assert.equal(ok.status, 200);
    assert.equal((await ctx.request('GET', '/me', { token: u.token })).status, 200);
    assert.equal((await ctx.request('GET', '/me', { token: otherToken })).status, 401);
    const relogin = await ctx.request('POST', '/auth/login', { body: { email: u.email, password: 'NewPass123' } });
    assert.equal(relogin.status, 200);
  });
});

describe('forgot and reset password (OTP by email)', () => {
  let ctx;
  before(async () => {
    ctx = await startTestServer();
  });
  after(async () => ctx.close());

  test('an unknown email gets the same answer and no email is sent', async () => {
    const before = ctx.sent.length;
    const res = await ctx.request('POST', '/auth/forgot-password', { body: { email: uniqueEmail('nobody') } });
    assert.equal(res.status, 202);
    assert.match(res.body.data.message, /If an account exists/);
    assert.equal(ctx.sent.length, before);
  });

  test('a known email receives a six-digit code by email', async () => {
    const u = await createUser(ctx);
    const before = ctx.sent.length;
    const res = await ctx.request('POST', '/auth/forgot-password', { body: { email: u.email } });
    assert.equal(res.status, 202);
    assert.equal(ctx.sent.length, before + 1);
    assert.equal(ctx.sent[ctx.sent.length - 1].to, u.email);
    assert.match(lastOtpFrom(ctx.sent), /^\d{6}$/);
  });

  test('a wrong code is rejected and a correct code then resets the password and signs out sessions', async () => {
    const u = await createUser(ctx);
    await ctx.request('POST', '/auth/forgot-password', { body: { email: u.email } });
    const otp = lastOtpFrom(ctx.sent);
    const wrong = otp === '000000' ? '111111' : '000000';

    const bad = await ctx.request('POST', '/auth/reset-password', {
      body: { email: u.email, otp: wrong, newPassword: 'Brand3new' },
    });
    assert.equal(bad.status, 400);
    assert.equal(bad.body.error.code, 'INVALID_OTP');

    const good = await ctx.request('POST', '/auth/reset-password', {
      body: { email: u.email, otp, newPassword: 'Brand3new' },
    });
    assert.equal(good.status, 200);

    assert.equal((await ctx.request('GET', '/me', { token: u.token })).status, 401);
    assert.equal((await ctx.request('POST', '/auth/login', { body: { email: u.email, password: u.password } })).status, 401);
    assert.equal((await ctx.request('POST', '/auth/login', { body: { email: u.email, password: 'Brand3new' } })).status, 200);
  });

  test('a code cannot be reused after a successful reset', async () => {
    const u = await createUser(ctx);
    await ctx.request('POST', '/auth/forgot-password', { body: { email: u.email } });
    const otp = lastOtpFrom(ctx.sent);
    await ctx.request('POST', '/auth/reset-password', { body: { email: u.email, otp, newPassword: 'Second4pass' } });
    const again = await ctx.request('POST', '/auth/reset-password', { body: { email: u.email, otp, newPassword: 'Third5pass' } });
    assert.equal(again.status, 400);
    assert.equal(again.body.error.code, 'INVALID_OTP');
  });

  test('an expired code is rejected', async () => {
    const u = await createUser(ctx);
    await ctx.request('POST', '/auth/forgot-password', { body: { email: u.email } });
    const otp = lastOtpFrom(ctx.sent);
    ctx.db
      .prepare('UPDATE password_resets SET expires_at = ? WHERE user_id = ?')
      .run('2000-01-01T00:00:00.000Z', u.user.id);
    const res = await ctx.request('POST', '/auth/reset-password', { body: { email: u.email, otp, newPassword: 'Fresh1pass' } });
    assert.equal(res.status, 400);
    assert.equal(res.body.error.code, 'INVALID_OTP');
  });

  test('the code locks after the maximum number of wrong attempts, even when the code is then correct', async () => {
    const u = await createUser(ctx);
    await ctx.request('POST', '/auth/forgot-password', { body: { email: u.email } });
    const otp = lastOtpFrom(ctx.sent);
    const wrong = otp === '000000' ? '111111' : '000000';

    for (let i = 0; i < 5; i += 1) {
      const res = await ctx.request('POST', '/auth/reset-password', { body: { email: u.email, otp: wrong, newPassword: 'Fresh1pass' } });
      assert.equal(res.body.error.code, 'INVALID_OTP');
    }
    const locked = await ctx.request('POST', '/auth/reset-password', { body: { email: u.email, otp, newPassword: 'Fresh1pass' } });
    assert.equal(locked.status, 429);
    assert.equal(locked.body.error.code, 'OTP_ATTEMPTS_EXCEEDED');
  });

  test('a new request invalidates the previous code', async () => {
    const u = await createUser(ctx);
    await ctx.request('POST', '/auth/forgot-password', { body: { email: u.email } });
    const first = lastOtpFrom(ctx.sent);
    await ctx.request('POST', '/auth/forgot-password', { body: { email: u.email } });
    const second = lastOtpFrom(ctx.sent);
    if (first !== second) {
      const stale = await ctx.request('POST', '/auth/reset-password', { body: { email: u.email, otp: first, newPassword: 'Fresh1pass' } });
      assert.equal(stale.status, 400);
    }
    const fresh = await ctx.request('POST', '/auth/reset-password', { body: { email: u.email, otp: second, newPassword: 'Fresh1pass' } });
    assert.equal(fresh.status, 200);
  });

  test('reset validates the code format and password policy', async () => {
    const res = await ctx.request('POST', '/auth/reset-password', {
      body: { email: 'x@example.org', otp: '12a', newPassword: 'nodigits' },
    });
    assert.equal(res.status, 400);
    const fields = res.body.error.details.map((d) => d.field);
    assert.ok(fields.includes('otp'));
    assert.ok(fields.includes('newPassword'));
  });
});

describe('reset code cooldown', () => {
  let ctx;
  before(async () => {
    ctx = await startTestServer({ OTP_RESEND_SECONDS: '60' });
  });
  after(async () => ctx.close());

  test('a second code within the cooldown is not emailed', async () => {
    const u = await createUser(ctx);
    await ctx.request('POST', '/auth/forgot-password', { body: { email: u.email } });
    const count = ctx.sent.length;
    const res = await ctx.request('POST', '/auth/forgot-password', { body: { email: u.email } });
    assert.equal(res.status, 202);
    assert.equal(ctx.sent.length, count);
  });
});
