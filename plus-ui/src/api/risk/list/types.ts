export type RiskId = string | number;

export interface RiskListQuery extends PageQuery {
    listType?: string;
    subjectType?: string;
    subjectHash?: string;
    sourceCode?: string;
    entryStatus?: string;
    params?: Record<string, unknown>;
}

export interface RiskListEntryVO extends BaseEntity {
    entryId: RiskId;
    listType: "BLACK" | "WHITE" | "GRAY";
    subjectType: string;
    subjectValue?: string;
    subjectHash?: string;
    sourceType?: string;
    sourceCode: string;
    sourceRecordId?: string;
    reasonCode: string;
    reason?: string;
    listVersion: string;
    strategyAction?: string;
    effectiveTime: string;
    expireTime?: string;
    entryStatus: string;
    remark?: string;
}

export interface RiskListEntryForm {
    entryId?: RiskId;
    listType: "BLACK" | "WHITE" | "GRAY";
    subjectType: string;
    /** 编辑且未授权查看原值时留空，由服务端保留原对象值。 */
    subjectValue?: string;
    subjectHash?: string;
    sourceType?: string;
    sourceCode: string;
    sourceRecordId?: string;
    reasonCode: string;
    reason?: string;
    listVersion: string;
    strategyAction?: string;
    effectiveTime: string;
    expireTime?: string;
    entryStatus?: string;
    remark?: string;
}
