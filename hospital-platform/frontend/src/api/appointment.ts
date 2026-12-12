import request from './request'
import type {
  ApiResponse,
  Schedule,
  ScheduleCreateBatchRequest,
  ScheduleCreateResponse,
  BookingRequest,
  BookingResponse,
  Appointment,
  WaitingPatient,
  Doctor,
  Department,
  RegistLevel,
  BookingScheduleQuery,
  BookingSchedulePage,
  PageData,
  ScheduleAiDraftResponse,
  PendingAppointment,
  SettlementVO,
  PayRequest,
  PayResponse,
  RefundRequest,
  RefundResponse
} from '../types'

// ============ 排班管理 (Admin) ============
export const createScheduleBatch = (data: ScheduleCreateBatchRequest) =>
  request.post<ApiResponse<ScheduleCreateResponse>>('/appointment-service/admin/schedule/create', data)

export const createAiScheduleDraft = (data: { startDate: string; endDate: string; deptIds?: string[]; minDoctorsPerSlot?: number }) =>
  request.post<ApiResponse<ScheduleAiDraftResponse>>('/appointment-service/admin/schedule/ai-draft', data)

export const saveAiScheduleDraft = (data: { mergeMode: string; draftSchedules: any[] }) =>
  request.post<ApiResponse<{ savedCount: number; skippedCount: number; mergeMode: string }>>('/appointment-service/admin/schedule/ai-save', data)

export const getScheduleList = () =>
  request.get<ApiResponse<PageData<Schedule>>>('/appointment-service/admin/schedule/list')

export const deleteSchedule = (scheduleId: string) =>
  request.delete<ApiResponse>(`/appointment-service/admin/schedule/${scheduleId}`)

export const updateSchedule = (scheduleId: string, data: any) =>
  request.put<ApiResponse>(`/appointment-service/admin/schedule/${scheduleId}`, data)

// ============ 医生管理 (Admin) ============
export const getDoctorList = () =>
  request.get<ApiResponse<Doctor[]>>('/appointment-service/admin/doctor/list')

export const getDeptList = () =>
  request.get<ApiResponse<Department[]>>('/appointment-service/admin/dept/list')

// ============ 挂号级别 ============
export const getRegistLevelList = () =>
  request.get<ApiResponse<RegistLevel[]>>('/appointment-service/regist-level/list')

export const getRegistLevelByTitle = (doctorTitle: string) =>
  request.get<ApiResponse<RegistLevel[]>>('/appointment-service/regist-level/list/by-title', {
    params: { doctorTitle }
  })

// ============ 患者挂号 ============
export const bookAppointment = (data: BookingRequest) =>
  request.post<ApiResponse<BookingResponse>>('/appointment-service/booking/book', data)

export const getMyAppointments = (patientId: string) =>
  request.get<ApiResponse<PageData<Appointment>>>(`/appointment-service/booking/appointment`, {
    params: { patientId }
  })

export const getBookingList = (params?: BookingScheduleQuery) =>
  request.get<ApiResponse<BookingSchedulePage>>('/appointment-service/booking/list', { params })

export const cancelAppointment = (appointmentId: string) =>
  request.put<ApiResponse>('/appointment-service/booking/cancel', { appointmentId })

// ============ 医生叫号 ============
export const callPatient = (data: { scheduleId: string; appointmentId: string }) =>
  request.put<ApiResponse>('/appointment-service/status/call', data)

export const finishConsultation = (appointmentId?: string) =>
  request.put<ApiResponse>('/appointment-service/status/finish', null, {
    params: { appointmentId }
  })

export const getWaitingList = (doctorId: string) =>
  request.get<ApiResponse<WaitingPatient[]>>('/appointment-service/doctor/list', {
    params: { doctorId }
  })

export const getAllPatientList = (doctorId: string) =>
  request.get<ApiResponse<WaitingPatient[]>>('/appointment-service/doctor/list/all', {
    params: { doctorId }
  })

export const walkInAppointment = (data: { scheduleId: string; patientId?: string; idCardNo?: string; patientName?: string }) =>
  request.post<ApiResponse>('/appointment-service/booking/walk-in', data)

// ============ 付费功能 ============
export const getPendingSettlements = () =>
  request.get<ApiResponse<PendingAppointment[]>>('/appointment-service/settlement/pending')

export const paySettlement = (data: PayRequest) =>
  request.post<ApiResponse<PayResponse>>('/appointment-service/settlement/pay', data)

export const refundSettlement = (data: RefundRequest) =>
  request.post<ApiResponse<RefundResponse>>('/appointment-service/settlement/refund', data)

export const getSettlementRecords = (appointmentId: string) =>
  request.get<ApiResponse<SettlementVO[]>>(`/appointment-service/settlement/record/${appointmentId}`)

export const getPatientSettlementHistory = (patientId: string) =>
  request.get<ApiResponse<SettlementVO[]>>(`/appointment-service/settlement/patient/${patientId}`)

export const querySettlementRecords = (params?: { patientName?: string; patientId?: string; page?: number; size?: number }) =>
  request.get<ApiResponse<PageData<SettlementVO>>>('/appointment-service/settlement/query', { params })
