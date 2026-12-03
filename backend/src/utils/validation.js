'use strict';

const { AppError } = require('./errors');

const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const PHONE_RE = /^\+?[0-9][0-9 -]{5,19}$/;
const DATE_RE = /^\d{4}-\d{2}-\d{2}$/;
const PASSWORD_MIN = 8;
const PASSWORD_MAX = 128;

/**
 * Collects field errors for one request body and throws a single 400 at the end.
 * A field that is absent from the body is skipped, so the same rules serve create and partial update.
 * A field that is present but null or blank is cleared when the field is optional and nullable.
 */
class Validator {
  constructor(input) {
    this.errors = [];
    this.values = {};
    if (input === null || typeof input !== 'object' || Array.isArray(input)) {
      this.input = {};
      this.errors.push({ field: 'body', message: 'Request body must be a JSON object' });
    } else {
      this.input = input;
    }
  }

  fail(field, message) {
    this.errors.push({ field, message });
    return this;
  }

  /**
   * @param {string} field
   * @param {object} [opts]
   * @param {boolean} [opts.required=true]
   * @param {boolean} [opts.nullable=true] whether a blank value clears an optional field
   * @param {number} [opts.min=1]
   * @param {number} [opts.max=255]
   * @param {string} [opts.label]
   */
  string(field, { required = true, nullable = true, min = 1, max = 255, label = field } = {}) {
    const raw = this.input[field];
    if (raw === undefined) {
      if (required) this.fail(field, `${label} is required`);
      return this;
    }
    if (raw === null || raw === '') {
      if (required) return this.fail(field, `${label} is required`);
      if (nullable) this.values[field] = null;
      else this.fail(field, `${label} must not be empty`);
      return this;
    }
    if (typeof raw !== 'string') return this.fail(field, `${label} must be text`);
    const value = raw.trim();
    if (value.length < min) return this.fail(field, `${label} must be at least ${min} characters`);
    if (value.length > max) return this.fail(field, `${label} must be at most ${max} characters`);
    this.values[field] = value;
    return this;
  }

  email(field, { required = true } = {}) {
    const raw = this.input[field];
    if (raw === undefined || raw === null || raw === '') {
      if (required) this.fail(field, 'Email is required');
      else if (raw === null) this.values[field] = null;
      return this;
    }
    if (typeof raw !== 'string') return this.fail(field, 'Email must be text');
    const value = raw.trim().toLowerCase();
    if (value.length > 254 || !EMAIL_RE.test(value)) return this.fail(field, 'Email is not valid');
    this.values[field] = value;
    return this;
  }

  phone(field, { required = false } = {}) {
    const raw = this.input[field];
    if (raw === undefined) {
      if (required) this.fail(field, 'Phone number is required');
      return this;
    }
    if (raw === null || raw === '') {
      this.values[field] = null;
      return this;
    }
    if (typeof raw !== 'string') return this.fail(field, 'Phone number must be text');
    const value = raw.trim();
    if (!PHONE_RE.test(value)) return this.fail(field, 'Phone number is not valid');
    this.values[field] = value;
    return this;
  }

  password(field, label = 'Password') {
    const raw = this.input[field];
    if (raw === undefined || raw === null || raw === '') return this.fail(field, `${label} is required`);
    if (typeof raw !== 'string') return this.fail(field, `${label} must be text`);
    if (raw.length < PASSWORD_MIN || raw.length > PASSWORD_MAX) {
      return this.fail(field, `${label} must be ${PASSWORD_MIN}-${PASSWORD_MAX} characters`);
    }
    if (!/[A-Za-z]/.test(raw) || !/[0-9]/.test(raw)) {
      return this.fail(field, `${label} must contain at least one letter and one number`);
    }
    this.values[field] = raw;
    return this;
  }

  pattern(field, re, message, { required = true } = {}) {
    const raw = this.input[field];
    if (raw === undefined || raw === null || raw === '') {
      if (required) this.fail(field, `${field} is required`);
      return this;
    }
    if (typeof raw !== 'string' || !re.test(raw)) return this.fail(field, message);
    this.values[field] = raw;
    return this;
  }

  integer(field, { required = true, min = 1, max = Number.MAX_SAFE_INTEGER, label = field } = {}) {
    const raw = this.input[field];
    if (raw === undefined || raw === null) {
      if (required) this.fail(field, `${label} is required`);
      else if (raw === null) this.values[field] = null;
      return this;
    }
    if (!Number.isInteger(raw)) return this.fail(field, `${label} must be a whole number`);
    if (raw < min || raw > max) return this.fail(field, `${label} must be between ${min} and ${max}`);
    this.values[field] = raw;
    return this;
  }

  oneOf(field, allowed, { required = true, label = field } = {}) {
    const raw = this.input[field];
    if (raw === undefined || raw === null || raw === '') {
      if (required) this.fail(field, `${label} is required`);
      else if (raw === null) this.values[field] = null;
      return this;
    }
    if (!allowed.includes(raw)) return this.fail(field, `${label} must be one of: ${allowed.join(', ')}`);
    this.values[field] = raw;
    return this;
  }

  /** Accepts YYYY-MM-DD and checks that the calendar date exists. */
  date(field, { required = true, label = field } = {}) {
    const raw = this.input[field];
    if (raw === undefined || raw === null || raw === '') {
      if (required) this.fail(field, `${label} is required`);
      else if (raw === null) this.values[field] = null;
      return this;
    }
    if (typeof raw !== 'string' || !DATE_RE.test(raw)) return this.fail(field, `${label} must be a date in YYYY-MM-DD format`);
    const parsed = new Date(`${raw}T00:00:00Z`);
    if (Number.isNaN(parsed.getTime()) || parsed.toISOString().slice(0, 10) !== raw) {
      return this.fail(field, `${label} is not a real calendar date`);
    }
    this.values[field] = raw;
    return this;
  }

  /** Accepts an ISO 8601 date-time and stores it normalised to UTC. */
  dateTime(field, { required = false, label = field } = {}) {
    const raw = this.input[field];
    if (raw === undefined) {
      if (required) this.fail(field, `${label} is required`);
      return this;
    }
    if (raw === null || raw === '') {
      this.values[field] = null;
      return this;
    }
    const parsed = typeof raw === 'string' ? new Date(raw) : null;
    if (!parsed || Number.isNaN(parsed.getTime())) return this.fail(field, `${label} must be a valid ISO 8601 date-time`);
    this.values[field] = parsed.toISOString();
    return this;
  }

  /** Returns the cleaned values, or throws a 400 listing every field error. */
  finish() {
    if (this.errors.length > 0) {
      throw new AppError(400, 'VALIDATION_ERROR', 'Request validation failed', this.errors);
    }
    return this.values;
  }
}

module.exports = { Validator, EMAIL_RE, PASSWORD_MIN, PASSWORD_MAX };
