<template>
  <div class="p-2 page-shell mall-promotion-page">
    <div class="search-wrap">
      <el-card shadow="hover" class="search-panel" :class="{ 'is-collapsed': !showSearch }">
        <template #header>
          <div class="panel-heading search-panel-toggle" @click.stop="showSearch = !showSearch">
            <div><h3>筛选条件</h3></div>
          </div>
        </template>
        <el-form ref="queryFormRef" :model="queryParams" :inline="true" class="query-form">
          <el-form-item label="标题(西语)" prop="titleEs">
            <el-input v-model="queryParams.titleEs" placeholder="请输入西班牙语活动标题" clearable @keyup.enter="handleQuery" />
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
            <h3>促销活动列表</h3>
          </div>
          <div class="toolbar-actions">
            <el-button type="primary" plain icon="Plus" @click="handleAdd" v-hasPermi="['mall:promotion:add']">新增</el-button>
            <el-button type="success" plain icon="Edit" :disabled="single" @click="handleUpdate()" v-hasPermi="['mall:promotion:edit']">修改</el-button>
            <el-button type="danger" plain icon="Delete" :disabled="multiple" @click="handleDelete()" v-hasPermi="['mall:promotion:remove']">删除</el-button>
            <right-toolbar v-model:show-search="showSearch" :search="false" @query-table="getList"></right-toolbar>
          </div>
        </div>
      </template>

      <el-table v-loading="loading" border class="data-table" :data="promotionList" @selection-change="handleSelectionChange">
        <el-table-column type="selection" width="55" align="center" />
        <el-table-column label="封面" prop="coverUrl" width="120" align="center">
          <template #default="scope">
            <image-preview :src="scope.row.coverUrl" :width="100" :height="50" />
          </template>
        </el-table-column>
        <el-table-column label="标题(西语)" prop="titleEs" min-width="160" show-overflow-tooltip />
        <el-table-column label="中文标题" prop="titleZh" min-width="140" show-overflow-tooltip />
        <el-table-column label="开始时间" prop="startTime" width="160" align="center" />
        <el-table-column label="结束时间" prop="endTime" width="160" align="center" />
        <el-table-column label="关联商品数" width="100" align="center">
          <template #default="scope">{{ (scope.row.goodsIds || []).length }}</template>
        </el-table-column>
        <el-table-column label="排序" prop="sortOrder" width="80" align="center" />
        <el-table-column label="状态" prop="status" width="90" align="center">
          <template #default="scope">
            <dict-tag :options="mall_enable_status" :value="scope.row.status" />
          </template>
        </el-table-column>
        <el-table-column label="操作" align="center" class-name="small-padding fixed-width" width="100" fixed="right">
          <template #default="scope">
            <el-tooltip content="修改" placement="top">
              <el-button link type="primary" icon="Edit" @click="handleUpdate(scope.row)" v-hasPermi="['mall:promotion:edit']"></el-button>
            </el-tooltip>
            <el-tooltip content="删除" placement="top">
              <el-button link type="primary" icon="Delete" @click="handleDelete(scope.row)" v-hasPermi="['mall:promotion:remove']"></el-button>
            </el-tooltip>
          </template>
        </el-table-column>
      </el-table>

      <pagination v-show="total > 0" :total="total" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" @pagination="getList" />
    </el-card>

    <!-- 添加或修改促销活动对话框 -->
    <el-dialog :title="dialog.title" v-model="dialog.visible" width="640px" append-to-body>
      <el-form ref="promotionFormRef" :model="form" :rules="rules" label-width="120px">
        <el-form-item label="西班牙语标题" prop="titleEs">
          <el-input v-model="form.titleEs" placeholder="请输入西班牙语活动标题" />
        </el-form-item>
        <el-form-item label="中文标题" prop="titleZh">
          <el-input v-model="form.titleZh" placeholder="请输入中文活动标题" />
        </el-form-item>
        <el-form-item label="英文标题" prop="titleEn">
          <el-input v-model="form.titleEn" placeholder="请输入英文活动标题" />
        </el-form-item>
        <el-form-item label="西语描述" prop="descriptionEs">
          <el-input v-model="form.descriptionEs" type="textarea" :rows="3" placeholder="请输入内容" />
        </el-form-item>
        <el-form-item label="中文描述" prop="descriptionZh">
          <el-input v-model="form.descriptionZh" type="textarea" :rows="3" placeholder="请输入内容" />
        </el-form-item>
        <el-form-item label="英文描述" prop="descriptionEn">
          <el-input v-model="form.descriptionEn" type="textarea" :rows="3" placeholder="请输入内容" />
        </el-form-item>
        <el-form-item label="封面图" prop="coverOssId">
          <image-upload v-model="form.coverOssId" :limit="1" />
        </el-form-item>
        <el-form-item label="开始时间" prop="startTime">
          <el-date-picker clearable v-model="form.startTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" placeholder="请选择开始时间(墨西哥城时间)" />
        </el-form-item>
        <el-form-item label="结束时间" prop="endTime">
          <el-date-picker clearable v-model="form.endTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" placeholder="请选择结束时间(须晚于开始时间)" />
        </el-form-item>
        <el-form-item label="关联商品" prop="goodsIds">
          <el-select v-model="form.goodsIds" multiple filterable placeholder="请选择关联的商品" style="width: 100%">
            <el-option v-for="item in goodsOptions" :key="item.goodsId" :label="item.nameZh || item.nameEs" :value="item.goodsId" />
          </el-select>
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

