'use strict';

const { errors } = require('../utils/errors');
const { Validator } = require('../utils/validation');
const { nowIso } = require('../db/database');
const { ORGANS, BLOOD_GROUPS, DONATION_STATUSES } = require('../db/schema');

function toDonor(row) {
  return {
    id: row.id,
    name: row.name,
    age: row.age,
    bloodGroup: row.blood_group,
    organ: row.organ,
    contact: row.contact,
    notes: row.notes,
    createdAt: row.created_at,
    updatedAt: row.updated_at,
  };
}

function toDonation(row) {
  return {
    id: row.id,
    donorId: row.donor_id,
    donorName: row.donor_name,
    organ: row.organ,
    donatedOn: row.donated_on,
    status: row.status,
    notes: row.notes,
    createdAt: row.created_at,
    updatedAt: row.updated_at,
  };
}

function createDonorService({ db }) {
  const SELECT_DONATION = `
    SELECT dn.*, d.name AS donor_name, d.owner_id AS owner_id
      FROM donations dn JOIN donors d ON d.id = dn.donor_id`;

  // ----- Donor profiles -----

  function getRow(id) {
    const row = db.prepare('SELECT * FROM donors WHERE id = ?').get(id);
    if (!row) throw errors.notFound('Donor');
    return row;
  }

  function getOwnedRow(ownerId, id) {
    const row = db.prepare('SELECT * FROM donors WHERE id = ? AND owner_id = ?').get(id, ownerId);
    if (!row) throw errors.notFound('Donor');
    return row;
  }

  function validateDonor(input, { partial }) {
    const required = !partial;
    return new Validator(input)
      .string('name', { required, min: 2, max: 100, label: 'Name' })
      .integer('age', { required: false, min: 1, max: 120, label: 'Age' })
      .oneOf('bloodGroup', BLOOD_GROUPS, { required, label: 'Blood group' })
      .oneOf('organ', ORGANS, { required, label: 'Organ' })
      .string('contact', { required: false, nullable: true, max: 100, label: 'Contact' })
      .string('notes', { required: false, nullable: true, max: 1000, label: 'Notes' })
      .finish();
  }

  function listOwnDonors(ownerId) {
    return db.prepare('SELECT * FROM donors WHERE owner_id = ? ORDER BY name COLLATE NOCASE').all(ownerId).map(toDonor);
  }

  /** Admin view: every donor profile, so an administrator can assign one to a request. */
  function listAllDonors() {
    return db.prepare('SELECT * FROM donors ORDER BY name COLLATE NOCASE').all().map(toDonor);
  }

  function createDonor(ownerId, input) {
    const data = validateDonor(input, { partial: false });
    const now = nowIso();
    const result = db
      .prepare(
        `INSERT INTO donors (owner_id, name, age, blood_group, organ, contact, notes, created_at, updated_at)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)`,
      )
      .run(
        ownerId,
        data.name,
        data.age ?? null,
        data.bloodGroup,
        data.organ,
        data.contact ?? null,
        data.notes ?? null,
        now,
        now,
      );
    return toDonor(getRow(Number(result.lastInsertRowid)));
  }

  function updateDonor(ownerId, id, input) {
    const current = getOwnedRow(ownerId, id);
    const data = validateDonor(input, { partial: true });
    const merged = {
      name: data.name ?? current.name,
      age: data.age !== undefined ? data.age : current.age,
      blood_group: data.bloodGroup ?? current.blood_group,
      organ: data.organ ?? current.organ,
      contact: data.contact !== undefined ? data.contact : current.contact,
      notes: data.notes !== undefined ? data.notes : current.notes,
    };
    db.prepare(
      `UPDATE donors SET name = ?, age = ?, blood_group = ?, organ = ?, contact = ?, notes = ?, updated_at = ?
        WHERE id = ?`,
    ).run(merged.name, merged.age, merged.blood_group, merged.organ, merged.contact, merged.notes, nowIso(), id);
    return toDonor(getRow(id));
  }

  function removeDonor(ownerId, id) {
    getOwnedRow(ownerId, id);
    const donations = db.prepare('SELECT COUNT(*) AS n FROM donations WHERE donor_id = ?').get(id).n;
    if (Number(donations) > 0) {
      throw errors.conflict('DONOR_HAS_DONATIONS', 'Delete this donor\'s donation records before deleting the donor');
    }
    const open = db
      .prepare(`SELECT COUNT(*) AS n FROM requests WHERE donor_id = ? AND status IN ('pending', 'assigned')`)
      .get(id).n;
    if (Number(open) > 0) {
      throw errors.conflict('DONOR_IN_USE', 'This donor is assigned to open requests and cannot be deleted');
    }
    db.prepare('DELETE FROM donors WHERE id = ?').run(id);
    return { message: 'Donor deleted' };
  }

  // ----- Donation records -----

  function listOwnDonations(ownerId, { donorId } = {}) {
    const rows = donorId
      ? db
          .prepare(`${SELECT_DONATION} WHERE d.owner_id = ? AND dn.donor_id = ? ORDER BY dn.donated_on DESC, dn.id DESC`)
          .all(ownerId, donorId)
      : db
          .prepare(`${SELECT_DONATION} WHERE d.owner_id = ? ORDER BY dn.donated_on DESC, dn.id DESC`)
          .all(ownerId);
    return rows.map(toDonation);
  }

  function getOwnedDonationRow(ownerId, id) {
    const row = db.prepare(`${SELECT_DONATION} WHERE dn.id = ? AND d.owner_id = ?`).get(id, ownerId);
    if (!row) throw errors.notFound('Donation');
    return row;
  }

  function createDonation(ownerId, input) {
    const data = new Validator(input)
      .integer('donorId', { label: 'Donor ID' })
      .oneOf('organ', ORGANS, { label: 'Organ' })
      .date('donatedOn', { label: 'Donation date' })
      .oneOf('status', DONATION_STATUSES, { required: false, label: 'Status' })
      .string('notes', { required: false, nullable: true, max: 1000, label: 'Notes' })
      .finish();

    getOwnedRow(ownerId, data.donorId);
    const now = nowIso();
    const result = db
      .prepare(
        `INSERT INTO donations (donor_id, organ, donated_on, status, notes, created_at, updated_at)
         VALUES (?, ?, ?, ?, ?, ?, ?)`,
      )
      .run(data.donorId, data.organ, data.donatedOn, data.status ?? 'planned', data.notes ?? null, now, now);
    return toDonation(getOwnedDonationRow(ownerId, Number(result.lastInsertRowid)));
  }

  function updateDonation(ownerId, id, input) {
    const current = getOwnedDonationRow(ownerId, id);
    const data = new Validator(input)
      .oneOf('organ', ORGANS, { required: false, label: 'Organ' })
      .date('donatedOn', { required: false, label: 'Donation date' })
      .oneOf('status', DONATION_STATUSES, { required: false, label: 'Status' })
      .string('notes', { required: false, nullable: true, max: 1000, label: 'Notes' })
      .finish();
    const merged = {
      organ: data.organ ?? current.organ,
      donated_on: data.donatedOn ?? current.donated_on,
      status: data.status ?? current.status,
      notes: data.notes !== undefined ? data.notes : current.notes,
    };
    db.prepare('UPDATE donations SET organ = ?, donated_on = ?, status = ?, notes = ?, updated_at = ? WHERE id = ?').run(
      merged.organ,
      merged.donated_on,
      merged.status,
      merged.notes,
      nowIso(),
      id,
    );
    return toDonation(getOwnedDonationRow(ownerId, id));
  }

  function removeDonation(ownerId, id) {
    getOwnedDonationRow(ownerId, id);
    db.prepare('DELETE FROM donations WHERE id = ?').run(id);
    return { message: 'Donation deleted' };
  }

  // ----- Admin view -----

  function listAllDonations() {
    return db
      .prepare(`${SELECT_DONATION} ORDER BY dn.donated_on DESC, dn.id DESC`)
      .all()
      .map(toDonation);
  }

  return {
    getRow,
    listOwnDonors,
    listAllDonors,
    createDonor,
    updateDonor,
    removeDonor,
    listOwnDonations,
    createDonation,
    updateDonation,
    removeDonation,
    listAllDonations,
  };
}

module.exports = { createDonorService, toDonor, toDonation };
