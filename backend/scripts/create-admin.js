#!/usr/bin/env node
'use strict';

/**
 * Creates an administrator account. Public registration always creates regular users.
 *
 * Usage:
 *   ADMIN_PASSWORD='...' npm run create-admin -- --email admin@example.org --name "Site Admin"
 *   ADMIN_PASSWORD='...' npm run create-admin -- --email existing@example.org --promote
 *
 * The password is read from ADMIN_PASSWORD so it does not appear in shell history or the process list.
 */

const { loadConfig } = require('../src/config');
const { openDatabase, nowIso } = require('../src/db/database');
const { hashPassword } = require('../src/utils/crypto');
const { Validator } = require('../src/utils/validation');
const { AppError } = require('../src/utils/errors');

function parseArgs(argv) {
  const args = { email: '', name: '', promote: false };
  for (let i = 0; i < argv.length; i += 1) {
    const arg = argv[i];
    if (arg === '--email') args.email = argv[(i += 1)] || '';
    else if (arg === '--name') args.name = argv[(i += 1)] || '';
    else if (arg === '--promote') args.promote = true;
    else throw new Error(`Unknown argument: ${arg}`);
  }
  return args;
}

function main() {
  const args = parseArgs(process.argv.slice(2));
  const config = loadConfig();
  const values = new Validator({ email: args.email, name: args.name, password: process.env.ADMIN_PASSWORD })
    .email('email')
    .string('name', { min: 2, max: 100, label: 'Name' })
    .password('password')
    .finish();

  const db = openDatabase(config.databasePath);
  try {
    const existing = db.prepare('SELECT id, role FROM users WHERE email = ?').get(values.email);
    if (existing) {
      if (existing.role === 'admin') {
        process.stdout.write(`${values.email} is already an administrator\n`);
        return;
      }
      if (!args.promote) {
        throw new Error(`${values.email} already exists as a user. Re-run with --promote to make it an administrator.`);
      }
      db.prepare("UPDATE users SET role = 'admin', updated_at = ? WHERE id = ?").run(nowIso(), existing.id);
      process.stdout.write(`Promoted ${values.email} to administrator\n`);
      return;
    }
    const now = nowIso();
    db.prepare(
      `INSERT INTO users (name, email, phone, password_hash, role, created_at, updated_at)
       VALUES (?, ?, NULL, ?, 'admin', ?, ?)`,
    ).run(values.name, values.email, hashPassword(values.password), now, now);
    process.stdout.write(`Created administrator ${values.email}\n`);
  } finally {
    db.close();
  }
}

try {
  main();
} catch (err) {
  if (err instanceof AppError && err.details) {
    for (const d of err.details) process.stderr.write(`${d.field}: ${d.message}\n`);
  } else {
    process.stderr.write(`${err.message}\n`);
  }
  process.exit(1);
}
