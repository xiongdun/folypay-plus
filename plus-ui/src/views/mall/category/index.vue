<template>
  <div class="p-2 page-shell mall-category-page">
    <el-card shadow="hover" class="table-panel">
      <template #header>
        <div class="toolbar-shell">
          <div class="table-heading">
            <h3>商品分类列表</h3>
          </div>
          <div class="toolbar-actions">
            <el-button type="primary" plain icon="Plus" @click="handleAdd()" v-hasPermi="['mall:category:add']">新增</el-button>
            <el-button type="info" plain icon="Sort" @click="handleToggleExpand">展开/折叠</el-button>
            <right-toolbar :search="false" @query-table="getList" />
          </div>
        </div>
      </template>

      <el-table
        v-loading="loading"
        border
        class="data-table"
        :data="categoryTree"
        row-key="categoryId"
        :default-expand-all="isExpandAll"
        :tree-props="{ children: 'children', hasChildren: 'hasChildren' }"
      >
        <el-table-column label="分类名称(西语)" prop="nameEs" min-width="180" />
        <el-table-column label="中文名" prop="nameZh" min-width="140" />
        <el-table-column label="图标" prop="iconUrl" width="100" align="center">
          <template #default="scope">
            <image-preview v-if="scope.row.iconUrl" :src="scope.row.iconUrl" :width="40" :height="40" />
          </template>
        </el-table-column>
        <el-table-column label="排序" prop="sortOrder" width="80" align="center" />
        <el-table-column label="状态" prop="status" width="100" align="center">
          <template #default="scope">
            <dict-tag :options="mall_enable_status" :value="scope.row.status" />
          </template>
        </el-table-column>
        <el-table-column label="创建时间" prop="createTime" width="160" align="center">
          <template #default="scope">
            <span>{{ parseTime(scope.row.createTime) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" align="center" class-name="small-padding fixed-width" width="120" fixed="right">
          <template #default="scope">
            <el-tooltip content="新增下级分类" placement="top" v-if="scope.row.parentId == 0">
              <el-button link type="primary" icon="Plus" @click="handleAdd(scope.row as CategoryVO)" v-hasPermi="['mall:category:add']"></el-button>
            </el-tooltip>
            <el-tooltip content="修改" placement="top">
              <el-button link type="primary" icon="Edit" @click="handleUpdate(scope.row as CategoryVO)" v-hasPermi="['mall:category:edit']"></el-button>
            </el-tooltip>
            <el-tooltip content="删除" placement="top">
              <el-button link type="primary" icon="Delete" @click="handleDelete(scope.row as CategoryVO)" v-hasPermi="['mall:category:remove']"></el-button>
            </el-tooltip>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- 添加或修改商品分类对话框 -->
    <el-dialog :title="dialog.title" v-model="dialog.visible" width="620px" append-to-body>
      <el-form ref="categoryFormRef" :model="form" :rules="rules" label-width="120px">
        <el-form-item label="上级分类" prop="parentId">
          <el-tree-select
            v-model="form.parentId"
            :data="parentOptions"
            value-key="id"
            check-strictly
            default-expand-all
            placeholder="不选择表示一级分类(最多两级)"
            clearable
          />
        </el-form-item>
        <el-form-item label="西班牙语名称" prop="nameEs">
          <el-input v-model="form.nameEs" placeholder="例如 Celulares" />
        </el-form-item>
        <el-form-item label="中文名称" prop="nameZh">
          <el-input v-model="form.nameZh" placeholder="例如 手机" />
        </el-form-item>
        <el-form-item label="英文名称" prop="nameEn">
          <el-input v-model="form.nameEn" placeholder="例如 Cell Phones" />
        </el-form-item>
        <el-form-item label="分类图标" prop="iconOssId">
          <image-upload v-model="form.iconOssId" :limit="1" />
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

<script setup name="MallCategory" lang="ts">
import { addCategory, delCategory, getCategory, listCategory, updateCategory } from '@/api/mall/category';
import { CategoryForm, CategoryVO } from '@/api/mall/category/types';
import { useLoading } from '@/hooks/async/useLoading';
import { useFormDialog } from '@/hooks/dialog/useFormDialog';
import { handleTree, parseTime } from '@/utils/ruoyi';
import { useDict } from '@/utils/dict';
import modal from '@/plugins/modal';

const { mall_enable_status } = toRefs<any>(useDict('mall_enable_status'));

interface ParentOption {
  id: string | number;
  label: string;
  children?: ParentOption[];
}

const categoryTree = ref<CategoryVO[]>([]);
const parentOptions = ref<ParentOption[]>([]);
const buttonLoading = ref(false);
const isExpandAll = ref(true);
const { loading, withLoading } = useLoading(true);

const categoryFormRef = ref<ElFormInstance>();

const initFormData: CategoryForm = {
  categoryId: undefined,
  parentId: 0,
  nameEs: undefined,
  nameZh: undefined,
  nameEn: undefined,
  iconOssId: undefined,
  sortOrder: 0,
  status: 'ENABLE',
  remark: undefined
};
const data = reactive<PageData<CategoryForm, any>>({
  form: { ...initFormData },
  queryParams: {},
  rules: {
    nameEs: [{ required: true, message: '西班牙语分类名不能为空', trigger: 'blur' }]
  }
});
const { form, rules } = toRefs(data);
const { dialog, resetForm: reset, openDialog, showDialog, closeDialog } = useFormDialog({
  form,
  formRef: categoryFormRef,
  initialFormData: initFormData
});

/** 查询商品分类列表并组装为两级树 */
const getList = async () => {
  await withLoading(async () => {
    const res = await listCategory();
    const tree = handleTree<CategoryVO>(res.data, 'categoryId', 'parentId');
    categoryTree.value = tree;
    // 只有启用的一级分类可以作为上级分类,分类最多两级
    parentOptions.value = (tree || []).map(item => ({
      id: item.categoryId,
      label: item.nameZh || item.nameEs
    }));
  });
};

/** 展开或折叠全部 */
const handleToggleExpand = () => {
  isExpandAll.value = !isExpandAll.value;
  getList();
};

/** 取消按钮 */
const cancel = () => {
  reset();
  closeDialog();
};

/** 新增按钮操作,传入一级分类行表示在其下新增二级分类 */
const handleAdd = (row?: CategoryVO) => {
  reset();
  form.value.parentId = row && row.parentId == 0 ? row.categoryId : 0;
  openDialog('添加商品分类');
};

/** 修改按钮操作 */
const handleUpdate = async (row: CategoryVO) => {
  reset();
  const res = await getCategory(row.categoryId);
  Object.assign(form.value, res.data);
  showDialog('修改商品分类');
};

/** 提交按钮 */
const submitForm = () => {
  categoryFormRef.value?.validate(async (valid: boolean) => {
    if (!valid) {
      return;
    }
    buttonLoading.value = true;
    if (form.value.categoryId) {
      await updateCategory(form.value).finally(() => (buttonLoading.value = false));
    } else {
      await addCategory(form.value).finally(() => (buttonLoading.value = false));
    }
    modal.msgSuccess('操作成功');
    closeDialog();
    await getList();
  });
};

/** 删除按钮操作 */
const handleDelete = async (row: CategoryVO) => {
  await modal.confirm('是否确认删除分类"' + (row.nameZh || row.nameEs) + '"？');
  await delCategory(row.categoryId);
  modal.msgSuccess('删除成功');
  await getList();
};

onMounted(() => {
  getList();
});
</script>
