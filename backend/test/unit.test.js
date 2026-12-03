'use strict';

const { describe, test } = require('node:test');
const assert = require('node:assert/strict');
const { Validator } = require('../src/utils/validation');
const {
  hashPassword,
  verifyPassword,
  hashOtp,
  constantTimeEqualHex,
  generateOtp,
  generateToken,
  hashToken,
} = require('../src/utils/crypto');
const { loadConfig } = require('../src/config');
const { AppError } = require('../src/utils/errors');

function captureError(fn) {
  try {
    fn();
  } catch (err) {
    return err;
  }
  assert.fail('expected the function to throw');
}

describe('Validator', () => {
  test('collects every field error into a single 400 response', () => {
    const err = captureError(() =>
      new Validator({ email: 'not-an-email', password: 'short' }).email('email').password('password').finish(),
    );
    assert.ok(err instanceof AppError);
    assert.equal(err.status, 400);
    assert.equal(err.code, 'VALIDATION_ERROR');
    assert.deepEqual(err.details.map((d) => d.field), ['email', 'password']);
  });

  test('rejects a body that is not a JSON object', () => {
    const err = captureError(() => new Validator(['array']).string('name').finish());
    assert.equal(err.details[0].field, 'body');
  });

  test('normalises email to trimmed lower case', () => {
    const values = new Validator({ email: '  Alice@Example.ORG ' }).email('email').finish();
    assert.equal(values.email, 'alice@example.org');
  });

  test('password must be 8 to 128 characters with a letter and a digit', () => {
    assert.equal(captureError(() => new Validator({ p: 'abc1' }).password('p').finish()).code, 'VALIDATION_ERROR');
    assert.equal(captureError(() => new Validator({ p: 'abcdefgh' }).password('p').finish()).code, 'VALIDATION_ERROR');
    assert.equal(captureError(() => new Validator({ p: '12345678' }).password('p').finish()).code, 'VALIDATION_ERROR');
    assert.deepEqual(new Validator({ p: 'abcdef12' }).password('p').finish(), { p: 'abcdef12' });
  });

  test('absent optional fields are omitted and null clears a nullable field', () => {
    const values = new Validator({ phone: null }).phone('phone').string('notes', { required: false }).finish();
    assert.deepEqual(values, { phone: null });
  });

  test('a non-nullable optional field rejects a blank value', () => {
    const err = captureError(() => new Validator({ name: '' }).string('name', { required: false, nullable: false }).finish());
    assert.equal(err.details[0].field, 'name');
  });

  test('date rejects impossible calendar dates and accepts real ones', () => {
    assert.equal(captureError(() => new Validator({ d: '2026-02-30' }).date('d').finish()).code, 'VALIDATION_ERROR');
    assert.equal(captureError(() => new Validator({ d: '26-02-01' }).date('d').finish()).code, 'VALIDATION_ERROR');
    assert.deepEqual(new Validator({ d: '2028-02-29' }).date('d').finish(), { d: '2028-02-29' });
  });

  test('integer rejects fractions, text and out-of-range values', () => {
    assert.equal(captureError(() => new Validator({ n: 1.5 }).integer('n').finish()).code, 'VALIDATION_ERROR');
    assert.equal(captureError(() => new Validator({ n: '3' }).integer('n').finish()).code, 'VALIDATION_ERROR');
    assert.equal(captureError(() => new Validator({ n: 0 }).integer('n', { min: 1 }).finish()).code, 'VALIDATION_ERROR');
    assert.deepEqual(new Validator({ n: 7 }).integer('n', { min: 1 }).finish(), { n: 7 });
  });

  test('oneOf only accepts listed values', () => {
    const err = captureError(() => new Validator({ o: 'pancreas2' }).oneOf('o', ['kidney', 'liver']).finish());
    assert.match(err.details[0].message, /kidney, liver/);
  });

  test('dateTime normalises to UTC ISO 8601', () => {
    const values = new Validator({ t: '2026-12-10T10:00:00+05:30' }).dateTime('t').finish();
    assert.equal(values.t, '2026-12-10T04:30:00.000Z');
  });
});

describe('crypto helpers', () => {
  test('password hashing verifies the right password only and salts each hash', () => {
    const a = hashPassword('Correct1horse');
    const b = hashPassword('Correct1horse');
    assert.notEqual(a, b);
    assert.equal(verifyPassword('Correct1horse', a), true);
    assert.equal(verifyPassword('Wrong1horse', a), false);
  });

  test('verifyPassword returns false for malformed stored values', () => {
    assert.equal(verifyPassword('x', 'not-a-hash'), false);
    assert.equal(verifyPassword('x', undefined), false);
  });

  test('OTP hashes depend on the email and the secret', () => {
    const base = hashOtp('secret-one', 'a@example.org', '123456');
    assert.notEqual(base, hashOtp('secret-one', 'b@example.org', '123456'));
    assert.notEqual(base, hashOtp('secret-two', 'a@example.org', '123456'));
    assert.equal(constantTimeEqualHex(base, hashOtp('secret-one', 'a@example.org', '123456')), true);
    assert.equal(constantTimeEqualHex(base, 'abcd'), false);
  });

  test('generated OTPs are six digits and tokens are unique', () => {
    for (let i = 0; i < 50; i += 1) assert.match(generateOtp(), /^\d{6}$/);
    assert.notEqual(generateToken(), generateToken());
    assert.equal(hashToken('abc').length, 64);
  });
});

describe('configuration', () => {
  test('development generates an ephemeral secret when APP_SECRET is absent', () => {
    const config = loadConfig({ NODE_ENV: 'development' });
    assert.equal(config.ephemeralSecret, true);
    assert.ok(config.appSecret.length >= 32);
  });

  test('production refuses a short secret, log mail, and missing SMTP host', () => {
    assert.throws(() => loadConfig({ NODE_ENV: 'production', APP_SECRET: 'short', MAIL_TRANSPORT: 'smtp', SMTP_HOST: 'h' }), /APP_SECRET/);
    assert.throws(
      () => loadConfig({ NODE_ENV: 'production', APP_SECRET: 'x'.repeat(40), MAIL_TRANSPORT: 'log' }),
      /MAIL_TRANSPORT must be "smtp"/,
    );
    assert.throws(
      () => loadConfig({ NODE_ENV: 'production', APP_SECRET: 'x'.repeat(40), MAIL_TRANSPORT: 'smtp' }),
      /SMTP_HOST/,
    );
  });

  test('rejects unknown mail transports, bad integers and bad admin email', () => {
    assert.throws(() => loadConfig({ MAIL_TRANSPORT: 'pigeon' }), /MAIL_TRANSPORT/);
    assert.throws(() => loadConfig({ PORT: 'eighty' }), /PORT must be an integer/);
    assert.throws(() => loadConfig({ ADMIN_EMAIL: 'not-an-email' }), /ADMIN_EMAIL/);
  });

  test('reads documented values from the environment', () => {
    const config = loadConfig({ PORT: '8080', OTP_TTL_MINUTES: '15', ADMIN_EMAIL: 'Boss@Example.org' });
    assert.equal(config.port, 8080);
    assert.equal(config.otpTtlMinutes, 15);
    assert.equal(config.adminEmail, 'boss@example.org');
  });
});
