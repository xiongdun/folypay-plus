<template>
  <div class="p-2 page-shell mall-goods-page">
    <div class="search-wrap">
      <el-card shadow="hover" class="search-panel" :class="{ 'is-collapsed': !showSearch }">
        <template #header>
          <div class="panel-heading search-panel-toggle" @click.stop="showSearch = !showSearch">
            <div><h3>筛选条件</h3></div>
          </div>
        </template>
        <el-form ref="queryFormRef" :model="queryParams" :inline="true" class="query-form">
          <el-form-item label="商品名称" prop="nameEs">
            <el-input v-model="queryParams.nameEs" placeholder="请输入西班牙语商品名" clearable @keyup.enter="handleQuery" />
          </el-form-item>
          <el-form-item label="商品编码" prop="goodsCode">
            <el-input v-model="queryParams.goodsCode" placeholder="请输入商品编码" clearable @keyup.enter="handleQuery" />
          </el-form-item>
          <el-form-item label="所属分类" prop="categoryId">
            <el-tree-select
              v-model="queryParams.categoryId"
              :data="categoryTree"
              value-key="id"
              label-key="label"
              check-strictly
              default-expand-all
              placeholder="请选择所属分类"
              clearable
            />
          </el-form-item>
          <el-form-item label="上架状态" prop="status">
            <el-select v-model="queryParams.status" placeholder="请选择上架状态" clearable>
              <el-option v-for="dict in mall_goods_status" :key="dict.value" :label="dict.label" :value="dict.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="热门" prop="isHot">
            <el-select v-model="queryParams.isHot" placeholder="是否热门" clearable>
              <el-option label="是" value="1" />
              <el-option label="否" value="0" />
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
            <h3>商品列表</h3>
          </div>
          <div class="toolbar-actions">
            <el-button type="primary" plain icon="Plus" @click="handleAdd" v-hasPermi="['mall:goods:add']">新增</el-button>
            <el-button type="success" plain icon="Edit" :disabled="single" @click="handleUpdate()" v-hasPermi="['mall:goods:edit']">修改</el-button>
            <el-button type="danger" plain icon="Delete" :disabled="multiple" @click="handleDelete()" v-hasPermi="['mall:goods:remove']">删除</el-button>
            <right-toolbar v-model:show-search="showSearch" :search="false" @query-table="getList"></right-toolbar>
          </div>
        </div>
      </template>

      <el-table v-loading="loading" border class="data-table" :data="goodsList" @selection-change="handleSelectionChange">
        <el-table-column type="selection" width="55" align="center" />
        <el-table-column label="封面" prop="coverUrl" width="80" align="center">
          <template #default="scope">
            <image-preview :src="scope.row.coverUrl" :width="50" :height="50" />
          </template>
        </el-table-column>
        <el-table-column label="商品编码" prop="goodsCode" width="130" />
        <el-table-column label="商品名称(西语)" prop="nameEs" min-width="180" show-overflow-tooltip />
        <el-table-column label="中文名" prop="nameZh" min-width="140" show-overflow-tooltip />
        <el-table-column label="品牌/型号" min-width="140" show-overflow-tooltip>
          <template #default="scope">{{ scope.row.brand }} {{ scope.row.model }}</template>
        </el-table-column>
        <el-table-column label="售价(MXN)" prop="price" width="110" align="right" />
        <el-table-column label="划线价" prop="originalPrice" width="100" align="right" />
        <el-table-column label="库存" prop="stockQuantity" width="80" align="center" />
        <el-table-column label="上架状态" prop="status" width="90" align="center">
          <template #default="scope">
            <dict-tag :options="mall_goods_status" :value="scope.row.status" />
          </template>
        </el-table-column>
        <el-table-column label="热门" prop="isHot" width="70" align="center">
          <template #default="scope">
            <span>{{ scope.row.isHot === '1' ? '是' : '否' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" prop="createTime" width="160" align="center">
          <template #default="scope">
            <span>{{ parseTime(scope.row.createTime) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" align="center" class-name="small-padding fixed-width" width="100" fixed="right">
          <template #default="scope">
            <el-tooltip content="修改" placement="top">
              <el-button link type="primary" icon="Edit" @click="handleUpdate(scope.row)" v-hasPermi="['mall:goods:edit']"></el-button>
            </el-tooltip>
            <el-tooltip content="删除" placement="top">
              <el-button link type="primary" icon="Delete" @click="handleDelete(scope.row)" v-hasPermi="['mall:goods:remove']"></el-button>
            </el-tooltip>
          </template>
        </el-table-column>
      </el-table>

      <pagination v-show="total > 0" :total="total" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" @pagination="getList" />
    </el-card>

    <!-- 添加或修改商品对话框 -->
    <el-dialog :title="dialog.title" v-model="dialog.visible" width="760px" append-to-body>
      <el-form ref="goodsFormRef" :model="form" :rules="rules" label-width="130px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="所属分类" prop="categoryId">
              <el-tree-select
                v-model="form.categoryId"
                :data="categoryTree"
                value-key="id"
                label-key="label"
                check-strictly
                default-expand-all
                placeholder="请选择所属分类"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="商品编码" prop="goodsCode">
              <el-input v-model="form.goodsCode" placeholder="请输入商品编码" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="品牌" prop="brand">
              <el-input v-model="form.brand" placeholder="请输入品牌" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="型号" prop="model">
              <el-input v-model="form.model" placeholder="请输入型号" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-divider content-position="left">多语言名称与描述</el-divider>
        <el-form-item label="西班牙语名称" prop="nameEs">
          <el-input v-model="form.nameEs" placeholder="必填" />
        </el-form-item>
        <el-form-item label="中文名称" prop="nameZh">
          <el-input v-model="form.nameZh" placeholder="缺失时显示西班牙语" />
        </el-form-item>
        <el-form-item label="英文名称" prop="nameEn">
          <el-input v-model="form.nameEn" placeholder="缺失时显示西班牙语" />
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
        <el-divider content-position="left">价格与库存</el-divider>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="售价(MXN)" prop="price">
              <el-input-number v-model="form.price" controls-position="right" :min="0" :precision="2" :step="100" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="划线价" prop="originalPrice">
              <el-input-number v-model="form.originalPrice" controls-position="right" :min="0" :precision="2" :step="100" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="库存数量" prop="stockQuantity">
              <el-input-number v-model="form.stockQuantity" controls-position="right" :min="0" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="保修月数" prop="warrantyMonths">
              <el-input-number v-model="form.warrantyMonths" controls-position="right" :min="0" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-divider content-position="left">图片</el-divider>
        <el-form-item label="封面图" prop="coverOssId">
          <image-upload v-model="form.coverOssId" :limit="1" />
        </el-form-item>
        <el-form-item label="详情图" prop="imageOssIds">
          <image-upload v-model="form.imageOssIds" :limit="8" />
        </el-form-item>
        <el-divider content-position="left">展示设置</el-divider>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="上架状态" prop="status">
              <el-radio-group v-model="form.status">
                <el-radio v-for="dict in mall_goods_status" :key="dict.value" :value="dict.value">{{ dict.label }}</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="是否热门" prop="isHot">
              <el-radio-group v-model="form.isHot">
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

<script setup name="MallGoods" lang="ts">
import { addGoods, delGoods, getGoods, listGoods, updateGoods } from '@/api/mall/goods';
import { GoodsForm, GoodsQuery, GoodsVO } from '@/api/mall/goods/types';
import { listCategory } from '@/api/mall/category';
import { CategoryVO } from '@/api/mall/category/types';
import { useLoading } from '@/hooks/async/useLoading';
import { useFormDialog } from '@/hooks/dialog/useFormDialog';
import { useSearchReset } from '@/hooks/form/useSearchReset';
import { useSearchToggle } from '@/hooks/form/useSearchToggle';
import { useTableSelection } from '@/hooks/table/useTableSelection';
import { useDict } from '@/utils/dict';
import { handleTree, parseTime } from '@/utils/ruoyi';
import modal from '@/plugins/modal';

const { mall_goods_status } = toRefs<any>(useDict('mall_goods_status'));

interface CategoryNode {
  id: string | number;
  label: string;
  children?: CategoryNode[];
}

const goodsList = ref<GoodsVO[]>([]);
const categoryTree = ref<CategoryNode[]>([]);
const buttonLoading = ref(false);
const { loading, withLoading } = useLoading(true);
const { showSearch } = useSearchToggle();
const total = ref(0);

const queryFormRef = ref<ElFormInstance>();
const goodsFormRef = ref<ElFormInstance>();

const initFormData: GoodsForm = {
  goodsId: undefined,
  categoryId: undefined,
  goodsCode: undefined,
  brand: undefined,
  model: undefined,
  nameEs: undefined,
  nameZh: undefined,
  nameEn: undefined,
  descriptionEs: undefined,
  descriptionZh: undefined,
  descriptionEn: undefined,
  price: undefined,
  originalPrice: undefined,
  currency: 'MXN',
  stockQuantity: 0,
  warrantyMonths: 0,
  coverOssId: undefined,
  imageOssIds: undefined,
  status: 'OFF_SHELF',
  isHot: '0',
  sortOrder: 0,
  remark: undefined
};
const data = reactive<PageData<GoodsForm, GoodsQuery>>({
  form: { ...initFormData },
  queryParams: {
    pageNum: 1,
    pageSize: 10,
    nameEs: undefined,
    goodsCode: undefined,
    categoryId: undefined,
    status: undefined,
    isHot: undefined
  },
  rules: {
    categoryId: [{ required: true, message: '所属分类不能为空', trigger: 'change' }],
    nameEs: [{ required: true, message: '西班牙语商品名不能为空', trigger: 'blur' }],
    price: [{ required: true, message: '售价不能为空', trigger: 'change' }],
    coverOssId: [{ required: true, message: '商品封面图不能为空', trigger: 'change' }]
  }
});
const { queryParams, form, rules } = toRefs(data);
const { ids, single, multiple, handleSelectionChange } = useTableSelection<GoodsVO>(item => item.goodsId);
const { dialog, resetForm: reset, openDialog, showDialog, closeDialog } = useFormDialog({
  form,
  formRef: goodsFormRef,
  initialFormData: initFormData
});

/** 加载分类树(用于筛选与选择所属分类) */
const getCategoryTree = async () => {
  const res = await listCategory();
  const toNode = (item: CategoryVO): CategoryNode => ({
    id: item.categoryId,
    label: item.nameZh || item.nameEs,
    children: (item.children || []).map(toNode)
  });
  categoryTree.value = handleTree<CategoryVO>(res.data, 'categoryId', 'parentId').map(toNode);
};

/** 查询商品列表 */
const getList = async () => {
  await withLoading(async () => {
    const res = await listGoods(queryParams.value);
    goodsList.value = res.data?.rows;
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
  openDialog('添加商品');
};

/** 修改按钮操作 */
const handleUpdate = async (row?: Partial<GoodsVO>) => {
  reset();
  const targetGoodsId = row?.goodsId || ids.value[0];
  const res = await getGoods(targetGoodsId);
  Object.assign(form.value, res.data);
  showDialog('修改商品');
};

/** 提交按钮 */
const submitForm = () => {
  goodsFormRef.value?.validate(async (valid: boolean) => {
    if (!valid) {
      return;
    }
    // 划线价填写时不能低于售价
    if (form.value.originalPrice !== undefined && form.value.originalPrice !== null && form.value.originalPrice < (form.value.price || 0)) {
      modal.msgError('划线价不能低于售价');
      return;
    }
    buttonLoading.value = true;
    if (form.value.goodsId) {
      await updateGoods(form.value).finally(() => (buttonLoading.value = false));
    } else {
      await addGoods(form.value).finally(() => (buttonLoading.value = false));
    }
    modal.msgSuccess('操作成功');
    closeDialog();
    await getList();
  });
};

/** 删除按钮操作 */
const handleDelete = async (row?: Partial<GoodsVO>) => {
  const targetGoodsIds = row?.goodsId || ids.value;
  await modal.confirm('是否确认删除商品编号为"' + targetGoodsIds + '"的数据项？');
  await delGoods(targetGoodsIds);
  modal.msgSuccess('删除成功');
  await getList();
};

onMounted(() => {
  getCategoryTree();
  getList();
});
</script>
