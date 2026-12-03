'use strict';

const { errors } = require('../utils/errors');
const { Validator, EMAIL_RE } = require('../utils/validation');
const { nowIso } = require('../db/database');

function toDoctor(row) {
  return {
    id: row.id,
    name: row.name,
    specialization: row.specialization,
    hospital: row.hospital,
    phone: row.phone,
    email: row.email,
    createdAt: row.created_at,
    updatedAt: row.updated_at,
  };
}

function validateDoctor(input, { partial }) {
  const v = new Validator(input);
  const required = !partial;
  v.string('name', { required, min: 2, max: 100, label: 'Name' });
  v.string('specialization', { required, min: 2, max: 100, label: 'Specialization' });
  v.string('hospital', { required: false, nullable: true, max: 150, label: 'Hospital' });
  v.phone('phone');
  if (input && typeof input === 'object' && input.email !== undefined && input.email !== null && input.email !== '') {
    if (typeof input.email !== 'string' || !EMAIL_RE.test(input.email.trim().toLowerCase())) {
      v.fail('email', 'Email is not valid');
    } else {
      v.values.email = input.email.trim().toLowerCase();
    }
  } else if (input && input.email === null) {
    v.values.email = null;
  }
  return v.finish();
}

function createDoctorService({ db }) {
  function getRow(id) {
    const row = db.prepare('SELECT * FROM doctors WHERE id = ?').get(id);
    if (!row) throw errors.notFound('Doctor');
    return row;
  }

  function list(query = '') {
    const term = `%${String(query).trim().toLowerCase()}%`;
    const rows = db
      .prepare(
        `SELECT * FROM doctors
          WHERE ? = '%%' OR LOWER(name) LIKE ? OR LOWER(specialization) LIKE ? OR LOWER(COALESCE(hospital, '')) LIKE ?
          ORDER BY name COLLATE NOCASE`,
      )
      .all(term, term, term, term);
    return rows.map(toDoctor);
  }

  function get(id) {
    return toDoctor(getRow(id));
  }

  function create(input) {
    const data = validateDoctor(input, { partial: false });
    const now = nowIso();
    const result = db
      .prepare(
        `INSERT INTO doctors (name, specialization, hospital, phone, email, created_at, updated_at)
         VALUES (?, ?, ?, ?, ?, ?, ?)`,
      )
      .run(data.name, data.specialization, data.hospital ?? null, data.phone ?? null, data.email ?? null, now, now);
    return get(Number(result.lastInsertRowid));
  }

  function update(id, input) {
    const current = getRow(id);
    const data = validateDoctor(input, { partial: true });
    const merged = {
      name: data.name ?? current.name,
      specialization: data.specialization ?? current.specialization,
      hospital: data.hospital !== undefined ? data.hospital : current.hospital,
      phone: data.phone !== undefined ? data.phone : current.phone,
      email: data.email !== undefined ? data.email : current.email,
    };
    db.prepare(
      `UPDATE doctors SET name = ?, specialization = ?, hospital = ?, phone = ?, email = ?, updated_at = ?
        WHERE id = ?`,
    ).run(merged.name, merged.specialization, merged.hospital, merged.phone, merged.email, nowIso(), id);
    return get(id);
  }

  function remove(id) {
    getRow(id);
    const open = db
      .prepare(`SELECT COUNT(*) AS n FROM requests WHERE doctor_id = ? AND status IN ('pending', 'assigned')`)
      .get(id).n;
    if (Number(open) > 0) {
      throw errors.conflict('DOCTOR_IN_USE', 'This doctor is assigned to open requests and cannot be deleted');
    }
    db.prepare('DELETE FROM doctors WHERE id = ?').run(id);
    return { message: 'Doctor deleted' };
  }

  return { list, get, create, update, remove, getRow };
}

module.exports = { createDoctorService, toDoctor };
