export default {
  brand: 'FolyPay Store',
  nav: { overview: 'Overview', orders: 'Orders', create: 'Assisted order', purchase: 'Purchase flow', pickups: 'Pickup', label: 'Store workbench navigation' },
  action: { login: 'Sign in', logout: 'Sign out', switchStore: 'Switch store', refresh: 'Refresh', view: 'View', choose: 'Select', confirm: 'Confirm', cancel: 'Cancel', back: 'Back', save: 'Save', next: 'Continue', previous: 'Previous', retry: 'Retry', recover: 'Query and recover', revoke: 'Revoke code', regenerate: 'Generate new code', search: 'Search', reset: 'Reset', submitOrder: 'Create order', upload: 'Choose image', language: 'Language' },
  auth: { title: 'Employee sign in', username: 'Username', password: 'Password', selectTitle: 'Select a store', selectHint: 'A full store session is issued only after selecting a valid store.', expired: 'Your session expired. Sign in again.', revoked: 'The current store was disabled or access was revoked. Sign in again.', contextExpired: 'Store selection expired. Sign in again.', noStores: 'No enabled stores are available.', loginSuccess: 'Signed in', switched: 'Select the new store' },
  overview: { title: 'Store overview', total: 'Orders', applications: 'Applications in progress', pickups: 'Ready for pickup', processing: 'Deliveries processing', delivered: 'Delivered today', repaying: 'In repayment', serverTime: 'Server time' },
  order: { title: 'Store orders', createTitle: 'Assisted order', pickupTitle: 'Orders ready for pickup', orderNo: 'Order number', customer: 'Customer', phone: 'Mobile', goods: 'Vehicle / product', status: 'Status', progress: 'Progress', createdAt: 'Created', updatedAt: 'Updated', goodsId: 'Product ID', customerName: 'Customer name', documentType: 'Document type', documentNumber: 'Document number', quantity: 'Quantity', downPayment: 'Down payment', installmentTerm: 'Installment term', vin: 'VIN', empty: 'No orders', created: 'Order created', duplicateRecovered: 'Original order recovered', queryHint: 'Only orders for the current store can be queried.', timeline: 'Server-confirmed progress', detail: 'Order details' },
  evidence: { title: 'Vehicle evidence', vin: 'VIN (17 characters)', VIN: 'VIN photo (when required)', STAMP: 'Stamp photo', FRONT: 'Front', REAR: 'Rear', LEFT: 'Left side', RIGHT: 'Right side', contactName: 'Emergency contact name', contactPhone: 'Emergency contact mobile', contactRelationship: 'Relationship', authorization: 'I confirm the contact was informed and authorize this necessary record.', saved: 'Evidence saved', uploaded: 'Image uploaded; save this step', invalidVin: 'Invalid VIN: use 17 characters without I, O or Q.', vinMismatch: 'The VIN does not match the order vehicle.', incomplete: 'Required details or images are missing.', locked: 'Delivered evidence is locked; corrections require the controlled process.', version: 'Evidence version' },
  ticket: { title: 'Mobile upload code', hint: 'Scan the latest code. It only permits evidence for this order.', generate: 'Generate code', countdown: 'Expires in {time}', expired: 'Code expired', revoked: 'Code revoked', used: 'Code already used', active: 'Code available', revokedOk: 'Previous code revoked', generation: 'Code generation', regenerateRequired: 'The original QR code is not kept after refresh. Generate a new code and scan it.' },
  upload: { title: 'Upload vehicle evidence', subtitle: 'You can only edit evidence for the order bound to this code.', order: 'Order', sessionExpires: 'Upload session expires', stepVehicle: 'VIN', stepPhotos: 'Photos', stepContact: 'Contact', stepReview: 'Review', steps: 'Upload steps', exchangeFailed: 'The code is invalid, expired, revoked or already used. Request a new code.', noSession: 'No valid upload session. Scan the code again.', restored: 'Server draft restored', emptyProtected: 'An empty draft did not replace saved evidence.', forbidden: 'This session cannot access that order.', expired: 'Upload session expired. Scan a new code.', completed: 'Required evidence is saved. The store will confirm delivery.', operationFailed: 'The operation could not be completed. Check the data and retry without repeating submission.', imageError: 'Invalid image. Use a JPG, PNG or WebP up to 10 MB.' },
  delivery: { title: 'Delivery confirmation', precheck: 'Check delivery conditions', ready: 'This order meets delivery conditions.', missing: 'Missing items', blockers: 'Blockers', first: 'I confirm the vehicle, customer and all evidence were checked.', second: 'Final confirmation: delivery may start credit utilization. Continue?', submit: 'Confirm delivery', cancelled: 'Confirmation cancelled. No delivery, credit or channel action occurred.', processing: 'Delivery confirmed; disbursement is processing. Do not repeat delivery.', success: 'Delivery and final disbursement confirmed.', failed: 'The operation failed or needs recovery. Keep the request number.', repayment: 'In repayment', notRepayment: 'Final disbursement is not confirmed; repayment cannot be shown.', requestId: 'Delivery request', evidenceVersion: 'Evidence version', missingRecord: 'The original delivery request was not found. Recheck delivery conditions and try again.', cannotCancel: 'A delivered order cannot be cancelled as a normal order.', doubleConfirm: 'Complete the first confirmation first.' },
  status: {
    PENDING_CREDIT: 'Pending credit',
    CREDIT_APPROVED: 'Credit approved / ready for delivery',
    DISBURSING: 'Disbursement processing',
    REPAYING: 'In repayment',
    LOAN_REJECTED: 'Credit utilization rejected',
    CREDIT_REJECTED: 'Credit rejected',
    CANCELLED: 'Cancelled',
    UNPAID: 'Unpaid',
    COMPLETED: 'Completed',
    UNKNOWN: 'Unknown status'
  },
  step: {
    CREATED: 'Order created',
    READY: 'Ready for delivery',
    DELIVERY: 'Delivery confirmed',
    DISBURSEMENT: 'Disbursement processing',
    REPAYMENT: 'In repayment',
    REJECTED: 'Rejected',
    CANCELLED: 'Cancelled',
    UNKNOWN: 'Unknown progress'
  },
  missing: {
    VIN: 'Invalid or mismatched VIN',
    STAMP: 'Stamp photo',
    FRONT: 'Front photo',
    REAR: 'Rear photo',
    LEFT: 'Left side photo',
    RIGHT: 'Right side photo',
    EMERGENCY_NAME: 'Emergency contact name',
    EMERGENCY_PHONE: 'Emergency contact mobile',
    EMERGENCY_AUTHORIZATION: 'Emergency contact authorization',
    EMERGENCY_CONTACT: 'Emergency contact information',
    CUSTOMER_AUTHORIZATION: 'Customer authorization',
    EVIDENCE_DRAFT: 'Vehicle evidence draft',
    VIN_MISMATCH: 'VIN does not match the order vehicle'
  },
  blocker: {
    ORDER_NOT_CREDIT_APPROVED: 'Order is not yet credit approved / ready for delivery',
    CREDIT_CONTRACT_NOT_SIGNED: 'Credit contract not signed',
    DOWN_PAYMENT_NOT_CONFIRMED: 'Down payment not confirmed'
  }
};
