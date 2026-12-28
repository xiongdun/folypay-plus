export const installmentEs = {
  labels: {
    progress: { requestId: 'ID de solicitud', loanRequestId: 'ID de solicitud de desembolso' },
    scheduleStatus: { NOT_DUE: 'Aún no vence', DUE: 'Por pagar', PARTIAL: 'Pago parcial', PAID: 'Pagado', OVERDUE: 'Vencido', SETTLED: 'Liquidado', UNPAID: 'Sin pagar', CANCELLED: 'Cancelado' },
    loanStatus: { EFFECTIVE: 'Vigente', REPAYING: 'En pagos', SETTLED: 'Liquidado', EARLY_SETTLED: 'Liquidación anticipada', OVERDUE: 'Vencido', TERMINATED: 'Terminado', NOT_DISBURSED: 'Sin desembolsar', DISBURSING: 'Desembolso en proceso' },
    repayMethod: { EQUAL_INSTALLMENT: 'Cuota fija (capital e interés)', EQUAL_PRINCIPAL: 'Capital fijo', INTEREST_FIRST: 'Interés primero', DAILY: 'Pago diario / flexible' },
    submissionStatus: { PENDING: 'Registrado localmente, pendiente de recepción', ACCEPTED: 'Solicitud recibida', PROCESSING: 'En proceso', REJECTED: 'Rechazado', UNKNOWN: 'Resultado desconocido; consulta con el mismo folio' },
    contractStatus: { SIGNING: 'Firma en proceso', SIGNED: 'Firmado', DISBURSED: 'Desembolsado', REVISION_PENDING: 'Revisión pendiente', FAILED: 'Firma fallida', TECHNICAL_FAILURE: 'No se pudo confirmar la firma', PROCESSING: 'En proceso', PENDING: 'Pendiente' },
    supplementStatus: { PENDING: 'Pendiente de asignación', CLAIMED: 'Asignada', IN_REVIEW: 'En revisión', WAITING_SUPPLEMENT: 'Esperando documentos', PENDING_SECOND_REVIEW: 'Pendiente de segunda revisión', APPROVED: 'Aprobada', REJECTED: 'Rechazada', CLOSED: 'Cerrada', TIMEOUT: 'Vencida' },
    actionStatus: { SUCCESS: 'Completado', REJECTED: 'Rechazado', PROCESSING: 'En proceso', FAILED: 'Fallido', REVISION_PENDING: 'Revisión pendiente', UNKNOWN: 'Resultado desconocido' }
  },
  title: 'Solicitud a plazos', listTitle: 'Mis plazos', viewJourney: 'Ver solicitud a plazos', orderNo: 'Pedido', applicationNo: 'Solicitud',
  pendingClaim: { title: 'Pedido de tienda por reclamar', hint: 'Un asesor de la tienda creó un pedido con tu celular. Reclámalo para continuar en Foly Pay.', claimAction: 'Reclamar pedido', notFound: 'El pedido no existe o no está disponible para tu cuenta', failed: 'No se pudo reclamar el pedido. Inténtalo de nuevo.' },
  backAccount: 'Volver a mi cuenta', refresh: 'Actualizar', retry: 'Reintentar', loading: 'Consultando el estado...', saved: 'Borrador guardado',
  saveDraft: 'Guardar borrador', submit: 'Enviar solicitud', next: 'Continuar', previous: 'Anterior', empty: 'Aún no tienes solicitudes a plazos',
  listHint: { credit: 'Continuar con la solicitud a plazos', process: 'Ver progreso del desembolso', repayment: 'Ver pagaré y pagos', journey: 'Ver detalle de la solicitud' },
  step: { draft: 'Datos', identity: 'Identidad', risk: 'Evaluación', plan: 'Plan', contract: 'Contrato', down_payment: 'Enganche', delivery: 'Entrega', result: 'Resultado', submitting: 'Enviando', supplement: 'Documentos', disbursement: 'Desembolso', repayment: 'Pagos', completed: 'Completado', rejected: 'Rechazado', cancelled: 'Cancelado', unknown: 'No disponible' },
  section: { personal: 'Datos personales', address: 'Domicilio', employment: 'Empleo e ingresos', contacts: 'Contacto', bank: 'Cuenta CLABE', documents: 'Documentos', consents: 'Autorizaciones' },
  form: {
    name: 'Nombre completo', mobile: 'Celular (+52)', curp: 'CURP', rfc: 'RFC', ine: 'INE (10 a 20 caracteres)', documentNumber: 'Número de identificación',
    birthday: 'Fecha de nacimiento', email: 'Correo (opcional)', contactName: 'Nombre del contacto', contactRelationship: 'Relación', contactMobile: 'Celular del contacto',
    contactInformed: 'Confirmo que informé a mi contacto', state: 'Estado', municipality: 'Alcaldía o municipio', colonia: 'Colonia', street: 'Calle',
    exterior: 'Número exterior', postalCode: 'Código postal', employmentType: 'Tipo de empleo', occupation: 'Ocupación', monthlyIncome: 'Ingreso mensual',
    clabe: 'CLABE (18 dígitos)', bankCode: 'Código del banco', ineFront: 'INE frontal', ineBack: 'INE reverso', addressProof: 'Comprobante de domicilio',
    incomeProof: 'Comprobante de ingresos', bankCard: 'Tarjeta bancaria', formal: 'Empleo formal', informal: 'Empleo informal', independent: 'Independiente', retired: 'Jubilado'
  },
  upload: { choose: 'Elegir imagen', replace: 'Reemplazar imagen', uploaded: 'Imagen cargada; guarda el borrador para confirmar', processing: 'Procesando imagen...', hint: 'JPG, PNG o WebP; máximo 10 MB. Se eliminan los metadatos.' },
  consent: {
    title: 'Autorizaciones', privacy: 'Acepto el aviso de privacidad y la consulta necesaria para evaluar mi solicitud.', biometric: 'Autorizo el tratamiento de mis datos biométricos para verificar mi identidad.',
    behaviorEvent: 'Autorizo la recopilación de eventos de comportamiento de esta solicitud (como cambios de campo y copiar/pegar) para la evaluación de riesgo.',
    grant: 'Registrar autorizaciones', revoke: 'Revocar autorización biométrica', revoked: 'Autorización revocada; la verificación se detuvo', required: 'Debes otorgar las autorizaciones requeridas'
  },
  verification: {
    title: 'Verificación de identidad', ocr: 'Lectura de documento (OCR)', liveness: 'Prueba de vida', faceMatch: 'Comparación facial', start: 'Iniciar', retry: 'Reintentar verificación',
    processing: 'Verificación en curso; puedes actualizar o volver más tarde', pendingReview: 'La verificación requiere revisión; aún no está aprobada', pass: 'Verificación aprobada',
    reject: 'La verificación no fue aprobada', technicalFailure: 'No pudimos completar la verificación; tu solicitud no fue aprobada automáticamente', expired: 'La verificación venció; inicia una nueva',
    notStarted: 'Pendiente de iniciar', required: 'Requerida', confidence: 'Confianza', reviewFields: 'Revisa los datos reconocidos', nativeUnavailable: 'Este navegador no admite la prueba de vida nativa. Usa la app autorizada o el canal H5 habilitado; no se ha marcado como completada.',
    untrustedOrigin: 'Este origen no está autorizado para usar las funciones protegidas de la app.', permissionDenied: 'No diste permiso a la cámara. Puedes habilitarlo o continuar por el canal alternativo disponible.', externalPending: 'Volviste de la verificación. Confirmaremos el resultado con el servidor.'
  },
  risk: {
    title: 'Resultado de evaluación', processing: 'Estamos evaluando tu solicitud', pass: 'Evaluación aprobada', reject: 'Solicitud rechazada', manual: 'Tu solicitud está en revisión manual',
    supplement: 'Necesitamos documentos adicionales', technicalFailure: 'La evaluación no pudo completarse; puedes volver a consultar', due: 'Fecha límite', submitSupplement: 'Enviar documento', structuredContent: 'Campos adicionales opcionales como objeto JSON, por ejemplo {"nota":"..."}',
    submitted: 'Documento enviado; la nueva evaluación se confirmará en el servidor', pollStopped: 'La actualización automática terminó. Tu solicitud sigue en proceso; puedes consultar de nuevo.'
  },
  plan: {
    title: 'Elige tu plan', select: 'Seleccionar', selected: 'Seleccionado', principal: 'Monto', term: 'Plazo', months: '{n} meses', annualRate: 'Tasa anual', interest: 'Intereses',
    fees: 'Comisiones', taxes: 'Impuestos', total: 'Total a pagar', installment: 'Pago por periodo', expires: 'Vigencia hasta', confirm: 'Confirmar plan', expired: 'El plan venció; actualiza para obtener opciones vigentes',
    schedule: 'Calendario de pagos', period: 'Periodo', dueDate: 'Vencimiento', amount: 'Importe', noPlans: 'No hay planes vigentes disponibles', amountMismatch: 'Los importes del plan no coinciden; no puede confirmarse'
  },
  contract: {
    title: 'Contrato', view: 'Leer contrato', sign: 'Firmar contrato', continue: 'Continuar firma', selectSignature: 'Subir imagen de firma', signatureReady: 'La evidencia de firma está lista; puedes firmar el contrato', revise: 'Solicitar revisión controlada', revisionPending: 'La revisión fue registrada; confirma el plan y firma la nueva versión', revisionReasonPlaceholder: 'Describe el motivo de la revisión', signing: 'Firma en proceso; confirma el resultado aquí', signed: 'Contrato firmado', rejected: 'La firma no se completó',
    technicalFailure: 'No pudimos confirmar la firma; no se considera firmado', externalPending: 'El regreso desde la página externa no confirma la firma. Consultaremos el servidor.', readOnly: 'El contrato está firmado. Los datos y el plan no pueden editarse desde el flujo normal.'
  },
  progress: {
    title: 'Progreso del pedido', order: 'Estado del pedido', delivery: 'Entrega', disbursing: 'Desembolso en proceso', disbursed: 'Desembolso confirmado', failed: 'El desembolso no se completó',
    notStarted: 'Aún no iniciado', repayment: 'Calendario de pagos', paymentProcessing: 'El pago aún no está confirmado por el servidor', notRepaying: 'El desembolso sigue en proceso; el crédito aún no está en etapa de pagos',
    billNo: 'Pagare / factura', principal: 'Capital', interest: 'Interés', fees: 'Comisiones', taxes: 'Impuestos', total: 'Total', status: 'Estado',
    loanSummary: 'Datos del pagaré', loanStatus: 'Estado del pagaré', loanPrincipal: 'Capital del pagaré', loanTerm: 'Plazo', annualRate: 'Tasa anual', catRate: 'CAT', repayMethod: 'Forma de pago', disburseTime: 'Fecha de desembolso', totalInterest: 'Interés total', totalTax: 'Impuestos totales', totalAmount: 'Total a pagar'
  },
  payment: {
    title: 'Pagos de enganche y cuotas', downPaymentTitle: 'Pago de enganche', repaymentTitle: 'Pago de cuota', amount: 'Importe a pagar', fee: 'Comisión', tax: 'Impuesto (IVA)', received: 'Importe recibido', currency: 'Moneda',
    channel: 'Canal de pago', selectChannel: 'Selecciona el canal de pago', status: 'Estado del pago', paymentNo: 'Número de pago', referenceNo: 'Número de referencia', copy: 'Copiar', copied: 'Copiado', paymentInstruction: 'Instrucciones de pago',
    payUrl: 'Abrir página de pago', validUntil: 'Vigente hasta', expired: 'Vencido', expiredHint: 'La instrucción de pago venció; vuelve a iniciar el pago.', refresh: 'Actualizar estado', refreshAll: 'Actualizar pagos', query: 'Consultar con el canal',
    noPayments: 'Aún no hay pagos', createDownPayment: 'Iniciar pago de enganche', createRepayment: 'Iniciar pago de cuota', earlyRepayment: 'Pagar anticipadamente', earlyRepaymentTitle: 'Confirmar liquidación anticipada', earlyRepaymentConfirm: '¿Liquidar de una vez todo el saldo pendiente de {amount} con {channel}? Se actualizarán todos los periodos y el estado del pagaré.', earlyRepaymentConfirmAction: 'Confirmar liquidación', earlyRepaymentUnavailable: 'El estado actual del pedido no permite el pago anticipado.', earlyRepaymentSettled: 'El pagaré ya está liquidado; no es necesario pagar anticipadamente.', earlyRepaymentNoOutstanding: 'No quedan periodos pendientes de pago.', earlyRepaymentPendingPayment: 'Hay un pago de cuota en proceso o pendiente de registro. Consulta o reintenta el registro antes de pagar anticipadamente.', retryPosting: 'Reintentar registro', period: 'Periodo', periodPlaceholder: 'Selecciona un periodo (opcional)', amountPlaceholder: 'Importe a pagar',
    billNo: 'Número de pagaré', localPosting: 'Registro / conciliación local', posting: 'Estado de registro', postingPending: 'Pago confirmado; el registro local está en proceso', postingFailed: 'Pago confirmado; el registro local falló. El estado se confirma con el servidor.',
    postingSuccess: 'Registrado', loading: 'Consultando el estado del pago...', externalPending: 'Volviste de la página de pago. Estamos consultando y recuperando el resultado en el servidor; aún no es un éxito.', pollStopped: 'La consulta automática se detuvo. El pago sigue en proceso; actualiza o consulta más tarde.',
    serverUnconfirmed: 'El servidor aún no confirma el pago como exitoso', success: 'Pago exitoso (confirmación final del servidor)', pending: 'Pago en proceso', unconfirmed: 'Pago por confirmar', stale: 'No se pudo actualizar; el estado no está confirmado',
    failed: 'Pago fallido', expiredState: 'Pago vencido', waitServer: 'El resultado solo cuenta como exitoso cuando el servidor lo confirma en firme; volver de la página del canal no confirma el pago.', accepted: 'Solicitud de pago recibida; confirmaremos el resultado',
    repayHint: 'Después del pago, el estado del periodo depende del registro local confirmado por el servidor.',
    channels: { SPEI: 'Transferencia SPEI', OXXO: 'Efectivo OXXO', CARD: 'Tarjeta bancaria', PAY_PAGE: 'Página de pago' },
    statuses: { CREATED: 'Creado', WAIT_PAY: 'Pendiente de pago', PROCESSING: 'En proceso', UNKNOWN: 'Resultado desconocido', RECOVERING: 'Recuperando consulta', SUCCESS: 'Pago exitoso', FAILED: 'Pago fallido', EXPIRED: 'Vencido' },
    postingStatuses: { PENDING: 'Pendiente', PROCESSING: 'En proceso', POSTED: 'Registrado', SUCCESS: 'Registrado', FAILED: 'Fallido' },
    manualReview: 'Revisión manual', manualReviewResolved: 'Pago revisado manualmente; se levantó el bloqueo del pago anticipado. El fallo de registro original se conserva y el estado final lo confirma el servidor.', manualReviewReason: 'Motivo de revisión manual: {reason}',
    manualReviewStatuses: { NONE: 'Sin revisar', RESOLVED: 'Revisado manualmente' }
  },
  errors: {
    REQUIRED: 'Este campo es obligatorio', PHONE_MX: 'Ingresa +52 y 10 dígitos', CURP: 'La CURP no tiene un formato válido', RFC: 'El RFC no tiene un formato válido', INE: 'La INE debe tener de 10 a 20 letras o dígitos',
    EMAIL: 'Ingresa un correo válido', POSTAL_CODE: 'El código postal debe tener 5 dígitos', CONTACT_SAME_AS_CUSTOMER: 'El contacto debe tener otro celular', CONTACT_INFORMED: 'Confirma que informaste a tu contacto',
    CLABE: 'La CLABE debe tener 18 dígitos', POSITIVE_AMOUNT: 'Ingresa un monto mayor a cero', REQUIRED_FILE: 'Este documento es obligatorio', VALIDATION_FAILED: 'Revisa los campos marcados',
    EMPTY_DRAFT: 'Un borrador vacío no puede reemplazar datos guardados', DRAFT_VERSION_CONFLICT: 'Hay una versión más reciente del borrador', REQUEST_FAILED: 'No se pudo completar la operación; inténtalo de nuevo',
    IMAGE_TYPE: 'Usa una imagen JPG, PNG o WebP', IMAGE_EMPTY: 'La imagen está vacía', IMAGE_TOO_LARGE: 'La imagen supera 10 MB', IMAGE_DECODE: 'No pudimos leer la imagen; toma otra foto', IMAGE_OUTPUT_TOO_LARGE: 'La imagen sigue siendo demasiado grande; usa una resolución menor',
    UPLOAD_FAILED: 'No se pudo cargar el documento', PLAN_EXPIRED: 'El plan venció; actualiza las opciones', LOAD_FAILED: 'No pudimos recuperar tu solicitud', INVALID: 'Revisa este campo', CONSENT_REQUIRED: 'Registra al menos una autorización válida',
    CONSENT_REVOKE_UNAVAILABLE: 'La revocación posterior al envío aún no está disponible; no se ha marcado como revocada.', IDENTITY_EVIDENCE_REQUIRED: 'Faltan la referencia controlada y los hashes del documento; no se inició OCR.',
    SIGN_EVIDENCE_REQUIRED: 'Falta la evidencia de firma controlada; el contrato no se ha firmado.', OWNERSHIP_CONFLICT: 'La respuesta no pertenece a tu pedido; el estado no fue actualizado.', CONTRACT_URL_EXPIRED: 'El enlace temporal del contrato es inválido o venció; solicita uno nuevo.', REVISION_REASON_REQUIRED: 'Describe un motivo de revisión de hasta 500 caracteres.', REVISION_RECOVERY_REQUIRED: 'La revisión fue registrada, pero aún no pudimos confirmar la nueva versión; actualiza antes de firmar.', SUPPLEMENT_UNAVAILABLE: 'Este tipo de documento adicional no tiene un canal controlado disponible; no se ha enviado ningún documento.', SUPPLEMENT_EXPIRED: 'Este documento venció y no puede enviarse; la decisión de riesgo depende del estado del servicio.', SUPPLEMENT_CONTENT_REQUIRED: 'Agrega campos adicionales o un documento controlado antes de enviar.', SUPPLEMENT_CONTENT_INVALID: 'Los campos adicionales deben ser un objeto JSON válido.', CONTRACT_UNAVAILABLE: 'El servicio aún no proporciona los importes o recursos necesarios para continuar de forma segura.', JOURNEY_RETRY_REQUIRED: 'No pudimos recuperar el progreso de tu solicitud en este momento; inténtalo de nuevo.',
    PAYMENT_AMOUNT_INVALID: 'Ingresa un importe mayor a cero con hasta dos decimales', PAYMENT_CHANNEL_INVALID: 'Selecciona un canal de pago válido', PAYMENT_NOT_ALLOWED: 'El estado actual no permite esta operación de pago', REPAYMENT_BILL_UNAVAILABLE: 'El número de pagaré aún no está disponible; no se inició el pago', EARLY_REPAYMENT_PERIOD_INVALID: 'La liquidación anticipada no puede indicar un periodo'
  },
  conflict: { title: 'Borrador actualizado en otro dispositivo', description: 'Tus cambios no se enviaron. Recupera la versión del servidor antes de continuar.', recover: 'Recuperar versión del servidor' },
  status: { PROCESSING: 'En proceso', PENDING_REVIEW: 'Revisión pendiente', PASS: 'Aprobado', REJECT: 'Rechazado', MANUAL: 'Revisión manual', SUPPLEMENT: 'Documentos pendientes', TECHNICAL_FAILURE: 'Error técnico', EXPIRED: 'Vencido', SIGNED: 'Firmado' }
};

