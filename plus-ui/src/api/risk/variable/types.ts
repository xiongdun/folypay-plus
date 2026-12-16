export type RiskId = string | number;

export interface RiskVariableQuery extends PageQuery {
    variableCode?: string;
    variableName?: string;
    sourceType?: string;
    variableStatus?: string;
    params?: Record<string, unknown>;
}

export interface RiskVariableVO extends BaseEntity {
    variableId: RiskId;
    variableCode: string;
    variableName: string;
    businessDefinition: string;
    dataType: string;
    numericPrecision?: number;
    numericScale?: number;
    unit?: string;
    sourceType: string;
    sourceCode: string;
    ownerId?: RiskId;
    sensitiveLevel?: string;
    currentVersion?: string;
    variableStatus?: string;
    remark?: string;
}

export interface RiskVariableForm {
    variableId?: RiskId;
    variableCode: string;
    variableName: string;
    businessDefinition: string;
    dataType: string;
    numericPrecision?: number;
    numericScale?: number;
    unit?: string;
    sourceType: string;
    sourceCode: string;
    ownerId?: RiskId;
    sensitiveLevel?: string;
    remark?: string;
}

export interface RiskVariableVersionQuery extends PageQuery {
    variableId?: RiskId;
    versionNo?: string;
    versionStatus?: string;
    validationStatus?: string;
}

export interface RiskVariableVersionVO extends BaseEntity {
    variableVersionId: RiskId;
    variableId: RiskId;
    versionNo: string;
    sourceType: string;
    sourceCode: string;
    dataType: string;
    numericPrecision?: number;
    numericScale?: number;
    calcLogic?: string;
    windowType: string;
    windowValue?: number;
    windowUnit: string;
    engineVersion: string;
    onlineImplHash?: string;
    offlineImplHash?: string;
    consistencyTolerance?: number;
    nullRateThreshold?: number;
    freshnessThresholdMs?: number;
    driftThreshold?: number;
    missingPolicy?: string;
    defaultValue?: string;
    versionStatus?: string;
    validationStatus?: string;
    validationReport?: string;
    effectiveTime?: string;
    expireTime?: string;
    remark?: string;
}

export interface RiskVariableVersionForm {
    variableVersionId?: RiskId;
    variableId: RiskId;
    versionNo?: string;
    sourceType: string;
    sourceCode: string;
    dataType: string;
    numericPrecision?: number;
    numericScale?: number;
    calcLogic?: string;
    windowType: string;
    windowValue?: number;
    windowUnit: string;
    engineVersion: string;
    onlineImplHash?: string;
    offlineImplHash?: string;
    consistencyTolerance?: number;
    nullRateThreshold?: number;
    freshnessThresholdMs?: number;
    driftThreshold?: number;
    missingPolicy?: string;
    defaultValue?: string;
    effectiveTime?: string;
    expireTime?: string;
    remark?: string;
}

export interface RiskVariableLineageVO extends BaseEntity {
    lineageId: RiskId;
    variableVersionId: RiskId;
    sourceType: string;
    sourceId?: RiskId;
    sourceCode: string;
    sourceVersion?: string;
    targetType: string;
    targetId?: RiskId;
    targetCode: string;
    targetVersion?: string;
    relationType: string;
    dependencyPath?: string;
    remark?: string;
}

export interface RiskVariableDependencyVO {
    objectType: string;
    objectCode: string;
    objectVersion?: string;
}

export interface RiskVariableImpactVO {
    variableCode: string;
    affectedNodes: RiskVariableDependencyVO[];
    affectedLineages: RiskVariableLineageVO[];
}

export interface RiskVariableSetVO extends BaseEntity {
    variableSetId: RiskId;
    setCode: string;
    setName: string;
    versionNo: string;
    purpose: "RULE" | "STRATEGY" | "MODEL";
    ownerId?: RiskId;
    artifactHash?: string;
    versionStatus?: string;
    description?: string;
    remark?: string;
}

export interface RiskVariableSetForm {
    variableSetId?: RiskId;
    setCode: string;
    setName: string;
    versionNo: string;
    purpose: "RULE" | "STRATEGY" | "MODEL";
    ownerId?: RiskId;
    description?: string;
    remark?: string;
}

export interface RiskVariableSetItemVO extends BaseEntity {
    itemId: RiskId;
    variableSetId: RiskId;
    variableId: RiskId;
    variableVersionId: RiskId;
    variableCode: string;
    variableVersion: string;
    aliasName?: string;
    sortNo?: number;
    requiredFlag: string;
    missingPolicy?: string;
    remark?: string;
}

export interface RiskVariableSetItemForm {
    itemId?: RiskId;
    variableSetId: RiskId;
    variableId: RiskId;
    variableVersionId: RiskId;
    variableCode: string;
    variableVersion: string;
    aliasName?: string;
    sortNo?: number;
    requiredFlag: string;
    missingPolicy?: string;
    remark?: string;
}
