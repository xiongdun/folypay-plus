export const installmentEs = {
  title: 'Solicitud a plazos', listTitle: 'Mis plazos', viewJourney: 'Ver solicitud a plazos', orderNo: 'Pedido', applicationNo: 'Solicitud',
  backAccount: 'Volver a mi cuenta', refresh: 'Actualizar', retry: 'Reintentar', loading: 'Consultando el estado...', saved: 'Borrador guardado',
  saveDraft: 'Guardar borrador', submit: 'Enviar solicitud', next: 'Continuar', previous: 'Anterior', empty: 'Aún no tienes solicitudes a plazos',
  step: { draft: 'Datos', identity: 'Identidad', risk: 'Evaluación', plan: 'Plan', contract: 'Contrato', delivery: 'Entrega', submitting: 'Enviando', supplement: 'Documentos', disbursement: 'Desembolso', repayment: 'Pagos', completed: 'Completado', rejected: 'Rechazado', cancelled: 'Cancelado', unknown: 'No disponible' },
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
    notStarted: 'Aún no iniciado', receipt: 'Ver pagaré', repayment: 'Calendario de pagos', paymentProcessing: 'El pago aún no está confirmado por el servidor', notRepaying: 'El desembolso sigue en proceso; el crédito aún no está en etapa de pagos',
    billNo: 'Pagare / factura', principal: 'Capital', interest: 'Interés', fees: 'Comisiones', taxes: 'Impuestos', total: 'Total', status: 'Estado'
  },
  errors: {
    REQUIRED: 'Este campo es obligatorio', PHONE_MX: 'Ingresa +52 y 10 dígitos', CURP: 'La CURP no tiene un formato válido', RFC: 'El RFC no tiene un formato válido', INE: 'La INE debe tener de 10 a 20 letras o dígitos',
    EMAIL: 'Ingresa un correo válido', POSTAL_CODE: 'El código postal debe tener 5 dígitos', CONTACT_SAME_AS_CUSTOMER: 'El contacto debe tener otro celular', CONTACT_INFORMED: 'Confirma que informaste a tu contacto',
    CLABE: 'La CLABE debe tener 18 dígitos', POSITIVE_AMOUNT: 'Ingresa un monto mayor a cero', REQUIRED_FILE: 'Este documento es obligatorio', VALIDATION_FAILED: 'Revisa los campos marcados',
    EMPTY_DRAFT: 'Un borrador vacío no puede reemplazar datos guardados', DRAFT_VERSION_CONFLICT: 'Hay una versión más reciente del borrador', REQUEST_FAILED: 'No se pudo completar la operación; inténtalo de nuevo',
    IMAGE_TYPE: 'Usa una imagen JPG, PNG o WebP', IMAGE_EMPTY: 'La imagen está vacía', IMAGE_TOO_LARGE: 'La imagen supera 10 MB', IMAGE_DECODE: 'No pudimos leer la imagen; toma otra foto', IMAGE_OUTPUT_TOO_LARGE: 'La imagen sigue siendo demasiado grande; usa una resolución menor',
    UPLOAD_FAILED: 'No se pudo cargar el documento', PLAN_EXPIRED: 'El plan venció; actualiza las opciones', LOAD_FAILED: 'No pudimos recuperar tu solicitud', INVALID: 'Revisa este campo', CONSENT_REQUIRED: 'Registra al menos una autorización válida',
    CONSENT_REVOKE_UNAVAILABLE: 'La revocación posterior al envío aún no está disponible; no se ha marcado como revocada.', IDENTITY_EVIDENCE_REQUIRED: 'Faltan la referencia controlada y los hashes del documento; no se inició OCR.',
    SIGN_EVIDENCE_REQUIRED: 'Falta la evidencia de firma controlada; el contrato no se ha firmado.', OWNERSHIP_CONFLICT: 'La respuesta no pertenece a tu pedido; el estado no fue actualizado.', CONTRACT_URL_EXPIRED: 'El enlace temporal del contrato es inválido o venció; solicita uno nuevo.', REVISION_REASON_REQUIRED: 'Describe un motivo de revisión de hasta 500 caracteres.', REVISION_RECOVERY_REQUIRED: 'La revisión fue registrada, pero aún no pudimos confirmar la nueva versión; actualiza antes de firmar.', SUPPLEMENT_UNAVAILABLE: 'Este tipo de documento adicional no tiene un canal controlado disponible; no se ha enviado ningún documento.', SUPPLEMENT_EXPIRED: 'Este documento venció y no puede enviarse; la decisión de riesgo depende del estado del servicio.', SUPPLEMENT_CONTENT_REQUIRED: 'Agrega campos adicionales o un documento controlado antes de enviar.', SUPPLEMENT_CONTENT_INVALID: 'Los campos adicionales deben ser un objeto JSON válido.', CONTRACT_UNAVAILABLE: 'El servicio aún no proporciona los importes o recursos necesarios para continuar de forma segura.'
  },
  conflict: { title: 'Borrador actualizado en otro dispositivo', description: 'Tus cambios no se enviaron. Recupera la versión del servidor antes de continuar.', recover: 'Recuperar versión del servidor' },
  status: { PROCESSING: 'En proceso', PENDING_REVIEW: 'Revisión pendiente', PASS: 'Aprobado', REJECT: 'Rechazado', MANUAL: 'Revisión manual', SUPPLEMENT: 'Documentos pendientes', TECHNICAL_FAILURE: 'Error técnico', EXPIRED: 'Vencido', SIGNED: 'Firmado' }
};

