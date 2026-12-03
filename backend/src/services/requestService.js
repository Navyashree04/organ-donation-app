'use strict';

const { errors } = require('../utils/errors');
const { Validator } = require('../utils/validation');
const { nowIso } = require('../db/database');
const { ORGANS, BLOOD_GROUPS, REQUEST_STATUSES } = require('../db/schema');

const SELECT_REQUEST = `
  SELECT r.*,
         u.name AS requester_name, u.email AS requester_email, u.phone AS requester_phone,
         d.name AS doctor_name, d.specialization AS doctor_specialization, d.hospital AS doctor_hospital,
         d.phone AS doctor_phone, d.email AS doctor_email,
         dn.name AS donor_name, dn.age AS donor_age, dn.blood_group AS donor_blood_group,
         dn.organ AS donor_organ, dn.contact AS donor_contact
    FROM requests r
    JOIN users u ON u.id = r.user_id
    LEFT JOIN doctors d ON d.id = r.doctor_id
    LEFT JOIN donors dn ON dn.id = r.donor_id`;

/**
 * Serialises a request row. Recipients see the assigned doctor and a limited donor profile.
 * Admins also see the requester and the donor's contact details.
 */
function toRequest(row, { admin = false } = {}) {
  const base = {
    id: row.id,
    organ: row.organ,
    bloodGroup: row.blood_group,
    hospital: row.hospital,
    notes: row.notes,
    status: row.status,
    meetingAt: row.meeting_at,
    meetingNote: row.meeting_note,
    createdAt: row.created_at,
    updatedAt: row.updated_at,
    doctor: row.doctor_id
      ? {
          id: row.doctor_id,
          name: row.doctor_name,
          specialization: row.doctor_specialization,
          hospital: row.doctor_hospital,
          phone: row.doctor_phone,
          email: row.doctor_email,
        }
      : null,
    donor: row.donor_id
      ? {
          id: row.donor_id,
          name: row.donor_name,
          bloodGroup: row.donor_blood_group,
          organ: row.donor_organ,
          ...(admin ? { age: row.donor_age, contact: row.donor_contact } : {}),
        }
      : null,
  };
  if (admin) {
    base.requester = {
      id: row.user_id,
      name: row.requester_name,
      email: row.requester_email,
      phone: row.requester_phone,
    };
  }
  return base;
}

