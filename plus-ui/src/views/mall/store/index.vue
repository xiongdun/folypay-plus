<template>
  <div class="p-2 page-shell mall-store-page">
    <div class="search-wrap">
      <el-card shadow="hover" class="search-panel" :class="{ 'is-collapsed': !showSearch }">
        <template #header>
          <div class="panel-heading search-panel-toggle" @click.stop="showSearch = !showSearch">
            <div><h3>筛选条件</h3></div>
          </div>
        </template>
        <el-form ref="queryFormRef" :model="queryParams" :inline="true" class="query-form">
          <el-form-item label="门店名(西语)" prop="nameEs">
            <el-input v-model="queryParams.nameEs" placeholder="请输入西班牙语门店名" clearable @keyup.enter="handleQuery" />
          </el-form-item>
          <el-form-item label="州" prop="state">
            <el-input v-model="queryParams.state" placeholder="请输入州" clearable @keyup.enter="handleQuery" />
          </el-form-item>
          <el-form-item label="市" prop="municipality">
            <el-input v-model="queryParams.municipality" placeholder="请输入市" clearable @keyup.enter="handleQuery" />
          </el-form-item>
          <el-form-item label="状态" prop="status">
            <el-select v-model="queryParams.status" placeholder="请选择状态" clearable>
              <el-option v-for="dict in mall_enable_status" :key="dict.value" :label="dict.label" :value="dict.value" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
            <el-button icon="Refresh" @click="resetQuery">重置</el-button>
          </el-form-item>
        </el-form>
      </el-card>
    </div>

    <el-card shadow="hover" class="table-panel">
      <template #header>
        <div class="toolbar-shell">
          <div class="table-heading">
            <h3>门店列表</h3>
          </div>
          <div class="toolbar-actions">
            <el-button type="primary" plain icon="Plus" @click="handleAdd" v-hasPermi="['mall:store:add']">新增</el-button>
            <el-button type="success" plain icon="Edit" :disabled="single" @click="handleUpdate()" v-hasPermi="['mall:store:edit']">修改</el-button>
            <el-button type="danger" plain icon="Delete" :disabled="multiple" @click="handleDelete()" v-hasPermi="['mall:store:remove']">删除</el-button>
            <right-toolbar v-model:show-search="showSearch" :search="false" @query-table="getList"></right-toolbar>
          </div>
        </div>
      </template>

      <el-table v-loading="loading" border class="data-table" :data="storeList" @selection-change="handleSelectionChange">
        <el-table-column type="selection" width="55" align="center" />
        <el-table-column label="门店名(西语)" prop="nameEs" min-width="160" show-overflow-tooltip />
        <el-table-column label="中文名" prop="nameZh" min-width="130" show-overflow-tooltip />
        <el-table-column label="州/市" min-width="180" show-overflow-tooltip>
          <template #default="scope">{{ scope.row.state }} / {{ scope.row.municipality }}</template>
        </el-table-column>
        <el-table-column label="地址" min-width="200" show-overflow-tooltip>
          <template #default="scope">{{ scope.row.street }} {{ scope.row.numExterior }}, Col. {{ scope.row.colonia }}, C.P. {{ scope.row.postalCode }}</template>
        </el-table-column>
        <el-table-column label="联系电话" prop="phone" width="140" />
        <el-table-column label="增值税率" width="100" align="right">
          <template #default="scope">{{ scope.row.ivaRate }}%</template>
        </el-table-column>
        <el-table-column label="支持自提" width="90" align="center">
          <template #default="scope">
            <span>{{ scope.row.supportPickup === '1' ? '是' : '否' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" prop="status" width="90" align="center">
          <template #default="scope">
            <dict-tag :options="mall_enable_status" :value="scope.row.status" />
          </template>
        </el-table-column>
        <el-table-column label="操作" align="center" class-name="small-padding fixed-width" width="100" fixed="right">
          <template #default="scope">
            <el-tooltip content="修改" placement="top">
              <el-button link type="primary" icon="Edit" @click="handleUpdate(scope.row)" v-hasPermi="['mall:store:edit']"></el-button>
            </el-tooltip>
            <el-tooltip content="删除" placement="top">
              <el-button link type="primary" icon="Delete" @click="handleDelete(scope.row)" v-hasPermi="['mall:store:remove']"></el-button>
            </el-tooltip>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- 添加或修改门店对话框 -->
    <el-dialog :title="dialog.title" v-model="dialog.visible" width="760px" append-to-body>
      <el-form ref="storeFormRef" :model="form" :rules="rules" label-width="130px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="西班牙语名称" prop="nameEs">
              <el-input v-model="form.nameEs" placeholder="例如 Sucursal Centro" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="中文名称" prop="nameZh">
              <el-input v-model="form.nameZh" placeholder="缺失时显示西班牙语" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="英文名称" prop="nameEn">
              <el-input v-model="form.nameEn" placeholder="缺失时显示西班牙语" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="营业时间" prop="businessHours">
              <el-input v-model="form.businessHours" placeholder="例如 Lun-Sáb 10:00-20:00" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="联系电话" prop="phone">
              <el-input v-model="form.phone" placeholder="含 +52 国家码" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="WhatsApp" prop="whatsapp">
              <el-input v-model="form.whatsapp" placeholder="含 +52 国家码" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-divider content-position="left">地址</el-divider>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="州" prop="state">
              <el-input v-model="form.state" placeholder="例如 Ciudad de México" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="市/区" prop="municipality">
              <el-input v-model="form.municipality" placeholder="例如 Cuauhtémoc" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="社区" prop="colonia">
              <el-input v-model="form.colonia" placeholder="例如 Centro" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="邮编" prop="postalCode">
              <el-input v-model="form.postalCode" placeholder="5 位邮编" />
            </el-form-item>
          </el-col>
          <el-col :span="16">
            <el-form-item label="街道" prop="street">
              <el-input v-model="form.street" placeholder="例如 Av. Reforma" />
            </el-form-item>
          </el-col>
          <el-col :span="4">
            <el-form-item label-width="0" prop="numExterior">
              <el-input v-model="form.numExterior" placeholder="室外门牌号" />
            </el-form-item>
          </el-col>
          <el-col :span="4">
            <el-form-item label-width="0" prop="numInterior">
              <el-input v-model="form.numInterior" placeholder="室内门牌号" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="参考地标" prop="addressReference">
              <el-input v-model="form.addressReference" placeholder="例如 frente al parque" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-divider content-position="left">位置与自提</el-divider>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="纬度" prop="latitude">
              <el-input-number v-model="form.latitude" controls-position="right" :precision="7" :step="0.0001" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="经度" prop="longitude">
              <el-input-number v-model="form.longitude" controls-position="right" :precision="7" :step="0.0001" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="增值税率(%)" prop="ivaRate">
              <el-input-number v-model="form.ivaRate" controls-position="right" :min="0" :max="100" :precision="2" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="支持到店自提" prop="supportPickup">
              <el-radio-group v-model="form.supportPickup">
                <el-radio value="1">是</el-radio>
                <el-radio value="0">否</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="显示顺序" prop="sortOrder">
              <el-input-number v-model="form.sortOrder" controls-position="right" :min="0" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态" prop="status">
              <el-radio-group v-model="form.status">
                <el-radio v-for="dict in mall_enable_status" :key="dict.value" :value="dict.value">{{ dict.label }}</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="备注" prop="remark">
          <el-input v-model="form.remark" type="textarea" placeholder="请输入内容" />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button :loading="buttonLoading" type="primary" @click="submitForm">确 定</el-button>
          <el-button @click="cancel">取 消</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup name="MallStore" lang="ts">
import { addStore, delStore, getStore, listStore, updateStore } from '@/api/mall/store';
import { StoreForm, StoreQuery, StoreVO } from '@/api/mall/store/types';
import { useLoading } from '@/hooks/async/useLoading';
import { useFormDialog } from '@/hooks/dialog/useFormDialog';
import { useSearchReset } from '@/hooks/form/useSearchReset';
import { useSearchToggle } from '@/hooks/form/useSearchToggle';
import { useTableSelection } from '@/hooks/table/useTableSelection';
import { useDict } from '@/utils/dict';
import modal from '@/plugins/modal';

const { mall_enable_status } = toRefs<any>(useDict('mall_enable_status'));

const storeList = ref<StoreVO[]>([]);
const buttonLoading = ref(false);
const { loading, withLoading } = useLoading(true);
const { showSearch } = useSearchToggle();

const queryFormRef = ref<ElFormInstance>();
const storeFormRef = ref<ElFormInstance>();

const initFormData: StoreForm = {
  storeId: undefined,
  nameEs: undefined,
  nameZh: undefined,
  nameEn: undefined,
  phone: undefined,
  whatsapp: undefined,
  businessHours: undefined,
  state: undefined,
  municipality: undefined,
  colonia: undefined,
  street: undefined,
  numExterior: undefined,
  numInterior: undefined,
  postalCode: undefined,
  addressReference: undefined,
  latitude: undefined,
  longitude: undefined,
  ivaRate: 16,
  supportPickup: '1',
  status: 'ENABLE',
  sortOrder: 0,
  remark: undefined
};
const data = reactive<PageData<StoreForm, StoreQuery>>({
  form: { ...initFormData },
  queryParams: {
    nameEs: undefined,
    state: undefined,
    municipality: undefined,
    status: undefined
  },
  rules: {
    nameEs: [{ required: true, message: '西班牙语门店名不能为空', trigger: 'blur' }],
    state: [{ required: true, message: '州不能为空', trigger: 'blur' }],
    municipality: [{ required: true, message: '市不能为空', trigger: 'blur' }],
    street: [{ required: true, message: '街道不能为空', trigger: 'blur' }],
    latitude: [{ required: true, message: '纬度不能为空', trigger: 'change' }],
    longitude: [{ required: true, message: '经度不能为空', trigger: 'change' }]
  }
});
const { queryParams, form, rules } = toRefs(data);
const { ids, single, multiple, handleSelectionChange } = useTableSelection<StoreVO>(item => item.storeId);
const { dialog, resetForm: reset, openDialog, showDialog, closeDialog } = useFormDialog({
  form,
  formRef: storeFormRef,
  initialFormData: initFormData
});

/** 查询门店列表 */
const getList = async () => {
  await withLoading(async () => {
    const res = await listStore(queryParams.value);
    storeList.value = res.data;
  });
};

/** 取消按钮 */
const cancel = () => {
  reset();
  closeDialog();
};

/** 搜索按钮操作 */
const handleQuery = () => {
  getList();
};

const { resetQuery } = useSearchReset({
  queryFormRef,
  queryParams,
  afterReset: () => {
    handleQuery();
  }
});

/** 新增按钮操作 */
const handleAdd = () => {
  openDialog('添加门店');
};

/** 修改按钮操作 */
const handleUpdate = async (row?: Partial<StoreVO>) => {
  reset();
  const targetStoreId = row?.storeId || ids.value[0];
  const res = await getStore(targetStoreId);
  Object.assign(form.value, res.data);
  showDialog('修改门店');
};

/** 提交按钮 */
const submitForm = () => {
  storeFormRef.value?.validate(async (valid: boolean) => {
    if (!valid) {
      return;
    }
    buttonLoading.value = true;
    if (form.value.storeId) {
      await updateStore(form.value).finally(() => (buttonLoading.value = false));
    } else {
      await addStore(form.value).finally(() => (buttonLoading.value = false));
    }
    modal.msgSuccess('操作成功');
    closeDialog();
    await getList();
  });
};

/** 删除按钮操作 */
const handleDelete = async (row?: Partial<StoreVO>) => {
  const targetStoreIds = row?.storeId || ids.value;
  await modal.confirm('是否确认删除门店编号为"' + targetStoreIds + '"的数据项？');
  await delStore(targetStoreIds);
  modal.msgSuccess('删除成功');
  await getList();
};

onMounted(() => {
  getList();
});
</script>
