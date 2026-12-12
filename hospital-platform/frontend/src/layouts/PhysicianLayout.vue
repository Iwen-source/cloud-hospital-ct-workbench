<template>
  <el-container class="layout">
    <el-aside :width="isCollapse ? '64px' : '240px'" class="sidebar">
      <div class="logo">
        <div class="logo-icon">
          <el-icon :size="22"><FirstAidKit /></el-icon>
        </div>
        <span v-show="!isCollapse" class="logo-text">门诊医生</span>
      </div>
      <el-menu
        :default-active="route.path"
        :collapse="isCollapse"
        :collapse-transition="false"
        background-color="transparent"
        text-color="var(--text-sidebar)"
        active-text-color="var(--text-sidebar-active)"
        @select="handleMenuSelect"
      >
        <el-menu-item index="/physician/patient">
          <el-icon><User /></el-icon>
          <span>患者查看</span>
        </el-menu-item>
        
        <el-sub-menu index="诊疗">
          <template #title>
            <el-icon><Document /></el-icon>
            <span>医生诊疗</span>
          </template>
          <el-menu-item index="/physician/medical-record">病历首页</el-menu-item>
          <el-menu-item index="/physician/check-request">检查申请</el-menu-item>
          <el-menu-item index="/physician/inspection-request">检验申请</el-menu-item>
          <el-menu-item index="/physician/history">看诊记录</el-menu-item>
          <el-menu-item index="/physician/check-results">检查结果</el-menu-item>
          <el-menu-item index="/physician/inspection-results">检验结果</el-menu-item>
          <el-menu-item index="/physician/diagnosis">门诊确诊</el-menu-item>
          <el-menu-item index="/physician/prescription">开立处方</el-menu-item>
          <el-menu-item index="/physician/disposal-request">处置申请</el-menu-item>
        </el-sub-menu>
        
        <el-menu-item index="/physician/expense-query">
          <el-icon><Money /></el-icon>
          <span>费用查询</span>
        </el-menu-item>
        <el-menu-item index="/doctor/ct-workbench?from=/physician/check-results">
          <el-icon><Document /></el-icon>
          <span>CT 影像工作台</span>
        </el-menu-item>
      </el-menu>
      <div class="sidebar-footer" v-show="!isCollapse">
        <div class="user-badge">
          <el-avatar :size="28" icon="UserFilled" />
          <span class="user-badge-name">{{ userStore.userName || '医生' }}</span>
        </div>
      </div>
    </el-aside>

    <el-container>
      <el-header class="header">
        <div class="header-left">
          <el-icon class="collapse-btn" @click="isCollapse = !isCollapse">
            <Fold v-if="!isCollapse" />
            <Expand v-else />
          </el-icon>
          <span class="header-title">{{ route.meta.title || '门诊医生' }}</span>
        </div>
        <div class="header-right">
          <el-dropdown trigger="click">
            <span class="user-info">
              <el-avatar :size="32" icon="UserFilled" />
              <span class="username">{{ userStore.userName || '医生' }}</span>
              <el-icon><ArrowDown /></el-icon>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item @click="handleLogout">
                  <el-icon><SwitchButton /></el-icon> 退出登录
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>
      <el-main class="main-content">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '../stores/user'
import { FirstAidKit, User, Document, Money, Fold, Expand, ArrowDown, SwitchButton, UserFilled } from '@element-plus/icons-vue'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const isCollapse = ref(false)
const navigating = ref(false)

function handleLogout() {
  userStore.logout()
  router.push('/login')
}

async function handleMenuSelect(index: string) {
  if (!index || navigating.value) return
  if (index === route.fullPath || index === route.path) return
  navigating.value = true
  try {
    await router.push(index)
  } finally {
    window.setTimeout(() => {
      navigating.value = false
    }, 180)
  }
}
</script>

<style scoped>
.layout { height: 100vh; }
.sidebar {
  background: var(--bg-sidebar);
  display: flex;
  flex-direction: column;
  overflow: hidden;
  transition: width 0.25s ease;
  z-index: 100;
}
.logo {
  height: 64px;
  display: flex;
  align-items: center;
  padding: 0 16px;
  gap: 10px;
  border-bottom: 1px solid #e2e8f0;
  flex-shrink: 0;
}
.logo-icon {
  width: 36px; height: 36px;
  background: linear-gradient(135deg, #10b981, #059669);
  border-radius: 10px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  flex-shrink: 0;
}
.logo-text {
  font-size: 18px;
  font-weight: 700;
  color: #1a202c;
  white-space: nowrap;
}
.sidebar .el-menu { border-right: none; flex: 1; padding: 8px; }
.sidebar .el-menu .el-menu-item { border-radius: 8px; margin: 2px 0; height: 44px; line-height: 44px; }
.sidebar .el-menu .el-menu-item.is-active {
  background: linear-gradient(135deg, rgba(16, 185, 129, 0.12), rgba(16, 185, 129, 0.06)) !important;
}
.sidebar .el-menu .el-menu-item:hover { background: #d1fae5 !important; }
.sidebar-footer { padding: 12px 16px; border-top: 1px solid #e2e8f0; flex-shrink: 0; }
.user-badge { display: flex; align-items: center; gap: 10px; }
.user-badge-name { font-size: 13px; color: var(--text-sidebar); white-space: nowrap; }

.header {
  height: 56px !important;
  background: var(--bg-header);
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 24px;
  border-bottom: 1px solid var(--border-light);
  box-shadow: 0 1px 2px rgba(0,0,0,0.03);
}
.header-left { display: flex; align-items: center; gap: 16px; }
.collapse-btn { font-size: 18px; cursor: pointer; color: var(--text-secondary); transition: color 0.2s; }
.collapse-btn:hover { color: var(--primary); }
.header-title { font-size: 16px; font-weight: 600; color: var(--text-primary); }
.header-right { display: flex; align-items: center; }
.user-info { display: flex; align-items: center; gap: 8px; cursor: pointer; padding: 4px 12px; border-radius: 8px; transition: background 0.2s; }
.user-info:hover { background: #f0f8fb; }
.username { font-size: 14px; color: var(--text-primary); font-weight: 500; }
.main-content {
  --physician-header-height: 56px;
  --prescription-ai-sticky-top: 16px;
  background: var(--bg-body);
  padding: 24px;
  overflow-y: auto;
}
</style>
