import { defineStore } from 'pinia'

export type LesionSource = 'ai' | 'doctor' | 'hybrid'
export type LesionRiskLevel = 'low' | 'medium' | 'high' | 'undetermined'

export interface Lesion {
  id: string
  lesionNo: number
  label: string
  source: LesionSource
  riskLevel: LesionRiskLevel
  plane?: string
  sliceIndex?: number
  x?: number
  y?: number
  w?: number
  h?: number
  confidence?: number
  createdAt: string
  updatedAt: string
}

export const useLesionStore = defineStore('lesion', {
  state: () => ({
    lesionList: [] as Lesion[],
    selectedLesionId: null as string | null,
    nextLesionNo: 1
  }),
  actions: {
    addLesion(payload: Partial<Lesion> = {}) {
      const lesionNo = this.nextLesionNo++
      const now = new Date().toISOString()
      const lesion: Lesion = {
        id: payload.id || `lesion-${Date.now()}-${lesionNo}`,
        lesionNo,
        label: payload.label || `Lesion #${lesionNo}`,
        source: payload.source || 'doctor',
        riskLevel: payload.riskLevel || 'undetermined',
        plane: payload.plane,
        sliceIndex: payload.sliceIndex,
        x: payload.x,
        y: payload.y,
        w: payload.w,
        h: payload.h,
        confidence: payload.confidence,
        createdAt: payload.createdAt || now,
        updatedAt: now
      }
      this.lesionList.push(lesion)
      this.selectedLesionId = lesion.id
      return lesion
    },
    updateLesion(id: string, patch: Partial<Lesion>) {
      const index = this.lesionList.findIndex((item) => item.id === id)
      if (index < 0) return null
      this.lesionList[index] = {
        ...this.lesionList[index],
        ...patch,
        id,
        updatedAt: new Date().toISOString()
      }
      return this.lesionList[index]
    },
    selectLesion(id: string | null) {
      this.selectedLesionId = id
    }
  }
})
