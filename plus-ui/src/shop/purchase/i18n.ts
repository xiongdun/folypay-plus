export const purchaseEs = {
  continueCredit: 'Continuar con la solicitud a plazos',
  myInstallments: 'Mis plazos y pagos',
  labels: {
    nextAction: {
      COMPLETED: 'Completado', CLOSED: 'Cerrado', GENERATE_VISIT_PASS: 'Generar código de llegada', WAIT_STAFF_ORDER: 'Esperando a que la sucursal cree el pedido',
      CONFIRM_DELIVERY: 'Confirmar entrega', WAIT_LOAN_RESULT: 'Esperando el resultado del desembolso', EXCEPTION_REVIEW: 'Excepción pendiente de revisión', WAIT_STAFF_DELIVERY: 'Esperando la entrega en sucursal',
      CONFIRM_COLLECTION: 'Confirmar cobro', QUERY_PAYMENT: 'Consultar resultado del pago', WAIT_STAFF_OR_PAY_ONLINE: 'Esperando a la sucursal o pago en línea',
      COMPLETE_IDENTITY: 'Completar verificación de identidad', SUBMIT_APPLICATION: 'Enviar solicitud de crédito', CONFIRM_OFFER: 'Confirmar oferta de crédito', SIGN_CONTRACT: 'Firmar contrato',
      PAY_DOWN_PAYMENT: 'Pagar enganche', RENEW_OFFER: 'Obtener un nuevo plan', CANCEL_AND_CHOOSE_OTHER: 'Cancelar y elegir otra opción', WAIT_CREDIT_RESULT: 'Esperando resultado de crédito', WAIT_CREDIT_DRAFT: 'Completa la solicitud de crédito'
    },
    collectionStatus: {
      WAIT_CONFIRM: 'Esperando confirmación del cliente', CREATED: 'Creado', WAIT_PAY: 'Pendiente de pago', PROCESSING: 'En proceso', UNKNOWN: 'Resultado desconocido',
      RECOVERING: 'Recuperando consulta', SUCCESS: 'Cobro exitoso', FAILED: 'Cobro fallido', EXPIRED: 'Vencido', VOID: 'Anulado'
    },
    deliveryStatus: { WAIT_CUSTOMER_CONFIRM: 'Esperando confirmación del cliente', CONFIRMED: 'Confirmado', REJECTED: 'Rechazado', CANCELLED: 'Cancelado', UNKNOWN: 'Resultado desconocido' },
    refundStatus: { REGISTERED: 'Registrado', PROCESSING: 'En proceso', SUCCESS: 'Reembolso exitoso', FAILED: 'Reembolso fallido', CANCELLED: 'Anulado', UNKNOWN: 'Resultado desconocido' },
    channel: { CASH: 'Efectivo', EXTERNAL_POS: 'Terminal POS de la sucursal', CARD: 'Tarjeta bancaria', SPEI: 'Transferencia SPEI', OXXO: 'Efectivo OXXO', PAY_PAGE: 'Página de pago' },
    creditNextStep: {
      IDENTITY: 'Verificación de identidad', FILL_DRAFT: 'Completa tus datos personales', SUBMIT: 'Completa y envía la solicitud', RISK: 'Esperando evaluación de riesgo', CONFIRM: 'Confirma la oferta de crédito', SIGN: 'Firma el contrato',
      DOWNLOAD_CONTRACT: 'Descargar el contrato', DOWN_PAYMENT: 'Pagar el enganche', DELIVERY: 'Esperando entrega en sucursal', OFFER_UNAVAILABLE: 'Oferta no disponible', REJECTED: 'Rechazado', UNKNOWN: 'Resultado desconocido'
    },
    loanStatus: {
      DISBURSING: 'Esperando el resultado del desembolso', REPAYING: 'Desembolso completado, en pagos', COMPLETED: 'Desembolsado y liquidado', LOAN_REJECTED: 'Desembolso rechazado, excepción pendiente de revisión'
    },
    exception: { DELIVERED_LOAN_REJECTED: 'Entregado pero uso de crédito rechazado', DUPLICATE_COLLECTION_SUCCESS: 'Se detectó un cobro exitoso duplicado' },
    riskResult: { PASS: 'Aprobado', REJECT: 'Rechazado', MANUAL: 'Revisión manual', SUPPLEMENT: 'Documentos adicionales', PROCESSING: 'En evaluación', TECHNICAL_FAILURE: 'Error técnico en la evaluación' },
    versionStatus: { DRAFT: 'Borrador', FROZEN: 'Congelada', OFFERED: 'Oferta disponible', CONFIRMED: 'Oferta confirmada', SIGNED: 'Firmada', REJECTED: 'Rechazada', BLOCKED: 'Bloqueada', SUPERSEDED: 'Reemplazada' }
  },
  credit: {
    title: 'Solicitud de crédito',
    notFound: 'No encontramos este pedido o no tienes acceso',
    notFoundHint: 'Inicia sesión con el mismo celular usado en la tienda y vuelve a abrir el enlace de invitación.',
    selectPlan: {
      title: 'Elige enganche y plazo',
      hint: 'La evaluación fue aprobada. Elige el enganche y el plazo para generar tu plan definitivo antes de confirmarlo.',
      goodsPrice: 'Precio del vehículo',
      minDownPayment: 'Enganche mínimo',
      financedAmount: 'Monto a financiar',
      downPayment: 'Enganche',
      term: 'Plazo (meses)',
      submit: 'Generar plan',
      required: 'Debes elegir enganche y plazo antes de confirmar el plan.',
      downPaymentRequired: 'El enganche debe ser mayor que 0',
      downPaymentInvalid: 'El enganche debe ser al menos {min}',
      downPaymentTooHigh: 'El enganche debe ser menor al precio del vehículo',
      applyAmountInvalid: 'El monto a financiar debe estar entre {min} y {max}',
      termInvalid: 'El plazo debe estar entre {min} y {max} meses',
      selected: 'Plan generado. Revísalo y confírmalo.',
      failed: 'No se pudo generar el plan: {message}'
    },
    sectionDocsAuths: 'Documentos y autorizaciones',
    consent: 'He leído y acepto la autorización de crédito y el tratamiento de mis datos personales',
    behaviorConsent: 'Autorizo la recopilación de eventos de comportamiento de esta solicitud para la evaluación de riesgo',
    identityHint: 'Sube primero el documento por ambos lados. OCR usa el frente del documento; la prueba de vida y la comparación facial se envían con la evidencia controlada capturada por la app.',
    identityFlow: {
      documentTitle: 'Subir identificación', documentHint: 'Sube el frente y reverso de tu INE o documento de identidad.', documentsRequired: 'Completa primero ambas caras del documento.',
      ocrTitle: 'Reconocer documento', ocrHint: 'Revisa los datos extraídos antes de continuar.', runOcr: 'Iniciar reconocimiento', ocrRequired: 'Completa el reconocimiento del documento.', ocrPassed: 'Documento reconocido correctamente',
      livenessTitle: 'Prueba de vida', livenessHint: 'Coloca tu rostro dentro del marco y sigue la animación de captura.', startLiveness: 'Iniciar prueba de vida', livenessRequired: 'Completa primero la prueba de vida.', livenessPassed: 'Prueba de vida aprobada',
      faceTitle: 'Comparación facial', faceHint: 'Compararemos tu rostro con la fotografía del documento.', startFaceMatch: 'Iniciar comparación facial', faceMatched: 'Identidad confirmada correctamente',
      livenessDialogTitle: 'Captura de prueba de vida', captureReady: 'Listo para capturar', capturing: 'Capturando y verificando…', captureHint: 'Mantén el rostro centrado, con buena luz y sin cubrir ojos ni rostro.', captureAction: 'Capturar y verificar',
      faceDialogTitle: 'Comparación de identidad', idPhoto: 'Foto del documento', liveFace: 'Rostro capturado', readyCompare: 'Listo para comparar', comparing: 'Comparando rasgos faciales…', compareHint: 'Confirma que el rostro capturado corresponde a la identidad del documento.', compareAction: 'Comparar rostro',
      externalPending: 'Continúa la verificación en la ventana externa y vuelve a consultar el estado.', fields: { documentType: 'Tipo de documento', documentNumber: 'Número de documento' }
    },
    identityConfirm: {
      title: 'Verificación de identidad completada',
      hint: 'Confirma para enviar formalmente esta solicitud e iniciar la evaluación de riesgo.',
      action: 'Confirmar y enviar solicitud'
    },
    runOcr: 'Ejecutar OCR',
    submitLiveness: 'Enviar verificación de vida',
    submitFaceMatch: 'Enviar comparación facial',
    confirmVersion: 'Confirmar esta versión de la oferta',
    contractMeta: 'Contrato {id}, versión {version}.',
    signExpires: 'Fecha límite para firmar',
    contractReader: {
      title: 'Contrato de crédito al consumo a plazos',
      hint: 'Desliza y lee el contrato hasta el final para habilitar la carga de tu firma.',
      completed: 'Lectura completada. Ya puedes cargar tu firma.',
      uploadLocked: 'Primero lee el contrato completo',
      signLocked: 'Completa la lectura del contrato antes de firmar',
      loadFailed: 'No se pudo cargar el contrato. Actualiza e inténtalo de nuevo.'
    },
    signWithEvidence: 'Firmar con la evidencia de firma cargada',
    recoverPayment: 'Consultar el resultado del pago original',
    waiting: 'En espera',
    draftPending: 'La solicitud de crédito se está preparando. Actualiza en unos momentos.',
    loadFailed: 'No se pudo cargar: {message}',
    tryLater: 'Inténtalo de nuevo más tarde',
    fileUploaded: 'Archivo cargado',
    uploadHint: 'Compatible con imágenes JPG, PNG y WebP',
    uploadFailed: 'Error al cargar: {message}',
    uploadFailedShort: 'Error al cargar',
    signatureUploaded: 'Evidencia de firma cargada',
    completeFields: 'Completa los datos: {errors}',
    draftSavedHint: 'Borrador guardado. Completa la verificación de identidad y envía la solicitud.',
    saveAndVerify: 'Guardar y verificar identidad',
    draftSavedPartial: 'Borrador guardado. Puedes seguir completando los datos.',
    saveFailed: 'Error al guardar: {message}',
    submitted: 'Solicitud enviada; esperando la evaluación de riesgo',
    submitFailed: 'Error al enviar: {message}',
    uploadFrontFirst: 'Sube primero el frente del documento',
    missingLivenessEvidence: 'Falta la evidencia de prueba de vida',
    finishLivenessFirst: 'Completa primero la verificación de vida',
    identitySubmitted: 'Verificación enviada. Completa la captura y actualiza el estado aquí.',
    identityFailed: 'Error en la verificación: {message}',
    offerConfirmed: 'Oferta confirmada',
    confirmFailed: 'Error al confirmar: {message}',
    uploadSignatureFirst: 'Sube primero la evidencia de firma',
    signed: 'Contrato firmado y vigente',
    signFailed: 'Error al firmar: {message}',
    paymentStarted: 'Pago iniciado; prevalece el resultado final',
    paymentSuccess: 'Pago del enganche completado',
    paymentStartFailed: 'No se pudo iniciar el enganche: {message}',
    recoverFailed: 'No se pudo consultar; inténtalo de nuevo más tarde',
    back: 'Volver al proceso',
    vehicleEvidence: {
      title: 'Fotos del vehículo',
      hint: 'Sube la foto del grabado y las cuatro vistas (frente, parte trasera, lado izquierdo y lado derecho) para que la sucursal pueda entregar el vehículo.',
      types: { STAMP: 'Foto del grabado', FRONT: 'Foto del frente', REAR: 'Foto de la parte trasera', LEFT: 'Foto del lado izquierdo', RIGHT: 'Foto del lado derecho' },
      missing: 'Faltan fotos obligatorias: {items}',
      complete: 'Las fotos obligatorias del vehículo están completas.',
      uploaded: 'Foto guardada, la sucursal ya puede verla.',
      uploadFailed: 'No se pudo subir o guardar la foto: {message}',
      loadFailed: 'No se pudieron cargar las fotos: {message}'
    },
    offer: {
      approvalResult: 'Resultado de evaluación',
      title: 'Crédito aprobado',
      description: 'Revisa el plan aprobado y confírmalo para continuar con la firma del contrato.',
      approvedAmount: 'Monto aprobado',
      term: 'Plazo',
      annualRate: 'Tasa anual',
      applicationNo: 'Solicitud',
      planVersion: 'Versión del plan',
      expired: 'El plan aprobado venció. Si la opción está disponible, puedes obtener un nuevo plan.',
      unavailable: 'El plan aprobado aún no está disponible. Actualiza e inténtalo de nuevo.',
      renew: 'Obtener nuevo plan',
      renewed: 'Se generó un nuevo plan. Revísalo y confírmalo.',
      renewFailed: 'No se pudo obtener otro plan: {message}'
    },
    result: {
      applicationNo: 'Solicitud',
      reviewStatus: 'Estado de revisión',
      supplementDeadline: 'Fecha límite para completar',
      processing: {
        title: 'Estamos evaluando tu solicitud',
        description: 'Puedes actualizar el estado en unos momentos; no necesitas enviar la solicitud de nuevo.'
      },
      manual: {
        title: 'Tu solicitud está en revisión manual',
        description: 'Un revisor está verificando tu información. Consulta aquí las actualizaciones.'
      },
      supplement: {
        title: 'Necesitamos documentos adicionales',
        description: 'Para continuar con la evaluación, prepara la información solicitada.',
        requiredDocuments: 'Documentos o información requeridos',
        supplementEmpty: 'El equipo de revisión indicará los documentos necesarios en breve.',
        supplementNote: 'Cuando tengas los materiales listos, actualiza esta página para consultar el avance de la revisión.',
        supplementItems: { income: 'Comprobante de ingresos', identity: 'Comprobante de identidad', address: 'Comprobante de domicilio', employment: 'Comprobante laboral', other: 'Información adicional' }
      },
      rejected: {
        title: 'La solicitud de crédito no fue aprobada',
        description: 'Esta solicitud no cumple las condiciones actuales de evaluación. Puedes volver al proceso para consultar otras formas de pago.'
      },
      technicalFailure: {
        title: 'No pudimos completar la evaluación',
        description: 'Esto no significa que tu solicitud haya sido rechazada. Actualiza en unos momentos para volver a consultar.'
      },
      blocked: {
        title: 'No se generó un plan disponible',
        description: 'La solicitud no cumple las condiciones del plan a plazos actual. Vuelve al proceso para consultar otras opciones.'
      },
      offerUnavailable: {
        title: 'El plan actual ya no está disponible',
        expired: 'El plan venció. Vuelve al proceso para consultar otras opciones.',
        replaced: 'El plan fue reemplazado por uno nuevo. Actualiza para consultar el plan vigente.',
        cancelled: 'El plan fue cancelado. Vuelve al proceso para consultar otras opciones.',
        unavailable: 'El plan ya no puede confirmarse. Vuelve al proceso para consultar otras opciones.'
      },
      unknown: {
        title: 'Solicitud en proceso',
        description: 'Actualiza la página para consultar el estado más reciente.'
      }
    }
  },
  title: 'Compra en tienda', notFound: 'No encontramos este proceso', processNo: 'Proceso',
  nextAction: 'Siguiente acción',
  visitPass: 'Código de llegada', expires: 'Vence', showStaff: 'Muestra este código al personal de la sucursal.',
  refreshPass: 'Generar nuevo código', createPass: 'Generar código de llegada',
  order: 'Pedido', full: 'Pago completo', installment: 'Pago a plazos', status: 'Estado',
  offline: 'En sucursal', online: 'En línea', confirmReceipt: 'Confirmar cobro', reject: 'Rechazar',
  refreshStatus: 'Actualizar estado', payOnline: 'Pagar en línea',
  creditStep: 'Siguiente paso de financiamiento', loanStep: 'Progreso del desembolso', confirmOffer: 'Confirmar oferta', fillProfile: 'Completar solicitud',
  payDownPayment: 'Pagar enganche', delivery: 'Entrega', confirmDelivery: 'Confirmar recepción',
  confirmDeliveryHint: 'La tienda registró la entrega. Confirma que recibiste el producto.', deliveryConfirmed: 'Recepción del producto confirmada',
  refund: 'Reembolso', confirmRefund: 'Confirmar reembolso', refresh: 'Actualizar',
  loadFailed: 'No se pudo cargar el proceso', operationFailed: 'No se pudo completar la acción',
  retryLoan: 'Reintentar desembolso', loanRetrySubmitted: 'Desembolso reintentado; actualiza en unos momentos',
  viewLoanRepayment: 'Ver pagaré y plan de pagos',
  followProvider: 'Continúa en la página de pago y actualiza aquí el estado.',
  onlinePaymentSuccess: 'Pago en línea completado',
  selectStore: 'Primero elige una sucursal', appointment: 'Visitar sucursal', buyInStore: 'Comprar en sucursal',
  startFailed: 'No se pudo iniciar el proceso de compra. Inténtalo de nuevo más tarde.',
  orderPickupCode: 'Código de recogida', orderPickupCodeHint: 'Muestra este código al personal de la sucursal al recoger tu pedido.',
  customerNextStep: {
    title: 'Siguiente paso',
    WAIT_STAFF_COLLECTION: 'Esperando a que la sucursal registre el cobro o elige pago en línea',
    CONFIRM_COLLECTION: 'La sucursal registró un cobro. Confirma si ya pagaste',
    WAIT_STAFF_DELIVERY: 'Cobro confirmado. Esperando a que la sucursal registre la entrega',
    CONFIRM_DELIVERY: 'La sucursal registró la entrega. Confirma que recibiste el producto',
    COMPLETED: 'El pedido y el proceso están completados',
    CANCELLED: 'El pedido fue cancelado'
  },
  creditNextHint: 'Completa la verificación, solicitud, firma o enganche según el siguiente paso. El personal no puede hacerlo por ti.',
  stage: { INTENT: 'Por visitar', AT_STORE: 'En sucursal', IN_TRADE: 'En proceso', EXCEPTION: 'Requiere revisión' }
};

