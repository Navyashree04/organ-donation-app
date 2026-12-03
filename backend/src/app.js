'use strict';

const express = require('express');
const { loadConfig } = require('./config');
const { openDatabase } = require('./db/database');
const { createLogger } = require('./utils/logger');
const { createMailer } = require('./services/mailer');
const { createServices } = require('./services');
const { createAuthenticate } = require('./middleware/auth');
const { notFoundHandler, createErrorHandler } = require('./middleware/errorHandler');
const { buildAuthRouter } = require('./routes/auth.routes');
const { buildUserRouter } = require('./routes/user.routes');
const { buildAdminRouter } = require('./routes/admin.routes');

/**
 * Builds the Express application. Dependencies can be injected (tests pass an in-memory database and a
 * capturing mailer); otherwise they are created from environment configuration.
 */
function createApp(options = {}) {
  const config = options.config || loadConfig();
  const logger = options.logger || createLogger(config.logLevel);
  const db = options.db || openDatabase(config.databasePath);
  const mailer = createMailer(config.mail, logger, options.mailer);
  const services = createServices({ db, config, logger, mailer });
  const authenticate = createAuthenticate(services.authService);

  const app = express();
  app.disable('x-powered-by');
  app.use((req, res, next) => {
    res.set('X-Content-Type-Options', 'nosniff');
    res.set('Cache-Control', 'no-store');
    next();
  });
  app.use(express.json({ limit: '100kb' }));

  app.get('/api/v1/health', (req, res) => res.json({ data: { status: 'ok' } }));

  app.use('/api/v1/auth', buildAuthRouter({ authService: services.authService, authenticate }));
  app.use('/api/v1', authenticate, buildUserRouter({ services }));
  app.use('/api/v1/admin', authenticate, buildAdminRouter({ services }));

  app.use(notFoundHandler);
  app.use(createErrorHandler(logger));

  return { app, db, config, logger, services };
}

module.exports = { createApp };
