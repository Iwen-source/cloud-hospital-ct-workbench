import request from './request'
import type { ApiResponse } from '../types'

export interface AdminDashboardStats {
  doctorCount: number | null
  todayScheduleCount: number | null
  drugCount: number | null
  todayAppointmentCount: number | null
}

export const getAdminDashboardStats = (date?: string) =>
  request.get<ApiResponse<AdminDashboardStats>>('/appointment-service/admin/dashboard/stats', {
    params: { date }
  })
