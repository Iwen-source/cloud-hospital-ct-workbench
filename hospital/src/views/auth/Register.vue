<template>
  <div class="register-page">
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
          <h2 class="form-title">患者注册</h2>
          <p class="form-subtitle">创建账号，开始使用智慧医疗服务</p>
        </div>

        <el-form ref="formRef" :model="form" :rules="rules" class="register-form" @keyup.enter="handleRegister">
          <el-form-item prop="phone">
            <div :class="['input-group', { active: focusField === 'phone', filled: form.phone }]">
              <el-icon :size="18"><Iphone /></el-icon>
              <div class="input-field">
                <el-input
                  v-model="form.phone"
                  placeholder=" "
                  maxlength="11"
                  @focus="focusField = 'phone'"
                  @blur="focusField = ''"
                />
                <label class="input-label">手机号</label>
              </div>
            </div>
          </el-form-item>

          <div class="form-row">
            <el-form-item prop="realName" class="form-row-item">
              <div :class="['input-group', { active: focusField === 'realName', filled: form.realName }]">
                <el-icon :size="18"><User /></el-icon>
                <div class="input-field">
                  <el-input
                    v-model="form.realName"
                    placeholder=" "
                    @focus="focusField = 'realName'"
                    @blur="focusField = ''"
                  />
                  <label class="input-label">真实姓名</label>
                </div>
              </div>
            </el-form-item>

            <el-form-item prop="idCardNo" class="form-row-item">
              <div :class="['input-group', { active: focusField === 'idCardNo', filled: form.idCardNo }]">
                <el-icon :size="18"><CreditCard /></el-icon>
                <div class="input-field">
                  <el-input
                    v-model="form.idCardNo"
                    placeholder=" "
                    @focus="focusField = 'idCardNo'"
                    @blur="focusField = ''"
                  />
                  <label class="input-label">身份证号</label>
                </div>
              </div>
            </el-form-item>
          </div>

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

          <el-form-item prop="confirmPassword">
            <div :class="['input-group', { active: focusField === 'confirmPassword', filled: form.confirmPassword }]">
              <el-icon :size="18"><Key /></el-icon>
              <div class="input-field">
                <el-input
                  v-model="form.confirmPassword"
                  type="password"
                  placeholder=" "
                  show-password
                  @focus="focusField = 'confirmPassword'"
                  @blur="focusField = ''"
                />
                <label class="input-label">确认密码</label>
              </div>
            </div>
          </el-form-item>

          <div class="form-actions">
            <button type="button" class="register-btn" :disabled="loading" @click="handleRegister">
              <span v-if="loading" class="btn-loading">
                <svg class="spin" viewBox="0 0 20 20" fill="none" width="18" height="18">
                  <circle cx="10" cy="10" r="8" stroke="currentColor" stroke-width="2" opacity="0.3" />
                  <path d="M10 2a8 8 0 018 8" stroke="currentColor" stroke-width="2" stroke-linecap="round" />
                </svg>
                注册中...
              </span>
              <span v-else>注册</span>
            </button>
          </div>
        </el-form>

        <div class="form-footer">
          <span>已有账号？<router-link to="/login">立即登录</router-link></span>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive } from 'vue'
import { useRouter } from 'vue-router'
import { Iphone, User, CreditCard, Lock, Key } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import { patientRegister } from '../../api/auth'

const router = useRouter()
const loading = ref(false)
const focusField = ref('')
const formRef = ref<FormInstance>()

const form = reactive({
  phone: '',
  password: '',
  confirmPassword: '',
  realName: '',
  idCardNo: '',
})

const validateConfirm = (_rule: any, value: string, callback: any) => {
  if (value !== form.password) {
    callback(new Error('两次输入的密码不一致'))
  } else {
    callback()
  }
}

