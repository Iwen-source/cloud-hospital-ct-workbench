<template>
  <div class="login-page">
    <div class="brand-panel">
      <div class="brand-pattern"></div>
      <div class="brand-content">
        <div class="brand-logo">
          <svg class="logo-cross" viewBox="0 0 32 32" fill="none">
            <rect x="12" y="2" width="8" height="28" rx="1.5" fill="currentColor" />
            <rect x="2" y="12" width="28" height="8" rx="1.5" fill="currentColor" />
          </svg>
          <span>智慧医院</span>
        </div>
        <h1 class="brand-title">智慧医院管理系统</h1>
        <p class="brand-desc">连接医生与患者，<br />让医疗服务触手可及</p>
        <div class="brand-features">
          <div class="brand-feature">
            <svg class="feat-icon" viewBox="0 0 18 18" fill="none">
              <rect x="1" y="2" width="16" height="15" rx="2" stroke="currentColor" stroke-width="1.2" />
              <path d="M1 7h16" stroke="currentColor" stroke-width="1.2" />
              <path d="M5 1v3M13 1v3" stroke="currentColor" stroke-width="1.2" stroke-linecap="round" />
              <circle cx="5" cy="10.5" r="1" fill="currentColor" />
              <circle cx="9" cy="10.5" r="1" fill="currentColor" />
              <circle cx="13" cy="10.5" r="1" fill="currentColor" />
            </svg>
            <span>在线预约挂号</span>
          </div>
          <div class="brand-feature">
            <svg class="feat-icon" viewBox="0 0 18 18" fill="none">
              <path d="M3 2h8l4 4v10a1 1 0 01-1 1H3a1 1 0 01-1-1V3a1 1 0 011-1z" stroke="currentColor" stroke-width="1.2" />
              <path d="M11 2v4h4" stroke="currentColor" stroke-width="1.2" stroke-linejoin="round" />
              <path d="M5 9h8M5 12h5" stroke="currentColor" stroke-width="1.2" stroke-linecap="round" />
            </svg>
            <span>电子病历管理</span>
          </div>
          <div class="brand-feature">
            <svg class="feat-icon" viewBox="0 0 18 18" fill="none">
              <path d="M9 1l1.5 4.5L15 7l-4.5 1.5L9 13l-1.5-4.5L3 7l4.5-1.5L9 1z" fill="currentColor" opacity="0.6" />
              <circle cx="13.5" cy="13" r="3" stroke="currentColor" stroke-width="1.2" />
              <path d="M13.5 11v4M11.5 13h4" stroke="currentColor" stroke-width="1.2" stroke-linecap="round" />
            </svg>
            <span>AI智能导诊</span>
          </div>
        </div>
      </div>
    </div>

    <div class="form-panel">
      <div class="form-card">
        <div class="form-header">
          <h2 class="form-title">登录</h2>
          <p class="form-subtitle">选择身份，开始使用智慧医疗服务</p>
        </div>

        <div class="role-selector">
          <div
            v-for="role in roles"
            :key="role.key"
            :class="['role-card', { active: activeRole === role.key }]"
            @click="switchRole(role.key)"
          >
            <div class="role-avatar">
              <el-icon :size="24"><component :is="role.icon" /></el-icon>
            </div>
            <span class="role-label">{{ role.label }}</span>
            <div class="role-check">
              <svg viewBox="0 0 12 12" fill="none" width="10" height="10">
                <path d="M2.5 6l2.5 2.5 4.5-5" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" />
              </svg>
            </div>
          </div>
        </div>

        <el-form ref="formRef" :model="form" :rules="rules" class="login-form" @keyup.enter="handleLogin">
          <el-form-item prop="username">
            <div :class="['input-group', { active: focusField === 'username', filled: form.username }]">
              <el-icon :size="18"><User /></el-icon>
              <div class="input-field">
                <el-input
                  v-model="form.username"
                  placeholder=" "
                  @focus="focusField = 'username'"
                  @blur="focusField = ''"
                />
                <label class="input-label">手机号</label>
              </div>
            </div>
          </el-form-item>

          <el-form-item prop="password">
            <div :class="['input-group', { active: focusField === 'password', filled: form.password }]">
              <el-icon :size="18"><Lock /></el-icon>
              <div class="input-field">
                <el-input
                  v-model="form.password"
                  type="password"
                  placeholder=" "
                  show-password
                  @focus="focusField = 'password'"
                  @blur="focusField = ''"
                />
                <label class="input-label">密码</label>
              </div>
            </div>
          </el-form-item>

          <div class="form-actions">
            <button type="button" class="login-btn" :disabled="loading" @click="handleLogin">
              <span v-if="loading" class="btn-loading">
                <svg class="spin" viewBox="0 0 20 20" fill="none" width="18" height="18">
                  <circle cx="10" cy="10" r="8" stroke="currentColor" stroke-width="2" opacity="0.3" />
                  <path d="M10 2a8 8 0 018 8" stroke="currentColor" stroke-width="2" stroke-linecap="round" />
                </svg>
                登录中...
              </span>
              <span v-else>登录</span>
            </button>
          </div>
        </el-form>

        <div class="form-footer">
          <span v-if="activeRole === 'PATIENT'">
            还没有账号？<router-link to="/register">立即注册</router-link>
          </span>
          <span v-if="activeRole === 'DOCTOR'">
            还没有账号？<router-link to="/doctor-register">立即注册</router-link>
          </span>
        </div>

        <div class="demo-section">
          <button
            class="demo-trigger"
            :class="{ expanded: showDemo }"
            @click="showDemo = !showDemo"
          >
            <svg viewBox="0 0 16 16" fill="none" width="14" height="14">
              <rect x="2" y="2" width="12" height="12" rx="2" stroke="currentColor" stroke-width="1.2" />
              <circle cx="5.5" cy="5.5" r="1.5" fill="currentColor" />
              <circle cx="10.5" cy="5.5" r="1.5" fill="currentColor" />
              <circle cx="5.5" cy="10.5" r="1.5" fill="currentColor" />
              <circle cx="10.5" cy="10.5" r="1.5" fill="currentColor" />
            </svg>
            预览模式
            <svg viewBox="0 0 12 12" fill="none" width="12" height="12" class="demo-chevron">
              <path d="M3 4.5l3 3 3-3" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" />
            </svg>
          </button>
          <div v-show="showDemo" class="demo-buttons">
            <button class="demo-btn" @click="demoLogin('PATIENT')">
              <el-icon :size="14"><User /></el-icon>
              患者端
            </button>
            <button class="demo-btn" @click="demoLogin('DOCTOR')">
              <el-icon :size="14"><MagicStick /></el-icon>
              医生端
            </button>
            <button class="demo-btn" @click="demoLogin('ADMIN')">
              <el-icon :size="14"><Setting /></el-icon>
              管理端
            </button>
            <button class="demo-btn" @click="demoLogin('CASHIER')">
              <el-icon :size="14"><Money /></el-icon>
              收费员
            </button>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, markRaw } from 'vue'
