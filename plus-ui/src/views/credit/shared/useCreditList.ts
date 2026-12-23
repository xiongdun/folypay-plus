import { ref } from 'vue';
import type { PageResult } from '@/api/types';
import { useLoading } from '@/hooks/async/useLoading';
import { useDateRangeQuery } from '@/hooks/form/useDateRangeQuery';
import { useSearchReset } from '@/hooks/form/useSearchReset';

type CreditQuery = PageQuery & { params?: Record<string, any> };

interface CreditListOptions<Q extends CreditQuery, R> {
  initialQuery: Q;
  fetchList: (query: Q) => Promise<{ data?: PageResult<R> }>;
  datePropName?: string;
}

/**
 * 信贷管理列表共享查询/分页/日期范围/重置逻辑；复用项目现有 loading、日期范围与重置 hooks。
 */
export function useCreditList<Q extends CreditQuery, R>(options: CreditListOptions<Q, R>) {
  const queryParams = ref<Q>({ ...options.initialQuery });
  const list = ref<R[]>([]);
  const total = ref(0);
  const queryFormRef = ref<ElFormInstance>();
  const { loading, withLoading } = useLoading(true);
  const { dateRange, applyDateRange, resetDateRange } = useDateRangeQuery(options.datePropName);

  const getList = async () => {
    await withLoading(async () => {
      const query = {
        ...queryParams.value,
        params: { ...queryParams.value.params }
      } as Q;
      const queryWithRange = applyDateRange(query);
      queryWithRange.params = Object.fromEntries(
        Object.entries(queryWithRange.params || {}).filter(([, value]) => value !== '' && value !== null && value !== undefined)
      );
      const response = await options.fetchList(queryWithRange);
      list.value = response.data?.rows || [];
      total.value = response.data?.total || 0;
    });
  };

  const handleQuery = () => {
    queryParams.value.pageNum = 1;
    void getList();
  };

  const { resetQuery } = useSearchReset({
    queryFormRef,
    queryParams,
    pageNumKey: 'pageNum',
    pageSizeKey: 'pageSize',
    initialPageNum: options.initialQuery.pageNum || 1,
    initialPageSize: options.initialQuery.pageSize || 10,
    resetExtras: resetDateRange,
    afterReset: handleQuery
  });

  return {
    queryParams,
    queryFormRef,
    list,
    total,
    loading,
    dateRange,
    getList,
    handleQuery,
    resetQuery,
    resetDateRange
  };
}
