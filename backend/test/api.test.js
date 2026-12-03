'use strict';

const { describe, test, before, after } = require('node:test');
const assert = require('node:assert/strict');
const { startTestServer, createUser, createAdmin, uniqueEmail } = require('./helpers');

const DOCTOR = { name: 'Dr. Meera Iyer', specialization: 'Nephrology', hospital: 'City Hospital', phone: '+91 80 5555 0101' };

describe('role-based access control', () => {
  let ctx;
  before(async () => {
    ctx = await startTestServer();
  });
  after(async () => ctx.close());

  test('a regular user cannot reach any admin endpoint', async () => {
    const u = await createUser(ctx);
    for (const path of ['/admin/users', '/admin/requests', '/admin/donations', '/admin/chats', '/admin/contact-messages']) {
      const res = await ctx.request('GET', path, { token: u.token });
      assert.equal(res.status, 403, path);
      assert.equal(res.body.error.code, 'FORBIDDEN');
    }
    const create = await ctx.request('POST', '/admin/doctors', { token: u.token, body: DOCTOR });
    assert.equal(create.status, 403);
  });

  test('an administrator can list users, and password hashes are never returned', async () => {
    const admin = await createAdmin(ctx);
    await createUser(ctx);
    const res = await ctx.request('GET', '/admin/users', { token: admin.token });
    assert.equal(res.status, 200);
    assert.ok(res.body.data.length >= 2);
    for (const row of res.body.data) {
      assert.equal(row.password_hash, undefined);
      assert.equal(row.passwordHash, undefined);
    }
  });

  test('the health endpoint is public', async () => {
    assert.equal((await ctx.request('GET', '/health')).status, 200);
  });

  test('unknown routes return 404 in the error envelope', async () => {
    const res = await ctx.request('GET', '/does-not-exist');
    assert.equal(res.status, 401);
    const u = await createUser(ctx);
    const authed = await ctx.request('GET', '/does-not-exist', { token: u.token });
    assert.equal(authed.status, 404);
    assert.equal(authed.body.error.code, 'ROUTE_NOT_FOUND');
  });
});

describe('doctors', () => {
  let ctx;
  before(async () => {
    ctx = await startTestServer();
  });
  after(async () => ctx.close());

  test('admin creates, updates and deletes doctors; users can only read them', async () => {
    const admin = await createAdmin(ctx);
    const u = await createUser(ctx);

    const created = await ctx.request('POST', '/admin/doctors', { token: admin.token, body: DOCTOR });
    assert.equal(created.status, 201);
    const id = created.body.data.id;

    const listed = await ctx.request('GET', '/doctors', { token: u.token });
    assert.ok(listed.body.data.some((d) => d.id === id));

    const details = await ctx.request('GET', `/doctors/${id}`, { token: u.token });
    assert.equal(details.body.data.specialization, 'Nephrology');

    const updated = await ctx.request('PUT', `/admin/doctors/${id}`, { token: admin.token, body: { hospital: 'New Hospital' } });
    assert.equal(updated.body.data.hospital, 'New Hospital');
    assert.equal(updated.body.data.name, DOCTOR.name);

    const forbidden = await ctx.request('PUT', `/admin/doctors/${id}`, { token: u.token, body: { hospital: 'x' } });
    assert.equal(forbidden.status, 403);

    const removed = await ctx.request('DELETE', `/admin/doctors/${id}`, { token: admin.token });
    assert.equal(removed.status, 200);
    assert.equal((await ctx.request('GET', `/doctors/${id}`, { token: u.token })).status, 404);
  });

  test('doctor validation names the failing field', async () => {
    const admin = await createAdmin(ctx);
    const res = await ctx.request('POST', '/admin/doctors', {
      token: admin.token,
      body: { name: 'X', specialization: '', email: 'nope', phone: 'abc' },
    });
    assert.equal(res.status, 400);
    const fields = res.body.error.details.map((d) => d.field);
    assert.ok(fields.includes('name'));
    assert.ok(fields.includes('specialization'));
    assert.ok(fields.includes('email'));
    assert.ok(fields.includes('phone'));
  });

  test('a doctor assigned to an open request cannot be deleted', async () => {
    const admin = await createAdmin(ctx);
    const u = await createUser(ctx);
    const doc = (await ctx.request('POST', '/admin/doctors', { token: admin.token, body: DOCTOR })).body.data;
    const req = await ctx.request('POST', '/requests', {
      token: u.token,
      body: { organ: 'kidney', bloodGroup: 'O+' },
    });
    await ctx.request('PUT', `/admin/requests/${req.body.data.id}/assignment`, {
      token: admin.token,
      body: { doctorId: doc.id },
    });
    const res = await ctx.request('DELETE', `/admin/doctors/${doc.id}`, { token: admin.token });
    assert.equal(res.status, 409);
    assert.equal(res.body.error.code, 'DOCTOR_IN_USE');
  });
});