export const purchaseEn = {
  continueCredit: 'Continue installment application',
  myInstallments: 'My installments and payments',
  labels: {
    nextAction: {
      COMPLETED: 'Completed', CLOSED: 'Closed', GENERATE_VISIT_PASS: 'Generate arrival pass', WAIT_STAFF_ORDER: 'Waiting for the store to create an order',
      CONFIRM_DELIVERY: 'Confirm delivery', WAIT_LOAN_RESULT: 'Waiting for the disbursement result', EXCEPTION_REVIEW: 'Exception requires review', WAIT_STAFF_DELIVERY: 'Waiting for the store to deliver',
      CONFIRM_COLLECTION: 'Confirm payment receipt', QUERY_PAYMENT: 'Check payment result', WAIT_STAFF_OR_PAY_ONLINE: 'Waiting for the store or pay online',
      COMPLETE_IDENTITY: 'Complete identity verification', SUBMIT_APPLICATION: 'Submit credit application', CONFIRM_OFFER: 'Confirm credit offer', SIGN_CONTRACT: 'Sign the contract',
      PAY_DOWN_PAYMENT: 'Pay the down payment', RENEW_OFFER: 'Get a new plan', CANCEL_AND_CHOOSE_OTHER: 'Cancel and choose another option', WAIT_CREDIT_RESULT: 'Waiting for the credit result', WAIT_CREDIT_DRAFT: 'Complete the credit application'
    },
    collectionStatus: {
      WAIT_CONFIRM: 'Awaiting customer confirmation', CREATED: 'Created', WAIT_PAY: 'Awaiting payment', PROCESSING: 'Processing', UNKNOWN: 'Result unknown',
      RECOVERING: 'Recovering status', SUCCESS: 'Payment received', FAILED: 'Payment failed', EXPIRED: 'Expired', VOID: 'Voided'
    },
    deliveryStatus: { WAIT_CUSTOMER_CONFIRM: 'Awaiting customer confirmation', CONFIRMED: 'Confirmed', REJECTED: 'Rejected', CANCELLED: 'Cancelled', UNKNOWN: 'Result unknown' },
    refundStatus: { REGISTERED: 'Registered', PROCESSING: 'Processing', SUCCESS: 'Refund successful', FAILED: 'Refund failed', CANCELLED: 'Cancelled', UNKNOWN: 'Result unknown' },
    channel: { CASH: 'Cash', EXTERNAL_POS: 'Store POS', CARD: 'Bank card', SPEI: 'SPEI transfer', OXXO: 'OXXO cash', PAY_PAGE: 'Payment page' },
    creditNextStep: {
      IDENTITY: 'Identity verification', FILL_DRAFT: 'Complete your personal profile', SUBMIT: 'Complete and submit the application', RISK: 'Awaiting risk assessment', CONFIRM: 'Confirm credit offer', SIGN: 'Sign the contract',
      DOWNLOAD_CONTRACT: 'Download the contract', DOWN_PAYMENT: 'Pay the down payment', DELIVERY: 'Waiting for store delivery', OFFER_UNAVAILABLE: 'Offer unavailable', REJECTED: 'Rejected', UNKNOWN: 'Result unknown'
    },
    loanStatus: {
      DISBURSING: 'Waiting for the disbursement result', REPAYING: 'Disbursed, in repayment', COMPLETED: 'Disbursed and fully repaid', LOAN_REJECTED: 'Disbursement rejected, exception requires review'
    },
    exception: { DELIVERED_LOAN_REJECTED: 'Delivered but credit utilization rejected', DUPLICATE_COLLECTION_SUCCESS: 'Duplicate successful collection detected' },
    riskResult: { PASS: 'Approved', REJECT: 'Rejected', MANUAL: 'Manual review', SUPPLEMENT: 'More documents required', PROCESSING: 'Assessing', TECHNICAL_FAILURE: 'Assessment technical failure' },
    versionStatus: { DRAFT: 'Draft', FROZEN: 'Frozen', OFFERED: 'Offer available', CONFIRMED: 'Offer confirmed', SIGNED: 'Signed', REJECTED: 'Rejected', BLOCKED: 'Blocked', SUPERSEDED: 'Superseded' }
  },
  credit: {
    title: 'Credit application',
    notFound: 'This order was not found or you do not have access',
    notFoundHint: 'Sign in with the same mobile used in the store and open the invitation link again.',
    selectPlan: {
      title: 'Choose down payment and term',
      hint: 'Your assessment passed. Choose the down payment and term to generate your final plan before confirming.',
      goodsPrice: 'Vehicle price',
      minDownPayment: 'Minimum down payment',
      financedAmount: 'Amount to finance',
      downPayment: 'Down payment',
      term: 'Term (months)',
      submit: 'Generate plan',
      required: 'Choose down payment and term before confirming the plan.',
      downPaymentRequired: 'Down payment must be greater than 0',
      downPaymentInvalid: 'Down payment must be at least {min}',
      downPaymentTooHigh: 'Down payment must be less than the vehicle price',
      applyAmountInvalid: 'Financed amount must be between {min} and {max}',
      termInvalid: 'Term must be between {min} and {max} months',
      selected: 'Plan generated. Review and confirm it.',
      failed: 'Could not generate the plan: {message}'
    },
    sectionDocsAuths: 'Documents and authorizations',
    consent: 'I have read and agree to the credit and personal data processing authorization',
    behaviorConsent: 'I authorize collecting behavior events from this application for risk assessment',
    identityHint: 'Upload both sides of your ID first. OCR uses the front of the ID; liveness and face match are submitted with the controlled evidence returned by native capture.',
    identityFlow: {
      documentTitle: 'Upload identification', documentHint: 'Upload the front and back of your ID document.', documentsRequired: 'Upload both sides of the document first.',
      ocrTitle: 'Recognize document', ocrHint: 'Review the extracted information before continuing.', runOcr: 'Start recognition', ocrRequired: 'Complete document recognition first.', ocrPassed: 'Document recognized successfully',
      livenessTitle: 'Liveness check', livenessHint: 'Place your face inside the frame and follow the capture animation.', startLiveness: 'Start liveness check', livenessRequired: 'Complete the liveness check first.', livenessPassed: 'Liveness check passed',
      faceTitle: 'Face comparison', faceHint: 'We will compare your face with the photo on your ID.', startFaceMatch: 'Start face comparison', faceMatched: 'Identity confirmed successfully',
      livenessDialogTitle: 'Liveness capture', captureReady: 'Ready to capture', capturing: 'Capturing and verifying…', captureHint: 'Keep your face centered in good light and do not cover your eyes or face.', captureAction: 'Capture and verify',
      faceDialogTitle: 'Identity comparison', idPhoto: 'Document photo', liveFace: 'Captured face', readyCompare: 'Ready to compare', comparing: 'Comparing facial features…', compareHint: 'Confirm that the captured face matches the identity document.', compareAction: 'Compare face',
      externalPending: 'Continue verification in the external window, then refresh this status.', fields: { documentType: 'Document type', documentNumber: 'Document number' }
    },
    identityConfirm: {
      title: 'Identity verification complete',
      hint: 'Confirm to formally submit this application and begin the risk assessment.',
      action: 'Confirm and submit application'
    },
    runOcr: 'Run OCR',
    submitLiveness: 'Submit liveness verification',
    submitFaceMatch: 'Submit face match verification',
    confirmVersion: 'Confirm this offer version',
    contractMeta: 'Contract number {id}, version {version}.',
    signExpires: 'Signing deadline',
    contractReader: {
      title: 'Mexican consumer installment credit agreement',
      hint: 'Scroll through and read the entire agreement to enable signature upload.',
      completed: 'Reading completed. You can now upload your signature.',
      uploadLocked: 'Read the full agreement first',
      signLocked: 'Complete the agreement reading before signing',
      loadFailed: 'The agreement could not be loaded. Refresh and try again.'
    },
    signWithEvidence: 'Sign with the uploaded signing evidence',
    recoverPayment: 'Check the original payment result',
    waiting: 'Waiting for processing',
    draftPending: 'Your credit application is being prepared. Refresh again shortly.',
    loadFailed: 'Could not load: {message}',
    tryLater: 'Please try again later',
    fileUploaded: 'File uploaded',
    uploadHint: 'Supports JPG, PNG and WebP images',
    uploadFailed: 'Upload failed: {message}',
    uploadFailedShort: 'Upload failed',
    signatureUploaded: 'Signing evidence uploaded',
    completeFields: 'Complete the required fields: {errors}',
    draftSavedHint: 'Draft saved. Complete identity verification before submitting.',
    saveAndVerify: 'Save and verify identity',
    draftSavedPartial: 'Draft saved. You can continue filling in the remaining fields.',
    saveFailed: 'Save failed: {message}',
    submitted: 'Application submitted; awaiting risk assessment',
    submitFailed: 'Submission failed: {message}',
    uploadFrontFirst: 'Upload the front of your ID first',
    missingLivenessEvidence: 'Liveness evidence is missing',
    finishLivenessFirst: 'Complete liveness verification first',
    identitySubmitted: 'Verification submitted. Complete the capture and come back to refresh the status.',
    identityFailed: 'Verification failed: {message}',
    offerConfirmed: 'Offer confirmed',
    confirmFailed: 'Confirmation failed: {message}',
    uploadSignatureFirst: 'Upload the signing evidence first',
    signed: 'Contract signed and effective',
    signFailed: 'Signing failed: {message}',
    paymentStarted: 'Payment started; the final result prevails',
    paymentSuccess: 'Down payment completed',
    paymentStartFailed: 'Could not start the down payment: {message}',
    recoverFailed: 'Could not check the payment; please try again later',
    back: 'Back to process',
    vehicleEvidence: {
      title: 'Vehicle photos',
      hint: 'Upload the stamp photo and the four exterior views (front, rear, left and right) so the store can hand over the vehicle.',
      types: { STAMP: 'Stamp photo', FRONT: 'Front photo', REAR: 'Rear photo', LEFT: 'Left side photo', RIGHT: 'Right side photo' },
      missing: 'Required photos missing: {items}',
      complete: 'Required vehicle photos are complete.',
      uploaded: 'Photo saved and visible to the store.',
      uploadFailed: 'Could not upload or save the photo: {message}',
      loadFailed: 'Could not load vehicle photos: {message}'
    },
    offer: {
      approvalResult: 'Assessment result',
      title: 'Credit approved',
      description: 'Review the approved installment plan and confirm it to continue to contract signing.',
      approvedAmount: 'Approved amount',
      term: 'Term',
      annualRate: 'Annual rate',
      applicationNo: 'Application',
      planVersion: 'Plan version',
      expired: 'The approved plan expired. If available, you can get a new plan.',
      unavailable: 'The approved plan is not available yet. Refresh and try again.',
      renew: 'Get a new plan',
      renewed: 'A new plan was generated. Review and confirm it.',
      renewFailed: 'Could not get another plan: {message}'
    },
    result: {
      applicationNo: 'Application',
      reviewStatus: 'Review status',
      supplementDeadline: 'Deadline to complete',
      processing: {
        title: 'We are assessing your application',
        description: 'You can refresh the status shortly; you do not need to submit the application again.'
      },
      manual: {
        title: 'Your application is under manual review',
        description: 'A reviewer is checking your information. Check here for updates.'
      },
      supplement: {
        title: 'Additional documents are needed',
        description: 'Prepare the requested information so the assessment can continue.',
        requiredDocuments: 'Required documents or information',
        supplementEmpty: 'The review team will specify the required documents shortly.',
        supplementNote: 'When your materials are ready, refresh this page to check the review progress.',
        supplementItems: { income: 'Proof of income', identity: 'Proof of identity', address: 'Proof of address', employment: 'Proof of employment', other: 'Additional information' }
      },
      rejected: {
        title: 'Your credit application was not approved',
        description: 'This application does not meet the current assessment conditions. You can return to the process to check other payment options.'
      },
      technicalFailure: {
        title: 'We could not complete the assessment',
        description: 'This does not mean your application was rejected. Refresh shortly to check again.'
      },
      blocked: {
        title: 'No available plan was generated',
        description: 'The application does not meet the current installment plan conditions. Return to the process to check other options.'
      },
      offerUnavailable: {
        title: 'The current plan is no longer available',
        expired: 'The plan expired. Go back to the process to check other options.',
        replaced: 'The plan was replaced by a new one. Refresh to check the current plan.',
        cancelled: 'The plan was cancelled. Go back to the process to check other options.',
        unavailable: 'The plan can no longer be confirmed. Go back to the process to check other options.'
      },
      unknown: {
        title: 'Application in progress',
        description: 'Refresh the page to check the latest status.'
      }
    }
  },
  title: 'In-store purchase', notFound: 'This process was not found', processNo: 'Process',
  nextAction: 'Next action',
  visitPass: 'Arrival code', expires: 'Expires', showStaff: 'Show this code to the store staff.',
  refreshPass: 'Generate a new code', createPass: 'Generate arrival code',
  order: 'Order', full: 'Full payment', installment: 'Installments', status: 'Status',
  offline: 'In store', online: 'Online', confirmReceipt: 'Confirm receipt of payment', reject: 'Reject',
  refreshStatus: 'Refresh status', payOnline: 'Pay online',
  creditStep: 'Next financing step', loanStep: 'Disbursement progress', confirmOffer: 'Confirm offer', fillProfile: 'Complete application',
  payDownPayment: 'Pay down payment', delivery: 'Delivery', confirmDelivery: 'Confirm receipt',
  confirmDeliveryHint: 'The store registered the delivery. Please confirm that you received the product.', deliveryConfirmed: 'Product receipt confirmed',
  refund: 'Refund', confirmRefund: 'Confirm refund', refresh: 'Refresh',
  loadFailed: 'Could not load this process', operationFailed: 'Could not complete this action',
  retryLoan: 'Retry disbursement', loanRetrySubmitted: 'Disbursement retried; refresh in a moment',
  viewLoanRepayment: 'View loan and repayment plan',
  followProvider: 'Continue on the payment page and refresh the status here.',
  onlinePaymentSuccess: 'Online payment completed',
  selectStore: 'Choose a store first', appointment: 'Visit a store', buyInStore: 'Buy in store',
  startFailed: 'Could not start the purchase flow. Please try again later.',
  orderPickupCode: 'Pickup code', orderPickupCodeHint: 'Show this pickup code to store staff when collecting your order.',
  customerNextStep: {
    title: 'Next step',
    WAIT_STAFF_COLLECTION: 'Waiting for the store to register payment, or choose online payment',
    CONFIRM_COLLECTION: 'The store registered a payment. Please confirm whether you have paid',
    WAIT_STAFF_DELIVERY: 'Payment confirmed. Waiting for the store to register delivery',
    CONFIRM_DELIVERY: 'The store registered delivery. Please confirm that you received the goods',
    COMPLETED: 'The order and process are complete',
    CANCELLED: 'The order was cancelled'
  },
  creditNextHint: 'Complete identity verification, application, signing or down payment as indicated. Store staff cannot do these for you.',
  stage: { INTENT: 'Planned visit', AT_STORE: 'At store', IN_TRADE: 'In progress', EXCEPTION: 'Needs review' }
};

