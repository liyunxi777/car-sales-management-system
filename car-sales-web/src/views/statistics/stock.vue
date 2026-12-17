<template>
  <div class="page-container">
    <!-- 汇总卡片（加载时同高骨架；失败且无数据时显示 —） -->
    <div class="stat-cards">
      <template v-if="loading && !loaded">
        <div v-for="n in 3" :key="n" class="stat-card">
          <el-skeleton animated>
            <template #template>
              <el-skeleton-item variant="text" style="width: 45%" />
              <el-skeleton-item variant="h1" style="width: 60%; height: 28px; margin-top: 12px" />
            </template>
          </el-skeleton>
        </div>
      </template>
      <template v-else>
        <div class="stat-card">
          <div class="stat-card__label">在库车辆总数</div>
          <div class="stat-card__value">{{ cardValue('totalStock', 0) }}</div>
        </div>
        <div class="stat-card">
          <div class="stat-card__label">库存总值（元）</div>
          <div class="stat-card__value">
            {{ formatMoney(cardValue('totalStockValue', '0.00')) }}
          </div>
        </div>
        <div class="stat-card">
          <div class="stat-card__label">预警车型数</div>
          <div class="stat-card__value">{{ cardValue('alertCount', 0) }}</div>
        </div>
      </template>
    </div>

    <!-- 各车型在库明细 -->
    <div class="table-card">
      <div class="table-card__head">
        <div class="chart-card__title">各车型在库明细</div>
      </div>
      <el-table v-loading="loading" :data="data.byModel || []" border stripe>
        <el-table-column prop="name" label="车型" />
        <el-table-column prop="value" label="在库数" width="120" align="center" />
        <el-table-column label="库存值（元）" width="180" align="right">
          <template #default="{ row }">
            <span class="text-money">{{ formatMoney(row.amount) }}</span>
          </template>
        </el-table-column>
        <template #empty>
          <ListState
            :error="error"
            :loaded="loaded"
            title="暂无库存统计数据"
            description="车辆入库后即可查看各车型在库明细"
            error-desc="库存统计加载失败，请检查网络后重试"
            @retry="loadData"
          />
        </template>
      </el-table>
    </div>
  </div>
</template>

<script setup>
/**
 * 库存统计页（需求 5.10，FR-10.5）。
 * 权限：ADMIN、STOCK（路由 meta 控制，后端 @RequireRole 兜底）。
 * 三态：首次加载骨架 / 失败重试 / 无数据空态。
 */
import { onActivated, onMounted, reactive, ref } from 'vue'
import { getStockStatistics } from '@/api/statistics'
import { formatMoney } from '@/utils'
import ListState from '@/components/ListState.vue'

const loading = ref(false)
const loaded = ref(false)
const error = ref(false)
const data = reactive({})

function cardValue(key, fallback) {
  if (error.value && !loaded.value) return '—'
  return data[key] ?? fallback
}

async function loadData() {
  loading.value = true
  error.value = false
  try {
    const res = await getStockStatistics()
    Object.keys(data).forEach(k => delete data[k])
    Object.assign(data, res?.data || {})
    loaded.value = true
  } catch {
    error.value = true
  } finally {
    loading.value = false
  }
}

let activated = false

onMounted(loadData)

onActivated(() => {
  if (!activated) {
    activated = true
    return
  }
  loadData()
})
</script>

<style scoped lang="scss">
@use '@/assets/styles/variables.scss' as *;

.stat-cards {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 16px;
  margin-bottom: 16px;
}

.stat-card {
  padding: 18px 20px;
  background-color: $card;
  border: 1px solid $line;
  border-radius: $radius;
  box-shadow: $shadow;

  &__label {
    font-size: 13px;
    color: $ink-2;
  }

  &__value {
    margin-top: 8px;
    font-size: 26px;
    font-weight: 700;
    color: $ink;
    font-variant-numeric: tabular-nums;
  }
}

.table-card {
  &__head {
    padding: 16px 16px 0;
  }
}

.chart-card__title {
  margin-bottom: 12px;
  font-size: 14px;
  font-weight: 600;
  color: $ink;
}
</style>