describe('recipient requests and admin assignment', () => {
  let ctx;
  before(async () => {
    ctx = await startTestServer();
  });
  after(async () => ctx.close());

  test('invalid organ and blood group are rejected with field errors', async () => {
    const u = await createUser(ctx);
    const res = await ctx.request('POST', '/requests', { token: u.token, body: { organ: 'elbow', bloodGroup: 'C+' } });
    assert.equal(res.status, 400);
    const fields = res.body.error.details.map((d) => d.field);
    assert.deepEqual(fields.sort(), ['bloodGroup', 'organ']);
  });

  test('a user can only see and change their own requests', async () => {
    const owner = await createUser(ctx);
    const other = await createUser(ctx);
    const created = await ctx.request('POST', '/requests', {
      token: owner.token,
      body: { organ: 'liver', bloodGroup: 'A+', hospital: 'City Hospital', notes: 'Urgent' },
    });
    assert.equal(created.status, 201);
    assert.equal(created.body.data.status, 'pending');
    const id = created.body.data.id;

    assert.equal((await ctx.request('GET', `/requests/${id}`, { token: other.token })).status, 404);
    assert.equal((await ctx.request('PUT', `/requests/${id}`, { token: other.token, body: { notes: 'x' } })).status, 404);
    assert.equal((await ctx.request('GET', '/requests', { token: other.token })).body.data.length, 0);
    assert.equal((await ctx.request('GET', '/requests', { token: owner.token })).body.data.length, 1);
  });

  test('a pending request can be edited, then cancelled; a cancelled request is locked', async () => {
    const u = await createUser(ctx);
    const id = (await ctx.request('POST', '/requests', { token: u.token, body: { organ: 'heart', bloodGroup: 'B-' } })).body.data.id;

    const edited = await ctx.request('PUT', `/requests/${id}`, { token: u.token, body: { notes: 'Updated note' } });
    assert.equal(edited.body.data.notes, 'Updated note');

    const cancelled = await ctx.request('PUT', `/requests/${id}`, { token: u.token, body: { status: 'cancelled' } });
    assert.equal(cancelled.body.data.status, 'cancelled');

    const locked = await ctx.request('PUT', `/requests/${id}`, { token: u.token, body: { notes: 'Again' } });
    assert.equal(locked.status, 409);
    assert.equal(locked.body.error.code, 'REQUEST_LOCKED');
  });

  test('a user cannot set a status other than cancelled', async () => {
    const u = await createUser(ctx);
    const id = (await ctx.request('POST', '/requests', { token: u.token, body: { organ: 'lung', bloodGroup: 'AB+' } })).body.data.id;
    const res = await ctx.request('PUT', `/requests/${id}`, { token: u.token, body: { status: 'completed' } });
    assert.equal(res.status, 400);
    assert.equal(res.body.error.details[0].field, 'status');
  });

  test('admin assigns a doctor and donor; the recipient is notified and sees the assignment', async () => {
    const admin = await createAdmin(ctx);
    const recipient = await createUser(ctx, { name: 'Recipient Person' });
    const donorOwner = await createUser(ctx);

    const doctor = (await ctx.request('POST', '/admin/doctors', { token: admin.token, body: DOCTOR })).body.data;
    const donor = (
      await ctx.request('POST', '/donors', {
        token: donorOwner.token,
        body: { name: 'Donor Person', age: 34, bloodGroup: 'A+', organ: 'kidney', contact: 'donor@example.org' },
      })
    ).body.data;
    const id = (await ctx.request('POST', '/requests', { token: recipient.token, body: { organ: 'kidney', bloodGroup: 'A+' } })).body.data.id;

    const assigned = await ctx.request('PUT', `/admin/requests/${id}/assignment`, {
      token: admin.token,
      body: { doctorId: doctor.id, donorId: donor.id, meetingAt: '2026-12-10T10:00:00+05:30', meetingNote: 'Initial consultation' },
    });
    assert.equal(assigned.status, 200);
    assert.equal(assigned.body.data.status, 'assigned');
    assert.equal(assigned.body.data.requester.id, recipient.user.id);

    const view = await ctx.request('GET', `/requests/${id}`, { token: recipient.token });
    assert.equal(view.body.data.status, 'assigned');
    assert.equal(view.body.data.doctor.name, DOCTOR.name);
    assert.equal(view.body.data.donor.name, 'Donor Person');
    assert.equal(view.body.data.donor.contact, undefined, 'recipients must not see donor contact details');
    assert.equal(view.body.data.meetingNote, 'Initial consultation');

    const notes = await ctx.request('GET', '/notifications', { token: recipient.token });
    const types = notes.body.data.items.map((n) => n.type);
    assert.ok(types.includes('doctor_assigned'));
    assert.ok(types.includes('donor_assigned'));
    assert.ok(types.includes('meeting_updated'));
    assert.equal(notes.body.data.unreadCount, 3);

    const locked = await ctx.request('PUT', `/requests/${id}`, { token: recipient.token, body: { notes: 'Changed' } });
    assert.equal(locked.body.error.code, 'REQUEST_LOCKED');
  });

  test('assignment validates input and referenced records', async () => {
    const admin = await createAdmin(ctx);
    const u = await createUser(ctx);
    const id = (await ctx.request('POST', '/requests', { token: u.token, body: { organ: 'cornea', bloodGroup: 'O-' } })).body.data.id;

    const empty = await ctx.request('PUT', `/admin/requests/${id}/assignment`, { token: admin.token, body: {} });
    assert.equal(empty.body.error.code, 'NOTHING_TO_ASSIGN');

    const missingDoctor = await ctx.request('PUT', `/admin/requests/${id}/assignment`, { token: admin.token, body: { doctorId: 99999 } });
    assert.equal(missingDoctor.status, 404);

    const badType = await ctx.request('PUT', `/admin/requests/${id}/assignment`, { token: admin.token, body: { doctorId: 'abc' } });
    assert.equal(badType.status, 400);
    assert.equal(badType.body.error.details[0].field, 'doctorId');
  });

  test('clearing the doctor and donor returns a pending request to pending', async () => {
    const admin = await createAdmin(ctx);
    const u = await createUser(ctx);
    const doctor = (await ctx.request('POST', '/admin/doctors', { token: admin.token, body: DOCTOR })).body.data;
    const id = (await ctx.request('POST', '/requests', { token: u.token, body: { organ: 'pancreas', bloodGroup: 'B+' } })).body.data.id;
    await ctx.request('PUT', `/admin/requests/${id}/assignment`, { token: admin.token, body: { doctorId: doctor.id } });
    const cleared = await ctx.request('PUT', `/admin/requests/${id}/assignment`, { token: admin.token, body: { doctorId: null } });
    assert.equal(cleared.body.data.status, 'pending');
    assert.equal(cleared.body.data.doctor, null);
  });

  test('admin can list requests filtered by status and change status, which notifies the recipient', async () => {
    const admin = await createAdmin(ctx);
    const u = await createUser(ctx);
    const id = (await ctx.request('POST', '/requests', { token: u.token, body: { organ: 'intestine', bloodGroup: 'AB-' } })).body.data.id;

    const pending = await ctx.request('GET', '/admin/requests?status=pending', { token: admin.token });
    assert.ok(pending.body.data.some((r) => r.id === id));

    const badFilter = await ctx.request('GET', '/admin/requests?status=bogus', { token: admin.token });
    assert.equal(badFilter.status, 400);

    const done = await ctx.request('PUT', `/admin/requests/${id}/status`, { token: admin.token, body: { status: 'completed' } });
    assert.equal(done.body.data.status, 'completed');
    const notes = await ctx.request('GET', '/notifications', { token: u.token });
    assert.ok(notes.body.data.items.some((n) => n.type === 'request_status'));

    const cancelAttempt = await ctx.request('PUT', `/requests/${id}`, { token: u.token, body: { status: 'cancelled' } });
    assert.equal(cancelAttempt.body.error.code, 'REQUEST_LOCKED');
  });
});

