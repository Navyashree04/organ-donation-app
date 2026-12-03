'use strict';

const { createApp } = require('./app');

function start() {
  const { app, db, config, logger } = createApp();
  const server = app.listen(config.port, () => {
    logger.info('Organ donation API listening', { port: config.port, env: config.nodeEnv });
    if (config.ephemeralSecret) {
      logger.warn('APP_SECRET is not set; using a temporary secret. Password-reset codes will not survive a restart.');
    }
  });

  function shutdown(signal) {
    logger.info('Shutting down', { signal });
    server.close(() => {
      db.close();
      process.exit(0);
    });
    setTimeout(() => process.exit(1), 10_000).unref();
  }
  process.on('SIGINT', () => shutdown('SIGINT'));
  process.on('SIGTERM', () => shutdown('SIGTERM'));
  return server;
}

if (require.main === module) {
  try {
    start();
  } catch (err) {
    process.stderr.write(`Configuration error: ${err.message}\n`);
    process.exit(1);
  }
}

module.exports = { start };
