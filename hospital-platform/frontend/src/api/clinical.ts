import request from './request'
import type {
  ApiResponse,
  MedicalRecord,
  MedicalRecordCreateRequest,
  Prescription,
  PrescriptionAddRequest,
  ExamOrder,
  ExamOrderAddRequest,
  ExamItem,
  DrugItem,
  Disease,
  AIDiagnosisRequest,
  AIDiagnosisResponse,
  AISession,
  AIMessage,
  AIChatResponse,
  TriageRequest,
  TriageResponse,
  TriageStatusResponse,
  ClinicalAiAssistResponse
} from '../types'
import type { PageData } from '../types'

// ============ AI辅助 ============
export const getAIDiagnosisSuggest = (data: AIDiagnosisRequest) =>
  request.post<ApiResponse<AIDiagnosisResponse>>('/clinical-service/ai/diagnosis-suggest', data)

export const sendTriageMessage = (data: TriageRequest) =>
  request.post<ApiResponse<TriageResponse>>('/clinical-service/ai/triage/respond', data)

export const getTriageStatus = () =>
  request.get<ApiResponse<TriageStatusResponse>>('/clinical-service/ai/triage/status')

export const getClinicalAiAssist = (appointmentId: string, config?: any) =>
  request.get<ApiResponse<ClinicalAiAssistResponse>>(`/clinical-service/ai/clinical-assist/${appointmentId}`, config)

export const generateClinicalAiAssist = (data: any, config?: any) =>
  request.post<ApiResponse<ClinicalAiAssistResponse>>('/clinical-service/ai/clinical-assist', data, config)

export const generatePrescriptionAi = (data: any, config?: any) =>
  request.post<ApiResponse<any>>('/clinical-service/ai/prescription/generate', data, config)

export const checkPrescriptionAiStock = (data: any, config?: any) =>
  request.post<ApiResponse<any>>('/clinical-service/ai/prescription/check-stock', data, config)

export const checkPrescriptionAiRisk = (data: any, config?: any) =>
  request.post<ApiResponse<any>>('/clinical-service/ai/prescription/check-risk', data, config)

export const getCtMedicalRecordContext = (caseId: string) =>
  request.get<ApiResponse<any>>(`/ct-service/api/medical-records/${caseId}`, {
    skipErrorHandler: true
  } as any)

export const getCtWorkbenchRecordContext = (recordId: string) =>
  request.get<ApiResponse<any>>(`/ct-service/api/workbench/records/${recordId}`, {
    skipErrorHandler: true
  } as any)

export const getRecordImagingContext = (recordId: string, config?: any) =>
  request.get<ApiResponse<any>>(`/clinical-service/records/${recordId}/imaging-context`, config)

// ============ 患者 - 病历查询 ============
export const getPatientRecords = (patientId: string, page?: number, size?: number) =>
  request.get<ApiResponse<PageData<MedicalRecord>>>(`/clinical-service/record/${patientId}`, {
    params: { page, size }
  })

// ============ 处方 ============
export const getPrescriptions = (recordId: string) =>
  request.get<ApiResponse<Prescription[]>>(`/clinical-service/prescription/list/${recordId}`)

export const getPrescriptionTotal = (recordId: string) =>
  request.get<ApiResponse<number>>(`/clinical-service/prescription/total/${recordId}`)

// ============ 检查项目 ============
export const getExamOrders = (recordId: string) =>
  request.get<ApiResponse<PageData<ExamOrder>>>(`/clinical-service/exam-orders/${recordId}`)

export const getExamOrderTotal = (recordId: string) =>
  request.get<ApiResponse<number>>(`/clinical-service/exam-orders/total/${recordId}`)

// ============ 医生 - 病历管理 ============
export const createMedicalRecord = (data: MedicalRecordCreateRequest, config?: any) =>
  request.post<ApiResponse<MedicalRecord>>('/clinical-service/record/save', data, config)

export const updateMedicalRecord = (data: any) =>
  request.put<ApiResponse>('/clinical-service/record/update', data)