export const installmentEn = {
  labels: {
    progress: { requestId: 'Request ID', loanRequestId: 'Disbursement request ID' },
    scheduleStatus: { NOT_DUE: 'Not due yet', DUE: 'Due', PARTIAL: 'Partially paid', PAID: 'Paid', OVERDUE: 'Overdue', SETTLED: 'Settled', UNPAID: 'Unpaid', CANCELLED: 'Cancelled' },
    loanStatus: { EFFECTIVE: 'Effective', REPAYING: 'Repaying', SETTLED: 'Settled', EARLY_SETTLED: 'Early settled', OVERDUE: 'Overdue', TERMINATED: 'Terminated', NOT_DISBURSED: 'Not disbursed', DISBURSING: 'Disbursing' },
    repayMethod: { EQUAL_INSTALLMENT: 'Equal installment', EQUAL_PRINCIPAL: 'Equal principal', INTEREST_FIRST: 'Interest first', DAILY: 'Daily / flexible' },
    submissionStatus: { PENDING: 'Recorded locally, awaiting acceptance', ACCEPTED: 'Application received', PROCESSING: 'Processing', REJECTED: 'Rejected', UNKNOWN: 'Result unknown; recover with the same request ID' },
    contractStatus: { SIGNING: 'Signing in progress', SIGNED: 'Signed', DISBURSED: 'Disbursed', REVISION_PENDING: 'Revision pending', FAILED: 'Signing failed', TECHNICAL_FAILURE: 'Signing could not be confirmed', PROCESSING: 'Processing', PENDING: 'Pending' },
    supplementStatus: { PENDING: 'Awaiting assignment', CLAIMED: 'Claimed', IN_REVIEW: 'In review', WAITING_SUPPLEMENT: 'Awaiting documents', PENDING_SECOND_REVIEW: 'Awaiting second review', APPROVED: 'Approved', REJECTED: 'Rejected', CLOSED: 'Closed', TIMEOUT: 'Expired' },
    actionStatus: { SUCCESS: 'Completed', REJECTED: 'Rejected', PROCESSING: 'Processing', FAILED: 'Failed', REVISION_PENDING: 'Revision pending', UNKNOWN: 'Result unknown' }
  },
  title: 'Installment application', listTitle: 'My installments', viewJourney: 'View installment application', orderNo: 'Order', applicationNo: 'Application',
  pendingClaim: { title: 'Store order waiting to be claimed', hint: 'A store advisor created an order with your mobile. Claim it to continue in Foly Pay.', claimAction: 'Claim order', notFound: 'The order was not found or is not available for your account', failed: 'Could not claim the order. Try again.' },
  backAccount: 'Back to my account', refresh: 'Refresh', retry: 'Retry', loading: 'Checking status...', saved: 'Draft saved', saveDraft: 'Save draft', submit: 'Submit application',
  next: 'Continue', previous: 'Previous', empty: 'You have no installment applications yet',
  listHint: { credit: 'Continue installment application', process: 'View disbursement progress', repayment: 'View loan and repayment', journey: 'View installment details' },
  step: { draft: 'Details', identity: 'Identity', risk: 'Assessment', plan: 'Plan', contract: 'Contract', down_payment: 'Down payment', delivery: 'Delivery', result: 'Result', submitting: 'Submitting', supplement: 'Documents', disbursement: 'Disbursement', repayment: 'Repayment', completed: 'Completed', rejected: 'Rejected', cancelled: 'Cancelled', unknown: 'Unavailable' },
  section: { personal: 'Personal details', address: 'Address', employment: 'Employment and income', contacts: 'Contact', bank: 'CLABE account', documents: 'Documents', consents: 'Authorizations' },
  form: {
    name: 'Full name', mobile: 'Mobile (+52)', curp: 'CURP', rfc: 'RFC', ine: 'INE (10 to 20 letters or digits)', documentNumber: 'Identification number', birthday: 'Date of birth', email: 'Email (optional)',
    contactName: 'Contact first name', contactRelationship: 'Relationship', contactMobile: 'Contact mobile', contactInformed: 'I confirm that I informed my contact', state: 'State', municipality: 'Municipality', colonia: 'Neighborhood',
    street: 'Street', exterior: 'Exterior number', postalCode: 'Postal code', employmentType: 'Employment type', occupation: 'Occupation', monthlyIncome: 'Monthly income', clabe: 'CLABE (18 digits)',
    bankCode: 'Bank code', ineFront: 'Front of INE', ineBack: 'Back of INE', addressProof: 'Proof of address', incomeProof: 'Proof of income', bankCard: 'Bank card', formal: 'Formal employment', informal: 'Informal employment', independent: 'Self-employed', retired: 'Retired'
  },
  upload: { choose: 'Choose image', replace: 'Replace image', uploaded: 'Image uploaded; save the draft to confirm', processing: 'Processing image...', hint: 'JPG, PNG or WebP; up to 10 MB. Metadata is removed.' },
  consent: {
    title: 'Authorizations', privacy: 'I accept the privacy notice and the checks needed to assess my application.', biometric: 'I authorize biometric data processing to verify my identity.',
    behaviorEvent: 'I authorize collecting behavior events from this application (such as field changes and copy/paste) for risk assessment.',
    grant: 'Record authorizations',
    revoke: 'Revoke biometric authorization', revoked: 'Authorization revoked; verification has stopped', required: 'Required authorizations must be granted'
  },
  verification: {
    title: 'Identity verification', ocr: 'Document reading (OCR)', liveness: 'Liveness check', faceMatch: 'Face match', start: 'Start', retry: 'Retry verification', processing: 'Verification is in progress; refresh or come back later',
    pendingReview: 'Verification needs review; it is not approved yet', pass: 'Verification passed', reject: 'Verification did not pass', technicalFailure: 'We could not complete verification; your application was not automatically approved',
    expired: 'Verification expired; start a new one', notStarted: 'Not started', required: 'Required', confidence: 'Confidence', reviewFields: 'Review the recognized fields', nativeUnavailable: 'This browser does not support native liveness. Use the authorized app or an enabled H5 channel; it has not been marked complete.',
    untrustedOrigin: 'This origin is not authorized to use protected app capabilities.', permissionDenied: 'Camera permission was denied. Enable it or use an available alternative channel.', externalPending: 'You returned from verification. We will confirm the result with the server.'
  },
  risk: {
    title: 'Assessment result', processing: 'We are assessing your application', pass: 'Assessment passed', reject: 'Application rejected', manual: 'Your application is under manual review', supplement: 'Additional documents are needed',
    technicalFailure: 'Assessment could not be completed; check again', due: 'Deadline', submitSupplement: 'Submit document', structuredContent: 'Optional additional fields as a JSON object, for example {"note":"..."}', submitted: 'Document submitted; reassessment will be confirmed by the server', pollStopped: 'Automatic updates stopped. Your application is still processing; check again later.'
  },
  plan: {
    title: 'Choose your plan', select: 'Select', selected: 'Selected', principal: 'Principal', term: 'Term', months: '{n} months', annualRate: 'Annual rate', interest: 'Interest', fees: 'Fees', taxes: 'Taxes', total: 'Total payable',
    installment: 'Payment per period', expires: 'Valid until', confirm: 'Confirm plan', expired: 'The plan expired; refresh for current options', schedule: 'Repayment schedule', period: 'Period', dueDate: 'Due date', amount: 'Amount', noPlans: 'No current plans are available', amountMismatch: 'The plan amounts do not match; it cannot be confirmed'
  },
  contract: {
    title: 'Contract', view: 'Read contract', sign: 'Sign contract', continue: 'Continue signing', selectSignature: 'Upload signature image', signatureReady: 'Signing evidence is ready; you can sign the contract', revise: 'Request controlled revision', revisionPending: 'Revision recorded; confirm the plan and sign the new version', revisionReasonPlaceholder: 'Describe the reason for the revision', signing: 'Signing is in progress; confirm the result here', signed: 'Contract signed', rejected: 'Signing was not completed',
    technicalFailure: 'We could not confirm the signature; the contract is not signed', externalPending: 'Returning from an external page does not confirm signing. We will check the server.', readOnly: 'The contract is signed. Details and the plan cannot be changed through the normal flow.'
  },
  progress: {
    title: 'Order progress', order: 'Order status', delivery: 'Delivery', disbursing: 'Disbursement in progress', disbursed: 'Disbursement confirmed', failed: 'Disbursement was not completed', notStarted: 'Not started',
    repayment: 'Repayment schedule', paymentProcessing: 'The server has not confirmed the payment', notRepaying: 'Disbursement is still processing; the loan is not yet in repayment', billNo: 'Bill', principal: 'Principal', interest: 'Interest', fees: 'Fees', taxes: 'Taxes', total: 'Total', status: 'Status',
    loanSummary: 'Loan details', loanStatus: 'Loan status', loanPrincipal: 'Loan principal', loanTerm: 'Term', annualRate: 'Annual rate', catRate: 'CAT', repayMethod: 'Repayment method', disburseTime: 'Disbursement time', totalInterest: 'Total interest', totalTax: 'Total taxes', totalAmount: 'Total payable'
  },
  payment: {
    title: 'Down payment and installment payments', downPaymentTitle: 'Down payment', repaymentTitle: 'Installment payment', amount: 'Amount due', fee: 'Fee', tax: 'Tax (VAT)', received: 'Amount received', currency: 'Currency',
    channel: 'Payment channel', selectChannel: 'Select a payment channel', status: 'Payment status', paymentNo: 'Payment number', referenceNo: 'Reference number', copy: 'Copy', copied: 'Copied', paymentInstruction: 'Payment instructions',
    payUrl: 'Open payment page', validUntil: 'Valid until', expired: 'Expired', expiredHint: 'The payment instruction expired; start the payment again.', refresh: 'Refresh status', refreshAll: 'Refresh payments', query: 'Query channel',
    noPayments: 'No payments yet', createDownPayment: 'Start down payment', createRepayment: 'Start installment payment', earlyRepayment: 'Pay off early', earlyRepaymentTitle: 'Confirm early payoff', earlyRepaymentConfirm: 'Pay off all remaining balance of {amount} in one payment via {channel}? All periods and the loan document status will be updated.', earlyRepaymentConfirmAction: 'Confirm payoff', earlyRepaymentUnavailable: 'The current order status does not allow early payoff.', earlyRepaymentSettled: 'The loan document is already settled; early payoff is not needed.', earlyRepaymentNoOutstanding: 'No payable periods remain.', earlyRepaymentPendingPayment: 'An installment payment is processing or awaiting posting. Query or retry posting before paying off early.', retryPosting: 'Retry posting', period: 'Period', periodPlaceholder: 'Select a period (optional)', amountPlaceholder: 'Amount to pay',
    billNo: 'Loan document number', localPosting: 'Local posting / settlement', posting: 'Posting status', postingPending: 'Payment confirmed; local posting is still processing', postingFailed: 'Payment confirmed, but local posting failed. The status is confirmed by the server.',
    postingSuccess: 'Posted', loading: 'Checking payment status...', externalPending: 'You returned from the payment page. We are querying and recovering the result on the server; this is not a success yet.', pollStopped: 'Automatic checks stopped. The payment is still processing; refresh or query again later.',
    serverUnconfirmed: 'The server has not confirmed the payment as successful yet', success: 'Payment successful (final server confirmation)', pending: 'Payment processing', unconfirmed: 'Payment awaiting confirmation', stale: 'Could not refresh; the status is not confirmed',
    failed: 'Payment failed', expiredState: 'Payment expired', waitServer: 'A payment only counts as successful once the server confirms it in final state; returning from the channel page does not confirm it.', accepted: 'Payment request received; we will confirm the result',
    repayHint: 'After payment, the period status still depends on local posting confirmed by the server.',
    channels: { SPEI: 'SPEI transfer', OXXO: 'OXXO cash', CARD: 'Bank card', PAY_PAGE: 'Payment page' },
    statuses: { CREATED: 'Created', WAIT_PAY: 'Awaiting payment', PROCESSING: 'Processing', UNKNOWN: 'Result unknown', RECOVERING: 'Recovering status', SUCCESS: 'Payment successful', FAILED: 'Payment failed', EXPIRED: 'Expired' },
    postingStatuses: { PENDING: 'Pending', PROCESSING: 'Processing', POSTED: 'Posted', SUCCESS: 'Posted', FAILED: 'Failed' },
    manualReview: 'Manual review', manualReviewResolved: 'Payment manually reviewed; the early payoff block is lifted. The original posting failure is kept and the final status is still confirmed by the server.', manualReviewReason: 'Manual review note: {reason}',
    manualReviewStatuses: { NONE: 'Not reviewed', RESOLVED: 'Manually reviewed' }
  },
  errors: {
    REQUIRED: 'This field is required', PHONE_MX: 'Enter +52 and 10 digits', CURP: 'Enter a valid CURP format', RFC: 'Enter a valid RFC format', INE: 'INE must contain 10 to 20 letters or digits', EMAIL: 'Enter a valid email', POSTAL_CODE: 'Postal code must contain 5 digits',
    CONTACT_SAME_AS_CUSTOMER: 'The contact must use a different mobile', CONTACT_INFORMED: 'Confirm that you informed your contact', CLABE: 'CLABE must contain 18 digits', POSITIVE_AMOUNT: 'Enter an amount greater than zero', REQUIRED_FILE: 'This document is required',
    VALIDATION_FAILED: 'Review the highlighted fields', EMPTY_DRAFT: 'An empty draft cannot replace saved details', DRAFT_VERSION_CONFLICT: 'A newer draft version exists', REQUEST_FAILED: 'The operation could not be completed; try again', IMAGE_TYPE: 'Use a JPG, PNG or WebP image',
    IMAGE_EMPTY: 'The image is empty', IMAGE_TOO_LARGE: 'The image exceeds 10 MB', IMAGE_DECODE: 'We could not read the image; take another photo', IMAGE_OUTPUT_TOO_LARGE: 'The image is still too large; use a lower resolution', UPLOAD_FAILED: 'The document could not be uploaded', PLAN_EXPIRED: 'The plan expired; refresh the options', LOAD_FAILED: 'We could not recover your application', INVALID: 'Review this field', CONSENT_REQUIRED: 'Record at least one valid authorization',
    CONSENT_REVOKE_UNAVAILABLE: 'Post-submission revocation is not available yet; the authorization was not marked revoked.', IDENTITY_EVIDENCE_REQUIRED: 'The controlled document reference and hashes are missing; OCR was not started.',
    SIGN_EVIDENCE_REQUIRED: 'Controlled signing evidence is missing; the contract was not signed.', OWNERSHIP_CONFLICT: 'The response does not belong to your order; the state was not updated.', CONTRACT_URL_EXPIRED: 'The temporary contract link is invalid or expired; request a new one.', REVISION_REASON_REQUIRED: 'Enter a revision reason of up to 500 characters.', REVISION_RECOVERY_REQUIRED: 'The revision was recorded, but the new version is not confirmed yet; refresh before signing.', SUPPLEMENT_UNAVAILABLE: 'This supplement type has no controlled submission channel; no document was submitted.', SUPPLEMENT_EXPIRED: 'This supplement has expired and cannot be submitted; the risk outcome depends on the service status.', SUPPLEMENT_CONTENT_REQUIRED: 'Provide additional fields or a controlled document before submitting.', SUPPLEMENT_CONTENT_INVALID: 'Additional fields must be a valid JSON object.', CONTRACT_UNAVAILABLE: 'The service does not yet provide the amounts or resources needed to continue safely.', JOURNEY_RETRY_REQUIRED: 'We cannot recover your application progress right now. Please try again.',
    PAYMENT_AMOUNT_INVALID: 'Enter an amount greater than zero with up to two decimals', PAYMENT_CHANNEL_INVALID: 'Select a valid payment channel', PAYMENT_NOT_ALLOWED: 'The current status does not allow this payment operation', REPAYMENT_BILL_UNAVAILABLE: 'The loan document number is not available yet; the payment was not started', EARLY_REPAYMENT_PERIOD_INVALID: 'Early payoff cannot specify a period'
  },
  conflict: { title: 'Draft updated on another device', description: 'Your changes were not submitted. Recover the server version before continuing.', recover: 'Recover server version' },
  status: { PROCESSING: 'Processing', PENDING_REVIEW: 'Pending review', PASS: 'Passed', REJECT: 'Rejected', MANUAL: 'Manual review', SUPPLEMENT: 'Documents needed', TECHNICAL_FAILURE: 'Technical failure', EXPIRED: 'Expired', SIGNED: 'Signed' }
};

