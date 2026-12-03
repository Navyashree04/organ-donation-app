'use strict';

const LEVELS = { debug: 10, info: 20, warn: 30, error: 40, silent: 100 };

/**
 * Minimal structured logger that writes one JSON object per line.
 * Callers must never pass passwords, tokens or OTP codes as metadata.
 */
function createLogger(level = 'info', sink = process.stdout) {
  const threshold = LEVELS[level] ?? LEVELS.info;

  function write(lvl, msg, meta) {
    if (LEVELS[lvl] < threshold) return;
    const line = JSON.stringify({ time: new Date().toISOString(), level: lvl, msg, ...meta });
    (lvl === 'error' ? process.stderr : sink).write(`${line}\n`);
  }

  return {
    debug: (msg, meta = {}) => write('debug', msg, meta),
    info: (msg, meta = {}) => write('info', msg, meta),
    warn: (msg, meta = {}) => write('warn', msg, meta),
    error: (msg, meta = {}) => write('error', msg, meta),
  };
}

module.exports = { createLogger };