export const getRecordByAppointment = (appointmentId: string, config?: any) =>
  request.get<ApiResponse<MedicalRecord>>(`/clinical-service/record/appointment/${appointmentId}`, config)

// ============ 处方 ============
export const addPrescription = (data: PrescriptionAddRequest) =>
  request.post<ApiResponse>('/clinical-service/prescription/add', data)

// ============ 检查申请 ============
export const addExamOrder = (data: ExamOrderAddRequest) =>
  request.post<ApiResponse>('/clinical-service/exam-order/add', data)

// ============ 药品管理 (Admin) ============
export const getDrugStocks = (page?: number, size?: number) =>
  request.get<ApiResponse<PageData<DrugItem>>>('/clinical-service/drug-stocks/query', {
    params: { page, size }
  })

export const updateDrugStock = (data: DrugItem) =>
  request.post<ApiResponse>('/clinical-service/drug-stocks/update', data)

export const addDrug = (data: DrugItem) =>
  request.post<ApiResponse>('/clinical-service/admin/drug', data)

export const deleteDrug = (drugId: string) =>
  request.delete<ApiResponse>(`/clinical-service/drug/${drugId}`)

// ============ 检查项目选项 ============
export const getExamItems = () =>
  request.get<ApiResponse<ExamItem[]>>('/clinical-service/exam-items/list')

export const getExamItemsByType = (examType: string) =>
  request.get<ApiResponse<ExamItem[]>>('/clinical-service/exam-items/list/by-type', {
    params: { examType }
  })

// 根据医生类型获取检查项目
export const getExamItemsByDoctorType = (doctorType: string) => {
  const examTypeMap: Record<string, string | null> = {
    'IMAGING': 'IMAGING',
    'TREATMENT': 'TREATMENT',
    'LAB': 'LAB',
    'OUTPATIENT': null,
    'PHARMACY': null
  }
  const examType = examTypeMap[doctorType]
  if (examType) {
    return getExamItemsByType(examType)
  }
  return getExamItems()
}

// ============ 疾病列表 ============
export const getDiseaseList = () =>
  request.get<ApiResponse<Disease[]>>('/clinical-service/disease/list')

// ============ 医技申请（检查/检验/处置） ============
export const getPendingExamOrders = (doctorType: string) =>
  request.get<ApiResponse<any[]>>('/clinical-service/exam-orders/pending', {
    params: { doctorType }
  })

export const getExamOrderList = (doctorType: string, status?: string) =>
  request.get<ApiResponse<any[]>>('/clinical-service/exam-orders/list', {
    params: { doctorType, status }
  })

export const getExamOrdersByRecordId = (recordId: string) =>
  request.get<ApiResponse<any[]>>(`/clinical-service/exam-orders/${recordId}`)

export const updateExamOrderStatus = (data: { examOrderId: string; status: string; remark?: string }) =>
  request.put<ApiResponse>('/clinical-service/exam-order/status', data)

export const submitExamResult = (data: { 
  examOrderId: string; 
  result: string; 
  resultEmployeeId: string;
  examPosition?: string;
  remark?: string;
}) =>
  request.put<ApiResponse>('/clinical-service/exam-order/result', data)

// ============ 发药 ============
export const getPendingDispense = () =>
  request.get<ApiResponse<any[]>>('/clinical-service/prescription/pending-dispense')

export const dispensePrescription = (data: { prescriptionId: string; dispensedBy: string }) =>
  request.put<ApiResponse>('/clinical-service/prescription/dispense', data)

// ============ AI会话 ============
export const getAISessions = (userId: string, sessionId: string, sessionType: string, page?: number, size?: number) =>
  request.get<ApiResponse<{ content: AISession[]; total: number }>>(
    `/ai-gateway-service/sessions/${userId}/${sessionId}/${sessionType}`,
    { params: { page, size } }
  )

export const getAIMessages = (sessionId: string) =>
  request.get<ApiResponse<AIMessage[]>>(`/ai-gateway-service/session/${sessionId}/messages`)

export const sendAIChat = (data: { question: string; sessionId: string; stream: boolean }) =>
  request.post<ApiResponse<AIChatResponse>>('/', data)
