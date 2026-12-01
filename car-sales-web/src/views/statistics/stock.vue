<template>
  <div class="page-container">
    <!-- 汇总卡片 -->
    <div class="stat-cards">
      <div class="stat-card">
        <div class="stat-card__label">在库车辆总数</div>
        <div class="stat-card__value">{{ data.totalStock ?? 0 }}</div>
      </div>
      <div class="stat-card">
        <div class="stat-card__label">库存总值（元）</div>
        <div class="stat-card__value">{{ data.totalStockValue ?? '0.00' }}</div>
      </div>
      <div class="stat-card">
        <div class="stat-card__label">预警车型数</div>
        <div class="stat-card__value">{{ data.alertCount ?? 0 }}</div>
      </div>
    </div>

    <!-- 各车型在库明细 -->
    <div class="table-card">
      <div class="chart-card__title">各车型在库明细</div>
      <el-table v-loading="loading" :data="data.byModel || []" border stripe>
        <el-table-column prop="name" label="车型" />
        <el-table-column prop="value" label="在库数" width="120" align="center" />
        <el-table-column prop="amount" label="库存值（元）" width="180" align="right" />
      </el-table>
    </div>
  </div>
</template>

<script setup>
/**
 * 库存统计页（需求 5.10，FR-10.5）。
 * 权限：ADMIN、STOCK（路由 meta 控制，后端 @RequireRole 兜底）。
 */
import { onMounted, reactive, ref } from 'vue'
import { getStockStatistics } from '@/api/statistics'

const loading = ref(false)
const data = reactive({})

async function loadData() {
  loading.value = true
  try {
    const res = await getStockStatistics()
    Object.keys(data).forEach(k => delete data[k])
    Object.assign(data, res?.data || {})
  } finally {
    loading.value = false
  }
}

onMounted(loadData)
</script>

<style scoped lang="scss">
.stat-cards {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 16px;
  margin-bottom: 16px;
}

.stat-card {
  padding: 20px;
  background-color: #fff;
  border-radius: 8px;

  &__label {
    font-size: 13px;
    color: #909399;
  }

  &__value {
    margin-top: 8px;
    font-size: 26px;
    font-weight: 700;
    color: #303133;
  }
}

.chart-card__title {
  margin-bottom: 12px;
  font-size: 14px;
  font-weight: 600;
  color: #303133;
}
</style>
