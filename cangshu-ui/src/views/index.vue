<template>
  <div class="app-container dashboard">
    <el-card class="welcome-card" shadow="never">
      <div class="welcome">
        <img class="welcome-avatar" :src="avatar" alt="avatar" />
        <div class="welcome-text">
          <div class="welcome-title">{{ greeting }}，{{ nickName || name }}，欢迎使用仓鼠 AI 管理系统</div>
          <div class="welcome-subtitle">基于 JDK 25 + Spring Boot 4 + MyBatis-Flex + Vue 3 + Element Plus 构建</div>
        </div>
      </div>
    </el-card>

    <el-row :gutter="16" class="stat-row">
      <el-col :span="6" v-for="item in stats" :key="item.label">
        <el-card shadow="hover" class="stat-card">
          <div class="stat-icon" :style="{ background: item.color }">
            <el-icon :size="22"><component :is="item.icon" /></el-icon>
          </div>
          <div class="stat-info">
            <div class="stat-label">{{ item.label }}</div>
            <div class="stat-value">{{ item.value }}</div>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16" class="stat-row">
      <el-col :span="12">
        <el-card shadow="never">
          <template #header>
            <div class="card-header">
              <span>快捷入口</span>
            </div>
          </template>
          <div class="shortcut">
            <el-button v-for="link in shortcuts" :key="link.path" @click="$router.push(link.path)">
              <el-icon class="shortcut-icon"><component :is="link.icon" /></el-icon>
              {{ link.label }}
            </el-button>
          </div>
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card shadow="never">
          <template #header>
            <div class="card-header">
              <span>我的信息</span>
            </div>
          </template>
          <el-descriptions :column="1" border>
            <el-descriptions-item label="账号">{{ name }}</el-descriptions-item>
            <el-descriptions-item label="昵称">{{ nickName }}</el-descriptions-item>
            <el-descriptions-item label="角色">
              <el-tag v-for="role in roles" :key="role" size="small" style="margin-right: 4px">{{ role }}</el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="权限数量">{{ permissions.length }}</el-descriptions-item>
          </el-descriptions>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useUserStore } from '@/store/modules/user'

const userStore = useUserStore()
const avatar = computed(() => userStore.avatar)
const name = computed(() => userStore.name)
const nickName = computed(() => userStore.nickName)
const roles = computed(() => userStore.roles)
const permissions = computed(() => userStore.permissions)

const greeting = computed(() => {
  const hour = new Date().getHours()
  if (hour < 6) return '凌晨好'
  if (hour < 9) return '早上好'
  if (hour < 12) return '上午好'
  if (hour < 14) return '中午好'
  if (hour < 18) return '下午好'
  return '晚上好'
})

const stats = computed(() => [
  { label: '角色数量', value: roles.value.length, icon: 'UserFilled', color: '#409eff' },
  { label: '权限数量', value: permissions.value.length, icon: 'Key', color: '#67c23a' },
  { label: '在线用户', value: '在线', icon: 'Position', color: '#e6a23c' },
  { label: '服务状态', value: '正常', icon: 'Monitor', color: '#f56c6c' }
])

const shortcuts = [
  { label: '用户管理', path: '/system/user', icon: 'User' },
  { label: '角色管理', path: '/system/role', icon: 'UserFilled' },
  { label: '菜单管理', path: '/system/menu', icon: 'Menu' },
  { label: '定时任务', path: '/monitor/job', icon: 'Clock' },
  { label: '代码生成', path: '/tool/gen', icon: 'DocumentCopy' },
  { label: '服务监控', path: '/monitor/server', icon: 'Cpu' }
]
</script>

<style lang="scss" scoped>
.dashboard {
  .welcome-card {
    margin-bottom: 16px;
  }

  .welcome {
    display: flex;
    align-items: center;
  }

  .welcome-avatar {
    width: 56px;
    height: 56px;
    border-radius: 50%;
    margin-right: 16px;
  }

  .welcome-title {
    font-size: 18px;
    font-weight: 600;
    color: #303133;
  }

  .welcome-subtitle {
    margin-top: 6px;
    font-size: 13px;
    color: #909399;
  }

  .stat-row {
    margin-bottom: 16px;
  }

  .stat-card :deep(.el-card__body) {
    display: flex;
    align-items: center;
  }

  .stat-icon {
    width: 44px;
    height: 44px;
    border-radius: 8px;
    color: #fff;
    display: flex;
    align-items: center;
    justify-content: center;
    margin-right: 12px;
  }

  .stat-label {
    font-size: 13px;
    color: #909399;
  }

  .stat-value {
    font-size: 18px;
    font-weight: 600;
    color: #303133;
    margin-top: 2px;
  }

  .shortcut {
    display: flex;
    flex-wrap: wrap;
    gap: 10px;

    .shortcut-icon {
      margin-right: 4px;
    }
  }
}
</style>