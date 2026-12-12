// 通用响应结构
export interface ApiResponse<T = any> {
  code: number
  message: string
  data: T
}

// 分页响应
export interface PageData<T> {
  content: T[]
  total: number
  page: number
  size: number
  totalPages?: number
}

// 用户类型
export type UserType = 'PATIENT' | 'DOCTOR' | 'ADMIN' | 'CASHIER'

// 医生子类型
export type DoctorSubtype = 'OUTPATIENT' | 'IMAGING' | 'LAB' | 'TREATMENT' | 'PHARMACY'

// 登录请求
export interface LoginRequest {
  phone?: string
  username?: string
  password: string
}

// 登录响应
export interface LoginResponse {
  token: string
  realName?: string
  userType?: string
  doctorType?: DoctorSubtype | string
}

// 患者注册
export interface PatientRegisterRequest {
  phone: string
  password: string
  realName: string
  idCardNo: string
  userType: string
}

export interface PatientProfile {
  patientId?: string | number
  phone?: string
  realName?: string
  patientName?: string
  idCardNo?: string
  emergencyContact?: string
  allergyHistory?: string
  pastHistory?: string
  familyHistory?: string
  currentMedication?: string
  chronicDisease?: string
  birthday?: string
  age?: number
  gender?: string
  heightCm?: number
  weightKg?: number
  bloodType?: string
  homeAddress?: string
  remark?: string
  status?: string
}

export interface PatientUpdateRequest {
  patientName?: string
  phone?: string
  emergencyContact?: string
  allergyHistory?: string
  pastHistory?: string
  familyHistory?: string
  currentMedication?: string
  chronicDisease?: string
  birthday?: string
  gender?: string
  heightCm?: number
  weightKg?: number
  bloodType?: string
  homeAddress?: string
  remark?: string
}

// 结算类别
export interface SettleCategory {
  id: number
  settleCode: string
  settleName: string
  sequenceNo: number
}

// 挂号级别
export interface RegistLevel {
  id: string
  registCode: string
  registName: string
  registFee: number
  registQuota: number
}

// 疾病
export interface Disease {
  id: number
  diseaseCode: string
  diseaseName: string
  diseaseIcd: string
  diseaseCategory: string
}

// 排班
export interface Schedule {
  scheduleId: string
  workDate: string
  weekDay: string
  timeSlot: string
  timeSlotDesc: string
  totalQuota: number
  remainQuota: number
  status: string
  doctorId: string
  doctorName: string
  doctorTitle: string
  deptId: string
  deptName: string
  deptParentName: string
  registLevelId: string
  registName: string
  registFee: number
}

export interface BookingScheduleQuery {
  page?: number
  size?: number
  departmentId?: string
  doctorId?: string
  scheduleDate?: string
  sortBy?: 'date' | 'fee' | 'level' | 'remainingQuota'
  sortOrder?: 'asc' | 'desc'
}

export interface BookingSchedulePage extends PageData<Schedule> {
  departments?: Array<{
    deptId: string
    deptName: string
    children?: any[]
  }>
  doctors?: Array<{
    doctorId: string
    doctorName: string
    title?: string
    deptId: string
  }>
  sortBy?: 'date' | 'fee' | 'level' | 'remainingQuota'
  sortOrder?: 'asc' | 'desc'
}

// 批量创建排班
export interface ScheduleCreateBatchRequest {
  doctorId: string
  doctorName: string
  deptId: string
  deptName: string
  startDate: string
  endDate: string
  weekDays?: string
  timeSlot: string
  totalQuota: number
  registLevelId?: string
}

export interface ScheduleCreateResponse {
  totalDays: number
  createdCount: number
  skippedCount: number
  schedules: Array<{
    scheduleId: string
    workDate: string
    weekDay: string
    timeSlot: string
  }>
}

export interface ScheduleDraftItem {
  doctorId: string
  doctorName: string
  doctorTitle?: string
  doctorType?: string
  deptId: string
  deptName: string
  workDate: string
  timeSlot: string
  timeSlotDesc: string
  totalQuota: number
  registLevelId?: number
  reason?: string
}

export interface ScheduleAiDraftResponse {
  summary: string
  warnings: string[]
  unmetDemands: string[]
  draftSchedules: ScheduleDraftItem[]
  existingSchedules: Schedule[]
  disclaimer: string
  available?: boolean
  message?: string
  mock?: boolean
}

// 预约挂号
export interface BookingRequest {
  scheduleId: string
  patientId: string
  registLevelId?: number
  settleCategoryId?: number
  isBook?: string
  registMethod?: string
}

