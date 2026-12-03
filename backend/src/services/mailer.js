'use strict';

const nodemailer = require('nodemailer');

/**
 * Returns an object with `send({ to, subject, text })` that resolves to 'sent' or 'skipped'.
 * It throws if delivery fails. Transport is chosen by config.mail.transport:
 *   smtp - deliver through an SMTP server
 *   log  - development only: write the message to the log instead (contains OTP codes)
 *   none - do nothing
 */
function createMailer(mailConfig, logger, transportOverride) {
  if (transportOverride) return transportOverride;

  if (mailConfig.transport === 'smtp') {
    const transporter = nodemailer.createTransport({
      host: mailConfig.host,
      port: mailConfig.port,
      secure: mailConfig.secure,
      auth: mailConfig.user ? { user: mailConfig.user, pass: mailConfig.pass } : undefined,
    });
    return {
      async send({ to, subject, text }) {
        await transporter.sendMail({ from: mailConfig.from, to, subject, text });
        return 'sent';
      },
    };
  }

  if (mailConfig.transport === 'log') {
    return {
      async send({ to, subject, text }) {
        logger.warn('DEV MAIL (not delivered)', { to, subject, text });
        return 'sent';
      },
    };
  }

  return {
    async send() {
      return 'skipped';
    },
  };
}

module.exports = { createMailer };
