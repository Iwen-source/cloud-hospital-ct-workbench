<template>
  <div
    class="app-shell"
    :class="{
      'right-panel-open': store.assistantPanelVisible,
      'nav-collapsed': store.navCollapsed
    }"
  >
    <AppHeader>
      <template #contextAction>
        <slot name="header-context-action" />
      </template>
    </AppHeader>
    <div class="app-body" :class="{ 'settings-mode': store.activeModule === 'settings' }">
      <SideNav />
      <StudySidebar v-if="store.activeModule !== 'settings'" />
      <SettingsWorkspace v-if="store.activeModule === 'settings'" />
      <ImagingWorkspace v-else-if="['imaging', 'workspace'].includes(store.activeModule)" />
      <MedicalRecordWorkspace v-else-if="store.activeModule === 'record'" />
      <ToolsWorkspace v-else-if="store.activeModule === 'tools'" />
      <main v-else class="workspace module-placeholder">
        <section class="settings-panel module-panel">
          <div class="settings-panel-header">
            <div>
              <h2>{{ moduleMeta.title }}</h2>
              <p>{{ moduleMeta.description }}</p>
            </div>
            <el-tag type="info">建设中</el-tag>
          </div>
          <el-empty :description="moduleMeta.empty" />
        </section>
      </main>
      <AiAssistantPanel />
    </div>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, watch } from 'vue'
import { useRoute } from 'vue-router'
import AppHeader from './components/AppHeader.vue'
import AiAssistantPanel from './components/ai/ImagingAiPanel.vue'
import ImagingWorkspace from './components/imaging/ImagingWorkspace.vue'
import MedicalRecordWorkspace from './components/record/MedicalRecordWorkspace.vue'
import SettingsWorkspace from './components/settings/SettingsWorkspace.vue'
import SideNav from './components/SideNav.vue'
import StudySidebar from './components/StudySidebar.vue'
import ToolsWorkspace from './components/ToolsWorkspace.vue'
import { useWorkstationStore } from './stores/workstation'
import { useAiAssistantStore } from './stores/aiAssistant'
import { useMedicalRecordStore } from './stores/medicalRecord'
import { cancelRequestGroup, isRequestCanceled } from '../../api/requestControl'

const store = useWorkstationStore()
const ai = useAiAssistantStore()
const record = useMedicalRecordStore()
const route = useRoute()

const moduleMap = {
  patient: {
    title: '患者信息',
    description: '展示当前患者基本信息、历史病历和历史影像。',
    empty: '请先打开数据库病历；患者详情页将在第二阶段补齐。'
  },
  study: {
    title: '检查信息',
    description: '展示检查申请、DICOM 序列、影像参数和设备信息。',
    empty: '请先打开数据库病历；检查详情页将在第二阶段补齐。'
  },
  tools: {
    title: '影像工具',
    description: '集中管理分割、伪影检测、导出和标注工具。',
    empty: '当前工具入口仍保留在左侧图像调节卡片中。'
  },
  stats: {
    title: '统计分析',
    description: '统计读片任务、AI 使用、报告状态和质控指标。',
    empty: '统计页将在接入真实任务队列后启用。'
  }
}
const moduleMeta = computed(() => moduleMap[store.activeModule] || moduleMap.patient)

function stopInteractive3dBeacon() {
  if (!store.trameRunning) return
  const url = `${store.pythonBase.replace(/\/$/, '')}/api/trame/stop-beacon?port=9590`
  const token = localStorage.getItem('token')
  fetch(url, {
    method: 'POST',
    keepalive: true,
    headers: token ? { Authorization: token.startsWith('Bearer ') ? token : `Bearer ${token}` } : {}
  }).catch(() => {})
}

function releaseWorkbenchResources() {
  store.cancelActiveRequests('workbench-unload')
  cancelRequestGroup('ct-backend')
  cancelRequestGroup('ct-python')
  cancelRequestGroup('ct-blob')
  stopInteractive3dBeacon()
}

onMounted(async () => {
  window.addEventListener('beforeunload', releaseWorkbenchResources)
  try {
    await store.loadConfig()
    await store.checkPython()
    await ai.loadModels()
    await store.searchRecords().catch(() => {})
    const queryRecordId = route.query.recordId || route.query.medicalRecordId
    const queryPatientId = route.query.patientId
    const hasEntryIds = queryPatientId && (route.query.studyId || queryRecordId || route.query.examOrderId || route.query.appointmentId)
    if (hasEntryIds) {
      await store.openEntryContext({
        patientId: queryPatientId,
        appointmentId: route.query.appointmentId,
        recordId: queryRecordId,
        examOrderId: route.query.examOrderId,
        studyId: route.query.studyId || route.query.imagingStudyId,
        seriesId: route.query.seriesId,
        caseId: route.query.caseId
      })
    } else if (queryRecordId) {
      await store.openRecord(queryRecordId)
    } else if (queryPatientId) {
      await store.openPatientImaging(queryPatientId)
    }
    await store.loadCases()
  } catch (error) {
    if (!isRequestCanceled(error)) {
      console.warn('[ct] app init failed', error)
    }
  }
})

watch(
  () => store.currentRecord?.recordId,
  (newRecordId, oldRecordId) => {
    if (newRecordId && newRecordId !== oldRecordId) {
      record.loadFromWorkbenchContext(store.currentRecordContext)
      ai.resetAiSessionForRecord(store.currentRecordContext)
    } else if (!newRecordId && oldRecordId) {
      ai.clearMessages()
      ai.sessionId = null
      ai.currentRecordId = null
      ai.currentStudyId = null
      ai.currentPatientId = null
      ai.context = null
    }
  }
)

onBeforeUnmount(() => {
  window.removeEventListener('beforeunload', releaseWorkbenchResources)
  releaseWorkbenchResources()
})
</script>
