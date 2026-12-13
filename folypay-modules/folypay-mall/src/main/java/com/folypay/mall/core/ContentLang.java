package com.folypay.mall.core;

import com.folypay.common.core.utils.StringUtils;
import com.folypay.mall.enums.LangEnum;

/**
 * 商城多语言内容解析:按语言取对应内容,该语言未填写时回落西班牙语
 *
 * @author xiongdun
 * @since 2026/12/13
 */
public final class ContentLang {

    private ContentLang() {
    }

    /**
     * 按语言解析内容
     *
     * @param lang 语言
     * @param es   西班牙语内容(回落语言)
     * @param zh   中文内容
     * @param en   英文内容
     * @return 对应语言的内容,为空时返回西班牙语内容
     */
    public static String resolve(LangEnum lang, String es, String zh, String en) {
        if (lang == LangEnum.ZH) {
            return StringUtils.blankToDefault(zh, es);
        }
        if (lang == LangEnum.EN) {
            return StringUtils.blankToDefault(en, es);
        }
        return es;
    }

}
