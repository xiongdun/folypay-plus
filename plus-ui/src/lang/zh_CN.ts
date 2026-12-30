export default {
  // 路由国际化
  route: {
    dashboard: '首页',
    document: '项目文档'
  },
  authBrand: {
    pill: 'FoalPay 业务后台',
    appTitle: 'FoalPay后台管理系统',
    title: '商城与消费分期运营管理平台',
    description: '覆盖商品订单、门店员工、授信审批、支付还款、贷后催收与风险决策等核心业务。',
    highlights: {
      mall: '商城运营',
      store: '门店管理',
      credit: '信贷全流程',
      risk: '风险管控'
    },
    stats: {
      mall: { value: '商城与门店', label: '商品、促销、订单与门店员工' },
      credit: { value: '信贷管理', label: '授信、额度、用信、还款与催收' },
      risk: { value: '风险管控', label: '决策、策略、模型、名单与预警' }
    }
  },
  // 登录页面国际化
  login: {
    username: '用户名',
    password: '密码',
    login: '登 录',
    logging: '登 录 中...',
    code: '验证码',
    rememberPassword: '记住我',
    switchRegisterPage: '立即注册',
    eyebrow: '工作台登录',
    subtitle: '使用当前账号体系登录到业务工作台。',
    thirdPartyLogin: '第三方登录',
    rule: {
      username: {
        required: '请输入您的账号'
      },
      password: {
        required: '请输入您的密码'
      },
      code: {
        required: '请输入验证码'
      }
    },
    social: {
      facebook: 'Facebook登录',
      google: 'Google登录',
      apple: 'Apple登录'
    }
  },
  // 注册页面国际化
  register: {
    username: '用户名',
    password: '密码',
    confirmPassword: '确认密码',
    register: '注 册',
    registering: '注 册 中...',
    registerSuccess: '恭喜你，您的账号 {username} 注册成功！',
    alertTitle: '系统提示',
    code: '验证码',
    switchLoginPage: '使用已有账户登录',
    eyebrow: '工作台注册',
    subtitle: '创建新的业务工作台账号，接入当前系统权限与登录体系。',
    tip: '注册后将返回登录页继续完成认证',
    rule: {
      username: {
        required: '请输入您的账号',
        length: '用户账号长度必须介于 {min} 和 {max} 之间'
      },
      password: {
        required: '请输入您的密码',
        length: '用户密码长度必须介于 {min} 和 {max} 之间',
        pattern: '不能包含非法字符：{strings}'
      },
      code: {
        required: '请输入验证码'
      },
      confirmPassword: {
        required: '请再次输入您的密码',
        equalToPassword: '两次输入的密码不一致'
      }
    }
  },
  // 导航栏国际化
  navbar: {
    full: '全屏',
    language: '语言',
    dashboard: '首页',
    document: '项目文档',
    message: '消息',
    layoutSize: '布局大小',
    layoutSetting: '布局设置',
    personalCenter: '个人中心',
    logout: '退出登录'
  }
};