describe('donors and donations', () => {
  let ctx;
  before(async () => {
    ctx = await startTestServer();
  });
  after(async () => ctx.close());

  test('donor profiles are private to their owner', async () => {
    const owner = await createUser(ctx);
    const other = await createUser(ctx);
    const donor = (await ctx.request('POST', '/donors', { token: owner.token, body: { name: 'Asha', bloodGroup: 'O+', organ: 'liver' } })).body.data;

    assert.equal((await ctx.request('GET', '/donors', { token: other.token })).body.data.length, 0);
    assert.equal((await ctx.request('PUT', `/donors/${donor.id}`, { token: other.token, body: { name: 'X Y' } })).status, 404);
    assert.equal((await ctx.request('DELETE', `/donors/${donor.id}`, { token: other.token })).status, 404);

    const updated = await ctx.request('PUT', `/donors/${donor.id}`, { token: owner.token, body: { age: 40 } });
    assert.equal(updated.body.data.age, 40);
    assert.equal(updated.body.data.name, 'Asha');
  });

  test('donor input is validated', async () => {
    const u = await createUser(ctx);
    const res = await ctx.request('POST', '/donors', { token: u.token, body: { name: 'A', age: 200, bloodGroup: 'Z+', organ: 'elbow' } });
    assert.equal(res.status, 400);
    const fields = res.body.error.details.map((d) => d.field).sort();
    assert.deepEqual(fields, ['age', 'bloodGroup', 'name', 'organ']);
  });

  test('donations are recorded against an owned donor, listed, updated and deleted', async () => {
    const owner = await createUser(ctx);
    const other = await createUser(ctx);
    const donor = (await ctx.request('POST', '/donors', { token: owner.token, body: { name: 'Vikram', bloodGroup: 'A-', organ: 'kidney' } })).body.data;

    const notYours = await ctx.request('POST', '/donations', {
      token: other.token,
      body: { donorId: donor.id, organ: 'kidney', donatedOn: '2026-01-15' },
    });
    assert.equal(notYours.status, 404);

    const badDate = await ctx.request('POST', '/donations', {
      token: owner.token,
      body: { donorId: donor.id, organ: 'kidney', donatedOn: '2026-02-30' },
    });
    assert.equal(badDate.status, 400);

    const created = await ctx.request('POST', '/donations', {
      token: owner.token,
      body: { donorId: donor.id, organ: 'kidney', donatedOn: '2026-01-15', notes: 'Pre-screening done' },
    });
    assert.equal(created.status, 201);
    assert.equal(created.body.data.status, 'planned');
    const donationId = created.body.data.id;

    const listed = await ctx.request('GET', `/donations?donorId=${donor.id}`, { token: owner.token });
    assert.equal(listed.body.data.length, 1);
    assert.equal(listed.body.data[0].donorName, 'Vikram');

    const badFilter = await ctx.request('GET', '/donations?donorId=abc', { token: owner.token });
    assert.equal(badFilter.status, 400);

    const updated = await ctx.request('PUT', `/donations/${donationId}`, { token: owner.token, body: { status: 'completed' } });
    assert.equal(updated.body.data.status, 'completed');

    const blocked = await ctx.request('DELETE', `/donors/${donor.id}`, { token: owner.token });
    assert.equal(blocked.status, 409);
    assert.equal(blocked.body.error.code, 'DONOR_HAS_DONATIONS');

    assert.equal((await ctx.request('DELETE', `/donations/${donationId}`, { token: owner.token })).status, 200);
    assert.equal((await ctx.request('DELETE', `/donors/${donor.id}`, { token: owner.token })).status, 200);
  });

  test('admin can list every donor profile to assign one to a request', async () => {
    const admin = await createAdmin(ctx);
    const owner = await createUser(ctx);
    const donor = (await ctx.request('POST', '/donors', { token: owner.token, body: { name: 'Anita', bloodGroup: 'B+', organ: 'liver' } })).body.data;
    const asAdmin = await ctx.request('GET', '/admin/donors', { token: admin.token });
    assert.equal(asAdmin.status, 200);
    assert.ok(asAdmin.body.data.some((d) => d.id === donor.id && d.name === 'Anita'));
    const asUser = await ctx.request('GET', '/admin/donors', { token: owner.token });
    assert.equal(asUser.status, 403);
  });

  test('admin sees every donation across users', async () => {
    const admin = await createAdmin(ctx);
    const owner = await createUser(ctx);
    const donor = (await ctx.request('POST', '/donors', { token: owner.token, body: { name: 'Lakshmi', bloodGroup: 'O-', organ: 'cornea' } })).body.data;
    await ctx.request('POST', '/donations', { token: owner.token, body: { donorId: donor.id, organ: 'cornea', donatedOn: '2026-03-01' } });
    const res = await ctx.request('GET', '/admin/donations', { token: admin.token });
    assert.equal(res.status, 200);
    assert.ok(res.body.data.some((d) => d.donorName === 'Lakshmi'));
  });
});

