'use strict';

const { errors } = require('../utils/errors');
const { Validator } = require('../utils/validation');
const { nowIso } = require('../db/database');

function toMessage(row) {
  return {
    id: row.id,
    senderId: row.sender_id,
    senderName: row.sender_name,
    senderRole: row.sender_role,
    body: row.body,
    createdAt: row.created_at,
  };
}

function preview(text) {
  return text.length > 80 ? `${text.slice(0, 77)}...` : text;
}

/**
 * One conversation thread per user with the admin.
 * Users see only their own thread. Admins can see any user's thread.
 */
function createChatService({ db, notificationService }) {
  const SELECT_MESSAGE = `
    SELECT m.id, m.sender_id, m.body, m.created_at, s.name AS sender_name, s.role AS sender_role
      FROM messages m JOIN users s ON s.id = m.sender_id`;

  function messagesFor(threadUserId) {
    return db
      .prepare(`${SELECT_MESSAGE} WHERE m.thread_user_id = ? ORDER BY m.id ASC LIMIT 500`)
      .all(threadUserId)
      .map(toMessage);
  }

  function insert(threadUserId, senderId, body) {
    const result = db
      .prepare('INSERT INTO messages (thread_user_id, sender_id, body, created_at) VALUES (?, ?, ?, ?)')
      .run(threadUserId, senderId, body, nowIso());
    return Number(result.lastInsertRowid);
  }

  function readBody(input) {
    return new Validator(input).string('body', { max: 2000, label: 'Message' }).finish().body;
  }

  function getUserOrNotFound(userId) {
    const row = db.prepare("SELECT id, name FROM users WHERE id = ? AND role = 'user'").get(userId);
    if (!row) throw errors.notFound('User');
    return row;
  }

  // ----- User side -----

  function getOwnThread(userId) {
    return messagesFor(userId);
  }

  function sendAsUser(user, input) {
    const body = readBody(input);
    const id = insert(user.id, user.id, body);
    const admins = db.prepare("SELECT id FROM users WHERE role = 'admin'").all();
    for (const admin of admins) {
      notificationService.notify(admin.id, {
        type: 'chat',
        title: `New message from ${user.name}`,
        body: preview(body),
      });
    }
    return { id };
  }

  // ----- Admin side -----

  function listThreads() {
    return db
      .prepare(
        `SELECT u.id AS user_id, u.name, u.email, m.body AS last_body, m.created_at AS last_at
           FROM users u
           JOIN messages m ON m.id = (SELECT MAX(id) FROM messages WHERE thread_user_id = u.id)
          WHERE u.role = 'user'
          ORDER BY m.id DESC`,
      )
      .all()
      .map((row) => ({
        userId: row.user_id,
        name: row.name,
        email: row.email,
        lastMessage: preview(row.last_body),
        lastMessageAt: row.last_at,
      }));
  }

  function getThreadForAdmin(userId) {
    getUserOrNotFound(userId);
    return messagesFor(userId);
  }

  function sendAsAdmin(admin, userId, input) {
    const target = getUserOrNotFound(userId);
    const body = readBody(input);
    const id = insert(target.id, admin.id, body);
    notificationService.notify(target.id, {
      type: 'chat',
      title: 'New message from admin',
      body: preview(body),
    });
    return { id };
  }

  return { getOwnThread, sendAsUser, listThreads, getThreadForAdmin, sendAsAdmin };
}

module.exports = { createChatService, toMessage };
