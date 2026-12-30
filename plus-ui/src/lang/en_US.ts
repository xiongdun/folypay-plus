export default {
  // 路由国际化
  route: {
    dashboard: 'Dashboard',
    document: 'Document'
  },
  authBrand: {
    pill: 'FoalPay Business Admin',
    appTitle: 'FoalPay Admin',
    title: 'Mall & Installment Operations Platform',
    description: 'Covers core operations including products and orders, stores and staff, credit approval, payments and repayments, collections, and risk decisions.',
    highlights: {
      mall: 'Mall Operations',
      store: 'Store Management',
      credit: 'Credit Lifecycle',
      risk: 'Risk Control'
    },
    stats: {
      mall: { value: 'Mall & Stores', label: 'Products, promotions, orders & staff' },
      credit: { value: 'Credit', label: 'Approval, limits, loans, repayment & collections' },
      risk: { value: 'Risk', label: 'Decisions, strategies, models, lists & alerts' }
    }
  },
  // 登录页面国际化
  login: {
    username: 'Username',
    password: 'Password',
    login: 'Login',
    logging: 'Logging...',
    code: 'Verification Code',
    rememberPassword: 'Remember me',
    switchRegisterPage: 'Sign up now',
    eyebrow: 'Workspace Sign In',
    subtitle: 'Sign in to the business workspace with your current account.',
    thirdPartyLogin: 'Third-party login',
    rule: {
      username: {
        required: 'Please enter your account'
      },
      password: {
        required: 'Please enter your password'
      },
      code: {
        required: 'Please enter a verification code'
      }
    },
    social: {
      facebook: 'Facebook Login',
      google: 'Google Login',
      apple: 'Apple Login'
    }
  },
  // 注册页面国际化
  register: {
    username: 'Username',
    password: 'Password',
    confirmPassword: 'Confirm Password',
    register: 'Register',
    registering: 'Registering...',
    registerSuccess: 'Congratulations, your {username} account has been registered!',
    alertTitle: 'Notice',
    code: 'Verification Code',
    switchLoginPage: 'Log in with an existing account',
    eyebrow: 'Workspace Register',
    subtitle: 'Create a new business workspace account using the current permission and sign-in system.',
    tip: 'After registration you will return to the sign-in page to complete authentication.',
    rule: {
      username: {
        required: 'Please enter your account',
        length: 'The length of the user account must be between {min} and {max}'
      },
      password: {
        required: 'Please enter your password',
        length: 'The user password must be between {min} and {max} in length',
        pattern: "Can't contain illegal characters: {strings}"
      },
      code: {
        required: 'Please enter a verification code'
      },
      confirmPassword: {
        required: 'Please enter your password again',
        equalToPassword: 'The password entered twice is inconsistent'
      }
    }
  },
  // 导航栏国际化
  navbar: {
    full: 'Full Screen',
    language: 'Language',
    dashboard: 'Dashboard',
    document: 'Document',
    message: 'Message',
    layoutSize: 'Layout Size',
    layoutSetting: 'Layout Setting',
    personalCenter: 'Personal Center',
    logout: 'Logout'
  }
};
