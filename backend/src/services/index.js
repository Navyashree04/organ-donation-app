'use strict';

const { createAuthService } = require('./authService');
const { createNotificationService } = require('./notificationService');
const { createDoctorService } = require('./doctorService');
const { createDonorService } = require('./donorService');
const { createRequestService } = require('./requestService');
const { createChatService } = require('./chatService');
const { createContactService } = require('./contactService');
const { createAdminService } = require('./adminService');

/** Builds every service around one database handle, so they share a single source of truth. */
function createServices({ db, config, logger, mailer }) {
  const notificationService = createNotificationService({ db });
  const doctorService = createDoctorService({ db });
  const donorService = createDonorService({ db });
  const requestService = createRequestService({ db, notificationService, doctorService, donorService });
  const chatService = createChatService({ db, notificationService });
  const contactService = createContactService({ db, config, mailer, logger });
  const authService = createAuthService({ db, config, mailer, logger });
  const adminService = createAdminService({ db });
  return {
    authService,
    notificationService,
    doctorService,
    donorService,
    requestService,
    chatService,
    contactService,
    adminService,
  };
}

module.exports = { createServices };