export const installmentEn = {
  title: 'Installment application', listTitle: 'My installments', viewJourney: 'View installment application', orderNo: 'Order', applicationNo: 'Application',
  backAccount: 'Back to my account', refresh: 'Refresh', retry: 'Retry', loading: 'Checking status...', saved: 'Draft saved', saveDraft: 'Save draft', submit: 'Submit application',
  next: 'Continue', previous: 'Previous', empty: 'You have no installment applications yet',
  step: { draft: 'Details', identity: 'Identity', risk: 'Assessment', plan: 'Plan', contract: 'Contract', delivery: 'Delivery', submitting: 'Submitting', supplement: 'Documents', disbursement: 'Disbursement', repayment: 'Repayment', completed: 'Completed', rejected: 'Rejected', cancelled: 'Cancelled', unknown: 'Unavailable' },
  section: { personal: 'Personal details', address: 'Address', employment: 'Employment and income', contacts: 'Contact', bank: 'CLABE account', documents: 'Documents', consents: 'Authorizations' },
  form: {
    name: 'Full name', mobile: 'Mobile (+52)', curp: 'CURP', rfc: 'RFC', ine: 'INE (10 to 20 letters or digits)', documentNumber: 'Identification number', birthday: 'Date of birth', email: 'Email (optional)',
    contactName: 'Contact first name', contactRelationship: 'Relationship', contactMobile: 'Contact mobile', contactInformed: 'I confirm that I informed my contact', state: 'State', municipality: 'Municipality', colonia: 'Neighborhood',
    street: 'Street', exterior: 'Exterior number', postalCode: 'Postal code', employmentType: 'Employment type', occupation: 'Occupation', monthlyIncome: 'Monthly income', clabe: 'CLABE (18 digits)',
    bankCode: 'Bank code', ineFront: 'Front of INE', ineBack: 'Back of INE', addressProof: 'Proof of address', incomeProof: 'Proof of income', bankCard: 'Bank card', formal: 'Formal employment', informal: 'Informal employment', independent: 'Self-employed', retired: 'Retired'
  },
  upload: { choose: 'Choose image', replace: 'Replace image', uploaded: 'Image uploaded; save the draft to confirm', processing: 'Processing image...', hint: 'JPG, PNG or WebP; up to 10 MB. Metadata is removed.' },
  consent: {
    title: 'Authorizations', privacy: 'I accept the privacy notice and the checks needed to assess my application.', biometric: 'I authorize biometric data processing to verify my identity.', grant: 'Record authorizations',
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
    title: 'Order progress', order: 'Order status', delivery: 'Delivery', disbursing: 'Disbursement in progress', disbursed: 'Disbursement confirmed', failed: 'Disbursement was not completed', notStarted: 'Not started', receipt: 'View loan document',
    repayment: 'Repayment schedule', paymentProcessing: 'The server has not confirmed the payment', notRepaying: 'Disbursement is still processing; the loan is not yet in repayment', billNo: 'Bill', principal: 'Principal', interest: 'Interest', fees: 'Fees', taxes: 'Taxes', total: 'Total', status: 'Status'
  },
  errors: {
    REQUIRED: 'This field is required', PHONE_MX: 'Enter +52 and 10 digits', CURP: 'Enter a valid CURP format', RFC: 'Enter a valid RFC format', INE: 'INE must contain 10 to 20 letters or digits', EMAIL: 'Enter a valid email', POSTAL_CODE: 'Postal code must contain 5 digits',
    CONTACT_SAME_AS_CUSTOMER: 'The contact must use a different mobile', CONTACT_INFORMED: 'Confirm that you informed your contact', CLABE: 'CLABE must contain 18 digits', POSITIVE_AMOUNT: 'Enter an amount greater than zero', REQUIRED_FILE: 'This document is required',
    VALIDATION_FAILED: 'Review the highlighted fields', EMPTY_DRAFT: 'An empty draft cannot replace saved details', DRAFT_VERSION_CONFLICT: 'A newer draft version exists', REQUEST_FAILED: 'The operation could not be completed; try again', IMAGE_TYPE: 'Use a JPG, PNG or WebP image',
    IMAGE_EMPTY: 'The image is empty', IMAGE_TOO_LARGE: 'The image exceeds 10 MB', IMAGE_DECODE: 'We could not read the image; take another photo', IMAGE_OUTPUT_TOO_LARGE: 'The image is still too large; use a lower resolution', UPLOAD_FAILED: 'The document could not be uploaded', PLAN_EXPIRED: 'The plan expired; refresh the options', LOAD_FAILED: 'We could not recover your application', INVALID: 'Review this field', CONSENT_REQUIRED: 'Record at least one valid authorization',
    CONSENT_REVOKE_UNAVAILABLE: 'Post-submission revocation is not available yet; the authorization was not marked revoked.', IDENTITY_EVIDENCE_REQUIRED: 'The controlled document reference and hashes are missing; OCR was not started.',
    SIGN_EVIDENCE_REQUIRED: 'Controlled signing evidence is missing; the contract was not signed.', OWNERSHIP_CONFLICT: 'The response does not belong to your order; the state was not updated.', CONTRACT_URL_EXPIRED: 'The temporary contract link is invalid or expired; request a new one.', REVISION_REASON_REQUIRED: 'Enter a revision reason of up to 500 characters.', REVISION_RECOVERY_REQUIRED: 'The revision was recorded, but the new version is not confirmed yet; refresh before signing.', SUPPLEMENT_UNAVAILABLE: 'This supplement type has no controlled submission channel; no document was submitted.', SUPPLEMENT_EXPIRED: 'This supplement has expired and cannot be submitted; the risk outcome depends on the service status.', SUPPLEMENT_CONTENT_REQUIRED: 'Provide additional fields or a controlled document before submitting.', SUPPLEMENT_CONTENT_INVALID: 'Additional fields must be a valid JSON object.', CONTRACT_UNAVAILABLE: 'The service does not yet provide the amounts or resources needed to continue safely.'
  },
  conflict: { title: 'Draft updated on another device', description: 'Your changes were not submitted. Recover the server version before continuing.', recover: 'Recover server version' },
  status: { PROCESSING: 'Processing', PENDING_REVIEW: 'Pending review', PASS: 'Passed', REJECT: 'Rejected', MANUAL: 'Manual review', SUPPLEMENT: 'Documents needed', TECHNICAL_FAILURE: 'Technical failure', EXPIRED: 'Expired', SIGNED: 'Signed' }
};

