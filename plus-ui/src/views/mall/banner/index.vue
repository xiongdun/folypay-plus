<template>
  <div class="p-2 page-shell mall-banner-page">
    <div class="search-wrap">
      <el-card shadow="hover" class="search-panel" :class="{ 'is-collapsed': !showSearch }">
        <template #header>
          <div class="panel-heading search-panel-toggle" @click.stop="showSearch = !showSearch">
            <div><h3>筛选条件</h3></div>
          </div>
        </template>
        <el-form ref="queryFormRef" :model="queryParams" :inline="true" class="query-form">
          <el-form-item label="标题(西语)" prop="titleEs">
            <el-input v-model="queryParams.titleEs" placeholder="请输入西班牙语标题" clearable @keyup.enter="handleQuery" />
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
            <h3>轮播图列表</h3>
          </div>
          <div class="toolbar-actions">
            <el-button type="primary" plain icon="Plus" @click="handleAdd" v-hasPermi="['mall:banner:add']">新增</el-button>
            <el-button type="success" plain icon="Edit" :disabled="single" @click="handleUpdate()" v-hasPermi="['mall:banner:edit']">修改</el-button>
            <el-button type="danger" plain icon="Delete" :disabled="multiple" @click="handleDelete()" v-hasPermi="['mall:banner:remove']">删除</el-button>
            <right-toolbar v-model:show-search="showSearch" :search="false" @query-table="getList"></right-toolbar>
          </div>
        </div>
      </template>

      <el-table v-loading="loading" border class="data-table" :data="bannerList" @selection-change="handleSelectionChange">
        <el-table-column type="selection" width="55" align="center" />
        <el-table-column label="图片" prop="imageUrl" width="200" align="center">
          <template #default="scope">
            <image-preview :src="scope.row.imageUrl" :width="180" :height="72" />
          </template>
        </el-table-column>
        <el-table-column label="标题(西语)" prop="titleEs" min-width="160" show-overflow-tooltip />
        <el-table-column label="中文标题" prop="titleZh" min-width="140" show-overflow-tooltip />
        <el-table-column label="点击动作" prop="targetType" width="110" align="center">
          <template #default="scope">
            <dict-tag :options="mall_banner_target_type" :value="scope.row.targetType" />
          </template>
        </el-table-column>
        <el-table-column label="点击目标值" prop="targetValue" min-width="140" show-overflow-tooltip />
        <el-table-column label="排序" prop="sortOrder" width="80" align="center" />
        <el-table-column label="状态" prop="status" width="90" align="center">
          <template #default="scope">
            <dict-tag :options="mall_enable_status" :value="scope.row.status" />
          </template>
        </el-table-column>
        <el-table-column label="操作" align="center" class-name="small-padding fixed-width" width="100" fixed="right">
          <template #default="scope">
            <el-tooltip content="修改" placement="top">
              <el-button link type="primary" icon="Edit" @click="handleUpdate(scope.row)" v-hasPermi="['mall:banner:edit']"></el-button>
            </el-tooltip>
            <el-tooltip content="删除" placement="top">
              <el-button link type="primary" icon="Delete" @click="handleDelete(scope.row)" v-hasPermi="['mall:banner:remove']"></el-button>
            </el-tooltip>
          </template>
        </el-table-column>
      </el-table>

      <pagination v-show="total > 0" :total="total" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" @pagination="getList" />
    </el-card>

    <!-- 添加或修改轮播图对话框 -->
    <el-dialog :title="dialog.title" v-model="dialog.visible" width="640px" append-to-body>
      <el-form ref="bannerFormRef" :model="form" :rules="rules" label-width="120px">
        <el-form-item label="图片" prop="imageOssId">
          <image-upload v-model="form.imageOssId" :limit="1" />
        </el-form-item>
        <el-form-item label="西班牙语标题" prop="titleEs">
          <el-input v-model="form.titleEs" placeholder="请输入西班牙语标题" />
        </el-form-item>
        <el-form-item label="中文标题" prop="titleZh">
          <el-input v-model="form.titleZh" placeholder="请输入中文标题" />
        </el-form-item>
        <el-form-item label="英文标题" prop="titleEn">
          <el-input v-model="form.titleEn" placeholder="请输入英文标题" />
        </el-form-item>
        <el-form-item label="点击动作" prop="targetType">
          <el-select v-model="form.targetType" placeholder="请选择点击动作">
            <el-option v-for="dict in mall_banner_target_type" :key="dict.value" :label="dict.label" :value="dict.value" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="form.targetType !== 'NONE'" label="点击目标值" prop="targetValue">
          <el-input v-model="form.targetValue" placeholder="商品ID / 促销活动ID / 外部地址" />
        </el-form-item>
        <el-form-item label="显示顺序" prop="sortOrder">
          <el-input-number v-model="form.sortOrder" controls-position="right" :min="0" />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-radio-group v-model="form.status">
            <el-radio v-for="dict in mall_enable_status" :key="dict.value" :value="dict.value">{{ dict.label }}</el-radio>
          </el-radio-group>
        </el-form-item>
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

