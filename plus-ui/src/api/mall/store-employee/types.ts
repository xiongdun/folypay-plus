export interface StoreEmployeeVo {
  employeeId: string | number;
  username: string;
  employeeName: string;
  status: string;
  channel: string;
  storeIds: Array<string | number>;
  storeNames: string[];
  permissions: string[];
  createTime?: string;
}

export interface StoreEmployeeForm extends BaseEntity {
  employeeId?: string | number;
  username: string;
  password?: string;
  employeeName: string;
  status: string;
  storeIds: Array<string | number>;
  permissions: string[];
}

export interface StoreEmployeeQuery {
  username?: string;
  employeeName?: string;
  status?: string;
  storeId?: string | number;
}
