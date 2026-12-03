'use strict';

const express = require('express');
const { asyncHandler } = require('./helpers');

/** Public authentication endpoints, plus logout and change-password which need a session. */
function buildAuthRouter({ authService, authenticate }) {
  const router = express.Router();

  router.post('/register', asyncHandler(async (req, res) => {
    res.status(201).json({ data: authService.register(req.body) });
  }));

  router.post('/login', asyncHandler(async (req, res) => {
    res.json({ data: authService.login(req.body) });
  }));

  router.post('/forgot-password', asyncHandler(async (req, res) => {
    res.status(202).json({ data: await authService.forgotPassword(req.body) });
  }));

  router.post('/reset-password', asyncHandler(async (req, res) => {
    res.json({ data: authService.resetPassword(req.body) });
  }));

  router.post('/logout', authenticate, asyncHandler(async (req, res) => {
    authService.logout(req.token);
    res.json({ data: { message: 'Logged out' } });
  }));

  router.post('/change-password', authenticate, asyncHandler(async (req, res) => {
    res.json({ data: authService.changePassword(req.user.id, req.tokenHash, req.body) });
  }));

  return router;
}

module.exports = { buildAuthRouter };