export const installmentZh = {
  title: '分期申请', listTitle: '我的分期', viewJourney: '查看分期申请', orderNo: '订单号', applicationNo: '申请编号', backAccount: '返回我的账户', refresh: '刷新', retry: '重试', loading: '正在查询状态...',
  saved: '草稿已保存', saveDraft: '保存草稿', submit: '正式提交申请', next: '下一步', previous: '上一步', empty: '暂无分期申请',
  step: { draft: '资料', identity: '核身', risk: '风险评估', plan: '分期方案', contract: '合同', delivery: '交付', submitting: '提交中', supplement: '补件', disbursement: '放款', repayment: '还款', completed: '已完成', rejected: '已拒绝', cancelled: '已取消', unknown: '暂不可用' },
  section: { personal: '个人资料', address: '居住地址', employment: '工作与收入', contacts: '联系人', bank: '银行账户', documents: '证件资料', consents: '授权' },
  form: {
    name: '姓名', mobile: '手机号（+52）', curp: 'CURP', rfc: 'RFC', ine: 'INE（10-20 位字母或数字）', documentNumber: '证件号码', birthday: '出生日期', email: '邮箱（选填）', contactName: '联系人名字', contactRelationship: '与客户关系',
    contactMobile: '联系人手机号', contactInformed: '确认已告知联系人其信息被提供', state: '州', municipality: '市/区', colonia: '社区', street: '街道', exterior: '门牌号', postalCode: '邮编', employmentType: '就业类型', occupation: '职业', monthlyIncome: '月收入',
    clabe: 'CLABE（18 位数字）', bankCode: '银行代码', ineFront: 'INE 正面', ineBack: 'INE 背面', addressProof: '地址证明', incomeProof: '收入证明', bankCard: '银行卡', formal: '正式就业', informal: '非正式就业', independent: '自雇', retired: '退休'
  },
  upload: { choose: '选择图片', replace: '替换图片', uploaded: '影像已上传，保存草稿后生效', processing: '正在处理图片...', hint: '支持 JPG、PNG、WebP，不超过 10 MB，上传前移除元数据。' },
  consent: { title: '授权', privacy: '同意隐私告知以及评估申请所需的查询。', biometric: '授权为身份核验处理生物识别信息。', grant: '提交授权', revoke: '撤回生物识别授权', revoked: '授权已撤回，核验已停止', required: '必须先完成所需授权' },
  verification: {
    title: '身份验证', ocr: '证件识别（OCR）', liveness: '活体检测', faceMatch: '人脸比对', start: '开始', retry: '重新核验', processing: '核验处理中，可稍后刷新或重新进入', pendingReview: '核验需要人工复核，尚未通过', pass: '核验通过', reject: '核验未通过',
    technicalFailure: '核验未能完成，申请不会被自动视为通过', expired: '核验已过期，请重新发起', notStarted: '尚未开始', required: '必需', confidence: '置信度', reviewFields: '请核对识别字段', nativeUnavailable: '当前浏览器不支持原生活体，请使用受批准 App 或已启用的 H5 渠道；本次不会标记完成。',
    untrustedOrigin: '当前来源未获授权，不能调用受保护的原生能力。', permissionDenied: '相机权限被拒绝，可开启权限或使用可用的替代渠道。', externalPending: '您已从外部核验返回，最终结果以服务端查询为准。'
  },
  risk: { title: '风险评估结果', processing: '申请评估中', pass: '评估通过', reject: '申请已拒绝', manual: '申请正在人工复审', supplement: '需要补充资料', technicalFailure: '评估暂未完成，请重新查询', due: '补件期限', submitSupplement: '提交补件', structuredContent: '可选补充字段，使用 JSON 对象，例如 {"备注":"..."}', submitted: '补件已提交，重新评估结果以服务端为准', pollStopped: '自动查询已停止，申请仍在处理中，可稍后重新查询。' },
  plan: { title: '选择分期方案', select: '选择', selected: '已选择', principal: '本金', term: '期数', months: '{n} 期', annualRate: '年利率', interest: '利息', fees: '费用', taxes: '税费', total: '应还总额', installment: '每期金额', expires: '有效期至', confirm: '确认方案', expired: '方案已过期，请刷新获取最新方案', schedule: '还款计划', period: '期次', dueDate: '到期日', amount: '金额', noPlans: '暂无有效方案', amountMismatch: '方案金额不一致，不能确认' },
  contract: { title: '合同签署', view: '查看合同', sign: '签署合同', continue: '继续签署', selectSignature: '上传签名影像', signatureReady: '签名证据已受控上传，可以签署合同', revise: '申请受控修订', revisionPending: '修订已受理，请重新确认方案并签署新版本', revisionReasonPlaceholder: '请填写修订原因', signing: '签约处理中，请在此查询结果', signed: '合同已签署', rejected: '签约未完成', technicalFailure: '暂无法确认签约结果，不能视为已签署', externalPending: '从外部页面返回不代表签约成功，将以服务端查询为准。', readOnly: '合同已签署，不能通过普通流程修改资料或方案。' },
  progress: { title: '订单进度', order: '订单状态', delivery: '交付状态', disbursing: '放款处理中', disbursed: '放款已确认', failed: '放款未完成', notStarted: '尚未开始', receipt: '查看借据', repayment: '还款计划', paymentProcessing: '服务端尚未确认支付结果', notRepaying: '放款仍在处理中，当前不显示还款中', billNo: '账单号', principal: '本金', interest: '利息', fees: '费用', taxes: '税费', total: '合计', status: '状态' },
  errors: {
    REQUIRED: '此项必填', PHONE_MX: '请输入 +52 和 10 位手机号', CURP: 'CURP 格式不正确', RFC: 'RFC 格式不正确', INE: 'INE 必须为 10-20 位字母或数字', EMAIL: '邮箱格式不正确', POSTAL_CODE: '邮编必须为 5 位数字', CONTACT_SAME_AS_CUSTOMER: '联系人手机号不能与客户相同', CONTACT_INFORMED: '请确认已告知联系人', CLABE: 'CLABE 必须为 18 位数字', POSITIVE_AMOUNT: '请输入大于零的金额', REQUIRED_FILE: '请上传此证件',
    VALIDATION_FAILED: '请检查标记的字段', EMPTY_DRAFT: '空草稿不能覆盖已保存资料', DRAFT_VERSION_CONFLICT: '草稿存在更新版本', REQUEST_FAILED: '操作未完成，请重试', IMAGE_TYPE: '请使用 JPG、PNG 或 WebP 图片', IMAGE_EMPTY: '图片为空', IMAGE_TOO_LARGE: '图片超过 10 MB', IMAGE_DECODE: '无法读取图片，请重新拍摄', IMAGE_OUTPUT_TOO_LARGE: '处理后图片仍过大，请降低分辨率', UPLOAD_FAILED: '证件上传失败', PLAN_EXPIRED: '方案已过期，请刷新', LOAD_FAILED: '无法恢复申请', INVALID: '请检查此字段', CONSENT_REQUIRED: '请至少登记一项有效授权',
    CONSENT_REVOKE_UNAVAILABLE: '提交后的授权撤回尚未开放，本次不会标记为已撤回。', IDENTITY_EVIDENCE_REQUIRED: '缺少受控证件引用及哈希，未发起 OCR。',
    SIGN_EVIDENCE_REQUIRED: '缺少受控签约证据，合同未签署。', OWNERSHIP_CONFLICT: '响应与当前订单归属不一致，未更新状态。', CONTRACT_URL_EXPIRED: '合同临时地址无效或已过期，请重新获取。', REVISION_REASON_REQUIRED: '请填写不超过 500 字的修订原因。', REVISION_RECOVERY_REQUIRED: '修订已登记，但尚未查询到新合同版本，请刷新后再签署。', SUPPLEMENT_UNAVAILABLE: '此补件类型暂无受控提交渠道，未提交任何资料。', SUPPLEMENT_EXPIRED: '该补件已到期，不能提交；风险结果以服务状态为准。', SUPPLEMENT_CONTENT_REQUIRED: '请填写补充字段或选择受控材料后再提交。', SUPPLEMENT_CONTENT_INVALID: '补充字段必须是有效的 JSON 对象。', CONTRACT_UNAVAILABLE: '服务端尚未提供安全继续所需的金额或资源。'
  },
  conflict: { title: '草稿已在其他设备更新', description: '本次修改未提交，请先恢复服务端版本再继续。', recover: '恢复服务端版本' },
  status: { PROCESSING: '处理中', PENDING_REVIEW: '待复核', PASS: '通过', REJECT: '拒绝', MANUAL: '人工复审', SUPPLEMENT: '待补件', TECHNICAL_FAILURE: '技术失败', EXPIRED: '已过期', SIGNED: '已签署' }
};
