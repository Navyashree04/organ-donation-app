'use strict';

const crypto = require('node:crypto');

const SCRYPT_PARAMS = { N: 16384, r: 8, p: 1 };
const KEY_LENGTH = 64;

/** Hashes a password with scrypt. Output format: scrypt$N$r$p$salt$hash */
function hashPassword(password) {
  const salt = crypto.randomBytes(16);
  const key = crypto.scryptSync(password, salt, KEY_LENGTH, SCRYPT_PARAMS);
  return [
    'scrypt',
    SCRYPT_PARAMS.N,
    SCRYPT_PARAMS.r,
    SCRYPT_PARAMS.p,
    salt.toString('base64'),
    key.toString('base64'),
  ].join('$');
}

function verifyPassword(password, stored) {
  if (typeof stored !== 'string') return false;
  const parts = stored.split('$');
  if (parts.length !== 6 || parts[0] !== 'scrypt') return false;
  const params = { N: Number(parts[1]), r: Number(parts[2]), p: Number(parts[3]) };
  const salt = Buffer.from(parts[4], 'base64');
  const expected = Buffer.from(parts[5], 'base64');
  const actual = crypto.scryptSync(password, salt, expected.length, params);
  return crypto.timingSafeEqual(actual, expected);
}

/** Opaque bearer token: 256 bits of randomness, base64url encoded. */
function generateToken() {
  return crypto.randomBytes(32).toString('base64url');
}

/** Tokens are stored as SHA-256 digests so a database leak does not expose live sessions. */
function hashToken(token) {
  return crypto.createHash('sha256').update(token).digest('hex');
}

/** Six-digit one-time password, uniformly random. */
function generateOtp() {
  return crypto.randomInt(0, 1_000_000).toString().padStart(6, '0');
}

/** OTPs are keyed to the account email and the server secret, so they cannot be reused across accounts. */
function hashOtp(secret, email, otp) {
  return crypto.createHmac('sha256', secret).update(`${email}:${otp}`).digest('hex');
}

function constantTimeEqualHex(a, b) {
  if (typeof a !== 'string' || typeof b !== 'string' || a.length !== b.length) return false;
  return crypto.timingSafeEqual(Buffer.from(a, 'hex'), Buffer.from(b, 'hex'));
}

module.exports = {
  hashPassword,
  verifyPassword,
  generateToken,
  hashToken,
  generateOtp,
  hashOtp,
  constantTimeEqualHex,
};