export const installmentZh = {
  labels: {
    progress: { requestId: '请求号', loanRequestId: '放款申请号' },
    scheduleStatus: { NOT_DUE: '未到期', DUE: '待还款', PARTIAL: '部分还款', PAID: '已还清', OVERDUE: '逾期', SETTLED: '已结清', UNPAID: '未还款', CANCELLED: '已取消' },
    loanStatus: { EFFECTIVE: '生效', REPAYING: '还款中', SETTLED: '已结清', EARLY_SETTLED: '提前结清', OVERDUE: '逾期', TERMINATED: '已终止', NOT_DISBURSED: '未放款', DISBURSING: '放款处理中' },
    repayMethod: { EQUAL_INSTALLMENT: '等额本息', EQUAL_PRINCIPAL: '等额本金', INTEREST_FIRST: '先息后本', DAILY: '随借随还' },
    submissionStatus: { PENDING: '已登记，等待受理', ACCEPTED: '已受理', PROCESSING: '处理中', REJECTED: '已拒绝', UNKNOWN: '结果未知，请按原请求号恢复' },
    contractStatus: { SIGNING: '签约处理中', SIGNED: '已签署', DISBURSED: '已放款', REVISION_PENDING: '待修订', FAILED: '签约失败', TECHNICAL_FAILURE: '无法确认签约结果', PROCESSING: '处理中', PENDING: '待处理' },
    supplementStatus: { PENDING: '待领取', CLAIMED: '已领取', IN_REVIEW: '复审中', WAITING_SUPPLEMENT: '等待补件', PENDING_SECOND_REVIEW: '待双人复核', APPROVED: '已通过', REJECTED: '已拒绝', CLOSED: '已关闭', TIMEOUT: '已超时' },
    actionStatus: { SUCCESS: '成功', REJECTED: '已拒绝', PROCESSING: '处理中', FAILED: '失败', REVISION_PENDING: '待修订', UNKNOWN: '结果未知' }
  },
  title: '分期申请', listTitle: '我的分期',
  pendingClaim: { title: '门店代客订单待认领', hint: '门店顾问使用您的手机号创建了订单，认领后即可继续办理。', claimAction: '认领订单', notFound: '订单不存在或无权访问', failed: '认领失败，请稍后重试。' }, viewJourney: '查看分期申请', orderNo: '订单号', applicationNo: '申请编号', backAccount: '返回我的账户', refresh: '刷新', retry: '重试', loading: '正在查询状态...',
  saved: '草稿已保存', saveDraft: '保存草稿', submit: '正式提交申请', next: '下一步', previous: '上一步', empty: '暂无分期申请',
  listHint: { credit: '继续办理授信', process: '查看放款进度', repayment: '查看借据与还款', journey: '查看分期详情' },
  step: { draft: '资料', identity: '核身', risk: '风险评估', plan: '分期方案', contract: '合同', down_payment: '首付', delivery: '交付', result: '结果', submitting: '提交中', supplement: '补件', disbursement: '放款', repayment: '还款', completed: '已完成', rejected: '已拒绝', cancelled: '已取消', unknown: '暂不可用' },
  section: { personal: '个人资料', address: '居住地址', employment: '工作与收入', contacts: '联系人', bank: '银行账户', documents: '证件资料', consents: '授权' },
  form: {
    name: '姓名', mobile: '手机号（+52）', curp: 'CURP', rfc: 'RFC', ine: 'INE（10-20 位字母或数字）', documentNumber: '证件号码', birthday: '出生日期', email: '邮箱（选填）', contactName: '联系人名字', contactRelationship: '与客户关系',
    contactMobile: '联系人手机号', contactInformed: '确认已告知联系人其信息被提供', state: '州', municipality: '市/区', colonia: '社区', street: '街道', exterior: '门牌号', postalCode: '邮编', employmentType: '就业类型', occupation: '职业', monthlyIncome: '月收入',
    clabe: 'CLABE（18 位数字）', bankCode: '银行代码', ineFront: 'INE 正面', ineBack: 'INE 背面', addressProof: '地址证明', incomeProof: '收入证明', bankCard: '银行卡', formal: '正式就业', informal: '非正式就业', independent: '自雇', retired: '退休'
  },
  upload: { choose: '选择图片', replace: '替换图片', uploaded: '影像已上传，保存草稿后生效', processing: '正在处理图片...', hint: '支持 JPG、PNG、WebP，不超过 10 MB，上传前移除元数据。' },
  consent: { title: '授权', privacy: '同意隐私告知以及评估申请所需的查询。', biometric: '授权为身份核验处理生物识别信息。', behaviorEvent: '授权采集本申请的行为事件（如字段修改、复制粘贴）用于风险评估。', grant: '提交授权', revoke: '撤回生物识别授权', revoked: '授权已撤回，核验已停止', required: '必须先完成所需授权' },
  verification: {
    title: '身份验证', ocr: '证件识别（OCR）', liveness: '活体检测', faceMatch: '人脸比对', start: '开始', retry: '重新核验', processing: '核验处理中，可稍后刷新或重新进入', pendingReview: '核验需要人工复核，尚未通过', pass: '核验通过', reject: '核验未通过',
    technicalFailure: '核验未能完成，申请不会被自动视为通过', expired: '核验已过期，请重新发起', notStarted: '尚未开始', required: '必需', confidence: '置信度', reviewFields: '请核对识别字段', nativeUnavailable: '当前浏览器不支持原生活体，请使用受批准 App 或已启用的 H5 渠道；本次不会标记完成。',
    untrustedOrigin: '当前来源未获授权，不能调用受保护的原生能力。', permissionDenied: '相机权限被拒绝，可开启权限或使用可用的替代渠道。', externalPending: '您已从外部核验返回，最终结果以服务端查询为准。'
  },
  risk: { title: '风险评估结果', processing: '申请评估中', pass: '评估通过', reject: '申请已拒绝', manual: '申请正在人工复审', supplement: '需要补充资料', technicalFailure: '评估暂未完成，请重新查询', due: '补件期限', submitSupplement: '提交补件', structuredContent: '可选补充字段，使用 JSON 对象，例如 {"备注":"..."}', submitted: '补件已提交，重新评估结果以服务端为准', pollStopped: '自动查询已停止，申请仍在处理中，可稍后重新查询。' },
  plan: { title: '选择分期方案', select: '选择', selected: '已选择', principal: '本金', term: '期数', months: '{n} 期', annualRate: '年利率', interest: '利息', fees: '费用', taxes: '税费', total: '应还总额', installment: '每期金额', expires: '有效期至', confirm: '确认方案', expired: '方案已过期，请刷新获取最新方案', schedule: '还款计划', period: '期次', dueDate: '到期日', amount: '金额', noPlans: '暂无有效方案', amountMismatch: '方案金额不一致，不能确认' },
  contract: { title: '合同签署', view: '查看合同', sign: '签署合同', continue: '继续签署', selectSignature: '上传签名影像', signatureReady: '签名证据已受控上传，可以签署合同', revise: '申请受控修订', revisionPending: '修订已受理，请重新确认方案并签署新版本', revisionReasonPlaceholder: '请填写修订原因', signing: '签约处理中，请在此查询结果', signed: '合同已签署', rejected: '签约未完成', technicalFailure: '暂无法确认签约结果，不能视为已签署', externalPending: '从外部页面返回不代表签约成功，将以服务端查询为准。', readOnly: '合同已签署，不能通过普通流程修改资料或方案。' },
  progress: { title: '订单进度', order: '订单状态', delivery: '交付状态', disbursing: '放款处理中', disbursed: '放款已确认', failed: '放款未完成', notStarted: '尚未开始', repayment: '还款计划', paymentProcessing: '服务端尚未确认支付结果', notRepaying: '放款仍在处理中，当前不显示还款中', billNo: '账单号', principal: '本金', interest: '利息', fees: '费用', taxes: '税费', total: '合计', status: '状态', loanSummary: '借据信息', loanStatus: '借据状态', loanPrincipal: '借据本金', loanTerm: '借款期数', annualRate: '年利率', catRate: '综合年化成本（CAT）', repayMethod: '还款方式', disburseTime: '放款时间', totalInterest: '总利息', totalTax: '总税费', totalAmount: '总应还' },
  payment: {
    title: '首付与还款支付', downPaymentTitle: '首付支付', repaymentTitle: '还款支付', amount: '应付本金', fee: '手续费', tax: '税费（IVA）', received: '实收金额', currency: '币种',
    channel: '支付渠道', selectChannel: '请选择支付渠道', status: '支付状态', paymentNo: '支付单号', referenceNo: '参考号', copy: '复制', copied: '已复制', paymentInstruction: '支付指引',
    payUrl: '打开支付页面', validUntil: '有效期至', expired: '已过期', expiredHint: '支付指令已过期，请重新发起支付。', refresh: '刷新支付状态', refreshAll: '刷新支付状态', query: '向渠道查单',
    noPayments: '暂无支付记录', createDownPayment: '发起首付支付', createRepayment: '发起还款支付', earlyRepayment: '提前还款', earlyRepaymentTitle: '提前结清确认', earlyRepaymentConfirm: '确认一次性结清全部剩余欠款 {amount}（支付渠道：{channel}）？结清后将更新全部期次和借据状态。', earlyRepaymentConfirmAction: '确认结清', earlyRepaymentUnavailable: '当前订单状态不支持提前还款。', earlyRepaymentSettled: '借据已结清，无需提前还款。', earlyRepaymentNoOutstanding: '当前没有可还期次。', earlyRepaymentPendingPayment: '存在处理中或待入账的还款支付，请先查单或重试入账后再提前还款。', retryPosting: '重试入账', period: '期次', periodPlaceholder: '选择期次（可选）', amountPlaceholder: '请输入还款金额',
    billNo: '借据号', localPosting: '入账/核销状态', posting: '入账状态', postingPending: '支付已确认，入账处理中，请以服务端核销状态为准', postingFailed: '支付已确认，但入账失败，请以服务端核销状态为准',
    postingSuccess: '已入账', loading: '正在查询支付状态...', externalPending: '您已从支付页面返回，正在向服务端查询并恢复结果，暂不视为成功。', pollStopped: '自动查询已停止，支付仍在处理中，请稍后刷新或向渠道查单。',
    serverUnconfirmed: '服务端尚未最终确认支付成功', success: '支付成功（服务端最终确认）', pending: '支付处理中', unconfirmed: '支付待确认', stale: '支付状态刷新失败，当前未确认',
    failed: '支付失败', expiredState: '支付已过期', waitServer: '支付结果以服务端最终确认及核销状态为准，从渠道页面返回不代表成功。', accepted: '支付请求已受理，正在确认结果',
    repayHint: '支付成功后仍需等待服务端完成核销，期次状态以还款计划为准。',
    channels: { SPEI: 'SPEI 转账', OXXO: 'OXXO 现金', CARD: '银行卡', PAY_PAGE: '支付页' },
    statuses: { CREATED: '已创建', WAIT_PAY: '待支付', PROCESSING: '处理中', UNKNOWN: '结果未知', RECOVERING: '查单恢复中', SUCCESS: '支付成功', FAILED: '支付失败', EXPIRED: '已过期' },
    postingStatuses: { PENDING: '待入账', PROCESSING: '入账处理中', POSTED: '已入账', SUCCESS: '已入账', FAILED: '入账失败' },
    manualReview: '人工核对', manualReviewResolved: '该支付已人工核对，提前还款阻塞已解除；原入账失败状态仍保留，最终核销以服务端为准。', manualReviewReason: '人工核对说明：{reason}',
    manualReviewStatuses: { NONE: '未人工核对', RESOLVED: '已人工核对' }
  },
  errors: {
    REQUIRED: '此项必填', PHONE_MX: '请输入 +52 和 10 位手机号', CURP: 'CURP 格式不正确', RFC: 'RFC 格式不正确', INE: 'INE 必须为 10-20 位字母或数字', EMAIL: '邮箱格式不正确', POSTAL_CODE: '邮编必须为 5 位数字', CONTACT_SAME_AS_CUSTOMER: '联系人手机号不能与客户相同', CONTACT_INFORMED: '请确认已告知联系人', CLABE: 'CLABE 必须为 18 位数字', POSITIVE_AMOUNT: '请输入大于零的金额', REQUIRED_FILE: '请上传此证件',
    VALIDATION_FAILED: '请检查标记的字段', EMPTY_DRAFT: '空草稿不能覆盖已保存资料', DRAFT_VERSION_CONFLICT: '草稿存在更新版本', REQUEST_FAILED: '操作未完成，请重试', IMAGE_TYPE: '请使用 JPG、PNG 或 WebP 图片', IMAGE_EMPTY: '图片为空', IMAGE_TOO_LARGE: '图片超过 10 MB', IMAGE_DECODE: '无法读取图片，请重新拍摄', IMAGE_OUTPUT_TOO_LARGE: '处理后图片仍过大，请降低分辨率', UPLOAD_FAILED: '证件上传失败', PLAN_EXPIRED: '方案已过期，请刷新', LOAD_FAILED: '无法恢复申请', INVALID: '请检查此字段', CONSENT_REQUIRED: '请至少登记一项有效授权',
    CONSENT_REVOKE_UNAVAILABLE: '提交后的授权撤回尚未开放，本次不会标记为已撤回。', IDENTITY_EVIDENCE_REQUIRED: '缺少受控证件引用及哈希，未发起 OCR。',
    SIGN_EVIDENCE_REQUIRED: '缺少受控签约证据，合同未签署。', OWNERSHIP_CONFLICT: '响应与当前订单归属不一致，未更新状态。', CONTRACT_URL_EXPIRED: '合同临时地址无效或已过期，请重新获取。', REVISION_REASON_REQUIRED: '请填写不超过 500 字的修订原因。', REVISION_RECOVERY_REQUIRED: '修订已登记，但尚未查询到新合同版本，请刷新后再签署。', SUPPLEMENT_UNAVAILABLE: '此补件类型暂无受控提交渠道，未提交任何资料。', SUPPLEMENT_EXPIRED: '该补件已到期，不能提交；风险结果以服务状态为准。', SUPPLEMENT_CONTENT_REQUIRED: '请填写补充字段或选择受控材料后再提交。', SUPPLEMENT_CONTENT_INVALID: '补充字段必须是有效的 JSON 对象。', CONTRACT_UNAVAILABLE: '服务端尚未提供安全继续所需的金额或资源。', JOURNEY_RETRY_REQUIRED: '暂时无法恢复申请进度，请稍后重试。',
    PAYMENT_AMOUNT_INVALID: '请输入大于零且最多两位小数的金额', PAYMENT_CHANNEL_INVALID: '请选择有效的支付渠道', PAYMENT_NOT_ALLOWED: '当前状态不允许此支付操作', REPAYMENT_BILL_UNAVAILABLE: '借据号尚不可用，未发起还款支付', EARLY_REPAYMENT_PERIOD_INVALID: '提前结清不能指定期次'
  },
  conflict: { title: '草稿已在其他设备更新', description: '本次修改未提交，请先恢复服务端版本再继续。', recover: '恢复服务端版本' },
  status: { PROCESSING: '处理中', PENDING_REVIEW: '待复核', PASS: '通过', REJECT: '拒绝', MANUAL: '人工复审', SUPPLEMENT: '待补件', TECHNICAL_FAILURE: '技术失败', EXPIRED: '已过期', SIGNED: '已签署' }
};
