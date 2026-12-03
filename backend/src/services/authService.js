'use strict';

const { AppError, errors } = require('../utils/errors');
const { Validator } = require('../utils/validation');
const {
  hashPassword,
  verifyPassword,
  generateToken,
  hashToken,
  generateOtp,
  hashOtp,
  constantTimeEqualHex,
} = require('../utils/crypto');
const { transaction, nowIso } = require('../db/database');

// Verified against when the email is unknown, so login timing does not reveal which emails exist.
const DUMMY_HASH = hashPassword(generateToken());

const GENERIC_RESET_MESSAGE = 'If an account exists for this email, a one-time code has been sent.';

function createAuthService({ db, config, mailer, logger }) {
  const sessionTtlMs = config.sessionTtlHours * 60 * 60 * 1000;
  const otpTtlMs = config.otpTtlMinutes * 60 * 1000;
  const otpResendMs = config.otpResendSeconds * 1000;

  function toPublicUser(row) {
    return {
      id: row.id,
      name: row.name,
      email: row.email,
      phone: row.phone,
      role: row.role,
      createdAt: row.created_at,
    };
  }

  function findUserByEmail(email) {
    return db.prepare('SELECT * FROM users WHERE email = ?').get(email);
  }

  function getUserRow(userId) {
    return db.prepare('SELECT * FROM users WHERE id = ?').get(userId);
  }

  function register(input) {
    const data = new Validator(input)
      .string('name', { min: 2, max: 100, label: 'Name' })
      .email('email')
      .phone('phone')
      .password('password')
      .finish();

    if (findUserByEmail(data.email)) {
      throw errors.conflict('EMAIL_TAKEN', 'An account with this email already exists');
    }

    const now = nowIso();
    const result = db
      .prepare(
        `INSERT INTO users (name, email, phone, password_hash, role, created_at, updated_at)
         VALUES (?, ?, ?, ?, 'user', ?, ?)`,
      )
      .run(data.name, data.email, data.phone ?? null, hashPassword(data.password), now, now);

    return toPublicUser(getUserRow(Number(result.lastInsertRowid)));
  }

  function createSession(userId) {
    db.prepare('DELETE FROM sessions WHERE expires_at <= ?').run(nowIso());
    const token = generateToken();
    const expiresAt = new Date(Date.now() + sessionTtlMs).toISOString();
    db.prepare('INSERT INTO sessions (token_hash, user_id, expires_at, created_at) VALUES (?, ?, ?, ?)').run(
      hashToken(token),
      userId,
      expiresAt,
      nowIso(),
    );
    return { token, expiresAt };
  }

  function login(input) {
    const data = new Validator(input).email('email').string('password', { max: 128, label: 'Password' }).finish();
    const user = findUserByEmail(data.email);
    const passwordOk = verifyPassword(data.password, user ? user.password_hash : DUMMY_HASH);
    if (!user || !passwordOk) {
      throw new AppError(401, 'INVALID_CREDENTIALS', 'Email or password is incorrect');
    }
    const session = createSession(user.id);
    return { ...session, user: toPublicUser(user) };
  }

  function logout(token) {
    db.prepare('DELETE FROM sessions WHERE token_hash = ?').run(hashToken(token));
  }

  /** Resolves a bearer token to its user, or throws 401. */
  function authenticate(token) {
    const row = db
      .prepare(
        `SELECT u.id, u.name, u.email, u.phone, u.role, u.created_at
           FROM sessions s JOIN users u ON u.id = s.user_id
          WHERE s.token_hash = ? AND s.expires_at > ?`,
      )
      .get(hashToken(token), nowIso());
    if (!row) throw errors.unauthorized('Session is invalid or has expired');
    return toPublicUser(row);
  }

  async function forgotPassword(input) {
    const data = new Validator(input).email('email').finish();
    const user = findUserByEmail(data.email);
    if (!user) return { message: GENERIC_RESET_MESSAGE };

    const last = db
      .prepare('SELECT created_at FROM password_resets WHERE user_id = ? ORDER BY id DESC LIMIT 1')
      .get(user.id);
    if (last && Date.now() - Date.parse(last.created_at) < otpResendMs) {
      logger.info('Password reset code requested too soon; ignored', { userId: user.id });
      return { message: GENERIC_RESET_MESSAGE };
    }

    const otp = generateOtp();
    transaction(db, () => {
      db.prepare('UPDATE password_resets SET used = 1 WHERE user_id = ? AND used = 0').run(user.id);
      db.prepare(
        `INSERT INTO password_resets (user_id, otp_hash, expires_at, attempts, used, created_at)
         VALUES (?, ?, ?, 0, 0, ?)`,
      ).run(
        user.id,
        hashOtp(config.appSecret, user.email, otp),
        new Date(Date.now() + otpTtlMs).toISOString(),
        nowIso(),
      );
    });

    try {
      await mailer.send({
        to: user.email,
        subject: 'Your password reset code',
        text:
          `Your one-time code is ${otp}. It expires in ${config.otpTtlMinutes} minutes.\n\n` +
          'If you did not request a password reset, you can ignore this email.',
      });
    } catch (err) {
      // The response stays generic so callers cannot learn whether the account exists.
      logger.error('Failed to send password reset email', { userId: user.id, reason: err.message });
    }
    return { message: GENERIC_RESET_MESSAGE };
  }

  function resetPassword(input) {
    const data = new Validator(input)
      .email('email')
      .pattern('otp', /^\d{6}$/, 'Code must be 6 digits')
      .password('newPassword', 'New password')
      .finish();

    const invalid = () => new AppError(400, 'INVALID_OTP', 'The code is invalid or has expired');
    const user = findUserByEmail(data.email);
    if (!user) throw invalid();

    const reset = db
      .prepare('SELECT * FROM password_resets WHERE user_id = ? AND used = 0 ORDER BY id DESC LIMIT 1')
      .get(user.id);
    if (!reset || Date.parse(reset.expires_at) <= Date.now()) throw invalid();
    if (reset.attempts >= config.otpMaxAttempts) {
      throw errors.tooManyRequests('OTP_ATTEMPTS_EXCEEDED', 'Too many incorrect attempts. Request a new code.');
    }

    const expected = hashOtp(config.appSecret, user.email, data.otp);
    if (!constantTimeEqualHex(expected, reset.otp_hash)) {
      db.prepare('UPDATE password_resets SET attempts = attempts + 1 WHERE id = ?').run(reset.id);
      throw invalid();
    }

    transaction(db, () => {
      db.prepare('UPDATE password_resets SET used = 1 WHERE id = ?').run(reset.id);
      db.prepare('UPDATE users SET password_hash = ?, updated_at = ? WHERE id = ?').run(
        hashPassword(data.newPassword),
        nowIso(),
        user.id,
      );
      // A reset signs out every existing session for the account.
      db.prepare('DELETE FROM sessions WHERE user_id = ?').run(user.id);
    });
    return { message: 'Password has been reset. Please log in with your new password.' };
  }

  function changePassword(userId, currentTokenHash, input) {
    const data = new Validator(input)
      .string('currentPassword', { max: 128, label: 'Current password' })
      .password('newPassword', 'New password')
      .finish();

    const user = getUserRow(userId);
    if (!verifyPassword(data.currentPassword, user.password_hash)) {
      throw errors.badRequest('INVALID_CURRENT_PASSWORD', 'Current password is incorrect');
    }
    if (data.currentPassword === data.newPassword) {
      throw errors.badRequest('PASSWORD_UNCHANGED', 'New password must be different from the current password');
    }

    transaction(db, () => {
      db.prepare('UPDATE users SET password_hash = ?, updated_at = ? WHERE id = ?').run(
        hashPassword(data.newPassword),
        nowIso(),
        userId,
      );
      // Other devices are signed out; the current session stays active.
      db.prepare('DELETE FROM sessions WHERE user_id = ? AND token_hash <> ?').run(userId, currentTokenHash);
    });
    return { message: 'Password changed successfully' };
  }

  function getProfile(userId) {
    return toPublicUser(getUserRow(userId));
  }

  function updateProfile(userId, input) {
    const data = new Validator(input)
      .string('name', { required: false, nullable: false, min: 2, max: 100, label: 'Name' })
      .phone('phone')
      .finish();

    const current = getUserRow(userId);
    const name = data.name !== undefined ? data.name : current.name;
    const phone = data.phone !== undefined ? data.phone : current.phone;
    db.prepare('UPDATE users SET name = ?, phone = ?, updated_at = ? WHERE id = ?').run(name, phone, nowIso(), userId);
    return toPublicUser(getUserRow(userId));
  }

  return {
    register,
    login,
    logout,
    authenticate,
    forgotPassword,
    resetPassword,
    changePassword,
    getProfile,
    updateProfile,
    toPublicUser,
    getUserRow,
  };
}

module.exports = { createAuthService, GENERIC_RESET_MESSAGE };
