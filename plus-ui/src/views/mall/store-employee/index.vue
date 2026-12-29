<template>
  <div class="p-2 page-shell mall-store-employee-page">
    <div class="search-wrap">
      <el-card shadow="hover" class="search-panel" :class="{ 'is-collapsed': !showSearch }">
        <template #header>
          <div class="panel-heading search-panel-toggle" @click.stop="showSearch = !showSearch">
            <div><h3>筛选条件</h3></div>
          </div>
        </template>
        <el-form :model="query" :inline="true" class="query-form">
          <el-form-item label="登录账号">
            <el-input v-model="query.username" clearable placeholder="例如 mariana.centro" @keyup.enter="load" />
          </el-form-item>
          <el-form-item label="员工姓名">
            <el-input v-model="query.employeeName" clearable @keyup.enter="load" />
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="query.status" clearable placeholder="全部">
              <el-option label="启用" value="ENABLE" />
              <el-option label="停用" value="DISABLE" />
            </el-select>
          </el-form-item>
          <el-form-item label="授权门店">
            <el-select v-model="query.storeId" clearable filterable placeholder="全部门店">
              <el-option v-for="store in stores" :key="store.storeId" :label="storeLabel(store)" :value="store.storeId" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" icon="Search" @click="load">查询</el-button>
            <el-button icon="Refresh" @click="resetQuery">重置</el-button>
          </el-form-item>
        </el-form>
      </el-card>
    </div>

    <el-card shadow="hover" class="table-panel">
      <template #header>
        <div class="toolbar-shell">
          <div class="table-heading">
            <h3>门店员工</h3>
          </div>
          <div class="toolbar-actions">
            <el-button v-hasPermi="['mall:store:employee:add']" type="primary" plain icon="Plus" @click="openAdd">新增门店员工</el-button>
            <right-toolbar v-model:show-search="showSearch" :search="false" @query-table="load" />
          </div>
        </div>
      </template>
      <el-table v-loading="loading" :data="rows" class="data-table" border>
        <el-table-column prop="username" label="登录账号" min-width="150" />
        <el-table-column prop="employeeName" label="员工姓名" min-width="150" />
        <el-table-column label="授权门店" min-width="220">
          <template #default="{ row }">{{ row.storeNames.join('、') || '-' }}</template>
        </el-table-column>
        <el-table-column label="权限" min-width="230">
          <template #default="{ row }">
            <el-tag v-for="item in row.permissions" :key="item" class="mr-1" size="small">{{ permissionLabel(item) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="row.status === 'ENABLE' ? 'success' : 'info'">{{ row.status === 'ENABLE' ? '启用' : '停用' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="创建时间" width="180" />
        <el-table-column label="操作" align="center" class-name="small-padding fixed-width" width="100" fixed="right">
          <template #default="{ row }">
            <el-tooltip content="编辑" placement="top">
              <el-button v-hasPermi="['mall:store:employee:edit']" link type="primary" icon="Edit" @click="openEdit(row)"></el-button>
            </el-tooltip>
            <el-tooltip content="停用" placement="top" v-if="row.status === 'ENABLE'">
              <el-button v-hasPermi="['mall:store:employee:remove']" link type="danger" icon="Lock" @click="disable(row)"></el-button>
            </el-tooltip>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog v-model="visible" :title="form.employeeId ? '编辑门店员工' : '新增门店员工'" width="720px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="登录账号" prop="username">
          <el-input v-model="form.username" maxlength="64" placeholder="建议使用姓名拼音或工号" autocomplete="off" />
        </el-form-item>
        <el-form-item label="员工姓名" prop="employeeName">
          <el-input v-model="form.employeeName" maxlength="100" autocomplete="off" />
        </el-form-item>
        <el-form-item :label="form.employeeId ? '重置密码' : '初始密码'" prop="password">
          <el-input v-model="form.password" type="password" show-password maxlength="72" autocomplete="new-password"
                    :placeholder="form.employeeId ? '留空表示不修改密码' : '8-72 个字符'" />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-radio-group v-model="form.status">
            <el-radio value="ENABLE">启用</el-radio>
            <el-radio value="DISABLE">停用</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="授权门店" prop="storeIds">
          <el-select v-model="form.storeIds" multiple filterable class="w-full" placeholder="选择可登录的门店">
            <el-option v-for="store in stores" :key="store.storeId" :label="storeLabel(store)" :value="store.storeId" />
          </el-select>
        </el-form-item>
        <el-form-item label="操作权限" prop="permissions">
          <el-checkbox-group v-model="form.permissions">
            <el-checkbox v-for="item in permissionOptions" :key="item.value" :value="item.value">{{ item.label }}</el-checkbox>
          </el-checkbox-group>
        </el-form-item>
        <el-alert type="info" :closable="false" title="员工只能登录被授权且处于启用状态的门店；密码仅保存 BCrypt 摘要。" />
      </el-form>
      <template #footer>
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus';
import { addStoreEmployee, disableStoreEmployee, getStoreEmployee, listStoreEmployee, updateStoreEmployee } from '@/api/mall/store-employee';
import type { StoreEmployeeForm, StoreEmployeeQuery, StoreEmployeeVo } from '@/api/mall/store-employee/types';
import { listStore } from '@/api/mall/store';
import type { StoreVO } from '@/api/mall/store/types';
import { useSearchToggle } from '@/hooks/form/useSearchToggle';

const { showSearch } = useSearchToggle();
const loading = ref(false);
const saving = ref(false);
const visible = ref(false);
const rows = ref<StoreEmployeeVo[]>([]);
const stores = ref<StoreVO[]>([]);
const formRef = ref<FormInstance>();
const query = reactive<StoreEmployeeQuery>({});
const permissionOptions = [
  { value: 'store:*', label: '全部门店权限' },
  { value: 'store:visit:verify', label: '到店核验' },
  { value: 'store:order:create', label: '发起订单' },
  { value: 'store:order:list', label: '查看门店订单' },
  { value: 'store:collection:offline', label: '登记线下收款' },
  { value: 'store:collection:refund', label: '登记退款' },
  { value: 'store:delivery:create', label: '登记交付' },
  { value: 'store:delivery:recover', label: '恢复交付' },
  { value: 'store:evidence:edit', label: '编辑证据' },
  { value: 'store:evidence:list', label: '查看证据' },
  { value: 'store:audit:list', label: '查看审计' }
];
const defaultPermissions = ['store:visit:verify', 'store:order:create', 'store:collection:offline', 'store:delivery:create'];
const emptyForm = (): StoreEmployeeForm => ({ username: '', password: '', employeeName: '', status: 'ENABLE', storeIds: [], permissions: [...defaultPermissions] });
const form = reactive<StoreEmployeeForm>(emptyForm());
const rules: FormRules = {
  username: [{ required: true, message: '请输入登录账号', trigger: 'blur' }],
  employeeName: [{ required: true, message: '请输入员工姓名', trigger: 'blur' }],
  password: [{ validator: (_rule, value, callback) => {
    if (!form.employeeId && !value) callback(new Error('请输入初始密码'));
    else if (value && (value.length < 8 || value.length > 72)) callback(new Error('密码长度必须为8到72个字符'));
    else callback();
  }, trigger: 'blur' }],
  storeIds: [{ type: 'array', required: true, min: 1, message: '至少授权一个门店', trigger: 'change' }],
  permissions: [{ type: 'array', required: true, min: 1, message: '至少选择一个权限', trigger: 'change' }]
};

const storeLabel = (store: StoreVO) => `${store.nameZh || store.nameEs}（${store.storeId}）`;
const permissionLabel = (value: string) => permissionOptions.find(item => item.value === value)?.label || value;

async function loadStores() {
  stores.value = (await listStore({ status: 'ENABLE' })).data;
}
async function load() {
  loading.value = true;
  try { rows.value = (await listStoreEmployee(query)).data; }
  catch { ElMessage.error('门店员工加载失败'); }
  finally { loading.value = false; }
}
function resetQuery() {
  query.username = undefined; query.employeeName = undefined; query.status = undefined; query.storeId = undefined;
  load();
}
function openAdd() {
  Object.assign(form, emptyForm());
  visible.value = true;
}
async function openEdit(row: any) {
  try {
    const detail = (await getStoreEmployee(row.employeeId)).data;
    Object.assign(form, { ...detail, password: '' });
    visible.value = true;
  } catch { ElMessage.error('员工详情加载失败'); }
}
async function submit() {
  if (!(await formRef.value?.validate().catch(() => false))) return;
  saving.value = true;
  try {
    if (form.employeeId) await updateStoreEmployee({ ...form, password: form.password || undefined });
    else await addStoreEmployee({ ...form });
    ElMessage.success(form.employeeId ? '员工已更新' : '员工已创建');
    visible.value = false;
    await load();
  } catch { /* 请求封装已显示服务端错误 */ }
  finally { saving.value = false; }
}
async function disable(row: any) {
  try {
    await ElMessageBox.confirm(`停用 ${row.employeeName}（${row.username}）？停用后将立即无法登录门店工作台。`, '确认停用', { type: 'warning' });
    await disableStoreEmployee(row.employeeId);
    ElMessage.success('员工已停用');
    await load();
  } catch { /* 取消或请求已处理 */ }
}
onMounted(async () => { await loadStores(); await load(); });
</script>