describe('chat between users and the administrator', () => {
  let ctx;
  before(async () => {
    ctx = await startTestServer();
  });
  after(async () => ctx.close());

  test('a message from a user notifies admins; the admin replies; both sides see the thread', async () => {
    const admin = await createAdmin(ctx);
    const u = await createUser(ctx, { name: 'Chatty User' });
    const other = await createUser(ctx);

    const sent = await ctx.request('POST', '/chat', { token: u.token, body: { body: 'Hello, when can I meet the doctor?' } });
    assert.equal(sent.status, 201);

    const adminNotes = await ctx.request('GET', '/notifications', { token: admin.token });
    assert.ok(adminNotes.body.data.items.some((n) => n.type === 'chat' && n.title.includes('Chatty User')));

    const threads = await ctx.request('GET', '/admin/chats', { token: admin.token });
    const thread = threads.body.data.find((t) => t.name === 'Chatty User');
    assert.ok(thread);
    assert.equal(thread.lastMessage, 'Hello, when can I meet the doctor?');

    const reply = await ctx.request('POST', `/admin/chats/${u.user.id}`, { token: admin.token, body: { body: 'Tomorrow at 10 am.' } });
    assert.equal(reply.status, 201);

    const userNotes = await ctx.request('GET', '/notifications?unread=true', { token: u.token });
    assert.ok(userNotes.body.data.items.some((n) => n.type === 'chat'));

    const mine = await ctx.request('GET', '/chat', { token: u.token });
    assert.deepEqual(mine.body.data.map((m) => m.senderRole), ['user', 'admin']);
    assert.equal(mine.body.data[1].body, 'Tomorrow at 10 am.');

    const isolated = await ctx.request('GET', '/chat', { token: other.token });
    assert.equal(isolated.body.data.length, 0);
  });

  test('chat messages are required and length-limited', async () => {
    const u = await createUser(ctx);
    assert.equal((await ctx.request('POST', '/chat', { token: u.token, body: { body: '   ' } })).status, 400);
    const long = await ctx.request('POST', '/chat', { token: u.token, body: { body: 'x'.repeat(2001) } });
    assert.equal(long.body.error.details[0].field, 'body');
  });

  test('admin cannot open or write to a thread for an account that is not a user', async () => {
    const admin = await createAdmin(ctx);
    const res = await ctx.request('GET', `/admin/chats/${admin.user.id}`, { token: admin.token });
    assert.equal(res.status, 404);
    const post = await ctx.request('POST', `/admin/chats/${admin.user.id}`, { token: admin.token, body: { body: 'hi' } });
    assert.equal(post.status, 404);
  });
});

