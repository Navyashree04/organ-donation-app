'use strict';

function createAdminService({ db }) {
  /** Lists all accounts. Password hashes are never selected. */
  function listUsers() {
    return db
      .prepare('SELECT id, name, email, phone, role, created_at FROM users ORDER BY id ASC')
      .all()
      .map((row) => ({
        id: row.id,
        name: row.name,
        email: row.email,
        phone: row.phone,
        role: row.role,
        createdAt: row.created_at,
      }));
  }

  return { listUsers };
}

module.exports = { createAdminService };