import { useRouter } from 'vue-router'
import { User, Lock, MagicStick, Setting, Money } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import { useUserStore } from '../../stores/user'
import { patientLogin, doctorLogin, adminLogin, cashierLogin } from '../../api/auth'
import { getRequestErrorMessage, isRetryableRequestError } from '../../api/request'

const router = useRouter()
const userStore = useUserStore()

const roles = [
  { key: 'PATIENT', label: '患者', icon: markRaw(User) },
  { key: 'DOCTOR', label: '医生', icon: markRaw(MagicStick) },
  { key: 'ADMIN', label: '管理员', icon: markRaw(Setting) },
  { key: 'CASHIER', label: '收费员', icon: markRaw(Money) },
]

const activeRole = ref('PATIENT')
const loading = ref(false)
const showDemo = ref(false)
const focusField = ref('')
const formRef = ref<FormInstance>()

const form = reactive({ username: '', password: '' })
const rules: FormRules = {
  username: [{ required: true, message: '请输入手机号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
}

function switchRole(role: string) {
  activeRole.value = role
  form.username = ''
  form.password = ''
  formRef.value?.clearValidate()
}

function getRedirectPath(userType: string, doctorType?: string): string {
  if (userType === 'PATIENT') return '/patient/dashboard'
  if (userType === 'ADMIN') return '/admin/dashboard'
  if (userType === 'CASHIER') return '/registration/onsite-registration'
  if (userType === 'DOCTOR') {
    const map: Record<string, string> = {
      OUTPATIENT: '/physician/patient',
      IMAGING: '/check/manage',
      LAB: '/inspection/manage',
      TREATMENT: '/disposal/manage',
      PHARMACY: '/drugstore/give-medicine',
    }
    return map[doctorType || ''] || '/doctor/dashboard'
  }
  return '/login'
}

async function handleLogin() {
  if (loading.value) return
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  loading.value = true
  try {
    let res: any
    let userInfo: any
    if (activeRole.value === 'PATIENT') {
      res = await loginWithRetry(() => patientLogin({ phone: form.username, password: form.password }))
      userInfo = { userType: 'PATIENT', phone: form.username }
    } else if (activeRole.value === 'DOCTOR') {
      res = await loginWithRetry(() => doctorLogin({ phone: form.username, password: form.password }))
      userInfo = { userType: 'DOCTOR', phone: form.username }
    } else if (activeRole.value === 'CASHIER') {
      res = await loginWithRetry(() => cashierLogin({ phone: form.username, password: form.password }))
      userInfo = { userType: 'CASHIER', phone: form.username }
    } else {
      res = await loginWithRetry(() => adminLogin({ phone: form.username, password: form.password }))
      userInfo = { userType: 'ADMIN', phone: form.username }
    }
    if (res.data?.token) {
      userInfo.realName = res.data.realName || form.username
      userInfo.userType = res.data.userType || userInfo.userType
      if (res.data.doctorType) {
        userInfo.doctorType = res.data.doctorType
      }
      try {
        const base64 = res.data.token.replace('Bearer ', '').split('.')[1].replace(/-/g, '+').replace(/_/g, '/')
        const json = decodeURIComponent(escape(atob(base64)))
        const payload = JSON.parse(json)
        userInfo.userId = payload.sub || payload.userId
        userInfo.userType = payload.userType || userInfo.userType || activeRole.value
        userInfo.doctorSubtype = payload.doctorSubtype || userInfo.doctorType
        userInfo.realName = payload.realName || userInfo.realName || form.username
      } catch {}
      userStore.setLogin(res.data.token, userInfo)
      // 从登录响应中读取 doctorType
      if (res.data?.doctorType) {
        userInfo.doctorType = res.data.doctorType
        userStore.setLogin(res.data.token, userInfo)
      }
      ElMessage.success('登录成功')
      const redirectPath = getRedirectPath(userInfo.userType, userInfo.doctorType)
      router.push(redirectPath)
    }
  } catch (error: any) {
    ElMessage.warning(getRequestErrorMessage(error))
  } finally {
    loading.value = false
  }
}

async function loginWithRetry<T>(executor: () => Promise<T>): Promise<T> {
  try {
    return await executor()
  } catch (error) {
    if (!isRetryableRequestError(error)) {
      throw error
    }
    await new Promise((resolve) => setTimeout(resolve, 600))
    return executor()
  }
}

const demoUsers: Record<string, { name: string; info: any }> = {
  PATIENT: { name: '张明', info: { userType: 'PATIENT', phone: '13800138001', realName: '张明', userId: 1001, idCardNo: '210102199001011234' } },
  DOCTOR: { name: '李主任', info: { userType: 'DOCTOR', doctorType: 'OUTPATIENT', phone: '13900139001', realName: '李主任', doctorId: 2001, title: '副主任医师', deptId: 101, deptName: '骨科' } },
  ADMIN: { name: '系统管理员', info: { userType: 'ADMIN', username: 'admin', realName: '系统管理员' } },
  CASHIER: { name: '收费员', info: { userType: 'CASHIER', phone: '13700137001', realName: '王收费', userId: 3001 } },
}

function demoLogin(role: string) {
  const demo = demoUsers[role]
  if (!demo) return
  userStore.setLogin('demo_token_2024', demo.info)
  ElMessage.success({ message: `演示模式 — ${demo.name}`, icon: '🎉' })
  const rolePath: Record<string, string> = { 
    PATIENT: '/patient/dashboard', 
    DOCTOR: '/physician/patient', 
    ADMIN: '/admin/dashboard',
    CASHIER: '/registration/onsite-registration'
  }
  router.push(rolePath[role])
}
</script>

<style scoped>
.login-page {
  display: flex;
  min-height: 100vh;
  background:
    radial-gradient(900px 600px at 78% 18%, rgba(0, 150, 199, 0.1), transparent 60%),
    radial-gradient(700px 500px at 20% 82%, rgba(2, 62, 138, 0.08), transparent 62%),
    linear-gradient(135deg, #eef7fa 0%, #e2f1f8 55%, #dceef7 100%);
}

/* ===== Brand Panel ===== */
.brand-panel {
  position: relative;
  display: none;
  overflow: hidden;
  background: linear-gradient(140deg, #0a76a8 0%, #075c86 60%, #05496b 100%);
  color: #fff;
}

.brand-pattern {
  position: absolute;
  inset: 0;
  background-image: radial-gradient(rgba(255, 255, 255, 0.06) 1px, transparent 1px);
  background-size: 28px 28px;
}

.brand-pattern::before,
.brand-pattern::after {
  content: '';
  position: absolute;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.03);
}

.brand-pattern::before {
  width: 500px;
  height: 500px;
  top: -200px;
  right: -150px;
  animation: drift1 18s ease-in-out infinite;
}

.brand-pattern::after {
  width: 350px;
  height: 350px;
  bottom: -100px;
  left: -80px;
  animation: drift2 22s ease-in-out infinite;
}

@keyframes drift1 {
  0%, 100% { transform: translate(0, 0) scale(1); }
  33% { transform: translate(-25px, 20px) scale(1.06); }
  66% { transform: translate(15px, -25px) scale(0.94); }
}

@keyframes drift2 {
  0%, 100% { transform: translate(0, 0) scale(1); }
  33% { transform: translate(20px, -15px) scale(0.96); }
  66% { transform: translate(-20px, 25px) scale(1.04); }
}

.brand-content {
  position: relative;
  z-index: 1;
  display: flex;
  flex-direction: column;
  justify-content: center;
  padding: 64px 56px;
  height: 100%;
}

.brand-logo {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 40px;
}

.logo-cross {
  width: 28px;
  height: 28px;
  opacity: 0.9;
}

.brand-logo span {
  font-size: 18px;
  font-weight: 600;
  letter-spacing: 0.5px;
  opacity: 0.9;
}

.brand-title {
  font-size: 32px;
  font-weight: 700;
  line-height: 1.25;
  margin-bottom: 14px;
  letter-spacing: -0.3px;
}

.brand-desc {
  font-size: 15px;
  line-height: 1.7;
  opacity: 0.7;
  margin-bottom: 48px;
}

.brand-features {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.brand-feature {
  display: flex;
  align-items: center;
  gap: 12px;
  font-size: 14px;
  font-weight: 500;
  opacity: 0.85;
}

.feat-icon {
  width: 18px;
  height: 18px;
  flex-shrink: 0;
  opacity: 0.7;
}

/* ===== Form Panel ===== */
.form-panel {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 32px;
}

.form-card {
  width: 100%;
  max-width: 428px;
  background: rgba(255, 255, 255, 0.94);
  backdrop-filter: blur(6px);
  border: 1px solid rgba(255, 255, 255, 0.75);
  border-radius: 20px;
  box-shadow: 0 2px 4px rgba(15, 23, 42, 0.04), 0 44px 80px -56px rgba(15, 23, 42, 0.55);
  padding: 40px 38px;
  transition: transform 0.25s ease, box-shadow 0.25s ease;
}

.form-header {
  text-align: center;
  margin-bottom: 28px;
}

.form-title {
  font-size: 23px;
  font-weight: 700;
  letter-spacing: -0.02em;
  color: #0f172a;
  margin-bottom: 6px;
}

.form-subtitle {
  font-size: 14px;
  color: #64748b;
}

/* ===== Role Selector ===== */
.role-selector {
  display: flex;
  gap: 10px;
  margin-bottom: 24px;
}

.role-card {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  border: 1.5px solid #e2e8f0;
  border-radius: 10px;
  padding: 16px 8px 14px;
  position: relative;
  cursor: pointer;
  transition: border-color 0.2s, background 0.2s, box-shadow 0.2s;
  background: #fff;
  user-select: none;
}

.role-card:hover {
  border-color: #90cdf4;
  background: #f8fafc;
}

.role-card.active {
  border: 1.5px solid #0096c7;
  background: #f2fafd;
  box-shadow: 0 0 0 3px rgba(0, 150, 199, 0.1);
}

.role-avatar {
  width: 48px;
  height: 48px;
  border-radius: 50%;
  background: #f1f5f9;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #94a3b8;
  transition: background 0.2s, color 0.2s;
}

.role-card.active .role-avatar {
  background: #e0f2fe;
  color: #2EA8E5;
}

.role-label {
  font-size: 13px;
  font-weight: 600;
  color: #475569;
}

.role-check {
  position: absolute;
  bottom: -8px;
  right: -8px;
  width: 20px;
  height: 20px;
  border-radius: 50%;
  background: #2EA8E5;
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  border: 2px solid #fff;
  box-shadow: 0 2px 4px rgba(46, 168, 229, 0.35);
  opacity: 0;
  transition: opacity 0.2s;
}

.role-card.active .role-check {
  opacity: 1;
}

/* ===== Floating Label Inputs ===== */
.login-form .el-form-item {
  margin-bottom: 20px;
}

.input-group {
  position: relative;
  height: 50px;
  border: 1px solid #dfe8ee;
  border-radius: 10px;
  display: flex;
  align-items: center;
  padding: 0 14px;
  gap: 10px;
  background: #fff;
  transition: border-color 0.2s, box-shadow 0.2s;
}

.input-group.active {
  border-color: #0096c7;
  box-shadow: 0 0 0 3px rgba(0, 150, 199, 0.12);
}

.input-group > .el-icon {
  color: #94a3b8;
  flex-shrink: 0;
  font-size: 18px;
  transition: color 0.2s;
}

.input-group.active > .el-icon {
  color: #2EA8E5;
}

.input-field {
  position: relative;
  flex: 1;
  height: 100%;
}

.input-field :deep(.el-input) {
  height: 100%;
}

.input-field :deep(.el-input__wrapper) {
  border: none !important;
  box-shadow: none !important;
  background: transparent !important;
  padding: 0 !important;
  height: 100%;
}

.input-field :deep(.el-input__inner) {
  border: none;
  height: 100%;
  font-size: 14px;
  color: #1e293b;
  padding-top: 18px;
  padding-bottom: 4px;
  background: transparent;
  box-shadow: none;
}

.input-field :deep(.el-input__inner::placeholder) {
  color: transparent;
}

.input-field :deep(.el-input__suffix) {
  right: 0;
}

.input-label {
  position: absolute;
  left: 0;
  top: 50%;
  transform: translateY(-50%);
  font-size: 14px;
  color: #94a3b8;
  transition: all 0.2s cubic-bezier(0.4, 0, 0.2, 1);
  pointer-events: none;
  padding: 0 4px;
  background: #fff;
  line-height: 1;
  z-index: 1;
}

.input-group.active .input-label,
.input-group.filled .input-label {
  top: -1px;
  transform: translateY(-50%);
  font-size: 11px;
  color: #1A7FBF;
}

/* ===== Form Actions ===== */
.form-actions {
  margin-top: 4px;
}

.login-btn {
  width: 100%;
  height: 46px;
  border: none;
  border-radius: 10px;
  background: linear-gradient(180deg, #0aa7dc 0%, #0096c7 100%);
  box-shadow: 0 10px 22px -14px rgba(0, 150, 199, 0.9), inset 0 1px 0 rgba(255, 255, 255, 0.2);
  color: #fff;
  font-size: 15px;
  font-weight: 600;
  cursor: pointer;
  transition: background 0.2s, transform 0.2s, box-shadow 0.2s;
  display: flex;
  align-items: center;
  justify-content: center;
}

.login-btn:hover:not(:disabled) {
  background: #1A7FBF;
  transform: translateY(-1px);
  box-shadow: 0 4px 12px rgba(46, 168, 229, 0.3);
}

.login-btn:active:not(:disabled) {
  transform: translateY(0);
  box-shadow: none;
}

.login-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.btn-loading {
  display: flex;
  align-items: center;
  gap: 6px;
}

.spin {
  animation: spin 0.8s linear infinite;
}

@keyframes spin {
  to { transform: rotate(360deg); }
}

/* ===== Form Footer ===== */
.form-footer {
  text-align: center;
  margin-top: 20px;
  font-size: 13px;
  color: #64748b;
}

.form-footer a {
  color: #2EA8E5;
  text-decoration: none;
  font-weight: 600;
  margin-left: 2px;
  transition: color 0.2s;
}

.form-footer a:hover {
  color: #1A7FBF;
}

/* ===== Demo Section ===== */
.demo-section {
  margin-top: 20px;
  text-align: center;
}

.demo-trigger {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 12px;
  color: #94a3b8;
  background: none;
  border: none;
  cursor: pointer;
  padding: 6px 14px;
  border-radius: 8px;
  transition: all 0.2s;
  user-select: none;
}

.demo-trigger:hover,
.demo-trigger.expanded {
  color: #2EA8E5;
  background: #f0f9ff;
}

.demo-chevron {
  transition: transform 0.2s;
}

.demo-trigger.expanded .demo-chevron {
  transform: rotate(180deg);
}

.demo-buttons {
  display: flex;
  gap: 8px;
  margin-top: 12px;
  padding-top: 12px;
  border-top: 1px solid #f1f5f9;
}

.demo-btn {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 4px;
  font-size: 12px;
  height: 34px;
  border-radius: 6px;
  border: 1px solid #e2e8f0;
  color: #64748b;
  background: #fff;
  cursor: pointer;
  transition: all 0.2s;
}

.demo-btn:hover {
  border-color: #2EA8E5;
  color: #2EA8E5;
  background: #f0f9ff;
}

/* ===== Responsive ===== */
@media (prefers-reduced-motion: reduce) {
  .brand-pattern::before,
  .brand-pattern::after {
    animation: none;
  }
  .spin {
    animation: none;
  }
  .login-btn:hover:not(:disabled) {
    transform: none;
  }
}

@media (min-width: 768px) {
  .brand-panel {
    display: flex;
    width: 45%;
  }
  .form-panel {
    width: 55%;
  }
}

@media (min-width: 1024px) {
  .brand-panel {
    width: 50%;
  }
  .form-panel {
    width: 50%;
  }
  .brand-content {
    padding: 80px 64px;
  }
  .brand-title {
    font-size: 36px;
  }
}

@media (min-width: 1440px) {
  .brand-content {
    padding: 96px 80px;
  }
  .brand-title {
    font-size: 40px;
  }
}
</style>
