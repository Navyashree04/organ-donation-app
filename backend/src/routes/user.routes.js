'use strict';

const express = require('express');
const { parseId, asyncHandler } = require('./helpers');

/** Endpoints available to any signed-in user (admins included where they need them). */
function buildUserRouter({ services }) {
  const router = express.Router();
  const { authService, doctorService, requestService, donorService, chatService, notificationService, contactService } =
    services;

  // Profile
  router.get('/me', (req, res) => res.json({ data: authService.getProfile(req.user.id) }));
  router.put('/me', (req, res) => res.json({ data: authService.updateProfile(req.user.id, req.body) }));

  // Doctors (read-only for users)
  router.get('/doctors', (req, res) => res.json({ data: doctorService.list(req.query.q || '') }));
  router.get('/doctors/:id', (req, res) => res.json({ data: doctorService.get(parseId(req.params.id, 'Doctor ID')) }));

  // Recipient requests
  router.get('/requests', (req, res) => res.json({ data: requestService.listOwn(req.user.id) }));
  router.post('/requests', (req, res) => res.status(201).json({ data: requestService.create(req.user.id, req.body) }));
  router.get('/requests/:id', (req, res) =>
    res.json({ data: requestService.getOwnRequest(req.user.id, parseId(req.params.id, 'Request ID')) }),
  );
  router.put('/requests/:id', (req, res) =>
    res.json({ data: requestService.updateOwn(req.user.id, parseId(req.params.id, 'Request ID'), req.body) }),
  );

  // Donors and donations
  router.get('/donors', (req, res) => res.json({ data: donorService.listOwnDonors(req.user.id) }));
  router.post('/donors', (req, res) => res.status(201).json({ data: donorService.createDonor(req.user.id, req.body) }));
  router.put('/donors/:id', (req, res) =>
    res.json({ data: donorService.updateDonor(req.user.id, parseId(req.params.id, 'Donor ID'), req.body) }),
  );
  router.delete('/donors/:id', (req, res) =>
    res.json({ data: donorService.removeDonor(req.user.id, parseId(req.params.id, 'Donor ID')) }),
  );

  router.get('/donations', (req, res) => {
    const donorId = req.query.donorId === undefined ? undefined : parseId(String(req.query.donorId), 'Donor ID');
    res.json({ data: donorService.listOwnDonations(req.user.id, { donorId }) });
  });
  router.post('/donations', (req, res) =>
    res.status(201).json({ data: donorService.createDonation(req.user.id, req.body) }),
  );
  router.put('/donations/:id', (req, res) =>
    res.json({ data: donorService.updateDonation(req.user.id, parseId(req.params.id, 'Donation ID'), req.body) }),
  );
  router.delete('/donations/:id', (req, res) =>
    res.json({ data: donorService.removeDonation(req.user.id, parseId(req.params.id, 'Donation ID')) }),
  );

  // Chat with the admin
  router.get('/chat', (req, res) => res.json({ data: chatService.getOwnThread(req.user.id) }));
  router.post('/chat', (req, res) => res.status(201).json({ data: chatService.sendAsUser(req.user, req.body) }));

  // Notifications
  router.get('/notifications', (req, res) => {
    const unreadOnly = req.query.unread === 'true';
    res.json({ data: notificationService.list(req.user.id, { unreadOnly }) });
  });
  router.post('/notifications/read-all', (req, res) =>
    res.json({ data: notificationService.markAllRead(req.user.id) }),
  );
  router.post('/notifications/:id/read', (req, res) =>
    res.json({ data: notificationService.markRead(req.user.id, parseId(req.params.id, 'Notification ID')) }),
  );

  // Contact us
  router.post('/contact', asyncHandler(async (req, res) => {
    res.status(201).json({ data: await contactService.submit(req.user, req.body) });
  }));

  return router;
}

module.exports = { buildUserRouter };
