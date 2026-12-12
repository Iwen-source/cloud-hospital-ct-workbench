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
        </div>
        <h1 class="brand-title">智慧医院管理系统</h1>
        <p class="brand-subtitle">医生注册</p>
      </div>
    </div>

    <div class="form-panel">
      <div class="form-container">
        <div class="form-header">
          <h2>医生注册</h2>
          <p>创建医生账号以使用诊疗系统</p>
        </div>

        <el-form ref="formRef" :model="form" :rules="rules" label-width="0" class="register-form">
          <el-form-item prop="phone">
            <el-input v-model="form.phone" placeholder="手机号" size="large" :prefix-icon="Phone" />
          </el-form-item>
          <el-row :gutter="16">
            <el-col :span="12">
              <el-form-item prop="password">
                <el-input v-model="form.password" type="password" placeholder="密码" size="large" show-password :prefix-icon="Lock" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item prop="confirmPassword">
                <el-input v-model="form.confirmPassword" type="password" placeholder="确认密码" size="large" show-password :prefix-icon="Lock" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-form-item prop="realName">
            <el-input v-model="form.realName" placeholder="真实姓名" size="large" :prefix-icon="User" />
          </el-form-item>
          <el-form-item prop="idCardNo">
            <el-input v-model="form.idCardNo" placeholder="身份证号" size="large" :prefix-icon="Cellphone" />
          </el-form-item>
          <el-row :gutter="16">
            <el-col :span="12">
              <el-form-item prop="deptId">
                <el-select v-model="form.deptId" placeholder="所属科室" size="large" style="width: 100%" filterable>
                  <el-option v-for="d in deptOptions" :key="d.deptId" :label="d.deptName" :value="d.deptId" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item prop="title">
                <el-select v-model="form.title" placeholder="职称" size="large" style="width: 100%">
                  <el-option label="主任医师" value="主任医师" />
                  <el-option label="副主任医师" value="副主任医师" />
                  <el-option label="主治医师" value="主治医师" />
                  <el-option label="住院医师" value="住院医师" />
                </el-select>
              </el-form-item>
            </el-col>
          </el-row>
          <el-form-item>
            <el-button type="primary" size="large" class="submit-btn" :loading="loading" @click="handleRegister">
              注 册
            </el-button>
          </el-form-item>
        </el-form>

        <div class="form-footer">
          <span>已有账号？</span>
          <router-link to="/login">立即登录</router-link>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { User, Lock, Cellphone } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import { doctorRegister, getAuthDeptList } from '../../api/auth'
import type { Department } from '../../types'

const router = useRouter()
const loading = ref(false)
const formRef = ref<FormInstance>()
const deptOptions = ref<Department[]>([])

const form = reactive({
  phone: '',
  password: '',
  confirmPassword: '',
  realName: '',
  idCardNo: '',
  deptId: '',
  title: ''
})

const validateConfirm = (_rule: any, value: string, callback: any) => {
  if (value !== form.password) callback(new Error('两次输入的密码不一致'))
  else callback()
}

const rules: FormRules = {
  phone: [
    { required: true, message: '请输入手机号', trigger: 'blur' },
    { pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, message: '密码至少6位', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请确认密码', trigger: 'blur' },
    { validator: validateConfirm, trigger: 'blur' }
  ],
  realName: [{ required: true, message: '请输入真实姓名', trigger: 'blur' }],
  idCardNo: [
    { required: true, message: '请输入身份证号', trigger: 'blur' },
    { pattern: /^[1-9]\d{5}(18|19|20)\d{2}(0[1-9]|1[0-2])(0[1-9]|[12]\d|3[01])\d{3}[\dXx]$/, message: '身份证号格式不正确', trigger: 'blur' }
  ],
  deptId: [{ required: true, message: '请选择科室', trigger: 'change' }],
  title: [{ required: true, message: '请选择职称', trigger: 'change' }]
}

async function handleRegister() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  loading.value = true
  try {
    await doctorRegister({
      phone: form.phone,
      password: form.password,
      realName: form.realName,
      idCardNo: form.idCardNo,
      userType: 'DOCTOR',
      deptId: form.deptId,
      title: form.title
    })
    ElMessage.success('注册成功，请登录')
    router.push('/login')
  } catch (err) {
    console.error('注册失败:', err)
  } finally {
    loading.value = false
  }
}

onMounted(async () => {
  try {
    const res = await getAuthDeptList()
    deptOptions.value = res?.data || []
  } catch {}
})
</script>

<style scoped>
.register-page {
  min-height: 100vh;
  display: flex;
}
.brand-panel {
  width: 440px;
  background: linear-gradient(135deg, #023e8a 0%, #0096c7 100%);
  display: flex;
  align-items: center;
  justify-content: center;
  position: relative;
  overflow: hidden;
  flex-shrink: 0;
}
.brand-pattern {
  position: absolute;
  inset: 0;
  background-image: radial-gradient(circle at 30% 50%, rgba(255,255,255,0.08) 0%, transparent 50%),
                    radial-gradient(circle at 70% 80%, rgba(255,255,255,0.06) 0%, transparent 50%);
}
.brand-content {
  position: relative;
  z-index: 1;
  text-align: center;
  color: #fff;
  padding: 40px;
}
.brand-logo {
  width: 64px;
  height: 64px;
  margin: 0 auto 20px;
  background: rgba(255,255,255,0.15);
  border-radius: 16px;
  display: flex;
  align-items: center;
  justify-content: center;
  backdrop-filter: blur(10px);
}
.logo-cross { width: 32px; height: 32px; }
.brand-title {
  font-size: 24px;
  font-weight: 700;
  margin-bottom: 8px;
}
.brand-subtitle {
  font-size: 14px;
  opacity: 0.8;
}
.form-panel {
  flex: 1;
  background: #f5f9fb;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 40px;
}
.form-container {
  width: 100%;
  max-width: 520px;
  background: #fff;
  border-radius: 16px;
  padding: 40px;
  box-shadow: 0 4px 20px rgba(0,0,0,0.04);
}
.form-header {
  text-align: center;
  margin-bottom: 32px;
}
.form-header h2 {
  font-size: 22px;
  font-weight: 700;
  color: #1a202c;
  margin-bottom: 6px;
}
.form-header p {
  font-size: 14px;
  color: #909399;
}
.register-form { margin-top: 8px; }
.submit-btn {
  width: 100%;
  height: 46px;
  font-size: 16px;
  border-radius: 10px;
  font-weight: 600;
  letter-spacing: 2px;
}
.form-footer {
  text-align: center;
  margin-top: 20px;
  font-size: 14px;
  color: #909399;
}
.form-footer a {
  color: var(--primary);
  text-decoration: none;
  font-weight: 500;
  margin-left: 4px;
}

@media (max-width: 768px) {
  .brand-panel { display: none; }
  .form-panel { padding: 20px; }
  .form-container { padding: 24px; }
}
</style>
