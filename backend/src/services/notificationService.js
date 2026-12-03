'use strict';

const { errors } = require('../utils/errors');
const { nowIso } = require('../db/database');

function toNotification(row) {
  return {
    id: row.id,
    type: row.type,
    title: row.title,
    body: row.body,
    read: row.is_read === 1,
    createdAt: row.created_at,
  };
}

function createNotificationService({ db }) {
  function notify(userId, { type, title, body }) {
    db.prepare(
      'INSERT INTO notifications (user_id, type, title, body, is_read, created_at) VALUES (?, ?, ?, ?, 0, ?)',
    ).run(userId, type, title, body, nowIso());
  }

  function list(userId, { unreadOnly = false } = {}) {
    const rows = db
      .prepare(
        `SELECT * FROM notifications WHERE user_id = ? ${unreadOnly ? 'AND is_read = 0' : ''}
          ORDER BY id DESC LIMIT 200`,
      )
      .all(userId);
    const unreadCount = db
      .prepare('SELECT COUNT(*) AS n FROM notifications WHERE user_id = ? AND is_read = 0')
      .get(userId).n;
    return { items: rows.map(toNotification), unreadCount: Number(unreadCount) };
  }

  function markRead(userId, id) {
    const result = db.prepare('UPDATE notifications SET is_read = 1 WHERE id = ? AND user_id = ?').run(id, userId);
    if (result.changes === 0) throw errors.notFound('Notification');
    return { message: 'Notification marked as read' };
  }

  function markAllRead(userId) {
    const result = db.prepare('UPDATE notifications SET is_read = 1 WHERE user_id = ? AND is_read = 0').run(userId);
    return { updated: Number(result.changes) };
  }

  return { notify, list, markRead, markAllRead };
}

module.exports = { createNotificationService, toNotification };
