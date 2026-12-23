export default {
  brand: 'FolyPay 门店工作台',
  nav: { overview: '概览', orders: '订单', create: '代客下单', purchase: '到店成交', pickups: '提车', label: '门店工作台导航' },
  action: { login: '登录', logout: '退出', switchStore: '切换门店', refresh: '刷新', view: '查看', choose: '选择', confirm: '确认', cancel: '取消', back: '返回', save: '保存', next: '下一步', previous: '上一步', retry: '重试', recover: '查单恢复', revoke: '撤销二维码', regenerate: '重新出码', search: '查询', reset: '重置', submitOrder: '创建订单', upload: '选择图片', language: '语言' },
  auth: { title: '员工登录', username: '员工账号', password: '密码', selectTitle: '选择门店', selectHint: '只有选择有效门店后才会签发完整门店会话。', expired: '会话已过期，请重新登录。', revoked: '当前门店已停用或访问权限已撤销，请重新登录。', contextExpired: '选店上下文已过期，请重新登录。', noStores: '没有可用门店。', loginSuccess: '登录成功', switched: '请选择新门店' },
  overview: { title: '门店概览', total: '订单数', applications: '申请处理中', pickups: '待提车', processing: '交付处理中', delivered: '今日已交付', repaying: '还款中', serverTime: '服务端时间' },
  order: { title: '门店订单', createTitle: '代客下单', pickupTitle: '待提车订单', orderNo: '订单号', customer: '客户', phone: '手机号', goods: '车辆 / 商品', status: '状态', progress: '进度', createdAt: '创建时间', updatedAt: '更新时间', goodsId: '商品 ID', customerName: '客户姓名', documentType: '证件类型', documentNumber: '证件号码', quantity: '数量', downPayment: '首付金额', installmentTerm: '分期期数', vin: 'VIN', empty: '暂无订单', created: '订单创建成功', duplicateRecovered: '已恢复原订单', queryHint: '只能查询当前门店的订单。', timeline: '服务端确认进度', detail: '订单详情' },
  evidence: { title: '车辆证据', vin: 'VIN（17 位）', VIN: 'VIN 图片（按规则）', STAMP: '钢印图片', FRONT: '车前图片', REAR: '车后图片', LEFT: '车左图片', RIGHT: '车右图片', contactName: '紧急联系人姓名', contactPhone: '紧急联系人手机号', contactRelationship: '联系人关系', authorization: '确认已告知联系人并授权保存必要信息。', saved: '证据已保存', uploaded: '图片已上传，请保存当前步骤', invalidVin: 'VIN 无效：须为 17 位且不含 I、O、Q。', vinMismatch: 'VIN 与订单车辆不一致。', incomplete: '必填信息或图片不完整。', locked: '已交付证据已锁定，补正必须走受控流程。', version: '证据版本' },
  ticket: { title: '手机上传二维码', hint: '请扫描最新二维码。它只允许上传当前订单的证据。', generate: '生成二维码', countdown: '{time} 后过期', expired: '二维码已过期', revoked: '二维码已撤销', used: '二维码已使用', active: '二维码可用', revokedOk: '旧二维码已撤销', generation: '出码代数', regenerateRequired: '未保留原始二维码，请重新出码后扫码。' },
  upload: { title: '上传车辆证据', subtitle: '只能编辑本二维码绑定订单的证据。', order: '订单', sessionExpires: '上传会话过期时间', stepVehicle: 'VIN', stepPhotos: '车辆图片', stepContact: '紧急联系人', stepReview: '核对', steps: '上传步骤', exchangeFailed: '二维码无效、过期、已撤销或已使用，请重新扫码。', noSession: '没有有效上传会话，请重新扫码。', restored: '已恢复服务端草稿', emptyProtected: '空草稿未覆盖已保存证据。', forbidden: '当前上传会话无权访问该订单。', expired: '上传会话已过期，请重新扫码。', completed: '必填证据已保存，门店将确认最终交付。', operationFailed: '操作未完成，请核对后重试，不要重复提交。', imageError: '图片无效，请使用 10 MB 以内的 JPG、PNG 或 WebP。' },
  delivery: { title: '交付确认', precheck: '检查交付条件', ready: '订单满足交付条件。', missing: '缺失项', blockers: '阻塞原因', first: '我确认已核对车辆、客户和全部证据。', second: '最终确认：交付可能触发用信，是否继续？', submit: '确认交付', cancelled: '已取消确认，未产生交付、用信或渠道副作用。', processing: '交付已确认，放款处理中。请勿重复交付。', success: '交付与最终放款均已确认。', failed: '操作失败或需要恢复，请保留请求号。', repayment: '还款中', notRepayment: '尚未确认最终放款，不能显示还款中。', requestId: '交付请求号', evidenceVersion: '证据版本', missingRecord: '未找到原交付请求，请重新检查交付条件后重试。', cannotCancel: '已交付订单不能按普通订单取消。', doubleConfirm: '请先完成第一次确认。' },
  status: {
    PENDING_CREDIT: '待授信',
    CREDIT_APPROVED: '已授信 / 待交付',
    DISBURSING: '放款处理中',
    REPAYING: '还款中',
    LOAN_REJECTED: '用信已拒绝',
    CREDIT_REJECTED: '授信已拒绝',
    CANCELLED: '已取消',
    UNPAID: '待付款',
    COMPLETED: '已完成',
    UNKNOWN: '未知状态'
  },
  step: {
    CREATED: '已建单',
    READY: '待交付',
    DELIVERY: '交付确认',
    DISBURSEMENT: '放款处理中',
    REPAYMENT: '还款中',
    REJECTED: '已拒绝',
    CANCELLED: '已取消',
    UNKNOWN: '未知进度'
  },
  missing: {
    VIN: 'VIN 无效或不匹配',
    STAMP: '钢印图片',
    FRONT: '车前图片',
    REAR: '车后图片',
    LEFT: '车左图片',
    RIGHT: '车右图片',
    EMERGENCY_NAME: '紧急联系人姓名',
    EMERGENCY_PHONE: '紧急联系人手机号',
    EMERGENCY_AUTHORIZATION: '紧急联系人授权',
    EMERGENCY_CONTACT: '紧急联系人信息',
    CUSTOMER_AUTHORIZATION: '客户授权',
    EVIDENCE_DRAFT: '车辆证据草稿',
    VIN_MISMATCH: 'VIN 与订单车辆不一致'
  },
  blocker: {
    ORDER_NOT_CREDIT_APPROVED: '订单尚未达到已授信 / 待交付状态',
    CREDIT_CONTRACT_NOT_SIGNED: '授信合同未签署',
    DOWN_PAYMENT_NOT_CONFIRMED: '首付状态未确认'
  }
};
