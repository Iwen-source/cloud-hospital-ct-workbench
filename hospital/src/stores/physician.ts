import { defineStore } from 'pinia'
import { ref } from 'vue'

export const usePhysicianStore = defineStore('physician', () => {
  const recordId = ref('')
  const appointmentId = ref('')
  const patientInfo = ref<any>(null)
  const aiAssist = ref<any>(null)

  function setRecordInfo(data: { recordId: string; appointmentId: string; patientInfo: any }) {
    const contextChanged = appointmentId.value && appointmentId.value !== data.appointmentId
    recordId.value = data.recordId
    appointmentId.value = data.appointmentId
    patientInfo.value = data.patientInfo
    if (contextChanged) {
      aiAssist.value = null
    }
  }

  function mergePatientInfo(data: any) {
    patientInfo.value = {
      ...(patientInfo.value || {}),
      ...(data || {})
    }
  }

  function clearRecordInfo() {
    recordId.value = ''
    appointmentId.value = ''
    patientInfo.value = null
    aiAssist.value = null
  }

  function setAiAssist(data: any) {
    aiAssist.value = data
  }

  return {
    recordId,
    appointmentId,
    patientInfo,
    aiAssist,
    setRecordInfo,
    mergePatientInfo,
    setAiAssist,
    clearRecordInfo
  }
})
