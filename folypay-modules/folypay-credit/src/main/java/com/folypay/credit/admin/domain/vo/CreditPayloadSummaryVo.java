package com.folypay.credit.admin.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 进件原始报文摘要：只输出结构/字段名/计数与哈希，不输出字段值或原始报文。
 */
@Data
public class CreditPayloadSummaryVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String sha256;

    private long sizeBytes;

    private boolean parsed;

    private String message;

    private List<Section> sections = new ArrayList<>();

    @Data
    public static class Section implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        private String name;

        private String kind;

        private int fieldCount;

        private int itemCount;

        private List<String> fieldNames = new ArrayList<>();
    }
}
