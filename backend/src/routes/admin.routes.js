'use strict';

const express = require('express');
const { parseId } = require('./helpers');
const { requireAdmin } = require('../middleware/auth');

/** Administrator-only endpoints. Mounted after authenticate, and guarded by requireAdmin. */
function buildAdminRouter({ services }) {
  const router = express.Router();
  const { doctorService, requestService, donorService, chatService, contactService, adminService } = services;

  router.use(requireAdmin);

  // Doctors
  router.post('/doctors', (req, res) => res.status(201).json({ data: doctorService.create(req.body) }));
  router.put('/doctors/:id', (req, res) =>
    res.json({ data: doctorService.update(parseId(req.params.id, 'Doctor ID'), req.body) }),
  );
  router.delete('/doctors/:id', (req, res) =>
    res.json({ data: doctorService.remove(parseId(req.params.id, 'Doctor ID')) }),
  );

  // Organ requests
  router.get('/requests', (req, res) =>
    res.json({ data: requestService.listAll({ status: req.query.status }) }),
  );
  router.get('/requests/:id', (req, res) =>
    res.json({ data: requestService.getAdmin(parseId(req.params.id, 'Request ID')) }),
  );
  router.put('/requests/:id/assignment', (req, res) =>
    res.json({ data: requestService.assign(parseId(req.params.id, 'Request ID'), req.body) }),
  );
  router.put('/requests/:id/status', (req, res) =>
    res.json({ data: requestService.setStatus(parseId(req.params.id, 'Request ID'), req.body) }),
  );

  // Donor profiles (needed to assign a donor to a request), donations and users
  router.get('/donors', (req, res) => res.json({ data: donorService.listAllDonors() }));
  router.get('/donations', (req, res) => res.json({ data: donorService.listAllDonations() }));
  router.get('/users', (req, res) => res.json({ data: adminService.listUsers() }));

  // Chat with users
  router.get('/chats', (req, res) => res.json({ data: chatService.listThreads() }));
  router.get('/chats/:userId', (req, res) =>
    res.json({ data: chatService.getThreadForAdmin(parseId(req.params.userId, 'User ID')) }),
  );
  router.post('/chats/:userId', (req, res) =>
    res.status(201).json({ data: chatService.sendAsAdmin(req.user, parseId(req.params.userId, 'User ID'), req.body) }),
  );

  // Contact-us messages
  router.get('/contact-messages', (req, res) => res.json({ data: contactService.listAll() }));

  return router;
}

module.exports = { buildAdminRouter };
