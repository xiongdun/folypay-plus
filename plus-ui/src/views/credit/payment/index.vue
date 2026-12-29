<template>
  <div class="p-2 page-shell credit-payment-page">
    <el-card shadow="hover" class="monitor-panel">
      <template #header>
        <div class="panel-heading">
          <h3>支付运营与对账监控</h3>
          <el-tooltip content="刷新监控" placement="top">
            <el-button circle icon="Refresh" :loading="monitoringLoading" @click="loadMonitoring"></el-button>
          </el-tooltip>
        </div>
      </template>
      <el-alert
        type="info"
        :closable="false"
        show-icon
        title="支付状态仅以服务端与渠道最终确认为准。平台只提供原交易查单恢复、支付指令刷新、本地联动重试和对账差异核对，不提供修改交易为成功或强制放行的操作。"
      />
      <div class="monitor-grid">
        <div v-for="card in monitorCards" :key="card.key" class="monitor-card">
          <span class="monitor-card__label">{{ card.label }}</span>
          <strong class="monitor-card__value">{{ card.value }}</strong>
        </div>
      </div>
      <p class="monitor-hint">
        放款/首付支付处理中与非终态积压以服务端状态为准；“待核销”表示渠道已最终成功但本地入账/核销尚未完成，需要查单恢复或重试本地联动，不能直接标记为成功。
      </p>
    </el-card>

    <el-tabs v-model="activeTab" class="payment-tabs" @tab-change="handleTabChange">
      <el-tab-pane label="支付订单" name="orders">
        <div class="search-wrap">
          <el-card shadow="hover" class="search-panel" :class="{ 'is-collapsed': !showSearchOrders }">
            <template #header>
              <div class="panel-heading search-panel-toggle" @click.stop="showSearchOrders = !showSearchOrders">
                <div><h3>筛选条件</h3></div>
              </div>
            </template>
            <el-form :inline="true" :model="orderQuery" class="query-form">
              <el-form-item label="业务类型">
                <el-select v-model="orderQuery.paymentType" clearable placeholder="全部" style="width: 150px">
                  <el-option v-for="item in PAYMENT_TYPE_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
                </el-select>
              </el-form-item>
              <el-form-item label="渠道状态">
                <el-select v-model="orderQuery.status" clearable placeholder="全部" style="width: 170px">
                  <el-option v-for="item in PAYMENT_STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
                </el-select>
              </el-form-item>
              <el-form-item label="业务单号">
                <el-input v-model="orderQuery.businessNo" clearable placeholder="订单号 / 借据号" @keyup.enter="handleOrderQuery" />
              </el-form-item>
              <el-form-item>
                <el-button type="primary" icon="Search" @click="handleOrderQuery">搜索</el-button>
                <el-button icon="Refresh" @click="resetOrderQuery">重置</el-button>
              </el-form-item>
            </el-form>
          </el-card>
        </div>
        <el-card shadow="hover" class="table-panel">
          <template #header>
            <div class="toolbar-shell">
              <div class="table-heading"><h3>支付订单</h3></div>
              <div class="toolbar-actions">
                <right-toolbar v-model:show-search="showSearchOrders" :search="false" @query-table="loadOrders" />
              </div>
            </div>
          </template>
          <div class="quick-views">
            <el-radio-group v-model="orderView">
              <el-radio-button value="ALL">全部</el-radio-button>
              <el-radio-button value="PROCESSING">放款/支付处理中</el-radio-button>
              <el-radio-button value="UNPOSTED">待核销</el-radio-button>
              <el-radio-button value="UNKNOWN">结果未知</el-radio-button>
            </el-radio-group>
            <span class="quick-views__hint">状态视图基于当前页查询结果筛选</span>
          </div>
          <el-table v-loading="ordersLoading" :data="filteredOrders" border class="data-table">
            <el-table-column label="支付单号" prop="paymentNo" min-width="170" />
            <el-table-column label="业务类型" width="95">
              <template #default="scope">{{ paymentTypeLabel(scope.row.paymentType) }}</template>
            </el-table-column>
            <el-table-column label="业务单号" prop="businessNo" min-width="150" />
            <el-table-column label="金额 / 币种" width="150">
              <template #default="scope">{{ formatAmount(scope.row.amount, scope.row.currency) }}</template>
            </el-table-column>
            <el-table-column label="渠道" prop="channel" width="100" />
            <el-table-column label="渠道状态" width="150">
              <template #default="scope">
                <el-tag :type="orderTagType(scope.row)">{{ paymentStatusLabel(scope.row.status) }}</el-tag>
                <div v-if="scope.row.finalFlag" class="cell-note">finalFlag: {{ scope.row.finalFlag }}</div>
              </template>
            </el-table-column>
            <el-table-column label="本地入账/核销" width="150">
              <template #default="scope">
                <span>{{ postingStatusLabel(scope.row.localPostingStatus) }}</span>
                <div class="cell-note">{{ paymentOrderViewLabel(paymentOrderViewState(scope.row)) }}</div>
              </template>
            </el-table-column>
            <el-table-column label="人工核对" width="210">
              <template #default="scope">
                <span>{{ manualReviewStatusLabel(scope.row.manualReviewStatus) }}</span>
                <div v-if="scope.row.manualReviewedBy || scope.row.manualReviewedTime" class="cell-note">
                  {{ scope.row.manualReviewedBy || '-' }} · {{ formatDateTime(scope.row.manualReviewedTime) || '-' }}
                </div>
                <div v-if="scope.row.manualReviewReason" class="cell-note">{{ scope.row.manualReviewReason }}</div>
              </template>
            </el-table-column>
            <el-table-column label="受理时间" width="170">
              <template #default="scope">{{ formatDateTime(scope.row.acceptedTime) || '-' }}</template>
            </el-table-column>
            <el-table-column label="操作" width="195" fixed="right" align="center">
              <template #default="scope">
                <el-tooltip content="详情" placement="top">
                  <el-button v-hasPermi="['credit:payment:order:query']" link type="primary" icon="View" @click="openOrderDetail(scope.row as CreditPaymentOrderVO)"></el-button>
                </el-tooltip>
                <el-tooltip content="查单恢复" placement="top">
                  <el-button v-hasPermi="['credit:payment:order:recover']" link type="warning" icon="Search" @click="handleRecoverOrder(scope.row as CreditPaymentOrderVO)"></el-button>
                </el-tooltip>
                <el-tooltip content="刷新支付指令" placement="top">
                  <el-button v-hasPermi="['credit:payment:order:instruction']" link type="primary" icon="Refresh" @click="handleRefreshInstruction(scope.row as CreditPaymentOrderVO)"></el-button>
                </el-tooltip>
                <el-tooltip content="重试本地联动" placement="top">
                  <el-button v-hasPermi="['credit:payment:order:retry-posting']" link type="primary" icon="RefreshRight" @click="handleRetryPosting(scope.row as CreditPaymentOrderVO)"></el-button>
                </el-tooltip>
                <el-tooltip v-if="canManualReviewPayment(scope.row as CreditPaymentOrderVO)" content="人工核对解除阻塞" placement="top">
                  <el-button
                    v-hasPermi="['credit:payment:recon:review']"
                    link
                    type="warning"
                    icon="Unlock"
                    :loading="manualReviewActing"
                    @click="handleManualReview(scope.row as CreditPaymentOrderVO)"
                  ></el-button>
                </el-tooltip>
              </template>
            </el-table-column>
          </el-table>
          <el-pagination
            v-if="orderTotal > 0"
            v-model:current-page="orderQuery.pageNum"
            v-model:page-size="orderQuery.pageSize"
            :total="orderTotal"
            :page-sizes="[10, 20, 50]"
            layout="total, sizes, prev, pager, next"
            class="payment-pagination"
            @size-change="handleOrderQuery"
            @current-change="loadOrders"
          />
        </el-card>
      </el-tab-pane>

      <el-tab-pane v-if="auth.hasPermiOr(['mall:collection:order:list'])" label="商城全款收款" name="mall" lazy>
        <MallCollectionOpsPanel />
      </el-tab-pane>

      <el-tab-pane label="人工SLA队列" name="manual">
        <el-card shadow="hover" class="table-panel">
          <template #header>
            <div class="toolbar-shell">
              <div class="table-heading"><h3>超 SLA / 人工处理队列</h3></div>
              <div class="toolbar-actions">
                <right-toolbar :search="false" @query-table="loadManualQueue" />
              </div>
            </div>
          </template>
          <el-alert
            type="warning"
            :closable="false"
            show-icon
            title="进入人工队列的交易可能处于处理中、结果未知或本地联动失败状态。请使用“查单恢复”或“重试本地联动”，不存在直接改为成功的操作。"
          />
          <el-table v-loading="manualLoading" :data="manualQueue" border class="data-table">
            <el-table-column label="支付单号" prop="paymentNo" min-width="170" />
            <el-table-column label="业务类型" width="95">
              <template #default="scope">{{ paymentTypeLabel(scope.row.paymentType) }}</template>
            </el-table-column>
            <el-table-column label="业务单号" prop="businessNo" min-width="150" />
            <el-table-column label="金额 / 币种" width="150">
              <template #default="scope">{{ formatAmount(scope.row.amount, scope.row.currency) }}</template>
            </el-table-column>
            <el-table-column label="渠道状态" width="150">
              <template #default="scope">
                <el-tag :type="orderTagType(scope.row)">{{ paymentStatusLabel(scope.row.status) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="本地入账/核销" width="145">
              <template #default="scope">{{ postingStatusLabel(scope.row.localPostingStatus) }}</template>
            </el-table-column>
            <el-table-column label="人工核对" width="160">
              <template #default="scope">
                <span>{{ manualReviewStatusLabel(scope.row.manualReviewStatus) }}</span>
                <div v-if="scope.row.manualReviewReason" class="cell-note">{{ scope.row.manualReviewReason }}</div>
              </template>
            </el-table-column>
            <el-table-column label="恢复次数" prop="recoveryCount" width="95" />
            <el-table-column label="操作" width="175" fixed="right" align="center">
              <template #default="scope">
                <el-tooltip content="详情" placement="top">
                  <el-button v-hasPermi="['credit:payment:order:query']" link type="primary" icon="View" @click="openOrderDetail(scope.row as CreditPaymentOrderVO)"></el-button>
                </el-tooltip>
                <el-tooltip content="查单恢复" placement="top">
                  <el-button v-hasPermi="['credit:payment:order:recover']" link type="warning" icon="Search" @click="handleRecoverOrder(scope.row as CreditPaymentOrderVO)"></el-button>
                </el-tooltip>
                <el-tooltip content="重试联动" placement="top">
                  <el-button
                    v-hasPermi="['credit:payment:order:retry-posting']"
                    link
                    type="primary"
                    icon="RefreshRight"
                    @click="handleRetryPosting(scope.row as CreditPaymentOrderVO)"
                  ></el-button>
                </el-tooltip>
                <el-tooltip v-if="canManualReviewPayment(scope.row as CreditPaymentOrderVO)" content="人工核对解除阻塞" placement="top">
                  <el-button
                    v-hasPermi="['credit:payment:recon:review']"
                    link
                    type="warning"
                    icon="Unlock"
                    :loading="manualReviewActing"
                    @click="handleManualReview(scope.row as CreditPaymentOrderVO)"
                  ></el-button>
                </el-tooltip>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-tab-pane>

      <el-tab-pane label="对账差异" name="recon">
        <div class="search-wrap">
          <el-card shadow="hover" class="search-panel" :class="{ 'is-collapsed': !showSearchRecon }">
            <template #header>
              <div class="panel-heading search-panel-toggle" @click.stop="showSearchRecon = !showSearchRecon">
                <div><h3>发起每日对账</h3></div>
              </div>
            </template>
            <el-form :inline="true" :model="reconForm" class="query-form">
              <el-form-item label="渠道">
                <el-select v-model="reconForm.channel" style="width: 130px">
                  <el-option v-for="item in CHANNEL_OPTIONS" :key="item" :label="item" :value="item" />
                </el-select>
              </el-form-item>
              <el-form-item label="商户号">
                <el-input v-model="reconForm.merchantId" clearable placeholder="渠道商户号" />
              </el-form-item>
              <el-form-item label="业务日期">
                <el-date-picker v-model="reconForm.businessDate" type="date" value-format="YYYY-MM-DD" placeholder="选择日期" />
              </el-form-item>
              <el-form-item label="时区">
                <el-input v-model="reconForm.timezone" clearable placeholder="America/Mexico_City" />
              </el-form-item>
              <el-form-item label="业务类型">
                <el-select v-model="reconForm.paymentType" clearable placeholder="全部" style="width: 130px">
                  <el-option v-for="item in PAYMENT_TYPE_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
                </el-select>
              </el-form-item>
              <el-form-item>
                <el-button v-hasPermi="['credit:payment:recon:run']" type="primary" :loading="reconRunning" @click="submitRecon">
                  发起对账
                </el-button>
              </el-form-item>
            </el-form>
          </el-card>
        </div>

        <div class="search-wrap">
          <el-card shadow="hover" class="search-panel" :class="{ 'is-collapsed': !showSearchBatch }">
            <template #header>
              <div class="panel-heading search-panel-toggle" @click.stop="showSearchBatch = !showSearchBatch">
                <div><h3>筛选条件</h3></div>
              </div>
            </template>
            <el-form inline class="query-form">
              <el-form-item label="批次状态">
                <el-select v-model="batchQuery.status" clearable placeholder="全部" style="width: 150px">
                  <el-option v-for="item in BATCH_STATUS_OPTIONS" :key="item" :label="item" :value="item" />
                </el-select>
              </el-form-item>
              <el-form-item>
                <el-button type="primary" icon="Search" :loading="batchesLoading" @click="handleBatchQuery">搜索</el-button>
                <el-button icon="Refresh" @click="resetBatchQuery">重置</el-button>
              </el-form-item>
            </el-form>
          </el-card>
        </div>

        <el-card shadow="hover" class="table-panel">
          <template #header>
            <div class="toolbar-shell">
              <div class="table-heading"><h3>对账批次</h3></div>
              <div class="toolbar-actions">
                <right-toolbar v-model:show-search="showSearchBatch" :search="false" @query-table="loadBatches" />
              </div>
            </div>
          </template>
          <el-table v-loading="batchesLoading" :data="batches" border class="data-table">
            <el-table-column label="批次号" prop="batchNo" min-width="170" />
            <el-table-column label="渠道" prop="channel" width="90" />
            <el-table-column label="业务日期" prop="businessDate" width="115" />
            <el-table-column label="业务类型" width="95">
              <template #default="scope">{{ paymentTypeLabel(scope.row.paymentType) }}</template>
            </el-table-column>
            <el-table-column label="状态" prop="status" width="105" />
            <el-table-column label="本地/渠道/匹配" width="150">
              <template #default="scope">
                {{ scope.row.localCount ?? '-' }} / {{ scope.row.channelCount ?? '-' }} / {{ scope.row.matchedCount ?? '-' }}
              </template>
            </el-table-column>
            <el-table-column label="差异/未解决" width="115">
              <template #default="scope">{{ scope.row.diffCount ?? '-' }} / {{ scope.row.unresolvedCount ?? '-' }}</template>
            </el-table-column>
            <el-table-column label="操作" width="80" fixed="right" align="center">
              <template #default="scope">
                <el-tooltip content="查看差异" placement="top">
                  <el-button link type="primary" icon="View" @click="selectBatch(scope.row as CreditPaymentReconBatchVO)"></el-button>
                </el-tooltip>
              </template>
            </el-table-column>
          </el-table>
          <el-pagination
            v-if="batchTotal > 0"
            v-model:current-page="batchQuery.pageNum"
            v-model:page-size="batchQuery.pageSize"
            :total="batchTotal"
            :page-sizes="[10, 20, 50]"
            layout="total, sizes, prev, pager, next"
            class="payment-pagination"
            @size-change="loadBatches"
            @current-change="loadBatches"
          />
        </el-card>

        <div class="search-wrap">
          <el-card shadow="hover" class="search-panel" :class="{ 'is-collapsed': !showSearchDiff }">
            <template #header>
              <div class="panel-heading search-panel-toggle" @click.stop="showSearchDiff = !showSearchDiff">
                <div><h3>筛选条件</h3></div>
              </div>
            </template>
            <el-form inline class="query-form">
              <el-form-item label="差异状态">
                <el-select v-model="diffStatusFilter" clearable placeholder="全部" style="width: 170px">
                  <el-option v-for="item in RECON_DIFF_STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
                </el-select>
              </el-form-item>
              <el-form-item>
                <el-button type="primary" icon="Search" :loading="diffsLoading" @click="loadDiffs">搜索</el-button>
                <el-button icon="Refresh" @click="resetDiffQuery">重置</el-button>
              </el-form-item>
            </el-form>
          </el-card>
        </div>

        <el-card shadow="hover" class="table-panel">
          <template #header>
            <div class="toolbar-shell">
              <div class="table-heading"><h3>对账差异 <span v-if="selectedBatch">· 批次 {{ selectedBatch.batchNo || selectedBatch.batchId }}</span></h3></div>
              <div class="toolbar-actions">
                <el-button v-if="selectedBatch" icon="RefreshLeft" @click="clearSelectedBatch">查看全部差异</el-button>
                <right-toolbar v-model:show-search="showSearchDiff" :search="false" @query-table="loadDiffs" />
              </div>
            </div>
          </template>
          <el-table v-loading="diffsLoading" :data="diffs" border class="data-table">
            <el-table-column label="差异ID" prop="diffId" width="85" />
            <el-table-column label="差异类型" width="130">
              <template #default="scope">{{ reconDiffTypeLabel(scope.row.diffType) }}</template>
            </el-table-column>
            <el-table-column label="渠道/本地状态" min-width="140">
              <template #default="scope">{{ scope.row.channelStatus || '-' }} / {{ scope.row.localStatus || '-' }}</template>
            </el-table-column>
            <el-table-column label="本地金额 / 渠道金额" min-width="210">
              <template #default="scope">
                <span>{{ formatAmount(scope.row.localAmount, scope.row.localCurrency) }}</span>
                <span> / </span>
                <span>{{ formatAmount(scope.row.channelAmount, scope.row.channelCurrency) }}</span>
                <div v-if="isPaymentDiffMismatchBlocked(scope.row)" class="cell-note is-danger">金额/币种不一致，禁止自动放行</div>
              </template>
            </el-table-column>
            <el-table-column label="归属" prop="ownership" width="95" />
            <el-table-column label="差异状态" width="130">
              <template #default="scope">{{ reconDiffStatusLabel(scope.row.status) }}</template>
            </el-table-column>
            <el-table-column label="申请人 / 批准人" min-width="150">
              <template #default="scope">{{ scope.row.requestedBy || '-' }} / {{ scope.row.approvedBy || '-' }}</template>
            </el-table-column>
            <el-table-column label="操作" width="80" fixed="right" align="center">
              <template #default="scope">
                <el-tooltip content="查看/处理" placement="top">
                  <el-button link type="primary" icon="EditPen" @click="openDiff(scope.row as CreditPaymentReconDiffVO)"></el-button>
                </el-tooltip>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-tab-pane>
    </el-tabs>

    <el-dialog v-model="detailVisible" title="支付订单详情" width="980px" destroy-on-close>
      <div v-loading="detailLoading">
        <template v-if="detailOrder">
          <el-descriptions :column="2" border>
            <el-descriptions-item label="支付单号">{{ detailOrder.paymentNo || '-' }}</el-descriptions-item>
            <el-descriptions-item label="业务类型">{{ paymentTypeLabel(detailOrder.paymentType) }}</el-descriptions-item>
            <el-descriptions-item label="业务单号">{{ detailOrder.businessNo || '-' }}</el-descriptions-item>
            <el-descriptions-item label="商城订单号">{{ detailOrder.mallOrderNo || '-' }}</el-descriptions-item>
            <el-descriptions-item label="渠道">{{ detailOrder.channel || '-' }}</el-descriptions-item>
            <el-descriptions-item label="渠道状态">
              {{ paymentStatusLabel(detailOrder.status) }}（finalFlag: {{ detailOrder.finalFlag || '-' }}）
            </el-descriptions-item>
            <el-descriptions-item label="本地入账/核销">{{ postingStatusLabel(detailOrder.localPostingStatus) }}</el-descriptions-item>
            <el-descriptions-item label="只读状态视图">{{ paymentOrderViewLabel(paymentOrderViewState(detailOrder)) }}</el-descriptions-item>
            <el-descriptions-item label="应付金额">{{ formatAmount(detailOrder.amount, detailOrder.currency) }}</el-descriptions-item>
            <el-descriptions-item label="实收 / 手续费 / 税费">
              {{ formatAmount(detailOrder.receivedAmount, detailOrder.currency) }} /
              {{ formatAmount(detailOrder.feeAmount, detailOrder.currency) }} /
              {{ formatAmount(detailOrder.taxAmount, detailOrder.currency) }}
            </el-descriptions-item>
            <el-descriptions-item label="渠道交易号">{{ detailOrder.channelTradeNo || '-' }}</el-descriptions-item>
            <el-descriptions-item label="参考号">{{ detailOrder.referenceNo || '-' }}</el-descriptions-item>
            <el-descriptions-item label="失败信息">
              {{ detailOrder.failureCode || '-' }} {{ detailOrder.failureMessage || '' }}
            </el-descriptions-item>
            <el-descriptions-item label="入账错误">{{ detailOrder.postingError || '-' }}</el-descriptions-item>
            <el-descriptions-item label="人工核对状态">{{ manualReviewStatusLabel(detailOrder.manualReviewStatus) }}</el-descriptions-item>
            <el-descriptions-item label="人工核对人 / 时间">
              {{ detailOrder.manualReviewedBy || '-' }} / {{ formatDateTime(detailOrder.manualReviewedTime) || '-' }}
            </el-descriptions-item>
            <el-descriptions-item label="人工核对原因" :span="2">{{ detailOrder.manualReviewReason || '-' }}</el-descriptions-item>
            <el-descriptions-item label="受理时间">{{ formatDateTime(detailOrder.acceptedTime) || '-' }}</el-descriptions-item>
            <el-descriptions-item label="最终时间">{{ formatDateTime(detailOrder.finalTime) || '-' }}</el-descriptions-item>
            <el-descriptions-item label="入账时间">{{ formatDateTime(detailOrder.postedTime) || '-' }}</el-descriptions-item>
            <el-descriptions-item label="恢复次数">{{ detailOrder.recoveryCount ?? '-' }}</el-descriptions-item>
          </el-descriptions>
          <div v-if="canManualReviewPayment(detailOrder)" class="diff-actions">
            <el-button
              v-hasPermi="['credit:payment:recon:review']"
              type="warning"
              :loading="manualReviewActing"
              @click="handleManualReview(detailOrder)"
            >
              人工核对解除阻塞
            </el-button>
          </div>
          <h4 class="detail-heading">渠道尝试记录</h4>
          <el-table :data="detailAttempts" border size="small">
            <el-table-column label="序号" prop="attemptNo" width="65" />
            <el-table-column label="操作" prop="operation" width="110" />
            <el-table-column label="结果状态" prop="resultStatus" width="115" />
            <el-table-column label="渠道状态" prop="channelStatus" width="115" />
            <el-table-column label="错误" min-width="150">
              <template #default="scope">{{ scope.row.errorCode || '' }} {{ scope.row.errorMessage || '' }}</template>
            </el-table-column>
            <el-table-column label="发生时间" width="170">
              <template #default="scope">{{ formatDateTime(scope.row.occurredTime) || '-' }}</template>
            </el-table-column>
          </el-table>
          <h4 class="detail-heading">支付事件（脱敏）</h4>
          <el-table :data="detailEvents" border size="small">
            <el-table-column label="事件类型" prop="eventType" width="130" />
            <el-table-column label="事件状态" prop="status" width="110" />
            <el-table-column label="归属" prop="ownership" width="110" />
            <el-table-column label="渠道交易号" prop="channelTradeNo" min-width="150" />
            <el-table-column label="处理时间" width="170">
              <template #default="scope">{{ formatDateTime(scope.row.processedTime) || '-' }}</template>
            </el-table-column>
          </el-table>
        </template>
      </div>
    </el-dialog>

    <el-dialog v-model="diffVisible" title="对账差异核对" width="920px" destroy-on-close>
      <div v-loading="diffDetailLoading">
        <template v-if="selectedDiff">
          <el-alert
            v-if="diffMismatchBlocked"
            type="error"
            :closable="false"
            show-icon
            title="金额或币种不一致：禁止自动放行该差异，仅可记录人工核对结论并保留审计。"
          />
          <el-descriptions :column="2" border class="diff-detail">
            <el-descriptions-item label="差异ID">{{ selectedDiff.diffId }}</el-descriptions-item>
            <el-descriptions-item label="差异类型">{{ reconDiffTypeLabel(selectedDiff.diffType) }}</el-descriptions-item>
            <el-descriptions-item label="渠道状态 / 本地状态">
              {{ selectedDiff.channelStatus || '-' }} / {{ selectedDiff.localStatus || '-' }}
            </el-descriptions-item>
            <el-descriptions-item label="归属">{{ selectedDiff.ownership || '-' }}</el-descriptions-item>
            <el-descriptions-item label="本地金额 / 币种">
              {{ formatAmount(selectedDiff.localAmount, selectedDiff.localCurrency) }}
            </el-descriptions-item>
            <el-descriptions-item label="渠道金额 / 币种">
              {{ formatAmount(selectedDiff.channelAmount, selectedDiff.channelCurrency) }}
            </el-descriptions-item>
            <el-descriptions-item label="本地商户号">{{ selectedDiff.localMerchantId || '-' }}</el-descriptions-item>
            <el-descriptions-item label="渠道商户号">{{ selectedDiff.channelMerchantId || '-' }}</el-descriptions-item>
            <el-descriptions-item label="差异状态">{{ reconDiffStatusLabel(selectedDiff.status) }}</el-descriptions-item>
            <el-descriptions-item label="申请人 / 时间">
              {{ selectedDiff.requestedBy || '-' }} / {{ formatDateTime(selectedDiff.requestedTime) || '-' }}
            </el-descriptions-item>
            <el-descriptions-item label="批准人 / 时间">
              {{ selectedDiff.approvedBy || '-' }} / {{ formatDateTime(selectedDiff.approvedTime) || '-' }}
            </el-descriptions-item>
            <el-descriptions-item label="恢复请求号" :span="2">{{ selectedDiff.recoveryRequestId || '-' }}</el-descriptions-item>
            <el-descriptions-item label="处理结论" :span="2">{{ selectedDiff.resolution || '-' }}</el-descriptions-item>
          </el-descriptions>

          <div v-if="diffMismatchBlocked" class="diff-section">
            <h4>恢复申请与复核</h4>
            <p class="diff-blocked">金额或币种不一致的差异不允许申请自动恢复，也不允许批准恢复；请填写下方人工核对结论。</p>
          </div>
          <div v-else class="diff-section">
            <h4>恢复申请（requestId 幂等重试）</h4>
            <p class="diff-hint">
              仅渠道最终成功、本地未入账且归属/金额/币种/商户一致的差异可申请按原交易查单恢复；该操作只查原交易，不重发资金请求。
            </p>
            <el-button
              v-hasPermi="['credit:payment:recon:recovery:request']"
              type="warning"
              :loading="diffActing"
              :disabled="!diffRecoverEligible"
              @click="submitRecoveryRequest"
            >
              申请恢复
            </el-button>
            <span v-if="selectedDiff.requestedBy" class="diff-hint">已由 {{ selectedDiff.requestedBy }} 提交恢复申请</span>

            <h4>双人复核（申请人与批准人必须不同）</h4>
            <template v-if="selectedDiff.requestedBy && selectedDiff.status === 'MANUAL_REQUIRED'">
              <el-alert
                v-if="isSelfReview"
                type="warning"
                :closable="false"
                show-icon
                title="当前登录账号是恢复申请人，不能自行批准或拒绝；请由另一位具备信审权限的人员复核。"
              />
              <el-input
                v-model="reviewNote"
                type="textarea"
                :rows="2"
                maxlength="800"
                show-word-limit
                placeholder="复核说明（拒绝时必填）"
              />
              <div class="diff-actions">
                <el-button
                  v-hasPermi="['credit:payment:recon:recovery:approve']"
                  type="success"
                  :loading="diffActing"
                  :disabled="!diffReviewAllowed"
                  @click="submitRecoveryReview(true)"
                >
                  批准恢复
                </el-button>
                <el-button
                  v-hasPermi="['credit:payment:recon:recovery:approve']"
                  type="danger"
                  plain
                  :loading="diffActing"
                  :disabled="!diffReviewAllowed"
                  @click="submitRecoveryReview(false)"
                >
                  拒绝恢复
                </el-button>
              </div>
            </template>
            <p v-else class="diff-hint">当前没有待复核的恢复申请。</p>
          </div>

          <div class="diff-section">
            <h4>人工核对结论（只记录审计，不直接修改账务）</h4>
            <el-input
              v-model="resolveNote"
              type="textarea"
              :rows="3"
              maxlength="800"
              show-word-limit
              placeholder="填写人工核对结论（必填）"
              :disabled="!diffResolvable"
            />
            <div class="diff-actions">
              <el-button
                v-hasPermi="['credit:payment:recon:review']"
                type="primary"
                :loading="diffActing"
                :disabled="!diffResolvable"
                @click="submitResolve"
              >
                记录人工核对结论
              </el-button>
            </div>
          </div>

          <h4 class="detail-heading">审计动作</h4>
          <el-table :data="diffActions" border size="small">
            <el-table-column label="动作" width="140">
              <template #default="scope">{{ actionTypeLabel(scope.row.actionType) }}</template>
            </el-table-column>
            <el-table-column label="操作人 / 角色" min-width="160">
              <template #default="scope">{{ scope.row.operatorId || '-' }} / {{ scope.row.operatorRole || '-' }}</template>
            </el-table-column>
            <el-table-column label="请求号" prop="requestId" min-width="170" />
            <el-table-column label="结果" prop="result" width="95" />
            <el-table-column label="说明" prop="detail" min-width="180" />
            <el-table-column label="时间" width="170">
              <template #default="scope">{{ formatDateTime(scope.row.actionTime) || '-' }}</template>
            </el-table-column>
          </el-table>
        </template>
      </div>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue';
import { useRoute } from 'vue-router';
import { ElMessage, ElMessageBox } from 'element-plus';
import modal from '@/plugins/modal';
import auth from '@/plugins/auth';
import { useUserStore } from '@/store/modules/user';
import { useSearchToggle } from '@/hooks/form/useSearchToggle';
import {
  getPaymentOrder,
  getPaymentOrderMonitoring,
  listPaymentManualQueue,
  listPaymentOrder,
  listPaymentOrderAttempts,
  listPaymentOrderEvents,
  listPaymentReconActions,
  listPaymentReconBatchDiffs,
  listPaymentReconBatches,
  listPaymentReconDiffs,
  manualReviewPaymentOrder,
  recoverPaymentOrder,
  refreshPaymentOrderInstruction,
  requestPaymentDiffRecovery,
  resolvePaymentDiff,
  retryPaymentOrderPosting,
  reviewPaymentDiffRecovery,
  runPaymentRecon
} from '@/api/credit/payment';
import type {
  CreditPaymentAttemptVO,
  CreditPaymentEventVO,
  CreditPaymentMonitoring,
  CreditPaymentOrderQuery,
  CreditPaymentOrderVO,
  CreditPaymentReconActionVO,
  CreditPaymentReconBatchQuery,
  CreditPaymentReconBatchVO,
  CreditPaymentReconDiffVO,
  PaymentReconRunCommand
} from '@/api/credit/payment/types';
import {
  canManualReviewPayment,
  canRequestPaymentRecovery,
  canResolvePaymentDiff,
  canReviewPaymentRecovery,
  formatDuration,
  IdempotentRequestIds,
  isPaymentDiffMismatchBlocked,
  manualReviewStatusLabel,
  matchesPaymentOrderView,
  PAYMENT_STATUS_OPTIONS,
  PAYMENT_TYPE_OPTIONS,
  paymentOrderViewLabel,
  paymentOrderViewState,
  paymentStatusLabel,
  paymentTypeLabel,
  postingStatusLabel,
  RECON_DIFF_STATUS_OPTIONS,
  reconDiffStatusLabel,
  reconDiffTypeLabel,
  actionTypeLabel
} from './paymentBusiness';
import type { PaymentOrderQuickView } from './paymentBusiness';
import { formatDateTime, formatPrice } from '@/shop/utils/format';
import MallCollectionOpsPanel from './components/MallCollectionOpsPanel.vue';

const CHANNEL_OPTIONS = ['SPEI', 'OXXO', 'CARD', 'PAY_PAGE'];
const BATCH_STATUS_OPTIONS = ['RUNNING', 'COMPLETED', 'PARTIAL', 'FAILED'];
const userStore = useUserStore();
const route = useRoute();
const requestIds = new IdempotentRequestIds();

const activeTab = ref<'orders' | 'mall' | 'manual' | 'recon'>('orders');
const { showSearch: showSearchOrders } = useSearchToggle();
const { showSearch: showSearchRecon } = useSearchToggle();
const { showSearch: showSearchBatch } = useSearchToggle();
const { showSearch: showSearchDiff } = useSearchToggle();
const monitoring = ref<CreditPaymentMonitoring>();
const monitoringLoading = ref(false);

const routeBusinessNo = typeof route.query.businessNo === 'string' ? route.query.businessNo.trim() : '';
const orderQuery = reactive<CreditPaymentOrderQuery>({
  pageNum: 1,
  pageSize: 10,
  paymentType: undefined,
  status: undefined,
  businessNo: routeBusinessNo
});
const orders = ref<CreditPaymentOrderVO[]>([]);
const orderTotal = ref(0);
const ordersLoading = ref(false);
const orderView = ref<PaymentOrderQuickView>('ALL');
const filteredOrders = computed(() => orders.value.filter(row => matchesPaymentOrderView(row, orderView.value)));

const manualQueue = ref<CreditPaymentOrderVO[]>([]);
const manualLoading = ref(false);

const detailVisible = ref(false);
const detailLoading = ref(false);
const detailOrder = ref<CreditPaymentOrderVO>();
const detailAttempts = ref<CreditPaymentAttemptVO[]>([]);
const detailEvents = ref<CreditPaymentEventVO[]>([]);
const manualReviewActing = ref(false);

const reconRunning = ref(false);
const reconForm = reactive<PaymentReconRunCommand>({
  channel: 'SPEI',
  merchantId: '',
  businessDate: new Date().toISOString().slice(0, 10),
  timezone: 'America/Mexico_City',
  paymentType: undefined
});
const batchQuery = reactive<CreditPaymentReconBatchQuery>({ pageNum: 1, pageSize: 10, status: undefined });
const batches = ref<CreditPaymentReconBatchVO[]>([]);
const batchTotal = ref(0);
const batchesLoading = ref(false);
const selectedBatch = ref<CreditPaymentReconBatchVO>();
const diffStatusFilter = ref<string | undefined>();
const diffs = ref<CreditPaymentReconDiffVO[]>([]);
const diffsLoading = ref(false);

const diffVisible = ref(false);
const diffDetailLoading = ref(false);
const diffActing = ref(false);
const selectedDiff = ref<CreditPaymentReconDiffVO>();
const diffActions = ref<CreditPaymentReconActionVO[]>([]);
const reviewNote = ref('');
const resolveNote = ref('');

const monitorCards = computed(() => [
  { key: 'backlog', label: '非终态积压', value: monitoring.value?.backlog ?? '-' },
  { key: 'unknown', label: '结果未知/恢复中', value: monitoring.value?.unknown ?? '-' },
  { key: 'slaBreached', label: '人工SLA超时', value: monitoring.value?.slaBreached ?? '-' },
  { key: 'reconDifferences', label: '待核对差异', value: monitoring.value?.reconDifferences ?? '-' },
  { key: 'queryFailures', label: '查单失败次数', value: monitoring.value?.queryFailures ?? '-' },
  { key: 'oldest', label: '最久未终态', value: formatDuration(monitoring.value?.oldestRecoverySeconds) }
]);

const diffMismatchBlocked = computed(() => !!selectedDiff.value && isPaymentDiffMismatchBlocked(selectedDiff.value));
const diffRecoverEligible = computed(() => !!selectedDiff.value && canRequestPaymentRecovery(selectedDiff.value));
const diffResolvable = computed(() => !!selectedDiff.value && canResolvePaymentDiff(selectedDiff.value));
const isSelfReview = computed(() => !!selectedDiff.value?.requestedBy && selectedDiff.value.requestedBy === userStore.name);
const diffReviewAllowed = computed(() => !!selectedDiff.value && canReviewPaymentRecovery(selectedDiff.value, userStore.name));

function formatAmount(amount?: number, currency?: string): string {
  if (amount === undefined || amount === null) return '-';
  const price = formatPrice(amount);
  return currency ? `${price} ${currency}` : price || '-';
}

function orderTagType(row: Pick<CreditPaymentOrderVO, 'status' | 'finalFlag' | 'localPostingStatus'>): 'success' | 'warning' | 'danger' | 'info' {
  const state = paymentOrderViewState(row);
  if (state === 'success') return 'success';
  if (state === 'success-unposted') return 'warning';
  if (state === 'failed') return 'danger';
  if (state === 'unknown' || state === 'expired') return 'info';
  return 'warning';
}

function replaceOrderRow(updated?: CreditPaymentOrderVO) {
  if (!updated) return;
  orders.value = orders.value.map(item => (String(item.paymentOrderId) === String(updated.paymentOrderId) ? updated : item));
  manualQueue.value = manualQueue.value.map(item => (String(item.paymentOrderId) === String(updated.paymentOrderId) ? updated : item));
  if (detailOrder.value && String(detailOrder.value.paymentOrderId) === String(updated.paymentOrderId)) detailOrder.value = updated;
}

async function loadMonitoring() {
  if (!auth.hasPermiOr(['credit:payment:order:list'])) return;
  monitoringLoading.value = true;
  try {
    const response = await getPaymentOrderMonitoring();
    monitoring.value = response.data || {};
  } catch {
    ElMessage.error('支付监控加载失败');
  } finally {
    monitoringLoading.value = false;
  }
}

async function loadOrders() {
  ordersLoading.value = true;
  try {
    const response = await listPaymentOrder({
      ...orderQuery,
      businessNo: orderQuery.businessNo?.trim() || undefined
    });
    orders.value = response.data?.rows || [];
    orderTotal.value = response.data?.total || 0;
  } catch {
    ElMessage.error('支付订单查询失败');
  } finally {
    ordersLoading.value = false;
  }
}

function handleOrderQuery() {
  orderQuery.pageNum = 1;
  void loadOrders();
}

function resetOrderQuery() {
  orderQuery.paymentType = undefined;
  orderQuery.status = undefined;
  orderQuery.businessNo = '';
  orderQuery.pageNum = 1;
  orderView.value = 'ALL';
  void loadOrders();
}

async function loadManualQueue() {
  if (!auth.hasPermiOr(['credit:payment:order:list'])) return;
  manualLoading.value = true;
  try {
    const response = await listPaymentManualQueue();
    manualQueue.value = response.data || [];
  } catch {
    ElMessage.error('人工SLA队列加载失败');
  } finally {
    manualLoading.value = false;
  }
}

function handleTabChange(name: string | number) {
  if (name === 'manual') void loadManualQueue();
  if (name === 'recon' && auth.hasPermiOr(['credit:payment:recon:list'])) {
    void loadBatches();
    void loadDiffs();
  }
}

async function openOrderDetail(row: CreditPaymentOrderVO) {
  detailVisible.value = true;
  detailLoading.value = true;
  detailOrder.value = row;
  detailAttempts.value = [];
  detailEvents.value = [];
  try {
    const [order, attempts, events] = await Promise.all([
      getPaymentOrder(row.paymentOrderId),
      listPaymentOrderAttempts(row.paymentOrderId),
      listPaymentOrderEvents(row.paymentOrderId)
    ]);
    detailOrder.value = order.data || row;
    detailAttempts.value = attempts.data || [];
    detailEvents.value = events.data || [];
    replaceOrderRow(order.data);
  } catch {
    ElMessage.error('支付订单详情加载失败');
  } finally {
    detailLoading.value = false;
  }
}

async function handleRecoverOrder(row: CreditPaymentOrderVO) {
  try {
    await modal.confirm(`按原支付交易 ${row.paymentNo || row.paymentOrderId} 查单恢复？该操作按原交易查询，不重发资金请求，也不会直接改为成功。`);
  } catch {
    return;
  }
  try {
    const response = await recoverPaymentOrder(row.paymentOrderId);
    const updated = response.data;
    replaceOrderRow(updated);
    if (updated?.status === 'SUCCESS' && updated?.localPostingStatus === 'FAILED') {
      ElMessage.error(`查单确认渠道已成功，但本地入账仍未完成：${updated.postingError || '请查看支付订单详情'}`);
    } else {
      modal.msgSuccess('已按原交易提交查单恢复');
    }
    await Promise.all([loadMonitoring(), loadOrders(), activeTab.value === 'manual' ? loadManualQueue() : Promise.resolve()]);
  } catch {
    ElMessage.error('查单恢复失败');
  }
}

async function handleRefreshInstruction(row: CreditPaymentOrderVO) {
  try {
    await modal.confirm(`刷新支付单 ${row.paymentNo || row.paymentOrderId} 的支付页/SPEI指令/OXXO参考号？该操作不重发资金请求。`);
  } catch {
    return;
  }
  try {
    const response = await refreshPaymentOrderInstruction(row.paymentOrderId);
    replaceOrderRow(response.data);
    modal.msgSuccess('支付指令已刷新');
    await Promise.all([loadMonitoring(), loadOrders()]);
  } catch {
    ElMessage.error('刷新支付指令失败');
  }
}

async function reloadOrderDetailIfOpen(paymentOrderId: CreditPaymentOrderVO['paymentOrderId']) {
  if (!detailVisible.value || !detailOrder.value
    || String(detailOrder.value.paymentOrderId) !== String(paymentOrderId)) return;
  const [order, attempts, events] = await Promise.all([
    getPaymentOrder(paymentOrderId),
    listPaymentOrderAttempts(paymentOrderId),
    listPaymentOrderEvents(paymentOrderId)
  ]);
  detailOrder.value = order.data || detailOrder.value;
  detailAttempts.value = attempts.data || [];
  detailEvents.value = events.data || [];
  replaceOrderRow(order.data);
}

async function handleManualReview(row?: CreditPaymentOrderVO) {
  if (!row || !canManualReviewPayment(row) || manualReviewActing.value) return;
  let reason = '';
  try {
    const result = await ElMessageBox.prompt(
      '请填写人工核对原因（必填，最多500字符）。该操作仅解除 H5 提前还款阻塞，不修改渠道状态、本地入账/核销结果或任何账务数据。',
      `人工核对解除阻塞 - ${row.paymentNo || row.paymentOrderId}`,
      {
        inputType: 'textarea',
        inputPlaceholder: '例如：已核对原期次由另一笔还款结清，重复支付待退款处置',
        inputValidator: value => {
          const text = (value || '').trim();
          if (!text) return '人工核对原因不能为空';
          if (text.length > 500) return '人工核对原因不能超过500字符';
          return true;
        },
        confirmButtonText: '确认人工核对',
        cancelButtonText: '取消',
        type: 'warning'
      }
    );
    reason = result.value.trim();
  } catch {
    return;
  }
  manualReviewActing.value = true;
  const scope = `manual-review:${row.paymentOrderId}`;
  try {
    await manualReviewPaymentOrder(row.paymentOrderId, {
      requestId: requestIds.get(scope, 'pay-manual-review'),
      expectedVersion: row.version === undefined || row.version === null ? '' : String(row.version),
      reason
    });
    requestIds.clear(scope);
    modal.msgSuccess('已记录人工核对结论，原入账失败状态保持不变');
    await Promise.all([
      loadMonitoring(),
      loadOrders(),
      activeTab.value === 'manual' ? loadManualQueue() : Promise.resolve(),
      reloadOrderDetailIfOpen(row.paymentOrderId)
    ]);
  } catch {
    ElMessage.error('人工核对失败；可使用同一请求号重试或刷新');
  } finally {
    manualReviewActing.value = false;
  }
}

async function handleRetryPosting(row: CreditPaymentOrderVO) {
  try {
    await modal.confirm(`仅重试渠道最终成功交易 ${row.paymentNo || row.paymentOrderId} 的本地账务/核销联动？此操作不会更改渠道结果。`);
  } catch {
    return;
  }
  try {
    const response = await retryPaymentOrderPosting(row.paymentOrderId);
    const updated = response.data;
    replaceOrderRow(updated);
    if (updated?.status === 'SUCCESS' && updated?.localPostingStatus === 'POSTED') {
      modal.msgSuccess('本地联动已重试并完成入账/核销');
    } else {
      ElMessage.error(`本地联动仍未完成：${updated?.postingError || '请查看支付订单详情'}`);
    }
    await Promise.all([loadMonitoring(), loadOrders(), activeTab.value === 'manual' ? loadManualQueue() : Promise.resolve()]);
  } catch {
    ElMessage.error('重试本地联动失败');
  }
}

async function submitRecon() {
  if (!reconForm.channel.trim() || !reconForm.merchantId.trim() || !reconForm.businessDate || !reconForm.timezone.trim()) {
    ElMessage.warning('请填写渠道、商户号、业务日期和时区');
    return;
  }
  reconRunning.value = true;
  try {
    await runPaymentRecon({
      channel: reconForm.channel.trim(),
      merchantId: reconForm.merchantId.trim(),
      businessDate: reconForm.businessDate,
      timezone: reconForm.timezone.trim(),
      paymentType: reconForm.paymentType || undefined
    });
    modal.msgSuccess('对账任务已受理/完成，请查看最新批次');
    await Promise.all([loadBatches(), loadMonitoring()]);
  } catch {
    ElMessage.error('发起对账失败');
  } finally {
    reconRunning.value = false;
  }
}

async function loadBatches() {
  if (!auth.hasPermiOr(['credit:payment:recon:list'])) return;
  batchesLoading.value = true;
  try {
    const response = await listPaymentReconBatches({ ...batchQuery });
    batches.value = response.data?.rows || [];
    batchTotal.value = response.data?.total || 0;
  } catch {
    ElMessage.error('对账批次查询失败');
  } finally {
    batchesLoading.value = false;
  }
}

function handleBatchQuery() {
  batchQuery.pageNum = 1;
  void loadBatches();
}

function resetBatchQuery() {
  batchQuery.status = undefined;
  batchQuery.pageNum = 1;
  void loadBatches();
}

function selectBatch(batch: CreditPaymentReconBatchVO) {
  selectedBatch.value = batch;
  diffStatusFilter.value = undefined;
  void loadDiffs();
}

function clearSelectedBatch() {
  selectedBatch.value = undefined;
  diffStatusFilter.value = undefined;
  void loadDiffs();
}

async function loadDiffs() {
  if (!auth.hasPermiOr(['credit:payment:recon:list'])) return;
  diffsLoading.value = true;
  try {
    const response = selectedBatch.value
      ? await listPaymentReconBatchDiffs(selectedBatch.value.batchId, diffStatusFilter.value)
      : await listPaymentReconDiffs(diffStatusFilter.value);
    diffs.value = response.data || [];
  } catch {
    ElMessage.error('对账差异查询失败');
  } finally {
    diffsLoading.value = false;
  }
}

function resetDiffQuery() {
  diffStatusFilter.value = undefined;
  void loadDiffs();
}

function applyDiffResult(updated?: CreditPaymentReconDiffVO) {
  if (!updated) return;
  diffs.value = diffs.value.map(item => (String(item.diffId) === String(updated.diffId) ? updated : item));
  selectedDiff.value = updated;
  void loadDiffActions(updated.diffId);
}

async function loadDiffActions(diffId: CreditPaymentReconDiffVO['diffId']) {
  try {
    const response = await listPaymentReconActions(diffId);
    diffActions.value = response.data || [];
  } catch {
    ElMessage.error('审计动作加载失败');
  }
}

async function openDiff(row: CreditPaymentReconDiffVO) {
  selectedDiff.value = row;
  diffVisible.value = true;
  reviewNote.value = '';
  resolveNote.value = '';
  diffActions.value = [];
  diffDetailLoading.value = true;
  try {
    await loadDiffActions(row.diffId);
  } finally {
    diffDetailLoading.value = false;
  }
}

async function submitRecoveryRequest() {
  const diff = selectedDiff.value;
  if (!diff || !canRequestPaymentRecovery(diff) || diffActing.value) return;
  diffActing.value = true;
  const scope = `request:${diff.diffId}`;
  try {
    const response = await requestPaymentDiffRecovery(diff.diffId, { requestId: requestIds.get(scope, 'pay-recon') });
    requestIds.clear(scope);
    applyDiffResult(response.data);
    modal.msgSuccess('已提交恢复申请，等待另一授权人员复核');
  } catch {
    ElMessage.error('恢复申请失败，可使用同一请求号重试');
  } finally {
    diffActing.value = false;
  }
}

async function submitRecoveryReview(approved: boolean) {
  const diff = selectedDiff.value;
  if (!diff || !canReviewPaymentRecovery(diff, userStore.name) || diffActing.value) return;
  if (!approved && !reviewNote.value.trim()) {
    ElMessage.warning('拒绝恢复时请填写复核说明');
    return;
  }
  diffActing.value = true;
  const scope = `review:${diff.diffId}:${approved ? 'approve' : 'reject'}`;
  try {
    const response = await reviewPaymentDiffRecovery(diff.diffId, {
      requestId: requestIds.get(scope, 'pay-review'),
      approved,
      note: reviewNote.value.trim() || undefined
    });
    requestIds.clear(scope);
    reviewNote.value = '';
    applyDiffResult(response.data);
    modal.msgSuccess(approved ? '已批准并触发按原交易恢复' : '已拒绝恢复');
  } catch {
    ElMessage.error('复核失败，可使用同一请求号重试');
  } finally {
    diffActing.value = false;
  }
}

async function submitResolve() {
  const diff = selectedDiff.value;
  const note = resolveNote.value.trim();
  if (!diff || !canResolvePaymentDiff(diff) || diffActing.value) return;
  if (!note) {
    ElMessage.warning('请填写人工核对结论');
    return;
  }
  diffActing.value = true;
  const scope = `resolve:${diff.diffId}`;
  try {
    const response = await resolvePaymentDiff(diff.diffId, { requestId: requestIds.get(scope, 'pay-resolve'), note });
    requestIds.clear(scope);
    resolveNote.value = '';
    applyDiffResult(response.data);
    modal.msgSuccess('已记录人工核对结论与审计');
  } catch {
    ElMessage.error('记录人工核对结论失败，可使用同一请求号重试');
  } finally {
    diffActing.value = false;
  }
}

onMounted(() => {
  if (auth.hasPermiOr(['credit:payment:order:list'])) {
    void loadMonitoring();
    void loadOrders();
  } else if (auth.hasPermiOr(['credit:payment:recon:list'])) {
    activeTab.value = 'recon';
    void loadBatches();
    void loadDiffs();
  } else if (auth.hasPermiOr(['mall:collection:order:list'])) {
    activeTab.value = 'mall';
  }
});
</script>

<style lang="scss" scoped>
.credit-payment-page {
  .search-wrap { margin-bottom: 12px !important; }
  .monitor-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(140px, 1fr)); gap: 10px; margin-top: 12px; }
  .monitor-card { display: grid; gap: 6px; padding: 12px; border: 1px solid var(--el-border-color-lighter); border-radius: 8px; }
  .monitor-card__label { color: var(--el-text-color-secondary); font-size: 13px; }
  .monitor-card__value { font-size: 20px; }
  .monitor-hint { margin: 12px 0 0; color: var(--el-text-color-secondary); font-size: 13px; line-height: 1.6; }
  .quick-views { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; margin-bottom: 10px; }
  .quick-views__hint { color: var(--el-text-color-secondary); font-size: 12px; }
  .cell-note { margin-top: 2px; color: var(--el-text-color-secondary); font-size: 12px; }
  .cell-note.is-danger { color: var(--el-color-danger); }
  .payment-pagination { margin-top: 12px; justify-content: flex-end; }
  .table-panel, .recon-panel { margin-bottom: 12px; }
  .detail-heading { margin: 16px 0 8px; font-size: 14px; }
  .diff-detail { margin-top: 12px; }
  .diff-section { margin-top: 16px; padding-top: 12px; border-top: 1px solid var(--el-border-color-lighter); }
  .diff-section h4 { margin: 0 0 8px; font-size: 14px; }
  .diff-hint { color: var(--el-text-color-secondary); font-size: 13px; margin: 4px 0 8px; }
  .diff-blocked { color: var(--el-color-danger); margin: 4px 0; }
  .diff-actions { display: flex; gap: 8px; flex-wrap: wrap; margin-top: 10px; }
  @media (max-width: 480px) {
    .monitor-grid { grid-template-columns: minmax(0, 1fr); }
    .quick-views .el-radio-group { display: flex; flex-wrap: wrap; }
  }
}
</style>
