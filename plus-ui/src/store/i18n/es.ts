export default {
  brand: 'FolyPay Tienda',
  nav: { overview: 'Resumen', orders: 'Pedidos', create: 'Crear pedido', purchase: 'Compra en tienda', pickups: 'Entregas', label: 'Navegación de la tienda' },
  action: { login: 'Iniciar sesión', logout: 'Cerrar sesión', switchStore: 'Cambiar sucursal', refresh: 'Actualizar', view: 'Ver', choose: 'Seleccionar', confirm: 'Confirmar', cancel: 'Cancelar', back: 'Volver', save: 'Guardar', next: 'Continuar', previous: 'Anterior', retry: 'Reintentar', recover: 'Consultar y recuperar', revoke: 'Revocar código', regenerate: 'Generar código nuevo', search: 'Buscar', reset: 'Limpiar', submitOrder: 'Crear pedido', upload: 'Elegir imagen', language: 'Idioma' },
  auth: { title: 'Acceso de empleados', username: 'Usuario', password: 'Contraseña', selectTitle: 'Selecciona una sucursal', selectHint: 'La sesión completa se emite solo después de seleccionar la sucursal.', expired: 'La sesión expiró. Inicia sesión de nuevo.', revoked: 'La sucursal actual fue deshabilitada o el acceso fue revocado. Inicia sesión de nuevo.', contextExpired: 'La selección expiró. Inicia sesión de nuevo.', noStores: 'No hay sucursales habilitadas.', loginSuccess: 'Sesión iniciada', switched: 'Selecciona la nueva sucursal' },
  overview: { title: 'Resumen de la sucursal', total: 'Pedidos', applications: 'Solicitudes en curso', pickups: 'Listos para entrega', processing: 'Entregas en proceso', delivered: 'Entregados hoy', repaying: 'En pagos', serverTime: 'Hora del servidor' },
  order: { title: 'Pedidos', createTitle: 'Pedido para cliente', pickupTitle: 'Pedidos por entregar', orderNo: 'Número de pedido', customer: 'Cliente', phone: 'Celular', goods: 'Vehículo / producto', status: 'Estado', progress: 'Progreso', createdAt: 'Creado', updatedAt: 'Actualizado', goodsId: 'ID del producto', customerName: 'Nombre del cliente', documentType: 'Tipo de documento', documentNumber: 'Número de documento', quantity: 'Cantidad', downPayment: 'Enganche', installmentTerm: 'Plazo', vin: 'VIN', empty: 'No hay pedidos', created: 'Pedido creado', duplicateRecovered: 'Se recuperó el pedido original', queryHint: 'Consulta solo los pedidos de la sucursal actual.', timeline: 'Progreso confirmado por el servidor', detail: 'Detalle del pedido' },
  evidence: { title: 'Evidencia del vehículo', vin: 'VIN (17 caracteres)', VIN: 'Foto del VIN (si se requiere)', STAMP: 'Foto del grabado', FRONT: 'Frente', REAR: 'Parte trasera', LEFT: 'Lado izquierdo', RIGHT: 'Lado derecho', contactName: 'Nombre del contacto de emergencia', contactPhone: 'Celular del contacto', contactRelationship: 'Relación', authorization: 'Confirmo que el contacto fue informado y autorizo el registro.', saved: 'Evidencia guardada', uploaded: 'Imagen cargada; guarda este paso', invalidVin: 'VIN inválido: usa 17 caracteres sin I, O ni Q.', vinMismatch: 'El VIN no coincide con el vehículo del pedido.', incomplete: 'Faltan datos o imágenes obligatorios.', locked: 'La evidencia entregada está bloqueada; cualquier corrección requiere el proceso controlado.', version: 'Versión de evidencia' },
  ticket: { title: 'Código de carga móvil', hint: 'Escanea el código más reciente. Solo permite cargar evidencia de este pedido.', generate: 'Generar código', countdown: 'Vence en {time}', expired: 'Código vencido', revoked: 'Código revocado', used: 'Código ya utilizado', active: 'Código disponible', revokedOk: 'El código anterior fue revocado', generation: 'Generación del código', regenerateRequired: 'El código QR original no se conserva tras actualizar. Genera uno nuevo y escanéalo.' },
  upload: { title: 'Carga de evidencia', subtitle: 'Solo puedes editar el pedido vinculado a este código.', order: 'Pedido', sessionExpires: 'La sesión de carga vence', stepVehicle: 'VIN', stepPhotos: 'Fotos', stepContact: 'Contacto', stepReview: 'Revisión', steps: 'Pasos de carga', exchangeFailed: 'El código es inválido, está vencido, revocado o ya fue utilizado. Solicita un código nuevo.', noSession: 'No hay una sesión de carga válida. Escanea el código de nuevo.', restored: 'Borrador recuperado del servidor', emptyProtected: 'El borrador vacío no reemplazó la evidencia guardada.', forbidden: 'Esta sesión no permite acceder a ese pedido.', expired: 'La sesión de carga expiró. Escanea un código nuevo.', completed: 'Todos los datos obligatorios están guardados. La tienda confirmará la entrega.', operationFailed: 'No se pudo completar la operación. Revisa los datos e inténtalo de nuevo sin repetir el envío.', imageError: 'La imagen no es válida. Usa JPG, PNG o WebP de máximo 10 MB.' },
  delivery: { title: 'Confirmación de entrega', precheck: 'Validar condiciones', ready: 'El pedido cumple las condiciones de entrega.', missing: 'Faltantes', blockers: 'Bloqueos', first: 'Confirmo que el vehículo, cliente y evidencia fueron verificados.', second: 'Confirmación final: la entrega puede iniciar el uso del crédito. ¿Continuar?', submit: 'Confirmar entrega', cancelled: 'Confirmación cancelada; no se realizó ninguna operación.', processing: 'Entrega confirmada; el desembolso está en proceso. No repitas la entrega.', success: 'Entrega y desembolso confirmados.', failed: 'La operación falló o requiere recuperación. Conserva el número de solicitud.', repayment: 'En pagos', notRepayment: 'El desembolso final aún no está confirmado.', requestId: 'Solicitud de entrega', evidenceVersion: 'Versión de evidencia', missingRecord: 'No se encontró la solicitud de entrega original. Vuelve a validar las condiciones e inténtalo de nuevo.', cannotCancel: 'El pedido entregado no puede cancelarse como un pedido normal.', doubleConfirm: 'Debes completar la primera confirmación.' },
  status: {
    PENDING_CREDIT: 'Pendiente de crédito',
    CREDIT_APPROVED: 'Crédito aprobado / listo para entrega',
    DISBURSING: 'Desembolso en proceso',
    REPAYING: 'En pagos',
    LOAN_REJECTED: 'Uso de crédito rechazado',
    CREDIT_REJECTED: 'Crédito rechazado',
    CANCELLED: 'Cancelado',
    UNPAID: 'No pagado',
    COMPLETED: 'Completado',
    UNKNOWN: 'Estado desconocido'
  },
  step: {
    CREATED: 'Pedido creado',
    READY: 'Listo para entrega',
    DELIVERY: 'Entrega confirmada',
    DISBURSEMENT: 'Desembolso en proceso',
    REPAYMENT: 'En pagos',
    REJECTED: 'Rechazado',
    CANCELLED: 'Cancelado',
    UNKNOWN: 'Progreso desconocido'
  },
  missing: {
    VIN: 'VIN inválido o no coincide',
    STAMP: 'Foto del grabado',
    FRONT: 'Foto del frente',
    REAR: 'Foto de la parte trasera',
    LEFT: 'Foto del lado izquierdo',
    RIGHT: 'Foto del lado derecho',
    EMERGENCY_NAME: 'Nombre del contacto de emergencia',
    EMERGENCY_PHONE: 'Celular del contacto de emergencia',
    EMERGENCY_AUTHORIZATION: 'Autorización del contacto de emergencia',
    EMERGENCY_CONTACT: 'Datos del contacto de emergencia',
    CUSTOMER_AUTHORIZATION: 'Autorización del cliente',
    EVIDENCE_DRAFT: 'Borrador de evidencia del vehículo',
    VIN_MISMATCH: 'El VIN no coincide con el vehículo del pedido'
  },
  blocker: {
    ORDER_NOT_CREDIT_APPROVED: 'El pedido aún no está aprobado para crédito / listo para entrega',
    CREDIT_CONTRACT_NOT_SIGNED: 'Contrato de crédito no firmado',
    DOWN_PAYMENT_NOT_CONFIRMED: 'Enganche no confirmado'
  }
};