// 预约响应
export interface BookingResponse {
  appointment_id: string
  patient_name: string
  doctor_name: string
  dept_name: string
  schedule_date: string
  time_period: string
  registMoney?: number
}

export interface TriageMessage {
  role: 'assistant' | 'user'
  content: string
}

export interface TriageDepartmentOption {
  deptId: string
  deptName: string
  description?: string
}

export interface TriageRequest {
  step: number
  symptomDescription: string
  discomfortLocation: string
  durationText: string
  additionalDetails?: string
  messages: TriageMessage[]
  departments?: TriageDepartmentOption[]
}

export interface TriageRecommendation {
  departmentName?: string
  departmentId?: string
  reason?: string
  riskLevel?: 'HIGH' | 'MEDIUM' | 'LOW'
  riskLabel?: string
  riskReason?: string
  urgencyLevel?: 'EMERGENCY' | 'URGENT' | 'SOON' | 'ROUTINE'
  suggestedVisitTime?: string
  recommendedRegistrationLevel?: 'EMERGENCY' | 'SPECIALIST' | 'ASSOCIATE_SPECIALIST' | 'GENERAL'
  registrationReason?: string
  emergencySuggested?: boolean
  emergencyWarnings?: string[]
  preselectable?: boolean
}

export interface TriageResponse {
  reply: string
  stage: 'ASKING' | 'ANALYZING' | 'RECOMMENDED' | 'EMERGENCY'
  questionsToAsk: string[]
  followUpQuestions: string[]
  emergencyWarnings: string[]
  recommendedDepartmentName?: string
  recommendedDepartmentId?: string
  reason?: string
  riskLevel?: 'HIGH' | 'MEDIUM' | 'LOW'
  riskLabel?: string
  riskReason?: string
  urgencyLevel?: 'EMERGENCY' | 'URGENT' | 'SOON' | 'ROUTINE'
  suggestedVisitTime?: string
  recommendedRegistrationLevel?: 'EMERGENCY' | 'SPECIALIST' | 'ASSOCIATE_SPECIALIST' | 'GENERAL'
  registrationReason?: string
  emergencySuggested?: boolean
  recommendation?: TriageRecommendation
  disclaimer: string
  mock?: boolean
}

export interface TriageStatusResponse {
  purpose: string
  enabled: boolean
  configured: boolean
  available: boolean
  model: string
  provider: string
  message: string
}

// 预约记录
export interface Appointment {
  appointmentId: string
  appointmentNo: string
  doctorName: string
  deptName: string
  workDate: string
  timeSlot: string
  status: string
  visitNumber: number
  bookedAt: string
  patientName?: string
  sourceType?: string
  callTime?: string
  caseNumber?: string
  registLevelName?: string
  settleCategoryName?: string
  registMethod?: string
  registMoney?: number
}

// 待诊列表项
export interface WaitingPatient {
  appointmentId: string
  scheduleId: string
  patientId: string
  patientName: string
  visitNumber: number
  status: string
  sourceType: string
  bookedAt: string
  callTime?: string
  workDate: string
}

export interface ClinicalAiAssistResponse {
  recordId: string
  appointmentId: string
  summary: string
  presentIllnessDraft: string
  diagnosisSuggestions: string[]
  treatmentSuggestions: string[]
  prescriptionSuggestions: string[]
  followUpSuggestions: string[]
  missingInfo: string[]
  riskAlerts: string[]
  ctSummary: string
  disclaimer: string
  diagnosisAvailable?: boolean
  diagnosisMessage?: string
  diagnosisMock?: boolean
  prescriptionAvailable?: boolean
  prescriptionMessage?: string
  prescriptionMock?: boolean
  mock?: boolean
  context?: any
}

// 病历
export interface MedicalRecord {
  recordId: string
  appointmentId: string
  patientId: string
  patientName: string
  doctorId: string
  doctorName: string
  chiefComplaint: string
  presentIllness: string
  pastHistory: string
  diagnosis: string
  aiSuggestion: any
  status: string
  createdAt?: string
  updatedAt?: string
  prescriptions: Prescription[]
  examOrders: ExamOrder[]
  presentTreat?: string
  allergy?: string
  physique?: string
  proposal?: string
  careful?: string
  cure?: string
  diseases?: Disease[]
}

// 创建病历
export interface MedicalRecordCreateRequest {
  appointmentId: string
  chiefComplaint: string
  presentIllness: string
  pastHistory: string
  diagnosis: string
  aisuggestion: any
  status: string
  doctorId: string
  doctorName: string
  patientId: string
  patientName: string
  presentTreat?: string
  allergy?: string
  physique?: string
  proposal?: string
  careful?: string
  cure?: string
  diseaseIds?: number[]
}

