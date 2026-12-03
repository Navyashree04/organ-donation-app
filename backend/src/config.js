'use strict';

const path = require('node:path');
const crypto = require('node:crypto');

const MIN_SECRET_LENGTH = 32;
const MAIL_TRANSPORTS = ['smtp', 'log', 'none'];

function readInt(value, fallback, name) {
  if (value === undefined || value === '') return fallback;
  const parsed = Number.parseInt(value, 10);
  if (!Number.isFinite(parsed)) {
    throw new Error(`${name} must be an integer, got "${value}"`);
  }
  return parsed;
}

/**
 * Reads configuration from environment variables and validates it.
 * Secrets are never given defaults in production.
 */
function loadConfig(env = process.env) {
  const nodeEnv = env.NODE_ENV || 'development';
  const config = {
    nodeEnv,
    isProduction: nodeEnv === 'production',
    port: readInt(env.PORT, 3000, 'PORT'),
    databasePath: env.DATABASE_PATH || path.resolve(process.cwd(), 'data', 'organ-donation.db'),
    appSecret: env.APP_SECRET || '',
    sessionTtlHours: readInt(env.SESSION_TTL_HOURS, 168, 'SESSION_TTL_HOURS'),
    otpTtlMinutes: readInt(env.OTP_TTL_MINUTES, 10, 'OTP_TTL_MINUTES'),
    otpMaxAttempts: readInt(env.OTP_MAX_ATTEMPTS, 5, 'OTP_MAX_ATTEMPTS'),
    otpResendSeconds: readInt(env.OTP_RESEND_SECONDS, 60, 'OTP_RESEND_SECONDS'),
    adminEmail: (env.ADMIN_EMAIL || '').trim().toLowerCase(),
    logLevel: env.LOG_LEVEL || 'info',
    mail: {
      transport: env.MAIL_TRANSPORT || 'log',
      from: env.MAIL_FROM || 'Organ Donation <no-reply@localhost>',
      host: env.SMTP_HOST || '',
      port: readInt(env.SMTP_PORT, 587, 'SMTP_PORT'),
      secure: env.SMTP_SECURE === 'true',
      user: env.SMTP_USER || '',
      pass: env.SMTP_PASS || '',
    },
  };
  return validateConfig(config);
}

function validateConfig(config) {
  const { mail } = config;
  if (!MAIL_TRANSPORTS.includes(mail.transport)) {
    throw new Error(`MAIL_TRANSPORT must be one of: ${MAIL_TRANSPORTS.join(', ')}`);
  }
  if (config.port < 0 || config.port > 65535) {
    throw new Error('PORT must be between 0 and 65535');
  }
  if (config.adminEmail && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(config.adminEmail)) {
    throw new Error('ADMIN_EMAIL is not a valid email address');
  }
  if (config.isProduction) {
    if (config.appSecret.length < MIN_SECRET_LENGTH) {
      throw new Error(`APP_SECRET must be at least ${MIN_SECRET_LENGTH} characters in production`);
    }
    if (mail.transport !== 'smtp') {
      throw new Error('MAIL_TRANSPORT must be "smtp" in production (log mode would print OTP codes)');
    }
    if (!mail.host) {
      throw new Error('SMTP_HOST is required when MAIL_TRANSPORT=smtp');
    }
  }
  if (!config.appSecret) {
    // Development and test only: an ephemeral secret. OTPs issued before a restart stop working.
    config.appSecret = crypto.randomBytes(32).toString('hex');
    config.ephemeralSecret = true;
  } else {
    config.ephemeralSecret = false;
  }
  return config;
}

module.exports = { loadConfig, validateConfig, MIN_SECRET_LENGTH };