describe('notifications', () => {
  let ctx;
  before(async () => {
    ctx = await startTestServer();
  });
  after(async () => ctx.close());

  test('notifications can be marked read one at a time or all at once, and only by their owner', async () => {
    const admin = await createAdmin(ctx);
    const u = await createUser(ctx);
    const other = await createUser(ctx);
    await ctx.request('POST', '/chat', { token: u.token, body: { body: 'One' } });
    await ctx.request('POST', '/chat', { token: u.token, body: { body: 'Two' } });

    const list = await ctx.request('GET', '/notifications', { token: admin.token });
    assert.equal(list.body.data.unreadCount, 2);
    const first = list.body.data.items[0].id;

    assert.equal((await ctx.request('POST', `/notifications/${first}/read`, { token: other.token })).status, 404);
    assert.equal((await ctx.request('POST', `/notifications/${first}/read`, { token: admin.token })).status, 200);
    assert.equal((await ctx.request('GET', '/notifications', { token: admin.token })).body.data.unreadCount, 1);

    const all = await ctx.request('POST', '/notifications/read-all', { token: admin.token });
    assert.equal(all.body.data.updated, 1);
    assert.equal((await ctx.request('GET', '/notifications?unread=true', { token: admin.token })).body.data.items.length, 0);
  });
});

