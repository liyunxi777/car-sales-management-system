<template>
  <div class="error-page">
    <el-result icon="warning" title="403" sub-title="无权限访问该页面，请联系系统管理员">
      <template #extra>
        <el-button type="primary" @click="goHome">返回首页</el-button>
      </template>
    </el-result>
  </div>
</template>

<script setup>
/** 403 页面：角色或数据归属越权时由路由守卫跳入（需求 3.3） */
import { useRouter } from 'vue-router'

const router = useRouter()

function goHome() {
  router.push('/dashboard')
}
</script>

<style scoped lang="scss">
.error-page {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 100vh;
  background-color: #f5f7fa;
}
</style>