export const purchaseZh = {
  continueCredit: '继续办理分期授信',
  myInstallments: '我的分期与还款',
  labels: {
    nextAction: {
      COMPLETED: '已完成', CLOSED: '已关闭', GENERATE_VISIT_PASS: '生成到访凭证', WAIT_STAFF_ORDER: '等待门店下单',
      CONFIRM_DELIVERY: '确认交付', WAIT_LOAN_RESULT: '等待放款结果', EXCEPTION_REVIEW: '异常待处理', WAIT_STAFF_DELIVERY: '等待门店交付',
      CONFIRM_COLLECTION: '确认收款', QUERY_PAYMENT: '查询支付结果', WAIT_STAFF_OR_PAY_ONLINE: '等待门店处理或线上支付',
      COMPLETE_IDENTITY: '完成身份验证', SUBMIT_APPLICATION: '提交授信资料', CONFIRM_OFFER: '确认授信方案', SIGN_CONTRACT: '签署合同',
      PAY_DOWN_PAYMENT: '支付首付', RENEW_OFFER: '重新获取方案', CANCEL_AND_CHOOSE_OTHER: '取消并重新选择', WAIT_CREDIT_RESULT: '等待授信结果', WAIT_CREDIT_DRAFT: '等待填写授信资料'
    },
    collectionStatus: {
      WAIT_CONFIRM: '待客户确认', CREATED: '已创建', WAIT_PAY: '待支付', PROCESSING: '处理中', UNKNOWN: '结果未知',
      RECOVERING: '查单恢复中', SUCCESS: '收款成功', FAILED: '收款失败', EXPIRED: '已过期', VOID: '已作废'
    },
    deliveryStatus: { WAIT_CUSTOMER_CONFIRM: '待客户确认', CONFIRMED: '已确认', REJECTED: '已拒绝', CANCELLED: '已取消', UNKNOWN: '结果未知' },
    refundStatus: { REGISTERED: '已登记', PROCESSING: '处理中', SUCCESS: '退款成功', FAILED: '退款失败', CANCELLED: '已作废', UNKNOWN: '结果未知' },
    channel: { CASH: '现金', EXTERNAL_POS: '门店 POS', CARD: '银行卡', SPEI: 'SPEI 转账', OXXO: 'OXXO 现金', PAY_PAGE: '支付页面' },
    creditNextStep: {
      IDENTITY: '身份验证', FILL_DRAFT: '填写个人资料', SUBMIT: '填写并提交资料', RISK: '等待风险评估', CONFIRM: '确认授信方案', SIGN: '签署合同',
      DOWNLOAD_CONTRACT: '下载合同', DOWN_PAYMENT: '支付首付', DELIVERY: '等待门店交付', OFFER_UNAVAILABLE: '方案不可用', REJECTED: '已拒绝', UNKNOWN: '结果未知'
    },
    loanStatus: {
      DISBURSING: '等待放款结果', REPAYING: '放款成功，进入还款中', COMPLETED: '已放款并结清', LOAN_REJECTED: '放款被拒，异常待处理'
    },
    exception: { DELIVERED_LOAN_REJECTED: '已交付但用信被拒', DUPLICATE_COLLECTION_SUCCESS: '检测到重复成功收款' },
    riskResult: { PASS: '评估通过', REJECT: '评估拒绝', MANUAL: '人工复审', SUPPLEMENT: '需要补充资料', PROCESSING: '评估中', TECHNICAL_FAILURE: '评估异常' },
    versionStatus: { DRAFT: '草稿', FROZEN: '已冻结', OFFERED: '已出方案', CONFIRMED: '方案已确认', SIGNED: '已签署', REJECTED: '已拒绝', BLOCKED: '已冻结处理', SUPERSEDED: '已被新版本替换' }
  },
  credit: {
    title: '分期授信申请',
    notFound: '订单不存在或无权访问',
    notFoundHint: '请使用门店下单手机号匹配的账号登录后重新打开办理链接。',
    selectPlan: {
      title: '选择首付与期数',
      hint: '风控审核通过后，请选择首付金额与分期期数，生成最终方案后再确认。',
      goodsPrice: '车价',
      minDownPayment: '最低首付',
      financedAmount: '分期金额',
      downPayment: '首付金额',
      term: '分期期数（月）',
      submit: '生成方案',
      required: '请先选择首付与期数方案，再确认授信方案。',
      downPaymentRequired: '首付金额必须大于0',
      downPaymentInvalid: '首付金额不能低于 {min}',
      downPaymentTooHigh: '首付金额不能大于或等于车价',
      applyAmountInvalid: '分期金额须在 {min} 至 {max} 之间',
      termInvalid: '期数须在 {min} 至 {max} 个月之间',
      selected: '已生成方案，请核对后确认。',
      failed: '生成方案失败：{message}'
    },
    sectionDocsAuths: '证件与授权',
    consent: '我已阅读并同意授信及个人信息处理授权',
    behaviorConsent: '授权采集本申请的行为事件用于风险评估',
    identityHint: '请先上传正反面证件。OCR 使用证件正面；活体和人脸按原生采集返回的受控证据提交。',
    identityFlow: {
      documentTitle: '上传身份证件', documentHint: '请上传证件正面和反面，确保边缘完整、文字清晰。', documentsRequired: '请先完成证件正反面上传',
      ocrTitle: 'OCR 识别', ocrHint: '确认识别出的证件信息后继续。', runOcr: '开始 OCR 识别', ocrRequired: '请先完成 OCR 识别', ocrPassed: '证件识别成功',
      livenessTitle: '活体检测', livenessHint: '请将面部置于采集框内，按提示完成活体采集。', startLiveness: '开始活体检测', livenessRequired: '请先完成活体检测', livenessPassed: '活体检测通过',
      faceTitle: '人证比对', faceHint: '将现场人脸与证件照片进行一致性比对。', startFaceMatch: '开始人证比对', faceMatched: '人证核验通过',
      livenessDialogTitle: '活体采集', captureReady: '准备采集', capturing: '正在采集并核验…', captureHint: '请保持面部居中、光线充足，不要遮挡眼睛和面部。', captureAction: '开始采集并核验',
      faceDialogTitle: '人证比对', idPhoto: '证件照片', liveFace: '现场人脸', readyCompare: '准备比对', comparing: '正在比对面部特征…', compareHint: '请确认现场人脸与证件照片为同一人。', compareAction: '开始比对',
      externalPending: '请在弹出的外部页面完成核验，返回后刷新状态。', fields: { documentType: '证件类型', documentNumber: '证件号码' }
    },
    identityConfirm: {
      title: '核身已完成',
      hint: '请确认提交，系统将正式提交本次申请并进入风险评估。',
      action: '确认并提交申请'
    },
    runOcr: '执行 OCR',
    submitLiveness: '提交活体核验',
    submitFaceMatch: '提交人证核验',
    confirmVersion: '确认此方案版本',
    contractMeta: '合同编号 {id}，版本 {version}。',
    signExpires: '签署截止时间',
    contractReader: {
      title: '墨西哥分期消费合同',
      hint: '请向下滚动并阅读完整合同，读到底后才能上传签名。',
      completed: '合同已阅读完成，现在可以上传签名。',
      uploadLocked: '请先完整阅读合同',
      signLocked: '请先完整阅读合同再签署',
      loadFailed: '合同加载失败，请刷新后重试。'
    },
    signWithEvidence: '使用上传的签署证据签署',
    recoverPayment: '查询原支付结果',
    waiting: '等待处理',
    draftPending: '授信申请正在生成中，请稍后刷新重试。',
    loadFailed: '加载失败：{message}',
    tryLater: '请稍后重试',
    fileUploaded: '文件已上传',
    uploadHint: '支持 JPG、PNG、WebP 图片',
    uploadFailed: '上传失败：{message}',
    uploadFailedShort: '上传失败',
    signatureUploaded: '签署证据已上传',
    completeFields: '请补全资料：{errors}',
    draftSavedHint: '草稿已保存，请完成身份验证后正式提交',
    saveAndVerify: '保存并验证身份',
    draftSavedPartial: '草稿已保存，可继续补充资料',
    saveFailed: '保存失败：{message}',
    submitted: '资料已正式提交，等待风控',
    submitFailed: '提交失败：{message}',
    uploadFrontFirst: '请先上传证件正面',
    missingLivenessEvidence: '缺少活体证据',
    finishLivenessFirst: '请先完成活体核验',
    identitySubmitted: '身份验证已提交，请完成采集后回来刷新状态',
    identityFailed: '身份验证失败：{message}',
    offerConfirmed: '方案已确认',
    confirmFailed: '确认失败：{message}',
    uploadSignatureFirst: '请先上传签署证据',
    signed: '合同已签署生效',
    signFailed: '签署失败：{message}',
    paymentStarted: '支付已发起，请以最终结果为准',
    paymentSuccess: '首付支付成功',
    paymentStartFailed: '发起首付失败：{message}',
    recoverFailed: '查询失败，请稍后重试',
    back: '返回流程',
    vehicleEvidence: {
      title: '车辆照片上传',
      hint: '请上传车辆钢印照片以及车头、车尾、左侧、右侧四个角度的照片，门店提车时需核验这些必传照片。',
      types: { STAMP: '钢印照片', FRONT: '车头照片', REAR: '车尾照片', LEFT: '左侧照片', RIGHT: '右侧照片' },
      missing: '还缺少必传照片：{items}',
      complete: '必传车辆照片已全部上传。',
      uploaded: '照片已保存，门店端可以查看。',
      uploadFailed: '照片上传或保存失败：{message}',
      loadFailed: '加载车辆照片失败：{message}'
    },
    offer: {
      approvalResult: '审批结果',
      title: '授信审批通过',
      description: '请核对以下核准分期方案，确认后进入合同签署。',
      approvedAmount: '核准金额',
      term: '分期期数',
      annualRate: '年利率',
      applicationNo: '申请编号',
      planVersion: '方案版本',
      expired: '当前方案已过期，无法继续确认；符合条件时可重新获取新方案版本。',
      unavailable: '暂未获取到可确认的方案，请刷新重试。',
      renew: '重新获取方案',
      renewed: '已生成新方案，请重新核对并确认。',
      renewFailed: '重新获取方案失败：{message}'
    },
    result: {
      applicationNo: '申请编号',
      reviewStatus: '审核状态',
      supplementDeadline: '补件期限',
      processing: {
        title: '正在评估您的申请',
        description: '请稍候刷新查看进度，无需重复提交申请。'
      },
      manual: {
        title: '申请正在人工审核',
        description: '审核人员正在核对您的资料，请耐心等待，结果更新后可在此查看。'
      },
      supplement: {
        title: '需要补充资料',
        description: '为继续审核，请准备以下要求的资料。',
        requiredDocuments: '需补充的资料或信息',
        supplementEmpty: '审核人员将尽快告知需要补充的具体资料。',
        supplementNote: '资料准备好后，请刷新本页面查看最新审核进度。',
        supplementItems: { income: '收入证明', identity: '身份证明', address: '住址证明', employment: '工作证明', other: '其他补充信息' }
      },
      rejected: {
        title: '本次授信申请未通过',
        description: '很抱歉，本次授信申请暂未通过审核。您可返回流程查看其他支付方式。'
      },
      technicalFailure: {
        title: '评估暂未完成',
        description: '系统暂时无法完成本次评估，这不代表申请被拒绝。请稍后刷新重试。'
      },
      blocked: {
        title: '暂未生成可用方案',
        description: '本次申请未能满足当前分期方案条件，请返回流程查看其他选择。'
      },
      offerUnavailable: {
        title: '当前方案已失效',
        expired: '方案已超过有效期，无法继续确认。请返回流程查看其他选择。',
        replaced: '当前方案已被新方案替换，请刷新查看最新方案。',
        cancelled: '当前方案已取消，请返回流程查看其他选择。',
        unavailable: '当前方案已无法确认，请返回流程查看其他选择。'
      },
      unknown: {
        title: '申请处理中',
        description: '请刷新本页面查看最新进度。'
      }
    }
  },
  title: '门店购买', notFound: '流程不存在', processNo: '流程编号',
  nextAction: '下一步',
  visitPass: '到店凭证', expires: '有效期至', showStaff: '请向门店员工出示此凭证。',
  refreshPass: '重新生成凭证', createPass: '生成到店凭证',
  order: '订单', full: '全款', installment: '分期', status: '状态',
  offline: '线下', online: '线上', confirmReceipt: '确认已收款', reject: '拒绝',
  refreshStatus: '刷新状态', payOnline: '线上支付',
  creditStep: '下一步授信操作', loanStep: '放款进度', confirmOffer: '确认核准方案', fillProfile: '填写授信资料',
  payDownPayment: '支付首付', delivery: '交付', confirmDelivery: '确认收到商品',
  confirmDeliveryHint: '门店已登记交付，请确认您已收到商品。', deliveryConfirmed: '已确认收到商品',
  refund: '退款', confirmRefund: '确认收到退款', refresh: '刷新',
  loadFailed: '流程加载失败', operationFailed: '操作失败',
  retryLoan: '重新发起放款', loanRetrySubmitted: '已重新发起放款，请稍后刷新查看结果',
  viewLoanRepayment: '查看借据与还款计划',
  followProvider: '请在支付页面继续支付，返回后刷新状态。',
  onlinePaymentSuccess: '线上支付成功',
  selectStore: '请先选择门店', appointment: '预约到店', buyInStore: '到店购买',
  startFailed: '暂未开放或发起失败，请稍后重试',
  orderPickupCode: '取货码', orderPickupCodeHint: '到店交付时请向员工出示取货码。',
  customerNextStep: {
    title: '下一步',
    WAIT_STAFF_COLLECTION: '等待门店登记收款，或选择线上支付',
    CONFIRM_COLLECTION: '门店已登记收款，请确认是否已付款',
    WAIT_STAFF_DELIVERY: '已收款，等待门店登记交付',
    CONFIRM_DELIVERY: '门店已登记交付，请确认收到商品',
    COMPLETED: '订单与流程已完成',
    CANCELLED: '订单已取消'
  },
  creditNextHint: '请按下一步完成客户本人身份验证、资料提交、合同签署或首付，员工不能代做。',
  stage: { INTENT: '意向中', AT_STORE: '已到店', IN_TRADE: '成交处理中', EXCEPTION: '异常待处理' }
};