<script setup name="MallPromotion" lang="ts">
import { addPromotion, delPromotion, getPromotion, listPromotion, updatePromotion } from '@/api/mall/promotion';
import { PromotionForm, PromotionQuery, PromotionVO } from '@/api/mall/promotion/types';
import { listGoods } from '@/api/mall/goods';
import { GoodsVO } from '@/api/mall/goods/types';
import { useLoading } from '@/hooks/async/useLoading';
import { useFormDialog } from '@/hooks/dialog/useFormDialog';
import { useSearchReset } from '@/hooks/form/useSearchReset';
import { useSearchToggle } from '@/hooks/form/useSearchToggle';
import { useTableSelection } from '@/hooks/table/useTableSelection';
import { useDict } from '@/utils/dict';
import modal from '@/plugins/modal';

const { mall_enable_status } = toRefs<any>(useDict('mall_enable_status'));

const promotionList = ref<PromotionVO[]>([]);
const goodsOptions = ref<GoodsVO[]>([]);
const buttonLoading = ref(false);
const { loading, withLoading } = useLoading(true);
const { showSearch } = useSearchToggle();
const total = ref(0);

const queryFormRef = ref<ElFormInstance>();
const promotionFormRef = ref<ElFormInstance>();

const initFormData: PromotionForm = {
  promotionId: undefined,
  titleEs: undefined,
  titleZh: undefined,
  titleEn: undefined,
  descriptionEs: undefined,
  descriptionZh: undefined,
  descriptionEn: undefined,
  coverOssId: undefined,
  startTime: undefined,
  endTime: undefined,
  sortOrder: 0,
  status: 'ENABLE',
  goodsIds: [],
  remark: undefined
};
const data = reactive<PageData<PromotionForm, PromotionQuery>>({
  form: { ...initFormData },
  queryParams: {
    pageNum: 1,
    pageSize: 10,
    titleEs: undefined,
    status: undefined
  },
  rules: {
    titleEs: [{ required: true, message: '西班牙语活动标题不能为空', trigger: 'blur' }],
    coverOssId: [{ required: true, message: '活动封面图不能为空', trigger: 'change' }],
    startTime: [{ required: true, message: '活动开始时间不能为空', trigger: 'change' }],
    endTime: [{ required: true, message: '活动结束时间不能为空', trigger: 'change' }]
  }
});
const { queryParams, form, rules } = toRefs(data);
const { ids, single, multiple, handleSelectionChange } = useTableSelection<PromotionVO>(item => item.promotionId);
const { dialog, resetForm: reset, openDialog, showDialog, closeDialog } = useFormDialog({
  form,
  formRef: promotionFormRef,
  initialFormData: initFormData
});

/** 加载已上架的商品供选择关联 */
const getGoodsOptions = async () => {
  const res = await listGoods({ pageNum: 1, pageSize: 500, status: 'ON_SHELF' });
  goodsOptions.value = res.data?.rows;
};

/** 查询促销活动列表 */
const getList = async () => {
  await withLoading(async () => {
    const res = await listPromotion(queryParams.value);
    promotionList.value = res.data?.rows;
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
  openDialog('添加促销活动');
};

/** 修改按钮操作 */
const handleUpdate = async (row?: Partial<PromotionVO>) => {
  reset();
  const targetPromotionId = row?.promotionId || ids.value[0];
  const res = await getPromotion(targetPromotionId);
  Object.assign(form.value, res.data);
  showDialog('修改促销活动');
};

/** 提交按钮 */
const submitForm = () => {
  promotionFormRef.value?.validate(async (valid: boolean) => {
    if (!valid) {
      return;
    }
    // 结束时间必须晚于开始时间
    if (form.value.startTime && form.value.endTime && form.value.endTime <= form.value.startTime) {
      modal.msgError('活动结束时间必须晚于开始时间');
      return;
    }
    buttonLoading.value = true;
    if (form.value.promotionId) {
      await updatePromotion(form.value).finally(() => (buttonLoading.value = false));
    } else {
      await addPromotion(form.value).finally(() => (buttonLoading.value = false));
    }
    modal.msgSuccess('操作成功');
    closeDialog();
    await getList();
  });
};

/** 删除按钮操作 */
const handleDelete = async (row?: Partial<PromotionVO>) => {
  const targetPromotionIds = row?.promotionId || ids.value;
  await modal.confirm('是否确认删除促销活动编号为"' + targetPromotionIds + '"的数据项？');
  await delPromotion(targetPromotionIds);
  modal.msgSuccess('删除成功');
  await getList();
};

onMounted(() => {
  getGoodsOptions();
  getList();
});
</script>
