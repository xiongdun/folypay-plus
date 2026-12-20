// 自定义国际化配置
import { createI18n } from 'vue-i18n';
import { LanguageEnum } from '@/enums/LanguageEnum';
import en_US from '@/lang/en_US';
import zh_CN from '@/lang/zh_CN';
import es_MX from '@/lang/es_MX';
import shopZh from '@/shop/i18n/zh';
import shopEn from '@/shop/i18n/en';
import storeZh from '@/store/i18n/zh';
import storeEn from '@/store/i18n/en';

/**
 * 获取当前语言
 * @returns zh-cn|en ...
 */
export const getLanguage = (): LanguageEnum => {
  const language = useStorage<LanguageEnum>('language', LanguageEnum.zh_CN);
  if (language.value) {
    return language.value;
  }
  return LanguageEnum.zh_CN;
};

const i18n = createI18n({
  globalInjection: true,
  allowComposition: true,
  legacy: false,
  locale: getLanguage(),
  // 西班牙语只覆盖商城文案,后台文案缺失时回落英文
  fallbackLocale: LanguageEnum.en_US,
  messages: {
    // 商城文案以独立命名空间挂到各语言下,不改动后台原有的语言文件
    zh_CN: { ...zh_CN, shop: shopZh, storeWorkbench: storeZh },
    en_US: { ...en_US, shop: shopEn, storeWorkbench: storeEn },
    es_MX: es_MX
  }
});

export default i18n;

export type LanguageType = typeof zh_CN;
