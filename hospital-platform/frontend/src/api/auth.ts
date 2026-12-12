import request from './request'
import type { ApiResponse, LoginRequest, LoginResponse, PatientRegisterRequest, PatientUpdateRequest, PatientProfile, DoctorRegisterRequest, SettleCategory, Department } from '../types'

// ============ 患者 ============
export const patientRegister = (data: PatientRegisterRequest) =>
  request.post<ApiResponse>('/auth-service/patient/register', data)

export const patientLogin = (data: LoginRequest) =>
  request.post<ApiResponse<LoginResponse>>('/auth-service/patient/login', data, { skipErrorHandler: true } as any)

export const getPatientInfo = () =>
  request.get<ApiResponse<PatientProfile>>('/auth-service/patient/info')

export const patientUpdateInfo = (data: PatientUpdateRequest, config?: any) =>
  request.put<ApiResponse>('/auth-service/patient/update-info', data, config)

export const getPatientProfileById = (patientId: string | number, config?: any) =>
  request.get<ApiResponse<PatientProfile>>(`/auth-service/patient/profile/${patientId}`, config)

// ============ 医生 ============
export const doctorRegister = (data: DoctorRegisterRequest) =>
  request.post<ApiResponse>('/auth-service/doctor/register', data)

export const doctorLogin = (data: LoginRequest) =>
  request.post<ApiResponse<LoginResponse>>('/auth-service/doctor/login', data, { skipErrorHandler: true } as any)

// ============ 管理员 ============
export const adminLogin = (data: LoginRequest) =>
  request.post<ApiResponse<LoginResponse>>('/auth-service/admin/login', data, { skipErrorHandler: true } as any)

// ============ 挂号收费员 ============
export const cashierLogin = (data: LoginRequest) =>
  request.post<ApiResponse<LoginResponse>>('/auth-service/cashier/login', data, { skipErrorHandler: true } as any)

// ============ 通用 ============
export const getSettleCategoryList = () =>
  request.get<ApiResponse<SettleCategory[]>>('/auth-service/settle-category/list')

export const getAuthDeptList = () =>
  request.get<ApiResponse<Department[]>>('/auth-service/dept/list')
