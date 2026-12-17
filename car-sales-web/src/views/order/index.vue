<template>
  <div class="page-container">
    <!-- 审核视图页头（/order/audit，meta.auditView） -->
    <div v-if="isAuditView" class="audit-hero">
      <div class="audit-hero__main">
        <h2 class="audit-hero__title">订单审核</h2>
        <p class="audit-hero__desc">{{ auditHeroDesc }}</p>
      </div>
      <div class="audit-hero__aside">
        <div class="audit-hero__count" aria-live="polite">
          <span class="audit-hero__count-label">待审核</span>
          <el-skeleton v-if="auditCountLoading" animated class="audit-hero__count-skeleton">
            <template #template>
              <el-skeleton-item variant="h1" style="width: 60px; height: 30px" />
            </template>
          </el-skeleton>
          <span v-else-if="auditCountError" class="audit-hero__count-error">
            — <el-button link type="primary" @click="loadAuditCount">统计失败，点击重试</el-button>
          </span>
          <template v-else>
            <span class="audit-hero__count-num">{{ auditPendingTotal }}</span>
            <span class="audit-hero__count-unit">单</span>
          </template>
        </div>
        <div class="audit-hero__actions">
          <el-button link :icon="Refresh" @click="doSearch">刷新</el-button>
          <el-button link type="primary" @click="goOrderList">查看全部订单</el-button>
        </div>
      </div>
    </div>

    <!-- 搜索区 -->
    <div class="search-bar">
      <el-form :model="query" inline @submit.prevent>
        <el-form-item label="关键字">
          <el-input
            v-model="query.keyword"
            placeholder="订单号 / 客户姓名 / 电话"
            clearable
            style="width: 240px"
            @keyup.enter="doSearch"
            @clear="doSearch"
            @change="doSearch"
          />
        </el-form-item>
        <el-form-item v-if="!isAuditView" label="状态">
          <el-select
            v-model="query.status"
            placeholder="全部"
            clearable
            style="width: 150px"
            @change="doSearch"
          >
            <el-option
              v-for="opt in statusOptions"
              :key="opt.value"
              :label="opt.label"
              :value="Number(opt.value)"
            />
          </el-select>
        </el-form-item>
        <el-form-item v-if="isAuditView && isAdmin" label="销售顾问">
          <el-select
            v-model="query.salesId"
            placeholder="全部"
            clearable
            style="width: 150px"
            @change="doSearch"
          >
            <el-option v-for="s in salesOptions" :key="s.id" :label="s.name" :value="s.id" />
          </el-select>
        </el-form-item>
        <!-- 审核视图允许回看已驳回：状态默认待审核，可切换 -->
        <el-form-item v-if="isAuditView" label="审核状态">
          <el-select v-model="query.status" style="width: 150px" @change="doSearch">
            <el-option
              v-for="opt in auditStatusOptions"
              :key="opt.value"
              :label="opt.label"
              :value="opt.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="创建时间">
          <el-date-picker
            v-model="dateRange"
            type="daterange"
            value-format="YYYY-MM-DD"
            unlink-panels
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            style="width: 240px"
            @change="doSearch"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="doSearch">查询</el-button>
          <el-button :icon="Refresh" @click="doReset">重置</el-button>
        </el-form-item>
      </el-form>
    </div>

    <!-- 工具栏（仅列表视图：新建订单 / 计数 + 刷新，避免 ADMIN/FINANCE 出现空行） -->
    <div v-if="!isAuditView" class="table-toolbar">
      <el-button v-if="isSales" type="primary" :icon="Plus" @click="openCreate">新建订单</el-button>
      <span v-else class="table-toolbar__count">
        共 <b>{{ pagination.total }}</b> 单
      </span>
      <div class="table-toolbar__right">
        <el-button link :icon="Refresh" @click="doSearch">刷新</el-button>
      </div>
    </div>

    <!-- 表格 -->
    <div class="table-card">
      <div v-if="error && tableData.length" class="inline-error">
        <span>刷新失败，显示上次数据</span>
        <el-button link type="primary" @click="doSearch">重试</el-button>
      </div>
      <el-table v-loading="loading" :data="tableData" border stripe>
        <el-table-column label="订单号" width="145">
          <template #default="{ row }">
            <el-button link type="primary" class="cell-link mono" @click="openDetail(row)">
              {{ row.orderNo }}
            </el-button>
          </template>
        </el-table-column>
        <el-table-column prop="customerName" label="客户" width="90" show-overflow-tooltip />
        <!-- 销售顾问：SALES 全为本人，列表视图隐藏；审核视图（仅 ADMIN）保留 -->
        <el-table-column v-if="showSalesColumn" label="销售顾问" width="90">
          <template #default="{ row }">{{ row.salesName || '-' }}</template>
        </el-table-column>
        <el-table-column label="车辆" min-width="150">
          <template #default="{ row }">
            <div class="mono">{{ row.vinCode }}</div>
            <div class="cell-sub">
              {{ row.modelName }}<template v-if="row.color"> · {{ row.color }}</template>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="成交价" width="100" align="right">
          <template #default="{ row }">
            <span class="text-money">¥{{ formatMoney(row.dealPrice) }}</span>
          </template>
        </el-table-column>
        <el-table-column v-if="showStatusColumn" label="状态" width="84" align="center">
          <template #default="{ row }">
            <el-tag :type="statusTagType(row.status)">{{ row.statusName }}</el-tag>
          </template>
        </el-table-column>
        <!-- 交车状态：仅已完成订单展示（已交车带交车日期），其余状态留「—」避免噪点 -->
        <el-table-column v-if="!isAuditView" label="交车状态" width="90" align="center">
          <template #default="{ row }">
            <template v-if="row.status === ST.COMPLETED">
              <el-tooltip
                v-if="row.delivered === 1"
                :content="`交车日期：${formatDate(row.deliveryDate)}`"
                placement="top"
              >
                <el-tag type="success" size="small" plain>已交车</el-tag>
              </el-tooltip>
              <el-tag v-else type="info" size="small" plain>未交车</el-tag>
            </template>
            <span v-else class="text-muted">—</span>
          </template>
        </el-table-column>
        <el-table-column :label="isAuditView ? '提交时间' : '创建时间'" width="145">
          <template #default="{ row }">
            {{ formatDate(isAuditView ? row.submitTime : row.createTime, true) }}
          </template>
        </el-table-column>
        <el-table-column label="操作" :width="isAuditView ? 150 : 160" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
            <el-button
              v-if="actionsOf(row).primary"
              link
              :type="actionsOf(row).primary.type"
              :class="actionClass(actionsOf(row).primary)"
              @click="actionsOf(row).primary.handler"
            >
              {{ actionsOf(row).primary.label }}
            </el-button>
            <el-dropdown
              v-if="actionsOf(row).more.length"
              trigger="click"
              @command="key => runMore(row, key)"
            >
              <el-button link type="primary">
                更多<el-icon class="el-icon--right"><ArrowDown /></el-icon>
              </el-button>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item
                    v-for="act in actionsOf(row).more"
                    :key="act.key"
                    :command="act.key"
                    :class="{ 'dropdown-danger': act.danger }"
                  >
                    {{ act.label }}
                  </el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </template>
        </el-table-column>

        <!-- 三态：失败可重试 / 空态带主操作（不显示「暂无数据」冒充失败） -->
        <template #empty>
          <div v-if="error" class="state-block">
            <div class="state-block__title">订单加载失败</div>
            <div class="state-block__desc">请检查网络后重试</div>
            <el-button size="small" @click="doSearch">重试</el-button>
          </div>
          <div v-else-if="loaded" class="empty-block">
            <el-empty :image-size="72" :description="emptyTitle">
              <div class="empty-block__desc">{{ emptyDesc }}</div>
              <div class="empty-block__actions">
                <el-button v-if="hasFilter" size="small" @click="doReset">清空筛选</el-button>
                <el-button v-else-if="isAuditView" size="small" @click="goOrderList">
                  查看全部订单
                </el-button>
                <el-button v-else-if="isSales" size="small" type="primary" @click="openCreate">
                  新建订单
                </el-button>
              </div>
            </el-empty>
          </div>
        </template>
      </el-table>

      <div class="pagination-bar">
        <el-pagination
          v-model:current-page="pagination.pageNum"
          v-model:page-size="pagination.pageSize"
          :total="pagination.total"
          :page-sizes="pagination.pageSizes"
          layout="total, sizes, prev, pager, next, jumper"
          background
          @current-change="doPageChange"
          @size-change="doSizeChange"
        />
      </div>
    </div>

    <!-- 详情抽屉 -->
    <el-drawer v-model="detailVisible" title="订单详情" size="560px" @closed="onDetailClosed">
      <el-skeleton v-if="detailLoading && !detail" :rows="6" animated />
      <div v-else-if="detailError && !detail" class="state-block">
        <div class="state-block__title">订单详情加载失败</div>
        <div class="state-block__desc">请检查网络后重试</div>
        <el-button size="small" @click="loadDetail(detailId)">重试</el-button>
      </div>
      <template v-else-if="detail">
        <!-- 状态步骤条：已驳回/已取消是分支，不用数值大小当进度 -->
        <el-steps
          v-if="stepInfo"
          :active="stepInfo.active"
          align-center
          :process-status="stepInfo.processStatus"
          :finish-status="stepInfo.finishStatus"
          class="order-steps"
        >
          <el-step title="草稿" :description="stepInfo.draftDesc" />
          <el-step title="待审核" :description="stepInfo.pendingDesc" />
          <el-step title="已审核" :description="stepInfo.auditDesc" />
          <el-step :title="stepInfo.lastTitle" :description="stepInfo.lastDesc" />
        </el-steps>
        <el-alert
          v-if="detail.status === ST.REJECTED"
          type="warning"
          :closable="false"
          show-icon
          class="step-alert"
          :title="`审核未通过：${detail.auditRemark || '未填写原因'}`"
        />
        <el-alert
          v-if="detail.status === ST.CANCELED"
          type="error"
          :closable="false"
          show-icon
          class="step-alert"
          :title="cancelAlertText"
        />

        <el-descriptions :column="2" border>
          <el-descriptions-item label="订单号" :span="2">{{ detail.orderNo }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag :type="statusTagType(detail.status)">{{ detail.statusName }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="销售顾问">{{ detail.salesName }}</el-descriptions-item>
          <el-descriptions-item label="客户"
            >{{ detail.customerName }}（{{ detail.customerPhone }}）</el-descriptions-item
          >
          <el-descriptions-item label="车辆">{{ detail.vinCode }}</el-descriptions-item>
          <el-descriptions-item label="车型" :span="2"
            >{{ detail.brandName }} {{ detail.modelName }} ·
            {{ detail.color }}</el-descriptions-item
          >
          <el-descriptions-item label="成交价"
            >¥{{ formatMoney(detail.dealPrice) }}</el-descriptions-item
          >
          <el-descriptions-item label="定金"
            >¥{{ formatMoney(detail.depositAmount) }}</el-descriptions-item
          >
          <el-descriptions-item label="优惠"
            >¥{{ formatMoney(detail.discountAmount) }}</el-descriptions-item
          >
          <el-descriptions-item label="交车状态">
            <el-tag :type="detail.delivered === 1 ? 'success' : 'info'">
              {{ detail.delivered === 1 ? '已交车' : '未交车' }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item v-if="detail.delivered === 1" label="交车日期">{{
            formatDate(detail.deliveryDate)
          }}</el-descriptions-item>
          <el-descriptions-item v-if="detail.submitTime" label="提交时间">{{
            formatDate(detail.submitTime, true)
          }}</el-descriptions-item>
          <el-descriptions-item v-if="detail.auditRemark" label="审核意见" :span="2">{{
            detail.auditRemark
          }}</el-descriptions-item>
          <el-descriptions-item v-if="detail.cancelReason" label="取消原因" :span="2">{{
            detail.cancelReason
          }}</el-descriptions-item>
          <el-descriptions-item v-if="detail.remark" label="备注" :span="2">{{
            detail.remark
          }}</el-descriptions-item>
        </el-descriptions>

        <!-- 状态操作（与列表共用 buildOrderActions，审核视图只保留审核） -->
        <div v-if="detailActions.length" class="detail-actions">
          <el-button
            v-for="act in detailActions"
            :key="act.key"
            :type="act.type"
            @click="act.handler"
          >
            {{ act.label }}
          </el-button>
        </div>

        <!-- 流转日志 -->
        <el-divider content-position="left">流转日志</el-divider>
        <div v-if="logsError" class="inline-error inline-error--plain">
          <span>流转日志加载失败</span>
          <el-button link type="primary" @click="reloadLogs">重试</el-button>
        </div>
        <el-empty
          v-else-if="!logs.length"
          description="暂无流转日志"
          :image-size="64"
          class="logs-empty"
        />
        <el-timeline v-else>
          <el-timeline-item
            v-for="log in logs"
            :key="log.id"
            :timestamp="formatDate(log.createTime, true)"
          >
            <div>
              <strong>{{ log.actionName }}</strong>
              <span class="text-muted">（{{ log.operatorName }}）</span>
              <span v-if="log.beforeStatusName && log.afterStatusName" class="text-muted">
                {{ log.beforeStatusName }} → {{ log.afterStatusName }}
              </span>
            </div>
            <div v-if="log.remark" class="text-muted">{{ log.remark }}</div>
          </el-timeline-item>
        </el-timeline>
      </template>
    </el-drawer>

    <!-- 新建/编辑弹窗 -->
    <el-dialog v-model="formVisible" :title="editingId ? '编辑订单' : '新建订单'" width="560px">
      <!-- 来自客户详情「为客户开单」：提示条说明来源，客户已预填 -->
      <el-alert
        v-if="prefillInfo.fromCustomer"
        class="from-customer"
        type="info"
        :closable="false"
        show-icon
        :title="`来自客户：${prefillInfo.name}${prefillInfo.phone ? `（${prefillInfo.phone}）` : ''}`"
        description="客户已按来源预填，选择在库车辆并填写成交价即可保存。"
      />
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="90px">
        <el-form-item label="客户" prop="customerId">
          <el-select
            v-model="form.customerId"
            placeholder="选择客户"
            filterable
            style="width: 100%"
          >
            <el-option
              v-for="c in customers"
              :key="c.id"
              :label="`${c.name}（${c.phone}）`"
              :value="c.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="车辆" prop="vehicleId">
          <el-select
            v-model="form.vehicleId"
            placeholder="选择在库车辆"
            filterable
            style="width: 100%"
          >
            <el-option
              v-for="v in vehicles"
              :key="v.id"
              :label="`${v.vinCode}（${v.modelName}）`"
              :value="v.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="成交价" prop="dealPrice">
          <el-input v-model="form.dealPrice" placeholder="元" />
        </el-form-item>
        <el-form-item label="定金">
          <el-input v-model="form.depositAmount" placeholder="元（选填）" />
        </el-form-item>
        <el-form-item label="优惠">
          <el-input v-model="form.discountAmount" placeholder="元（选填）" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveForm">保存</el-button>
      </template>
    </el-dialog>

    <!-- 审核弹窗（720px，窄屏 92%：先拉详情摘要，再给结论） -->
    <el-dialog
      v-model="auditVisible"
      title="订单审核"
      width="min(720px, 92%)"
      :close-on-click-modal="false"
    >
      <el-skeleton v-if="auditLoading" :rows="6" animated />
      <div v-else-if="auditError || !auditOrder" class="state-block">
        <div class="state-block__title">订单加载失败</div>
        <div class="state-block__desc">请检查网络后重试</div>
        <el-button size="small" @click="loadAuditDetail(auditRowId)">重试</el-button>
      </div>
      <template v-else>
        <div class="audit-head">
          <el-tag type="warning">待审核</el-tag>
          <span class="audit-head__order-no mono">{{ auditOrder.orderNo }}</span>
          <el-button link :icon="CopyDocument" @click="copyText(auditOrder.orderNo)">
            复制
          </el-button>
        </div>

        <div class="audit-group">
          <p class="audit-group__label">订单</p>
          <el-descriptions :column="2" border size="small">
            <el-descriptions-item label="订单号">{{ auditOrder.orderNo }}</el-descriptions-item>
            <el-descriptions-item label="提交时间">
              {{ formatDate(auditOrder.submitTime, true) }}
            </el-descriptions-item>
            <el-descriptions-item label="销售顾问">
              {{ auditOrder.salesName || '-' }}
            </el-descriptions-item>
          </el-descriptions>
        </div>

        <div class="audit-group">
          <p class="audit-group__label">客户</p>
          <el-descriptions :column="2" border size="small">
            <el-descriptions-item label="客户姓名">
              {{ auditOrder.customerName }}
            </el-descriptions-item>
            <el-descriptions-item label="手机号">
              <span class="mono">{{ auditOrder.customerPhone }}</span>
            </el-descriptions-item>
          </el-descriptions>
        </div>

        <div class="audit-group">
          <p class="audit-group__label">车辆</p>
          <el-descriptions :column="2" border size="small">
            <el-descriptions-item label="品牌车型">
              {{ auditOrder.brandName }} {{ auditOrder.modelName }}
            </el-descriptions-item>
            <el-descriptions-item label="颜色">{{ auditOrder.color || '-' }}</el-descriptions-item>
            <el-descriptions-item label="VIN" :span="2">
              <span class="mono">{{ auditOrder.vinCode }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="当前车辆状态" :span="2">
              {{ vehicleStatusText }}
            </el-descriptions-item>
          </el-descriptions>
        </div>

        <div class="audit-group">
          <p class="audit-group__label">金额</p>
          <el-descriptions :column="2" border size="small">
            <el-descriptions-item label="成交价">
              <span class="audit-amount">¥{{ formatMoney(auditOrder.dealPrice) }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="定金">
              <span class="audit-amount">¥{{ formatMoney(auditOrder.depositAmount) }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="优惠">
              <span class="audit-amount">¥{{ formatMoney(auditOrder.discountAmount) }}</span>
            </el-descriptions-item>
          </el-descriptions>
        </div>

        <div v-if="auditOrder.remark" class="audit-group">
          <p class="audit-group__label">备注</p>
          <div class="audit-remark">{{ auditOrder.remark }}</div>
        </div>

        <el-divider />

        <div class="audit-decision">
          <p class="audit-group__label">审核结论</p>
          <el-radio-group v-model="auditForm.pass">
            <el-radio-button :value="true">通过</el-radio-button>
            <el-radio-button :value="false" :class="{ 'audit-decision--reject': !auditForm.pass }">
              驳回
            </el-radio-button>
          </el-radio-group>
        </div>
        <el-alert
          class="audit-consequence"
          :type="auditForm.pass ? 'info' : 'warning'"
          :closable="false"
          show-icon
          :title="auditConsequence"
        />

        <el-form ref="auditFormRef" :model="auditForm" :rules="auditRules" class="audit-form">
          <el-form-item
            :label="auditForm.pass ? '审核意见' : '驳回原因'"
            prop="reason"
            label-width="88px"
          >
            <el-input
              v-model="auditForm.reason"
              type="textarea"
              :rows="3"
              maxlength="200"
              show-word-limit
              :placeholder="
                auditForm.pass ? '可填写审核意见（选填）' : '请填写驳回原因，将通知销售顾问'
              "
            />
          </el-form-item>
        </el-form>
      </template>
      <template #footer>
        <el-button @click="auditVisible = false">取消</el-button>
        <el-button
          v-if="auditOrder && !auditLoading && !auditError"
          :type="auditForm.pass ? 'primary' : 'danger'"
          :loading="auditSubmitting"
          @click="submitAudit"
        >
          {{ auditForm.pass ? '确认通过' : '确认驳回' }}
        </el-button>
      </template>
    </el-dialog>

    <!-- 交车弹窗 -->
    <el-dialog v-model="deliveryVisible" title="交车登记" width="360px">
      <el-form label-width="90px">
        <el-form-item label="交车日期">
          <el-date-picker
            v-model="deliveryDate"
            type="date"
            value-format="YYYY-MM-DD"
            style="width: 100%"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="deliveryVisible = false">取消</el-button>
        <el-button type="primary" @click="doDelivery">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
/**
 * 销售订单页（需求 5.5，FR-5.x）：/order/list、/order/audit、/order/:id 共用本组件。
 *
 * - 列表视图（/order/list）：全量订单 + 状态命令操作（提交/审核/收款/取消/交车）；
 * - 审核视图（/order/audit，meta.auditView）：默认 status=2、页头待审核数量、
 *   行操作只保留「审核 + 详情」，不提供撤回/取消/删除；
 * - 路由共用组件不会重新挂载，视图切换必须 watch route.meta.auditView 重置查询条件。
 *
 * 红线（CLAUDE.md 2.3 / 三章）：前端不得 PATCH 订单状态，一律走状态命令接口；
 * 删除仅草稿/已驳回且 SALES 本人；金额展示只走 formatMoney，禁止 parseFloat 累加；
 * 前端隐藏按钮不是权限，最终由后端角色/数据归属校验。
 */
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { ArrowDown, CopyDocument, Plus, Refresh, Search } from '@element-plus/icons-vue'
import { usePagination } from '@/composables/usePagination'
import { useDict } from '@/composables/useDict'
import { useUserStore } from '@/store/user'
import { confirmDanger, confirmRun, notify } from '@/utils/ui'
import { formatMoney, formatDate, pickQuery } from '@/utils'
import { DICT_CODE, ROLE } from '@/utils/constants'
import {
  pageOrders,
  getOrder,
  listOrderLogs,
  createOrder,
  updateOrder,
  deleteOrder,
  submitOrder,
  auditOrder as auditOrderApi,
  withdrawOrder,
  paymentConfirmOrder,
  cancelOrder,
  deliveryOrder
} from '@/api/order'
import { pageCustomers } from '@/api/customer'
import { pageVehicles } from '@/api/vehicle'
import { pageEmployees } from '@/api/employee'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const isAdmin = computed(() => userStore.isAdmin)
const isSales = computed(() => userStore.isSales)
const isFinance = computed(() => userStore.isFinance)
const userId = computed(() => userStore.userId)

/** 审核视图（路由 meta.auditView） */
const isAuditView = computed(() => route.meta.auditView === true)

const { options: statusOptions } = useDict(DICT_CODE.ORDER_STATUS)

/** 订单状态编码（dic OrderStatus） */
const ST = { DRAFT: 1, PENDING: 2, AUDITED: 3, COMPLETED: 4, REJECTED: 5, CANCELED: 6 }

/** 审核视图可切换的状态：默认待审核，另可回看已驳回 */
const auditStatusOptions = computed(() => {
  const wanted = [ST.PENDING, ST.REJECTED]
  const fromDict = statusOptions.value
    .map(opt => ({ label: opt.label, value: Number(opt.value) }))
    .filter(opt => wanted.includes(opt.value))
  return fromDict.length
    ? fromDict
    : [
        { label: '待审核', value: ST.PENDING },
        { label: '已驳回', value: ST.REJECTED }
      ]
})

const dateRange = ref([])
const { tableData, loading, error, loaded, query, pagination, load } = usePagination(pageOrders, {
  keyword: '',
  status: isAuditView.value ? ST.PENDING : '',
  salesId: ''
})

/** 创建时间区间 → 接口 startTime/endTime（yyyy-MM-dd） */
function buildDateParams() {
  const extra = {}
  if (Array.isArray(dateRange.value) && dateRange.value.length === 2) {
    extra.startTime = dateRange.value[0]
    extra.endTime = dateRange.value[1]
  }
  return extra
}

function doSearch() {
  pagination.pageNum = 1
  if (isAuditView.value) loadAuditCount()
  return load(buildDateParams())
}

function doReset() {
  dateRange.value = []
  Object.keys(query).forEach(key => {
    query[key] = ''
  })
  query.status = isAuditView.value ? ST.PENDING : ''
  pagination.pageNum = 1
  if (isAuditView.value) loadAuditCount()
  return load()
}

/** 分页切换需带上日期条件，否则翻页会丢筛选 */
function doPageChange(pageNum) {
  pagination.pageNum = pageNum
  return load(buildDateParams())
}

function doSizeChange(size) {
  pagination.pageSize = size
  pagination.pageNum = 1
  return load(buildDateParams())
}

function statusTagType(status) {
  return (
    { 1: 'info', 2: 'warning', 3: 'primary', 4: 'success', 5: 'danger', 6: 'info' }[status] ||
    'info'
  )
}

function isOwner(row) {
  return String(row.salesId) === userId.value
}

// ---------------- 审核页头（待审核数量） ----------------
const auditPendingTotal = ref(0)
const auditCountLoading = ref(isAuditView.value)
const auditCountError = ref(false)

const AUDIT_HERO_TEXT = '仅展示待审核订单；通过后车辆保持占用，驳回后释放车辆并退回销售顾问。'

const auditHeroDesc = computed(() => {
  if (query.status === ST.REJECTED) {
    return '正在回看已驳回订单，仅可查看详情；切换回「待审核」可继续审核。'
  }
  const isZero = !auditCountLoading.value && !auditCountError.value && auditPendingTotal.value === 0
  return isZero ? `${AUDIT_HERO_TEXT}当前没有待审核订单。` : AUDIT_HERO_TEXT
})

async function loadAuditCount() {
  auditCountLoading.value = true
  auditCountError.value = false
  try {
    // 待审核数量独立于列表筛选，避免切换状态/关键字后页头数字失真
    const res = await pageOrders({ status: ST.PENDING, pageNum: 1, pageSize: 1 })
    auditPendingTotal.value = Number(res?.data?.total ?? 0)
  } catch {
    auditCountError.value = true
  } finally {
    auditCountLoading.value = false
  }
}

function goOrderList() {
  router.push('/order/list')
}

// ---------------- 列表筛选与空态 ----------------
const showSalesColumn = computed(() => isAdmin.value || isFinance.value)
/** 审核视图固定展示待审核时状态列无信息量；回看已驳回时恢复 */
const showStatusColumn = computed(() => !isAuditView.value || query.status !== ST.PENDING)

const hasFilter = computed(() => {
  if (query.keyword) return true
  if (Array.isArray(dateRange.value) && dateRange.value.length === 2) return true
  if (isAuditView.value) return Boolean(query.salesId) || query.status !== ST.PENDING
  return Boolean(query.status)
})

const emptyTitle = computed(() => {
  if (isAuditView.value) {
    return query.status === ST.REJECTED ? '暂无已驳回订单' : '暂无待审核订单'
  }
  if (hasFilter.value) return '没有找到符合条件的订单'
  return isSales.value ? '还没有订单' : '暂无订单'
})

const emptyDesc = computed(() => {
  if (isAuditView.value) {
    return query.status === ST.REJECTED
      ? '被驳回的订单会出现在这里'
      : '销售提交审核后，订单会出现在这里'
  }
  if (hasFilter.value) return '试试调整关键字或筛选条件'
  return isSales.value ? '选择客户与在库车辆即可开单' : '订单提交后会出现在这里'
})

// ---------------- 操作生成（列表与详情共用） ----------------
/**
 * 订单状态操作生成器（界面规格 §5.3）：列表与详情抽屉共用，避免文案/权限漂移。
 * @param {object} row 订单（SalesOrderVO 或列表行）
 * @param {boolean} auditOnly 审核视图：只保留「审核」，不给撤回/取消/删除
 * @returns {{primary: object|null, more: Array<object>}}
 */
function buildOrderActions(row, auditOnly) {
  const ownerSales = isSales.value && isOwner(row)
  const cancelAction = {
    key: 'cancel',
    label: '取消订单',
    danger: true,
    handler: () => doCancel(row)
  }

  if (auditOnly) {
    const audit =
      row.status === ST.PENDING && isAdmin.value
        ? { key: 'audit', label: '审核', type: 'primary', handler: () => openAudit(row) }
        : null
    return { primary: audit, more: [] }
  }

  if ((row.status === ST.DRAFT || row.status === ST.REJECTED) && ownerSales) {
    return {
      primary: { key: 'submit', label: '提交审核', type: 'primary', handler: () => doSubmit(row) },
      more: [
        { key: 'edit', label: '编辑', handler: () => openEdit(row) },
        { key: 'delete', label: '删除', danger: true, handler: () => doDelete(row) },
        cancelAction
      ]
    }
  }
  if (row.status === ST.PENDING && ownerSales) {
    return {
      primary: { key: 'withdraw', label: '撤回', type: 'warning', handler: () => doWithdraw(row) },
      more: [cancelAction]
    }
  }
  if (row.status === ST.PENDING && isAdmin.value) {
    return {
      primary: { key: 'audit', label: '审核', type: 'primary', handler: () => openAudit(row) },
      more: [cancelAction]
    }
  }
  if (row.status === ST.AUDITED && isFinance.value) {
    return {
      primary: {
        key: 'payment',
        label: '确认收款',
        type: 'success',
        handler: () => doPayment(row)
      },
      more: []
    }
  }
  if (row.status === ST.AUDITED && isAdmin.value) {
    return { primary: null, more: [cancelAction] }
  }
  if (row.status === ST.COMPLETED && row.delivered !== 1 && (isAdmin.value || ownerSales)) {
    return {
      primary: {
        key: 'delivery',
        label: '交车登记',
        type: 'success',
        handler: () => openDelivery(row)
      },
      more: []
    }
  }
  return { primary: null, more: [] }
}

function actionsOf(row) {
  return buildOrderActions(row, isAuditView.value)
}

function runMore(row, key) {
  const act = buildOrderActions(row, isAuditView.value).more.find(item => item.key === key)
  if (act) act.handler()
}

/** 低饱和 success/warning 小字对比度不足，改用文字安全色（规格 §1.2） */
function actionClass(act) {
  if (act.type === 'success') return 'order-link--success'
  if (act.type === 'warning') return 'order-link--warning'
  return ''
}

// ---------------- 详情与步骤条 ----------------
const detailVisible = ref(false)
const detail = ref(null)
const detailId = ref(null)
const detailLoading = ref(false)
const detailError = ref(false)
const logs = ref([])
const logsError = ref(false)

async function loadDetail(id) {
  detailLoading.value = true
  detailError.value = false
  logsError.value = false
  const [detailRes, logRes] = await Promise.allSettled([getOrder(id), listOrderLogs(id)])
  if (detailRes.status === 'fulfilled') {
    detail.value = detailRes.value.data
  } else {
    detailError.value = true
  }
  if (logRes.status === 'fulfilled') {
    logs.value = logRes.value.data || []
  } else {
    logsError.value = true
  }
  detailLoading.value = false
}

async function openDetail(row) {
  detailVisible.value = true
  detail.value = null
  logs.value = []
  detailId.value = row.id
  await loadDetail(row.id)
}

async function refreshDetail() {
  if (!detail.value) return
  await loadDetail(detail.value.id)
}

async function reloadLogs() {
  if (!detail.value) return
  logsError.value = false
  try {
    const res = await listOrderLogs(detail.value.id)
    logs.value = res?.data || []
  } catch {
    logsError.value = true
  }
}

function onDetailClosed() {
  detail.value = null
  logs.value = []
  detailError.value = false
  logsError.value = false
}

/**
 * 状态步骤条：草稿→待审核→已审核→已完成。
 * 已驳回(5)/已取消(6) 是分支不是阶段，不能用数值大小当进度。
 */
const stepInfo = computed(() => {
  const d = detail.value
  if (!d) return null
  return {
    active: { 1: 0, 2: 1, 3: 2, 4: 4, 5: 1, 6: 4 }[d.status] ?? 0,
    processStatus: d.status === ST.REJECTED ? 'error' : 'process',
    finishStatus: d.status === ST.CANCELED ? 'error' : 'success',
    draftDesc: formatDate(d.createTime, true),
    pendingDesc: d.status === ST.REJECTED ? '已驳回' : formatDate(d.submitTime, true),
    auditDesc: formatDate(d.auditTime, true),
    lastTitle: d.status === ST.CANCELED ? '已取消' : '已完成',
    lastDesc: formatDate(d.status === ST.CANCELED ? d.cancelTime : d.completeTime, true)
  }
})

const cancelAlertText = computed(() => {
  const d = detail.value
  const before = logs.value.find(log => log.afterStatus === ST.CANCELED)?.beforeStatusName
  const reason = d?.cancelReason || '未填写原因'
  return `订单已取消：${reason}${before ? `（取消前状态：${before}）` : ''}`
})

const detailActions = computed(() => {
  if (!detail.value) return []
  const { primary, more } = buildOrderActions(detail.value, isAuditView.value)
  return [...(primary ? [primary] : []), ...more]
})

// ---------------- 状态命令 ----------------
async function doSubmit(row) {
  const done = await confirmRun(`确认提交订单 ${row.orderNo} 审核？提交后将占用车辆。`, () =>
    submitOrder(row.id)
  )
  if (!done) return
  notify.success('已提交审核')
  await doSearch()
  if (detailVisible.value) await refreshDetail()
}

async function doWithdraw(row) {
  const done = await confirmRun('确认撤回该订单？撤回后车辆将释放为在库。', () =>
    withdrawOrder(row.id)
  )
  if (!done) return
  notify.success('已撤回')
  await doSearch()
  if (detailVisible.value) await refreshDetail()
}

async function doPayment(row) {
  const done = await confirmRun('确认收款？确认后订单完成、车辆置为已售。', () =>
    paymentConfirmOrder(row.id)
  )
  if (!done) return
  notify.success('收款确认完成')
  await doSearch()
  if (detailVisible.value) await refreshDetail()
}

async function doCancel(row) {
  // 取消原因在确认阶段取：只有「用户取消输入」才中断，接口失败照常上抛
  let reason
  try {
    const { value } = await ElMessageBox.prompt('请输入取消原因', '取消订单', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      inputPlaceholder: '取消原因（选填）'
    })
    reason = value || ''
  } catch {
    return // 用户取消/关闭输入框
  }
  await cancelOrder(row.id, reason)
  notify.success('订单已取消')
  await doSearch()
  if (detailVisible.value) await refreshDetail()
}

const deliveryVisible = ref(false)
const deliveryDate = ref('')
let deliveryTarget = null
function openDelivery(row) {
  deliveryTarget = row
  deliveryDate.value = ''
  deliveryVisible.value = true
}
async function doDelivery() {
  if (!deliveryDate.value) {
    notify.warning('请选择交车日期')
    return
  }
  await deliveryOrder(deliveryTarget.id, deliveryDate.value)
  notify.success('交车登记完成')
  deliveryVisible.value = false
  await doSearch()
  if (detailVisible.value) await refreshDetail()
}

// ---------------- 审核弹窗 ----------------
const auditVisible = ref(false)
const auditLoading = ref(false)
const auditError = ref(false)
const auditSubmitting = ref(false)
const auditOrder = ref(null)
const auditRowId = ref(null)
const auditFormRef = ref(null)
const auditForm = reactive({ pass: true, reason: '' })

const auditConsequence = computed(() =>
  auditForm.pass
    ? '通过后订单进入「已审核」，车辆保持占用（已预定），需财务确认收款后才算完成；审核后不可编辑、删除或撤回。'
    : '驳回后订单退回「已驳回」，车辆释放为「在库」，销售顾问可修改后重新提交。'
)

/**
 * 当前车辆状态：SalesOrderVO 没有车辆状态字段（本批不加接口），
 * 按订单状态与占车规则推定，避免审核人误以为「通过 = 新占车」。
 */
const vehicleStatusText = computed(() => {
  const status = auditOrder.value?.status
  if (status === ST.PENDING || status === ST.AUDITED) return '已预定（本单占用中）'
  if (status === ST.COMPLETED) return '已售'
  return '在库（本单未占用）'
})

/** 驳回原因必填（trim 后非空）；通过时选填 */
const auditRules = computed(() => ({
  reason: auditForm.pass
    ? []
    : [
        {
          trigger: 'blur',
          validator: (_rule, value, callback) => {
            if (value && value.trim()) {
              callback()
            } else {
              callback(new Error('请填写驳回原因'))
            }
          }
        }
      ]
}))

// 切换结论后清掉上一次的校验提示，避免「驳回」的必填错误残留在「通过」
watch(
  () => auditForm.pass,
  () => auditFormRef.value?.clearValidate('reason')
)

async function openAudit(row) {
  auditVisible.value = true
  auditOrder.value = null
  auditError.value = false
  auditRowId.value = row.id
  auditForm.pass = true
  auditForm.reason = ''
  auditFormRef.value?.clearValidate()
  await loadAuditDetail(row.id)
}

async function loadAuditDetail(id) {
  auditLoading.value = true
  auditError.value = false
  try {
    const res = await getOrder(id)
    auditOrder.value = res?.data || null
  } catch {
    auditError.value = true
  } finally {
    auditLoading.value = false
  }
}

async function submitAudit() {
  if (auditSubmitting.value || !auditOrder.value) return
  const valid = await auditFormRef.value?.validate().catch(() => false)
  if (!valid) return

  const pass = auditForm.pass
  const target = auditOrder.value
  try {
    if (pass) {
      await confirmDanger(
        `订单 ${target.orderNo} 通过后将进入「已审核」，车辆 ${target.vinCode} 继续锁定（已预定），需财务确认收款后才算完成；审核后不可编辑、删除或撤回。`,
        { title: '确认审核通过？', confirmText: '确认通过' }
      )
    } else {
      await confirmDanger(
        `驳回后订单退回「已驳回」，车辆 ${target.vinCode} 将释放为「在库」，销售顾问可修改后重新提交。请确认驳回原因已填写。`,
        { title: '确认驳回订单？', type: 'error', confirmText: '确认驳回' }
      )
    }
  } catch {
    return // 用户取消二次确认
  }

  auditSubmitting.value = true
  try {
    // 契约 body 为 OrderAuditForm：{ pass, reason }，不可拆成位置参数，否则请求体变成布尔值
    await auditOrderApi(target.id, { pass, reason: auditForm.reason.trim() })
    notify.success(pass ? '审核通过，订单已进入已审核' : '已驳回，车辆已释放')
    auditVisible.value = false
    await doSearch()
    if (detailVisible.value) await refreshDetail()
  } catch {
    // 失败保持弹窗与已填内容（错误提示由 axios 拦截器统一弹出）；
    // 并发下状态可能已变化（如 4003），刷新列表让审核人看到真实状态
    await doSearch()
  } finally {
    auditSubmitting.value = false
  }
}

async function copyText(text) {
  try {
    await navigator.clipboard.writeText(text)
    notify.success('订单号已复制')
  } catch {
    notify.warning('复制失败，请手动选择订单号')
  }
}

// ---------------- 新建/编辑/删除 ----------------
const formVisible = ref(false)
const saving = ref(false)
const editingId = ref(null)
const formRef = ref(null)
const customers = ref([])
const vehicles = ref([])
const form = reactive({
  customerId: null,
  vehicleId: null,
  dealPrice: '',
  depositAmount: '',
  discountAmount: '',
  remark: ''
})
const formRules = {
  customerId: [{ required: true, message: '请选择客户', trigger: 'change' }],
  vehicleId: [{ required: true, message: '请选择车辆', trigger: 'change' }],
  dealPrice: [{ required: true, message: '请输入成交价', trigger: 'blur' }]
}

/** 来源客户信息：仅用于新建订单弹窗的「来自客户」提示条 */
const prefillInfo = reactive({ fromCustomer: false, name: '', phone: '' })

function resetPrefillInfo() {
  prefillInfo.fromCustomer = false
  prefillInfo.name = ''
  prefillInfo.phone = ''
}

async function loadOptions() {
  const [cres, vres] = await Promise.all([
    pageCustomers({ pageNum: 1, pageSize: 200 }),
    pageVehicles({ status: 1, pageNum: 1, pageSize: 200 })
  ])
  customers.value = cres.data.records || []
  vehicles.value = vres.data.records || []
}

function openCreate() {
  editingId.value = null
  resetPrefillInfo()
  Object.assign(form, {
    customerId: null,
    vehicleId: null,
    dealPrice: '',
    depositAmount: '',
    discountAmount: '',
    remark: ''
  })
  formVisible.value = true
  // 返回下拉加载 Promise，便于深链预填时等选项就绪再选值
  return loadOptions()
}

function openEdit(row) {
  editingId.value = row.id
  resetPrefillInfo()
  Object.assign(form, {
    customerId: row.customerId,
    vehicleId: row.vehicleId,
    dealPrice: row.dealPrice ?? '',
    depositAmount: row.depositAmount ?? '',
    discountAmount: row.discountAmount ?? '',
    remark: row.remark || ''
  })
  formVisible.value = true
  loadOptions()
}

async function saveForm() {
  await formRef.value.validate()
  saving.value = true
  try {
    if (editingId.value) {
      await updateOrder(editingId.value, form)
    } else {
      await createOrder(form)
    }
    notify.success(editingId.value ? '订单已更新' : '订单创建成功')
    formVisible.value = false
    await doSearch()
  } finally {
    saving.value = false
  }
}

async function doDelete(row) {
  await confirmRun(
    `确认删除订单 ${row.orderNo}？`,
    async () => {
      await deleteOrder(row.id)
      notify.success('删除成功')
      // 详情抽屉里删除后不能继续刷新已删除订单
      if (detailVisible.value && String(detail.value?.id) === String(row.id)) {
        detailVisible.value = false
      }
      await doSearch()
    },
    { confirmText: '删除' }
  )
}

// ---------------- 审核视图销售顾问筛选 ----------------
const salesOptions = ref([])

async function loadSalesOptions() {
  const res = await pageEmployees({ role: ROLE.SALES, pageNum: 1, pageSize: 200 })
  salesOptions.value = res?.data?.records || []
}

// ---------------- 初始化与视图切换 ----------------
// 三个路由共用本组件，切换视图不会重新挂载：必须重置 query.status/pageNum 再 load
watch(
  () => route.meta.auditView,
  audit => {
    query.status = audit ? ST.PENDING : ''
    query.salesId = ''
    dateRange.value = []
    pagination.pageNum = 1
    load()
    if (audit) loadAuditCount()
  }
)

// 消息跳转 /order/:id → 自动打开详情；列表页进入时加载列表数据

/**
 * 首页卡片 / 客户详情「为客户开单」使用的 query 白名单，白名单外的参数一律忽略：
 * - `status`：订单状态默认筛选（如待审核卡片 `?status=2`）；
 * - `customerId`：来源客户，预填新建订单的客户；
 * - `action=create`：直接打开新建订单弹窗（首页快捷入口 / 客户详情）；
 * - `customerName` / `customerPhone`：来源客户信息，用于弹窗内「来自客户」提示条；
 * - `from=customer`：标记来源为客户详情，展示提示条。
 */
const ROUTE_QUERY_WHITELIST = [
  'status',
  'customerId',
  'action',
  'customerName',
  'customerPhone',
  'from'
]

/** 订单状态合法值（1 草稿 / 2 待审核 / 3 已审核 / 4 已完成 / 5 已驳回 / 6 已取消） */
const ORDER_STATUS = [1, 2, 3, 4, 5, 6]

/** 把白名单参数灌入查询条件（非法值按未传处理） */
function applyRouteQuery() {
  const params = pickQuery(route.query, ROUTE_QUERY_WHITELIST)
  if (params.status !== undefined) {
    const status = Number(params.status)
    // 状态下拉的取值类型为数字（见 auditStatusOptions），此处保持一致
    query.status = ORDER_STATUS.includes(status) ? status : ''
  }
  return params
}

/**
 * 客户预填：打开新建订单弹窗并选中来源客户（仅销售顾问可开单，其他角色忽略）。
 * 来源为客户详情时额外展示「来自客户」提示条。
 */
async function prefillFromCustomer(params) {
  if (!isSales.value) return
  await openCreate()
  let hit = null
  if (params.customerId !== undefined) {
    hit = customers.value.find(item => String(item.id) === String(params.customerId))
    if (hit) {
      form.customerId = hit.id
    } else {
      notify.warning('该客户不在当前可下单范围内')
    }
  }
  if (params.from === 'customer') {
    prefillInfo.fromCustomer = true
    prefillInfo.name = params.customerName || hit?.name || '该客户'
    prefillInfo.phone = params.customerPhone || hit?.phone || ''
  }
}

onMounted(async () => {
  const params = applyRouteQuery()
  await load()
  if (isAuditView.value) {
    loadAuditCount()
    loadSalesOptions()
  }
  if (route.params.id) {
    openDetail({ id: route.params.id })
  }
  if (params.action === 'create' || params.customerId !== undefined) {
    await prefillFromCustomer(params)
  }
})

// 同一页面内再次通过卡片 / 客户详情进入（仅 query 变化，组件不重建）时重新筛选
watch(
  () => route.query,
  async () => {
    const params = pickQuery(route.query, ROUTE_QUERY_WHITELIST)
    if (!Object.keys(params).length) return
    applyRouteQuery()
    await doSearch()
    if (params.action === 'create' || params.customerId !== undefined) {
      await prefillFromCustomer(params)
    }
  }
)
</script>

<style scoped lang="scss">
@use '@/assets/styles/variables.scss' as *;

.mono {
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-variant-numeric: tabular-nums;
}

/* 表格内金额、副信息 */
.cell-sub {
  font-size: 12px;
  color: $ink-2;
}

.cell-link {
  padding: 0;
  font-size: 13px;
}

/* 来自客户的提示条：与下方表单项留出间距 */
.from-customer {
  margin-bottom: 12px;
}

/* 工具栏计数（ADMIN/FINANCE 不出现空工具栏） */
.table-toolbar__count {
  font-size: 13px;
  color: $ink-2;

  b {
    font-size: 15px;
    color: $ink;
    font-variant-numeric: tabular-nums;
  }
}

/* 行内错误提示：刷新失败 / 日志失败 */
.inline-error {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 16px;
  font-size: 12px;
  color: $warning-text;
  background-color: #f8f3e8;
  border-bottom: 1px solid $line-soft;

  &--plain {
    border-bottom: none;
    background-color: transparent;
    padding: 8px 0;
  }
}

/* 审核视图页头 */
.audit-hero {
  display: flex;
  flex-wrap: wrap;
  gap: 16px;
  align-items: center;
  justify-content: space-between;
  padding: 18px 20px;
  margin-bottom: 14px;
  background-color: $card;
  border: 1px solid $line;
  border-left: 3px solid $gold-deep;
  border-radius: $radius;
  box-shadow: $shadow;

  &__title {
    margin: 0;
    font-size: 16px;
    font-weight: 600;
    color: $ink;
  }

  &__desc {
    max-width: 520px;
    margin: 6px 0 0;
    font-size: 12px;
    line-height: 1.6;
    color: $ink-2;
  }

  &__aside {
    display: flex;
    flex-wrap: wrap;
    gap: 20px;
    align-items: center;
  }

  &__count {
    display: flex;
    gap: 4px;
    align-items: baseline;
  }

  &__count-label {
    font-size: 13px;
    color: $ink-2;
  }

  &__count-num {
    font-size: 28px;
    font-weight: 700;
    line-height: 1;
    color: $gold-deep;
    font-variant-numeric: tabular-nums;
  }

  &__count-unit {
    font-size: 12px;
    color: $muted;
  }

  &__count-error {
    font-size: 13px;
    color: $warning-text;
  }

  &__count-skeleton {
    width: 60px;
  }

  &__actions {
    display: flex;
    gap: 4px;
    align-items: center;
  }
}

/* 空态 / 错误态：复用全局 .state-block（assets/styles/index.scss） */

.empty-block {
  padding: 12px 0;

  &__desc {
    font-size: 12px;
    color: $ink-2;
  }

  &__actions {
    display: flex;
    gap: 8px;
    justify-content: center;
    margin-top: 8px;
  }
}

/* 行内 link 按钮：success/warning 覆盖为文字安全色 */
.el-button.is-link.order-link--success {
  color: $success-text;
}

.el-button.is-link.order-link--warning {
  color: $warning-text;
}

/* 详情抽屉 */
.order-steps {
  margin-bottom: 16px;
}

:deep(.order-steps .el-step__title) {
  font-size: 13px;
  color: $ink;
}

:deep(.order-steps .el-step__description) {
  font-size: 12px;
  color: $ink-2;
}

.step-alert {
  margin-bottom: 14px;
}

.detail-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin: 16px 0;
}

.logs-empty {
  padding: 8px 0;
}

/* 审核弹窗 */
.audit-head {
  display: flex;
  gap: 8px;
  align-items: center;
  margin-bottom: 12px;

  &__order-no {
    font-size: 14px;
    font-weight: 600;
    color: $ink;
  }
}

.audit-group {
  margin-bottom: 12px;

  &__label {
    margin: 0 0 6px;
    font-size: 12px;
    font-weight: 600;
    color: $ink-2;
  }
}

.audit-amount {
  display: block;
  font-variant-numeric: tabular-nums;
  text-align: right;
}

.audit-remark {
  display: -webkit-box;
  overflow: hidden;
  font-size: 12px;
  line-height: 1.6;
  color: $ink-2;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.audit-decision {
  margin-bottom: 10px;
}

/* 驳回选中：danger 底 + 白字（通过保持黑金主色） */
.audit-decision--reject {
  :deep(.el-radio-button__inner) {
    color: #fff;
    background-color: var(--el-color-danger);
    border-color: var(--el-color-danger);
    box-shadow: -1px 0 0 0 var(--el-color-danger);
  }
}

.audit-consequence {
  margin-bottom: 14px;
}

.audit-form {
  :deep(.el-form-item) {
    margin-bottom: 0;
  }
}
</style>
