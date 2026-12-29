// 西班牙语(墨西哥)语言包:包含商城文案，以及后台登录/注册与导航文案，其余后台文案缺失时回落英文
import shopEs from '@/shop/i18n/es';
import storeEs from '@/store/i18n/es';

export default {
  // 路由国际化
  route: {
    dashboard: 'Inicio',
    document: 'Documento'
  },
  authBrand: {
    pill: 'Administración FoalPay',
    appTitle: 'Administración FoalPay',
    title: 'Plataforma de gestión de tienda y consumo a plazos',
    description:
      'Cubre productos y pedidos, tiendas y empleados, aprobación de crédito, pagos y cobros, gestión de mora y decisiones de riesgo.',
    highlights: {
      mall: 'Operación de tienda',
      store: 'Gestión de sucursales',
      credit: 'Crédito integral',
      risk: 'Control de riesgo'
    },
    stats: {
      mall: { value: 'Tienda y sucursales', label: 'Productos, promociones, pedidos y personal' },
      credit: { value: 'Crédito', label: 'Aprobación, línea, desembolso, pago y cobranza' },
      risk: { value: 'Riesgo', label: 'Decisiones, estrategias, modelos, listas y alertas' }
    }
  },
  // 登录页面国际化
  login: {
    username: 'Usuario',
    password: 'Contraseña',
    login: 'Iniciar sesión',
    logging: 'Iniciando sesión...',
    code: 'Código de verificación',
    rememberPassword: 'Recordarme',
    switchRegisterPage: 'Registrarse',
    eyebrow: 'Acceso al panel',
    subtitle: 'Inicia sesión en el panel de operaciones con tu cuenta actual.',
    thirdPartyLogin: 'Inicio de sesión con terceros',
    rule: {
      username: {
        required: 'Ingresa tu cuenta'
      },
      password: {
        required: 'Ingresa tu contraseña'
      },
      code: {
        required: 'Ingresa el código de verificación'
      }
    },
    social: {
      facebook: 'Iniciar sesión con Facebook',
      google: 'Iniciar sesión con Google',
      apple: 'Iniciar sesión con Apple'
    }
  },
  // 注册页面国际化
  register: {
    username: 'Usuario',
    password: 'Contraseña',
    confirmPassword: 'Confirmar contraseña',
    register: 'Registrarse',
    registering: 'Registrando...',
    registerSuccess: '¡Felicidades, tu cuenta {username} se registró correctamente!',
    alertTitle: 'Aviso del sistema',
    code: 'Código de verificación',
    switchLoginPage: 'Iniciar sesión con una cuenta existente',
    eyebrow: 'Registro en el panel',
    subtitle: 'Crea una cuenta del panel de operaciones con el sistema actual de permisos e inicio de sesión.',
    tip: 'Después del registro volverás a la página de inicio de sesión para completar la autenticación.',
    rule: {
      username: {
        required: 'Ingresa tu cuenta',
        length: 'La cuenta debe tener entre {min} y {max} caracteres'
      },
      password: {
        required: 'Ingresa tu contraseña',
        length: 'La contraseña debe tener entre {min} y {max} caracteres',
        pattern: 'No puede contener caracteres no permitidos: {strings}'
      },
      code: {
        required: 'Ingresa el código de verificación'
      },
      confirmPassword: {
        required: 'Vuelve a ingresar tu contraseña',
        equalToPassword: 'Las contraseñas no coinciden'
      }
    }
  },
  // 导航栏国际化
  navbar: {
    full: 'Pantalla completa',
    language: 'Idioma',
    dashboard: 'Inicio',
    document: 'Documento',
    message: 'Mensajes',
    layoutSize: 'Tamaño de diseño',
    layoutSetting: 'Configuración de diseño',
    personalCenter: 'Centro personal',
    logout: 'Cerrar sesión'
  },
  shop: shopEs,
  storeWorkbench: storeEs
};