<script setup name="MallBanner" lang="ts">
import { addBanner, delBanner, getBanner, listBanner, updateBanner } from '@/api/mall/banner';
import { BannerForm, BannerQuery, BannerVO } from '@/api/mall/banner/types';
import { useLoading } from '@/hooks/async/useLoading';
import { useFormDialog } from '@/hooks/dialog/useFormDialog';
import { useSearchReset } from '@/hooks/form/useSearchReset';
import { useSearchToggle } from '@/hooks/form/useSearchToggle';
import { useTableSelection } from '@/hooks/table/useTableSelection';
import { useDict } from '@/utils/dict';
import modal from '@/plugins/modal';

const { mall_enable_status, mall_banner_target_type } = toRefs<any>(
  useDict('mall_enable_status', 'mall_banner_target_type')
);

const bannerList = ref<BannerVO[]>([]);
const buttonLoading = ref(false);
const { loading, withLoading } = useLoading(true);
const { showSearch } = useSearchToggle();
const total = ref(0);

const queryFormRef = ref<ElFormInstance>();
const bannerFormRef = ref<ElFormInstance>();

const initFormData: BannerForm = {
  bannerId: undefined,
  titleEs: undefined,
  titleZh: undefined,
  titleEn: undefined,
  imageOssId: undefined,
  targetType: 'NONE',
  targetValue: undefined,
  sortOrder: 0,
  status: 'ENABLE',
  remark: undefined
};
const data = reactive<PageData<BannerForm, BannerQuery>>({
  form: { ...initFormData },
  queryParams: {
    pageNum: 1,
    pageSize: 10,
    titleEs: undefined,
    status: undefined
  },
  rules: {
    imageOssId: [{ required: true, message: '轮播图图片不能为空', trigger: 'change' }]
  }
});
const { queryParams, form, rules } = toRefs(data);
const { ids, single, multiple, handleSelectionChange } = useTableSelection<BannerVO>(item => item.bannerId);
const { dialog, resetForm: reset, openDialog, showDialog, closeDialog } = useFormDialog({
  form,
  formRef: bannerFormRef,
  initialFormData: initFormData
});

/** 查询轮播图列表 */
const getList = async () => {
  await withLoading(async () => {
    const res = await listBanner(queryParams.value);
    bannerList.value = res.data?.rows;
    total.value = res.data?.total;
  });
};

/** 取消按钮 */
const cancel = () => {
  reset();
  closeDialog();
};

/** 搜索按钮操作 */
const handleQuery = () => {
  queryParams.value.pageNum = 1;
  getList();
};

const { resetQuery } = useSearchReset({
  queryFormRef,
  queryParams,
  pageNumKey: 'pageNum',
  pageSizeKey: 'pageSize',
  initialPageSize: 10,
  afterReset: () => {
    handleQuery();
  }
});

/** 新增按钮操作 */
const handleAdd = () => {
  openDialog('添加轮播图');
};

/** 修改按钮操作 */
const handleUpdate = async (row?: Partial<BannerVO>) => {
  reset();
  const targetBannerId = row?.bannerId || ids.value[0];
  const res = await getBanner(targetBannerId);
  Object.assign(form.value, res.data);
  showDialog('修改轮播图');
};

/** 提交按钮 */
const submitForm = () => {
  bannerFormRef.value?.validate(async (valid: boolean) => {
    if (!valid) {
      return;
    }
    buttonLoading.value = true;
    if (form.value.bannerId) {
      await updateBanner(form.value).finally(() => (buttonLoading.value = false));
    } else {
      await addBanner(form.value).finally(() => (buttonLoading.value = false));
    }
    modal.msgSuccess('操作成功');
    closeDialog();
    await getList();
  });
};

/** 删除按钮操作 */
const handleDelete = async (row?: Partial<BannerVO>) => {
  const targetBannerIds = row?.bannerId || ids.value;
  await modal.confirm('是否确认删除轮播图编号为"' + targetBannerIds + '"的数据项？');
  await delBanner(targetBannerIds);
  modal.msgSuccess('删除成功');
  await getList();
};

onMounted(() => {
  getList();
});
</script>