describe('contact us', () => {
  test('a contact message is stored and emailed to the configured admin inbox', async () => {
    const ctx = await startTestServer({ ADMIN_EMAIL: 'admin-inbox@example.org' });
    try {
      const u = await createUser(ctx, { name: 'Contact Person' });
      const before = ctx.sent.length;
      const res = await ctx.request('POST', '/contact', {
        token: u.token,
        body: { subject: 'Question about donors', message: 'How do I register a donor profile?' },
      });
      assert.equal(res.status, 201);
      assert.equal(res.body.data.emailStatus, 'sent');
      assert.equal(ctx.sent.length, before + 1);
      assert.equal(ctx.sent[ctx.sent.length - 1].to, 'admin-inbox@example.org');
      assert.match(ctx.sent[ctx.sent.length - 1].text, /Contact Person/);
    } finally {
      await ctx.close();
    }
  });

  test('without ADMIN_EMAIL the message is kept and marked skipped', async () => {
    const ctx = await startTestServer({ ADMIN_EMAIL: '' });
    try {
      const admin = await createAdmin(ctx);
      const u = await createUser(ctx);
      const res = await ctx.request('POST', '/contact', { token: u.token, body: { subject: 'Hi', message: 'Hello there' } });
      assert.equal(res.body.data.emailStatus, 'skipped');
      const list = await ctx.request('GET', '/admin/contact-messages', { token: admin.token });
      assert.equal(list.body.data[0].message, 'Hello there');
      assert.equal(list.body.data[0].from.email, u.email);
    } finally {
      await ctx.close();
    }
  });

  test('a failing mail server does not lose the message', async () => {
    const { createApp } = require('../src/app');
    const { loadConfig } = require('../src/config');
    const { createLogger } = require('../src/utils/logger');
    const { openDatabase } = require('../src/db/database');
    const { once } = require('node:events');
    const config = loadConfig({ NODE_ENV: 'test', APP_SECRET: 'x'.repeat(40), ADMIN_EMAIL: 'inbox@example.org' });
    const failing = { async send() { throw new Error('SMTP unreachable'); } };
    const { app, db } = createApp({ config, logger: createLogger('silent'), db: openDatabase(':memory:'), mailer: failing });
    const server = app.listen(0, '127.0.0.1');
    await once(server, 'listening');
    const base = `http://127.0.0.1:${server.address().port}/api/v1`;
    try {
      const reg = await fetch(`${base}/auth/register`, {
        method: 'POST',
        headers: { 'content-type': 'application/json' },
        body: JSON.stringify({ name: 'Mail Test', email: uniqueEmail('mailfail'), password: 'Passw0rd!' }),
      });
      const email = (await reg.json()).data.email;
      const login = await fetch(`${base}/auth/login`, {
        method: 'POST',
        headers: { 'content-type': 'application/json' },
        body: JSON.stringify({ email, password: 'Passw0rd!' }),
      });
      const { token } = (await login.json()).data;
      const res = await fetch(`${base}/contact`, {
        method: 'POST',
        headers: { 'content-type': 'application/json', authorization: `Bearer ${token}` },
        body: JSON.stringify({ subject: 'Help', message: 'Still stored' }),
      });
      const body = await res.json();
      assert.equal(res.status, 201);
      assert.equal(body.data.emailStatus, 'failed');
      const stored = db.prepare('SELECT message, email_status FROM contact_messages').get();
      assert.equal(stored.message, 'Still stored');
      assert.equal(stored.email_status, 'failed');
    } finally {
      server.closeAllConnections();
      await new Promise((r) => server.close(r));
      db.close();
    }
  });
});

describe('input and error handling', () => {
  let ctx;
  before(async () => {
    ctx = await startTestServer();
  });
  after(async () => ctx.close());

  test('a non-numeric identifier returns INVALID_ID', async () => {
    const u = await createUser(ctx);
    const res = await ctx.request('GET', '/requests/abc', { token: u.token });
    assert.equal(res.status, 400);
    assert.equal(res.body.error.code, 'INVALID_ID');
  });

  test('error responses never include stack traces', async () => {
    const res = await ctx.request('POST', '/auth/login', { rawBody: '{bad json' });
    assert.equal(JSON.stringify(res.body).includes('at '), false);
  });
});