function createRequestService({ db, notificationService, doctorService, donorService }) {
  function getRow(id) {
    const row = db.prepare(`${SELECT_REQUEST} WHERE r.id = ?`).get(id);
    if (!row) throw errors.notFound('Request');
    return row;
  }

  function getOwned(userId, id) {
    const row = db.prepare(`${SELECT_REQUEST} WHERE r.id = ? AND r.user_id = ?`).get(id, userId);
    // Returns 404 rather than 403 so one user cannot learn whether another user's request exists.
    if (!row) throw errors.notFound('Request');
    return row;
  }

  // ----- Recipient (user) operations -----

  function create(userId, input) {
    const data = new Validator(input)
      .oneOf('organ', ORGANS, { label: 'Organ' })
      .oneOf('bloodGroup', BLOOD_GROUPS, { label: 'Blood group' })
      .string('hospital', { required: false, nullable: true, max: 150, label: 'Hospital' })
      .string('notes', { required: false, nullable: true, max: 1000, label: 'Notes' })
      .finish();

    const now = nowIso();
    const result = db
      .prepare(
        `INSERT INTO requests (user_id, organ, blood_group, hospital, notes, status, created_at, updated_at)
         VALUES (?, ?, ?, ?, ?, 'pending', ?, ?)`,
      )
      .run(userId, data.organ, data.bloodGroup, data.hospital ?? null, data.notes ?? null, now, now);
    return toRequest(getRow(Number(result.lastInsertRowid)));
  }

  function listOwn(userId) {
    return db
      .prepare(`${SELECT_REQUEST} WHERE r.user_id = ? ORDER BY r.id DESC`)
      .all(userId)
      .map((row) => toRequest(row));
  }

  function getOwnRequest(userId, id) {
    return toRequest(getOwned(userId, id));
  }

  /**
   * Recipients may edit details only while the request is pending.
   * They may cancel a pending or assigned request. Completed and cancelled requests are locked.
   */
  function updateOwn(userId, id, input) {
    const current = getOwned(userId, id);
    const data = new Validator(input)
      .oneOf('organ', ORGANS, { required: false, label: 'Organ' })
      .oneOf('bloodGroup', BLOOD_GROUPS, { required: false, label: 'Blood group' })
      .string('hospital', { required: false, nullable: true, max: 150, label: 'Hospital' })
      .string('notes', { required: false, nullable: true, max: 1000, label: 'Notes' })
      .oneOf('status', ['cancelled'], { required: false, label: 'Status' })
      .finish();

    const editing = ['organ', 'bloodGroup', 'hospital', 'notes'].some((k) => data[k] !== undefined);
    if (data.status === undefined && !editing) {
      return toRequest(current);
    }
    if (editing && current.status !== 'pending') {
      throw errors.conflict('REQUEST_LOCKED', 'Request details can only be changed while it is pending');
    }
    if (data.status === 'cancelled' && (current.status === 'completed' || current.status === 'cancelled')) {
      throw errors.conflict('REQUEST_LOCKED', `A ${current.status} request cannot be cancelled`);
    }

    const merged = {
      organ: data.organ ?? current.organ,
      blood_group: data.bloodGroup ?? current.blood_group,
      hospital: data.hospital !== undefined ? data.hospital : current.hospital,
      notes: data.notes !== undefined ? data.notes : current.notes,
      status: data.status ?? current.status,
    };
    db.prepare(
      `UPDATE requests SET organ = ?, blood_group = ?, hospital = ?, notes = ?, status = ?, updated_at = ?
        WHERE id = ?`,
    ).run(merged.organ, merged.blood_group, merged.hospital, merged.notes, merged.status, nowIso(), id);
    return toRequest(getRow(id));
  }

  // ----- Admin operations -----

  function listAll({ status } = {}) {
    if (status !== undefined && !REQUEST_STATUSES.includes(status)) {
      throw errors.badRequest('VALIDATION_ERROR', `status must be one of: ${REQUEST_STATUSES.join(', ')}`);
    }
    const rows = status
      ? db.prepare(`${SELECT_REQUEST} WHERE r.status = ? ORDER BY r.id DESC`).all(status)
      : db.prepare(`${SELECT_REQUEST} ORDER BY r.id DESC`).all();
    return rows.map((row) => toRequest(row, { admin: true }));
  }

  function getAdmin(id) {
    return toRequest(getRow(id), { admin: true });
  }

  /**
   * Assigns or clears the doctor, donor and meeting details. Each change notifies the requester.
   * A request becomes 'assigned' when a doctor or donor is present, and returns to 'pending' when both are cleared.
   */
  function assign(id, input) {
    const current = getRow(id);
    const data = new Validator(input)
      .integer('doctorId', { required: false, label: 'Doctor ID' })
      .integer('donorId', { required: false, label: 'Donor ID' })
      .dateTime('meetingAt', { label: 'Meeting time' })
      .string('meetingNote', { required: false, nullable: true, max: 1000, label: 'Meeting note' })
      .finish();

    if (Object.keys(data).length === 0) {
      throw errors.badRequest('NOTHING_TO_ASSIGN', 'Provide doctorId, donorId, meetingAt or meetingNote');
    }
    if (data.doctorId) doctorService.getRow(data.doctorId);
    if (data.donorId) donorService.getRow(data.donorId);

    const doctorId = data.doctorId !== undefined ? data.doctorId : current.doctor_id;
    const donorId = data.donorId !== undefined ? data.donorId : current.donor_id;
    const meetingAt = data.meetingAt !== undefined ? data.meetingAt : current.meeting_at;
    const meetingNote = data.meetingNote !== undefined ? data.meetingNote : current.meeting_note;
    let status = current.status;
    if (status === 'pending' || status === 'assigned') {
      status = doctorId || donorId ? 'assigned' : 'pending';
    }

    db.prepare(
      `UPDATE requests SET doctor_id = ?, donor_id = ?, meeting_at = ?, meeting_note = ?, status = ?, updated_at = ?
        WHERE id = ?`,
    ).run(doctorId ?? null, donorId ?? null, meetingAt ?? null, meetingNote ?? null, status, nowIso(), id);

    const requester = current.user_id;
    if (data.doctorId !== undefined && data.doctorId !== current.doctor_id && data.doctorId) {
      const doctor = doctorService.getRow(data.doctorId);
      notificationService.notify(requester, {
        type: 'doctor_assigned',
        title: 'Doctor assigned to your request',
        body: `Dr. ${doctor.name} (${doctor.specialization}) has been assigned to request #${id}.`,
      });
    }
    if (data.donorId !== undefined && data.donorId !== current.donor_id && data.donorId) {
      const donor = donorService.getRow(data.donorId);
      notificationService.notify(requester, {
        type: 'donor_assigned',
        title: 'Donor assigned to your request',
        body: `A donor profile (${donor.name}) has been assigned to request #${id}.`,
      });
    }
    const meetingChanged = meetingAt !== current.meeting_at || meetingNote !== current.meeting_note;
    if (meetingChanged && (data.meetingAt !== undefined || data.meetingNote !== undefined)) {
      notificationService.notify(requester, {
        type: 'meeting_updated',
        title: 'Meeting details updated',
        body: `The meeting details for request #${id} have been updated.`,
      });
    }
    return toRequest(getRow(id), { admin: true });
  }

  function setStatus(id, input) {
    const current = getRow(id);
    const data = new Validator(input).oneOf('status', REQUEST_STATUSES, { label: 'Status' }).finish();
    db.prepare('UPDATE requests SET status = ?, updated_at = ? WHERE id = ?').run(data.status, nowIso(), id);
    if (data.status !== current.status) {
      notificationService.notify(current.user_id, {
        type: 'request_status',
        title: 'Request status updated',
        body: `Your request #${id} is now ${data.status}.`,
      });
    }
    return toRequest(getRow(id), { admin: true });
  }

  return {
    create,
    listOwn,
    getOwnRequest,
    updateOwn,
    listAll,
    getAdmin,
    assign,
    setStatus,
    getRow,
  };
}

module.exports = { createRequestService, toRequest };
