import { createRouter, createWebHistory } from 'vue-router'
import type { UserType } from '../types'
import { cancelRequestGroup } from '../api/requestControl'

function routeGuard(to: any, _from: any, next: any) {
  const token = localStorage.getItem('token')
  const userInfoStr = localStorage.getItem('userInfo')

  if (!to.meta.requiresAuth) {
    next()
    return
  }

  if (!token || !userInfoStr) {
    next('/login')
    return
  }

  try {
    const userInfo = JSON.parse(userInfoStr)
    const userType: UserType = userInfo.userType
    const doctorType: string | undefined = userInfo.doctorType

    if (to.meta.role && to.meta.role !== userType) {
      next(redirectByRole(userType, doctorType))
      return
    }

    if (to.meta.doctorType && to.meta.doctorType !== doctorType) {
      next(redirectByRole(userType, doctorType))
      return
    }

    next()
  } catch {
    next('/login')
  }
}

function redirectByRole(role: UserType, doctorType?: string): string {
  const map: Record<string, string> = {
    PATIENT: '/patient/dashboard',
    ADMIN: '/admin/dashboard',
    CASHIER: '/registration/onsite-registration',
  }
  if (role === 'DOCTOR') {
    const typeMap: Record<string, string> = {
      OUTPATIENT: '/physician/patient',
      IMAGING: '/check/manage',
      LAB: '/inspection/manage',
      TREATMENT: '/disposal/manage',
      PHARMACY: '/drugstore/give-medicine',
    }
    return typeMap[doctorType || ''] || '/login'
  }
  return map[role] || '/login'
}

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', redirect: '/login' },

    // ========== 登录/注册 ==========
    {
      path: '/login',
      name: 'Login',
      component: () => import('../views/auth/Login.vue')
    },
    {
      path: '/register',
      name: 'Register',
      component: () => import('../views/auth/Register.vue')
    },
    {
      path: '/doctor-register',
      name: 'DoctorRegister',
      component: () => import('../views/auth/DoctorRegister.vue')
    },

    {
      path: '/doctor/ct-workbench',
      name: 'DoctorCtWorkbench',
      component: () => import('../views/doctor/CtWorkbench.vue'),
      meta: {
        requiresAuth: true,
        role: 'DOCTOR',
        fullscreen: true,
        title: 'CT 影像工作台'
      }
    },

    // ========== 患者端 ==========
    {
      path: '/patient',
      component: () => import('../layouts/PatientLayout.vue'),
      meta: { requiresAuth: true, role: 'PATIENT' },
      children: [
        { path: '', redirect: '/patient/dashboard' },
        { path: 'dashboard', name: 'PatientDashboard', component: () => import('../views/patient/Dashboard.vue'), meta: { title: '我的首页' } },
        { path: 'profile', name: 'PatientProfile', component: () => import('../views/patient/Profile.vue'), meta: { title: '个人信息' } },
        { path: 'book', name: 'PatientBook', component: () => import('../views/patient/BookAppointment.vue'), meta: { title: '预约挂号' } },
        { path: 'book-appointment', redirect: '/patient/book' },
        { path: 'appointments', name: 'PatientAppointments', component: () => import('../views/patient/MyAppointments.vue'), meta: { title: '我的预约' } },
        { path: 'records', name: 'PatientRecords', component: () => import('../views/patient/MedicalRecords.vue'), meta: { title: '电子病历' } },
        { path: 'expense', name: 'PatientExpense', component: () => import('../views/patient/PatientExpense.vue'), meta: { title: '费用查询' } },
        { path: 'ai', name: 'PatientAI', component: () => import('../views/patient/AIChat.vue'), meta: { title: 'AI导诊' } },
      ]
    },

    // ========== 门诊医生（接诊/处置） ==========
    {
      path: '/doctor',
      component: () => import('../layouts/DoctorLayout.vue'),
      meta: { requiresAuth: true, role: 'DOCTOR', doctorType: 'OUTPATIENT' },
      children: [
        { path: '', redirect: '/doctor/dashboard' },
        { path: 'dashboard', name: 'DoctorDashboard', component: () => import('../views/doctor/Dashboard.vue'), meta: { title: '工作台' } },
        { path: 'waiting', name: 'DoctorWaiting', component: () => import('../views/doctor/WaitingList.vue'), meta: { title: '待诊列表' } },
        { path: 'consultation/:appointmentId?', name: 'DoctorConsultation', component: () => import('../views/doctor/Consultation.vue'), meta: { title: '问诊' } },
        { path: 'ai', name: 'DoctorAI', component: () => import('../views/doctor/AIAssistant.vue'), meta: { title: 'AI辅助诊断' } },
      ]
    },

    // ========== 门诊医生模块 ==========
    {
      path: '/physician',
      component: () => import('../layouts/PhysicianLayout.vue'),
      meta: { requiresAuth: true, role: 'DOCTOR', doctorType: 'OUTPATIENT' },
      children: [
        { path: '', redirect: '/physician/patient' },
        { path: 'patient', name: 'PhysicianPatient', component: () => import('../views/physician/PhysicianPatient.vue'), meta: { title: '患者查看' } },
        { path: 'medical-record', name: 'HomeMedicalRecord', component: () => import('../views/physician/HomeMedicalRecord.vue'), meta: { title: '病历首页' } },
        { path: 'check-request', name: 'CheckRequest', component: () => import('../views/physician/CheckRequest.vue'), meta: { title: '检查申请' } },
        { path: 'inspection-request', name: 'InspectionRequest', component: () => import('../views/physician/InspectionRequest.vue'), meta: { title: '检验申请' } },
        { path: 'history', name: 'PhysicianHistory', component: () => import('../views/physician/PhysicianHistory.vue'), meta: { title: '看诊记录' } },
        { path: 'check-results', name: 'CheckResults', component: () => import('../views/physician/CheckResults.vue'), meta: { title: '检查结果' } },
        { path: 'inspection-results', name: 'InspectionResults', component: () => import('../views/physician/InspectionResults.vue'), meta: { title: '检验结果' } },
        { path: 'diagnosis', name: 'OutpatientDiagnosis', component: () => import('../views/physician/OutpatientDiagnosis.vue'), meta: { title: '门诊确诊' } },
        { path: 'prescription', name: 'WritePrescription', component: () => import('../views/physician/WritePrescription.vue'), meta: { title: '开立处方' } },
        { path: 'disposal-request', name: 'DisposalRequest', component: () => import('../views/physician/DisposalRequest.vue'), meta: { title: '处置申请' } },
        { path: 'expense-query', name: 'ExpenseQuery', component: () => import('../views/physician/ExpenseQuery.vue'), meta: { title: '费用查询' } },
      ]
    },

    // ========== 检查医生模块 ==========
    {
      path: '/check',
      component: () => import('../layouts/CheckLayout.vue'),
      meta: { requiresAuth: true, role: 'DOCTOR', doctorType: 'IMAGING' },
      children: [
        { path: '', redirect: '/check/manage' },
        { path: 'manage', name: 'CheckManage', component: () => import('../views/check/CheckManage.vue'), meta: { title: '检查管理' } },
      ]
    },

    // ========== 检验医生模块 ==========
    {
      path: '/inspection',
      component: () => import('../layouts/InspectionLayout.vue'),
      meta: { requiresAuth: true, role: 'DOCTOR', doctorType: 'LAB' },
      children: [
        { path: '', redirect: '/inspection/manage' },
        { path: 'manage', name: 'InspectionManage', component: () => import('../views/inspection/InspectionManage.vue'), meta: { title: '检验管理' } },
      ]
    },

    // ========== 药库管理模块 ==========
    {
      path: '/drugstore',
      component: () => import('../layouts/DrugstoreLayout.vue'),
      meta: { requiresAuth: true, role: 'DOCTOR', doctorType: 'PHARMACY' },
      children: [
        { path: '', redirect: '/drugstore/give-medicine' },
        { path: 'give-medicine', name: 'GiveMedicine', component: () => import('../views/drugstore/GiveMedicine.vue'), meta: { title: '药房发药' } },
        { path: 'drug-medicine', name: 'DrugMedicine', component: () => import('../views/drugstore/DrugMedicine.vue'), meta: { title: '药房退药' } },
        { path: 'drug-storage', name: 'DrugStorage', component: () => import('../views/drugstore/DrugStorage.vue'), meta: { title: '药库管理' } },
        { path: 'tran-history', name: 'TranHistory', component: () => import('../views/drugstore/TranHistory.vue'), meta: { title: '交易记录' } },
      ]
    },

    // ========== 处置医生模块 ==========
    {
      path: '/disposal',
      component: () => import('../layouts/DisposalLayout.vue'),
      meta: { requiresAuth: true, role: 'DOCTOR', doctorType: 'TREATMENT' },
      children: [
        { path: '', redirect: '/disposal/manage' },
        { path: 'manage', name: 'DisposalManage', component: () => import('../views/disposal/DisposalManage.vue'), meta: { title: '处置管理' } },
      ]
    },

    // ========== 管理端（排班管理员 / 检查医生 / 处置医生 / 药库医生 / 挂号收费员） ==========
    {
      path: '/admin',
      component: () => import('../layouts/AdminLayout.vue'),
      meta: { requiresAuth: true },
      children: [
        { path: '', redirect: '/admin/dashboard' },
        { path: 'dashboard', name: 'AdminDashboard', component: () => import('../views/admin/Dashboard.vue'), meta: { title: '控制台', role: 'ADMIN' } },
        { path: 'schedules', name: 'AdminSchedules', component: () => import('../views/admin/ScheduleManage.vue'), meta: { title: '排班管理', role: 'ADMIN' } },
        { path: 'drugs', name: 'AdminDrugs', component: () => import('../views/admin/DrugManage.vue'), meta: { title: '药品管理', role: 'ADMIN' } },
        { path: 'doctors', name: 'AdminDoctors', component: () => import('../views/admin/DoctorManage.vue'), meta: { title: '医生管理', role: 'ADMIN' } },
        { path: 'ai-services', name: 'AdminAiServices', component: () => import('../views/admin/AiServiceConfig.vue'), meta: { title: 'AI 服务配置', role: 'ADMIN' } },
        { path: 'cashier', name: 'AdminCashier', component: () => import('../views/admin/CashierRegister.vue'), meta: { title: '挂号收费', role: 'CASHIER' } },
        { path: 'cashier-workbench', name: 'AdminCashierWorkbench', component: () => import('../views/admin/CashierWorkbench.vue'), meta: { title: '收费员工作台', role: 'CASHIER' } },
        { path: 'exam-pending', name: 'AdminExamPending', component: () => import('../views/admin/ExamPending.vue'), meta: { title: '医技申请' } },
        { path: 'dispense', name: 'AdminDispense', component: () => import('../views/admin/Dispense.vue'), meta: { title: '药房发药' } },
      ]
    },

    // ========== 挂号收费模块 ==========
    {
      path: '/registration',
      component: () => import('../layouts/RegistrationLayout.vue'),
      meta: { requiresAuth: true, role: 'CASHIER' },
      children: [
        { path: '', redirect: '/registration/onsite-registration' },
        { path: 'onsite-registration', name: 'OnsiteRegistration', component: () => import('../views/registration/OnsiteRegistration.vue'), meta: { title: '窗口挂号' } },
        { path: 'registration-record', name: 'RegistrationRecord', component: () => import('../views/registration/RegistrationRecord.vue'), meta: { title: '窗口退号' } },
        { path: 'expense-charge', name: 'ExpenseCharge', component: () => import('../views/registration/ExpenseCharge.vue'), meta: { title: '收费' } },
        { path: 'expense-refund', name: 'ExpenseRefund', component: () => import('../views/registration/ExpenseRefund.vue'), meta: { title: '退费' } },
        { path: 'expense-manage', name: 'ExpenseManage', component: () => import('../views/registration/ExpenseManage.vue'), meta: { title: '费用记录' } },
      ]
    },
  ]
})

// 路由守卫
router.beforeEach((to, from, next) => {
  if (to.fullPath !== from.fullPath) {
    cancelRequestGroup('hospital')
    cancelRequestGroup('ct-backend')
    cancelRequestGroup('ct-python')
    cancelRequestGroup('ct-blob')
  }
  routeGuard(to, from, next)
})

export default router
