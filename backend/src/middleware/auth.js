'use strict';

const { errors } = require('../utils/errors');
const { hashToken } = require('../utils/crypto');

/** Reads "Authorization: Bearer <token>", resolves the user and attaches req.user, req.token and req.tokenHash. */
function createAuthenticate(authService) {
  return function authenticate(req, res, next) {
    try {
      const match = /^Bearer\s+(\S+)$/i.exec(req.get('authorization') || '');
      if (!match) throw errors.unauthorized();
      req.token = match[1];
      req.tokenHash = hashToken(match[1]);
      req.user = authService.authenticate(match[1]);
      next();
    } catch (err) {
      next(err);
    }
  };
}

function requireAdmin(req, res, next) {
  if (!req.user || req.user.role !== 'admin') {
    return next(errors.forbidden('Administrator access is required'));
  }
  return next();
}

module.exports = { createAuthenticate, requireAdmin };
