package org.dromara.credit.api.domain.apply;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 进件地址信息
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
public class AddressInfo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 地址类型(HOME住址 WORK工作地址)
     */
    private String addressType;

    /**
     * 州
     */
    private String state;

    /**
     * 市/区
     */
    private String municipality;

    /**
     * 社区
     */
    private String colonia;

    /**
     * 街道
     */
    private String street;

    /**
     * 门牌号(外)
     */
    private String numExterior;

    /**
     * 门牌号(内)
     */
    private String numInterior;

    /**
     * 邮编CP
     */
    private String postalCode;

    /**
     * 参考地标
     */
    private String reference;

    /**
     * 居住年限
     */
    private Integer yearsAtAddress;

    /**
     * 房屋性质(propia自有 rentada租赁 familiar亲属)
     */
    private String residenceType;

}
