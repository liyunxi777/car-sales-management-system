<template>
  <div class="page-container">
    <el-tabs v-model="activeTab" class="basic-tabs">
      <el-tab-pane label="品牌管理" name="brand">
        <BrandPanel />
      </el-tab-pane>
      <el-tab-pane label="车型管理" name="model">
        <VehicleModelPanel :active="activeTab === 'model'" />
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup>
/**
 * 品牌车型分类管理页（需求 5.9，FR-9.4 ~ FR-9.7）。
 *
 * 契约：docs/api/04-品牌车型分类-接口契约.md
 * 权限：路由 meta.roles 为空，四角色均可进入；写操作按钮按 ADMIN 隐藏（v-permission）。
 *
 * 两个 Tab 拆成独立子组件，避免单文件同时堆叠两套搜索区/表格/弹窗导致难以维护。
 */
import { ref } from 'vue'
import BrandPanel from './components/BrandPanel.vue'
import VehicleModelPanel from './components/VehicleModelPanel.vue'

const activeTab = ref('brand')
</script>

<style scoped lang="scss">
.basic-tabs {
  // 让 el-tab-pane 内容区不额外撑出内边距，与列表页版式对齐
  :deep(.el-tabs__content) {
    overflow: visible;
  }
}
</style>