const rules: FormRules = {
  phone: [
    { required: true, message: '请输入手机号', trigger: 'blur' },
    { pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' },
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, message: '密码至少6位', trigger: 'blur' },
  ],
  confirmPassword: [
    { required: true, message: '请确认密码', trigger: 'blur' },
    { validator: validateConfirm, trigger: 'blur' },
  ],
  realName: [{ required: true, message: '请输入真实姓名', trigger: 'blur' }],
  idCardNo: [
    { required: true, message: '请输入身份证号', trigger: 'blur' },
    { pattern: /^[1-9]\d{5}(18|19|20)\d{2}(0[1-9]|1[0-2])(0[1-9]|[12]\d|3[01])\d{3}[\dXx]$/, message: '身份证号格式不正确', trigger: 'blur' },
  ],
}

async function handleRegister() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  loading.value = true
  try {
    await patientRegister({
      phone: form.phone,
      password: form.password,
      realName: form.realName,
      idCardNo: form.idCardNo,
      userType: 'PATIENT',
    })
    ElMessage.success('注册成功，请登录')
    router.push('/login')
  } catch (err) {
    console.error('注册失败:', err)
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.register-page {
  display: flex;
  min-height: 100vh;
  background: linear-gradient(135deg, #E8F4F8 0%, #D1E8F5 100%);
}

/* ===== Brand Panel ===== */
.brand-panel {
  position: relative;
  display: none;
  overflow: hidden;
  background: linear-gradient(135deg, #1A7FBF 0%, #0D6B9B 100%);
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
  max-width: 460px;
  background: #fff;
  border-radius: 16px;
  box-shadow: 0 10px 25px -5px rgba(0, 0, 0, 0.05), 0 8px 10px -6px rgba(0, 0, 0, 0.02);
  padding: 36px 36px;
  transition: transform 0.25s ease, box-shadow 0.25s ease;
}

.form-header {
  text-align: center;
  margin-bottom: 24px;
}

.form-title {
  font-size: 22px;
  font-weight: 700;
  color: #1e293b;
  margin-bottom: 6px;
}

.form-subtitle {
  font-size: 14px;
  color: #64748b;
}

/* ===== Fields ===== */
.register-form .el-form-item {
  margin-bottom: 16px;
}

.form-row {
  display: flex;
  gap: 12px;
}

.form-row-item {
  flex: 1;
}

.form-row-item .el-form-item {
  margin-bottom: 0;
}

@media (max-width: 480px) {
  .form-row {
    flex-direction: column;
    gap: 16px;
  }
}

/* ===== Floating Label Inputs ===== */
.input-group {
  position: relative;
  height: 50px;
  border: 1px solid #e2e8f0;
  border-radius: 8px;
  display: flex;
  align-items: center;
  padding: 0 14px;
  gap: 10px;
  background: #fff;
  transition: border-color 0.2s, box-shadow 0.2s;
}

.input-group.active {
  border-color: #2EA8E5;
  box-shadow: 0 0 0 3px rgba(46, 168, 229, 0.1);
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
  margin-top: 8px;
}

.register-btn {
  width: 100%;
  height: 46px;
  border: none;
  border-radius: 8px;
  background: #2EA8E5;
  color: #fff;
  font-size: 15px;
  font-weight: 600;
  cursor: pointer;
  transition: background 0.2s, transform 0.2s, box-shadow 0.2s;
  display: flex;
  align-items: center;
  justify-content: center;
}

.register-btn:hover:not(:disabled) {
  background: #1A7FBF;
  transform: translateY(-1px);
  box-shadow: 0 4px 12px rgba(46, 168, 229, 0.3);
}

.register-btn:active:not(:disabled) {
  transform: translateY(0);
  box-shadow: none;
}

.register-btn:disabled {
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

/* ===== Responsive ===== */
@media (prefers-reduced-motion: reduce) {
  .brand-pattern::before,
  .brand-pattern::after {
    animation: none;
  }
  .spin {
    animation: none;
  }
  .register-btn:hover:not(:disabled) {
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