// 处方
export interface Prescription {
  prescriptionId: string
  recordId: string
  drugId: string
  drugName: string
  dosage: string
  frequency: string
  usageInstruction: string
  daysSupply: number
  quantity: number
  price: number
  specification: string
  unit: string
  totalAmount: number
}

// 添加处方
export interface PrescriptionAddRequest {
  recordId: string
  drugId: string
  dosage?: string
  frequency?: string
  usageInstruction?: string
  daysSupply?: number
  quantity?: number
}

// 检查项目（返回）
export interface ExamOrder {
  examOrderId: string
  recordId: string
  examItemId: number
  itemName: string
  bodyPart: string
  examNotes: string
  status: string
  orderedAt: string
  resultSummary: string
  price: number
  preparation: string
}

// 添加检查申请
export interface ExamOrderAddRequest {
  recordId: string
  examItemId: number
  examNotes?: string
  examPosition?: string
  remark?: string
}

// 检查项目选项
export interface ExamItem {
  examItemId: number
  examName: string
  bodyPart: string
  price: number
  preparation: string
  examType?: string
}

// 药品
export interface DrugItem {
  drugId: string
  drugName: string
  specification: string
  unit: string
  drugStock: number
  price: number
  manufacturer: string
  drugCode?: string
  drugType?: string
  drugDosage?: string
  genericName?: string
  approvalNumber?: string
  indication?: string
  usageInstructionDefault?: string
  contraindication?: string
  allergyRisk?: string
  precautions?: string
  stockWarningThreshold?: number
  stockStatus?: string
  isPrescription?: boolean
  isAntibiotic?: boolean
  enabled?: boolean
  sPrescription?: boolean
}

// 科室
export interface Department {
  deptId: string
  deptName: string
  description?: string
}

export interface Doctor {
  doctorId: string
  doctorName: string
  title: string
  doctorType?: string
  deptId: string
  deptName: string
  phone?: string
}

// AI诊断建议请求
export interface AIDiagnosisRequest {
  symptoms: string
  examResults: string
}

// AI诊断建议响应
export interface AIDiagnosisResponse {
  suggestions: string[]
}

// AI会话
export interface AISession {
  sessionId: string
  title: string
  sessionType: string
  createdAt: string
  lastActive: string
}

// AI消息
export interface AIMessage {
  role: 'USER' | 'ASSISTANT'
  content: string
  createdAt: string
}

// AI对话请求
export interface AIChatRequest {
  question: string
  sessionId: string
  stream: boolean
}

// AI对话响应
export interface AIChatResponse {
  sessionId: string
  answer: string
  references: string[]
}

// ============ 付费功能相关类型 ============

// 结算类型
export type SettlementType = 'REGISTRATION' | 'EXAMINATION' | 'DRUG'

// 支付方式
export type SettlementMethod = 'CASH' | 'CARD' | 'WECHAT' | 'ALIPAY' | 'MEDICAL'

// 结算状态
export type SettlementStatus = 'PAID' | 'REFUNDED' | 'UNPAID' | 'CANCELLED'

// 结算记录对象
export interface SettlementVO {
  settlementId: string
  appointmentId: string
  patientId: string
  patientName?: string
  settlementType: SettlementType
  settlementTypeName: string
  feeItemName?: string
  amount: number
  settlementMethod: SettlementMethod | null
  settlementMethodName: string
  settlementTime: string | null
  operatorId: string
  status: SettlementStatus
  refundTime: string | null
  refundReason: string | null
  createdAt: string
}

// 待收费列表项
export interface PendingAppointment {
  appointmentId: string
  patientId: string
  patientName: string
  doctorName: string
  deptName: string
  workDate: string
  registMoney: number
  registMethod: string
  registrationPaid: boolean
  examinationPaid: boolean
  drugPaid: boolean
}

// 收费请求
export interface PayRequest {
  appointmentId: string
  settlementType: SettlementType
  amount: number
  settlementMethod?: SettlementMethod
  operatorId?: string
}

// 退费请求
export interface RefundRequest {
  settlementId: string
  refundReason?: string
  operatorId?: string
}

// 收费响应
export interface PayResponse {
  settlementId: string
  appointmentId: string
  settlementType: SettlementType
  amount: number
  status: SettlementStatus
  settlementTime: string
}

// 退费响应
export interface RefundResponse {
  settlementId: string
  status: SettlementStatus
  refundTime: string
  refundAmount: number
}
