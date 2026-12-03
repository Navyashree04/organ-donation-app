'use strict';

const { Validator } = require('../utils/validation');
const { nowIso } = require('../db/database');

/**
 * Stores a "contact us" message and emails it to the admin when ADMIN_EMAIL and mail delivery are configured.
 * The message is kept even when the email cannot be sent. email_status records the outcome.
 */
function createContactService({ db, config, mailer, logger }) {
  async function submit(user, input) {
    const data = new Validator(input)
      .string('subject', { max: 150, label: 'Subject' })
      .string('message', { max: 2000, label: 'Message' })
      .finish();

    const result = db
      .prepare(
        `INSERT INTO contact_messages (user_id, subject, message, email_status, created_at)
         VALUES (?, ?, ?, 'pending', ?)`,
      )
      .run(user.id, data.subject, data.message, nowIso());
    const id = Number(result.lastInsertRowid);

    let emailStatus = 'skipped';
    if (config.adminEmail) {
      try {
        emailStatus = await mailer.send({
          to: config.adminEmail,
          subject: `Contact request: ${data.subject}`,
          text: `From: ${user.name} <${user.email}>\n\n${data.message}`,
        });
      } catch (err) {
        emailStatus = 'failed';
        logger.error('Failed to email contact message', { contactId: id, reason: err.message });
      }
    }
    db.prepare('UPDATE contact_messages SET email_status = ? WHERE id = ?').run(emailStatus, id);
    return { id, emailStatus };
  }

  function listAll() {
    return db
      .prepare(
        `SELECT c.id, c.subject, c.message, c.email_status, c.created_at, u.id AS user_id, u.name, u.email
           FROM contact_messages c JOIN users u ON u.id = c.user_id
          ORDER BY c.id DESC`,
      )
      .all()
      .map((row) => ({
        id: row.id,
        subject: row.subject,
        message: row.message,
        emailStatus: row.email_status,
        createdAt: row.created_at,
        from: { userId: row.user_id, name: row.name, email: row.email },
      }));
  }

  return { submit, listAll };
}

module.exports = { createContactService };
