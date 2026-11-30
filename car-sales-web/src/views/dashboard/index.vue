<template>
  <div class="page-container dashboard">
    <!-- 欢迎区 -->
    <el-card shadow="never" class="dashboard__welcome">
      <div class="dashboard__hello">
        <div>
          <div class="dashboard__title">欢迎回来，{{ userStore.userName || '同事' }}</div>
          <div class="dashboard__sub text-muted">
            {{ roleLabel }} · 账号 {{ userStore.userInfo?.account || '-' }}
          </div>
        </div>
        <el-tag type="primary" size="large">{{ roleLabel }}</el-tag>
      </div>
    </el-card>

    <!-- 功能快捷入口 -->
    <div class="dashboard__section-title">常用功能</div>
    <div class="dashboard__grid">
      <el-card
        v-for="item in visibleEntries"
        :key="item.title"
        shadow="hover"
        class="dashboard__entry"
        @click="go(item.to)"
      >
        <div class="dashboard__entry-body">
          <el-icon class="dashboard__entry-icon"><component :is="item.icon" /></el-icon>
          <div>
            <div class="dashboard__entry-title">{{ item.title }}</div>
            <div class="dashboard__entry-desc text-muted">{{ item.desc }}</div>
          </div>
        </div>
      </el-card>
    </div>

    <!-- 进度说明 -->
    <el-card shadow="never" class="dashboard__note">
      <template #header>
        <span class="dashboard__note-title">系统进度说明</span>
      </template>
      <ul class="dashboard__note-list">
        <li><el-tag type="success" size="small">已上线</el-tag> 登录认证、个人中心 / 修改密码</li>
        <li>
          <el-tag type="success" size="small">已上线</el-tag> 员工管理（新增 / 编辑 / 停用 / 调岗 /
          重置密码）
        </li>
        <li><el-tag type="success" size="small">已上线</el-tag> 品牌车型（增删改查、启停用）</li>
        <li>
          <el-tag type="info" size="small">开发中</el-tag>
          车辆档案、库存、客户、订单合同、回访、统计、消息中心
        </li>
      </ul>
    </el-card>
  </div>
</template>

<script setup>
/**
 * 首页（登录后落点）。
 *
 * 仅做欢迎与快捷入口，不请求业务接口，避免后端模块尚未就绪时报错。
 * 入口卡片按当前角色过滤（userStore.hasRole），未实现模块不放入入口。
 */
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { Lock, User, UserFilled, Van } from '@element-plus/icons-vue'
import { useUserStore } from '@/store/user'
import { ROLE, ROLE_NAME } from '@/utils/constants'

const router = useRouter()
const userStore = useUserStore()

const roleLabel = computed(() => ROLE_NAME[userStore.role] || userStore.role || '-')

const entries = [
  {
    title: '员工管理',
    desc: '员工账号、角色、停启用、重置密码',
    icon: UserFilled,
    to: '/system/employee',
    roles: [ROLE.ADMIN]
  },
  {
    title: '品牌车型',
    desc: '品牌与车型增删改查、启停用',
    icon: Van,
    to: '/system/basic',
    roles: []
  },
  {
    title: '修改密码',
    desc: '修改本人登录密码',
    icon: Lock,
    to: { path: '/profile', query: { tab: 'password' } },
    roles: []
  },
  { title: '个人中心', desc: '查看个人信息', icon: User, to: '/profile', roles: [] }
]

const visibleEntries = computed(() => entries.filter(item => userStore.hasRole(item.roles)))

function go(to) {
  router.push(to)
}
</script>

<style scoped lang="scss">
@use '@/assets/styles/variables.scss' as *;

.dashboard {
  &__welcome {
    margin-bottom: 20px;
  }

  &__hello {
    display: flex;
    align-items: center;
    justify-content: space-between;
  }

  &__title {
    font-size: 20px;
    font-weight: 600;
    color: #303133;
  }

  &__sub {
    margin-top: 6px;
    font-size: 13px;
  }

  &__section-title {
    margin: 8px 0 12px;
    font-size: 15px;
    font-weight: 600;
    color: #303133;
  }

  &__grid {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(240px, 1fr));
    gap: 16px;
  }

  &__entry {
    cursor: pointer;
  }

  &__entry-body {
    display: flex;
    gap: 12px;
    align-items: center;
  }

  &__entry-icon {
    flex-shrink: 0;
    font-size: 26px;
    color: $color-primary;
  }

  &__entry-title {
    font-size: 15px;
    font-weight: 600;
    color: #303133;
  }

  &__entry-desc {
    margin-top: 4px;
    font-size: 12px;
  }

  &__note {
    margin-top: 20px;
  }

  &__note-title {
    font-weight: 600;
  }

  &__note-list {
    margin: 0;
    padding-left: 0;
    list-style: none;

    li {
      display: flex;
      gap: 10px;
      align-items: center;
      padding: 8px 0;
      font-size: 13px;
      color: #606266;
      border-bottom: 1px dashed #ebeef5;

      &:last-child {
        border-bottom: none;
      }
    }
  }
}
</style>
