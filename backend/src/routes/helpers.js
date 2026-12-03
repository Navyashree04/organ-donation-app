'use strict';

const { errors } = require('../utils/errors');

/** Parses a positive integer route parameter, or throws 400. */
function parseId(value, label = 'ID') {
  if (typeof value !== 'string' || !/^\d+$/.test(value) || Number(value) < 1) {
    throw errors.badRequest('INVALID_ID', `${label} must be a positive whole number`);
  }
  return Number(value);
}

/** Wraps an async handler so rejections reach the error middleware (Express 4 does not do this itself). */
function asyncHandler(fn) {
  return (req, res, next) => {
    Promise.resolve(fn(req, res, next)).catch(next);
  };
}

module.exports = { parseId, asyncHandler };
