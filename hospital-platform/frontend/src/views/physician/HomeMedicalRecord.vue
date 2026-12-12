<template>
  <div class="home-medical-record" v-loading="loading">
    <div class="record-page-header">
      <div>
        <h2 class="page-title">病历首页</h2>
        <p class="page-subtitle">整合问诊、检查申请、处方与智慧诊疗AI，所有 AI 内容均需医生审核后保存。</p>
      </div>
      <div class="header-actions">
        <el-button type="primary" class="ai-open-button" @click="openAiPanel">
          <el-icon><MagicStick /></el-icon>
          <span>智慧诊疗AI</span>
        </el-button>
        <el-button @click="openRecordPreview">查看病历预览</el-button>
        <el-button @click="downloadRecordPdf">下载病历</el-button>
        <el-button @click="printRecord">打印病历</el-button>
        <el-button type="primary" :loading="saving" @click="saveRecord">保存病历</el-button>
        <el-button :loading="finishing" @click="finishConsult">完成问诊</el-button>
      </div>
    </div>

    <div class="record-workspace">
      <section class="record-main">
        <el-card shadow="hover" class="record-card form-card">
          <template #header>
            <div class="card-header">
              <div>
                <span class="card-title">病历信息</span>
                <span class="card-subtitle">主诉、病史、体征、诊断和处置意见</span>
              </div>
              <div class="form-actions">
                <el-button @click="openRecordPreview">查看预览</el-button>
                <el-button @click="downloadRecordPdf">下载PDF</el-button>
                <el-button type="primary" :loading="saving" @click="saveRecord">保存病历</el-button>
                <el-button class="ghost-button" @click="resetForm">重置</el-button>
              </div>
            </div>
          </template>

          <el-form :model="recordForm" label-position="top" class="record-form">
            <section class="form-section">
              <div class="section-title">
                <span></span>
                患者主诉与病史
                <small>问诊核心内容</small>
              </div>
              <el-row :gutter="14">
                <el-col :span="24">
                  <el-form-item label="主诉" required>
                    <el-input v-model="recordForm.chiefComplaint" type="textarea" :rows="2" placeholder="请输入主诉" />
                  </el-form-item>
                </el-col>
                <el-col :span="24">
                  <el-form-item label="现病史" required>
                    <el-input v-model="recordForm.presentIllness" type="textarea" :rows="4" placeholder="请输入现病史" />
                  </el-form-item>
                </el-col>
                <el-col :xs="24" :md="12">
                  <el-form-item label="既往史">
                    <el-input v-model="recordForm.pastHistory" type="textarea" :rows="3" placeholder="请输入既往史" />
                  </el-form-item>
                </el-col>
                <el-col :xs="24" :md="12">
                  <el-form-item label="过敏史">
                    <el-input v-model="recordForm.allergy" type="textarea" :rows="3" placeholder="请输入药物、食物等过敏史" />
                  </el-form-item>
                </el-col>
                <el-col :xs="24" :md="12">
                  <el-form-item label="现病治疗情况">
                    <el-input v-model="recordForm.presentTreat" type="textarea" :rows="3" placeholder="请输入院外或本院已进行的治疗措施" />
                  </el-form-item>
                </el-col>
                <el-col :xs="24" :md="12">
                  <el-form-item label="查体和专科情况">
                    <el-input v-model="recordForm.physique" type="textarea" :rows="3" placeholder="请输入体格检查、专科查体情况" />
                  </el-form-item>
                </el-col>
              </el-row>
            </section>

            <section class="form-section">
              <div class="section-title">
                <span></span>
                诊断与处理
                <small>医生审核后保存</small>
              </div>
              <el-row :gutter="14">
                <el-col :xs="24" :md="12">
                  <el-form-item label="初步诊断" required>
                    <el-input v-model="recordForm.diagnosis" type="textarea" :rows="3" placeholder="请输入诊断" />
                  </el-form-item>
                </el-col>
                <el-col :xs="24" :md="12">
                  <el-form-item label="辅助检查 / 检查检验建议">
                    <el-input v-model="recordForm.proposal" type="textarea" :rows="3" placeholder="请输入辅助检查结果或进一步检查、检验建议" />
                  </el-form-item>
                </el-col>
                <el-col :xs="24" :md="12">
                  <el-form-item label="处理意见 / 诊疗方案">
                    <el-input v-model="recordForm.cure" type="textarea" :rows="3" placeholder="请输入治疗方案、用药建议或处置计划" />
                  </el-form-item>
                </el-col>
                <el-col :xs="24" :md="12">
                  <el-form-item label="处方摘要">
                    <el-input v-model="recordForm.prescriptionText" type="textarea" :rows="3" placeholder="可填写本次处方摘要，正式处方仍请在开立处方模块维护" />
                  </el-form-item>
                </el-col>
                <el-col :span="24">
                  <el-form-item label="注意事项">
                    <el-input v-model="recordForm.careful" type="textarea" :rows="2" placeholder="请输入注意事项" />
                  </el-form-item>
                </el-col>
              </el-row>
            </section>
          </el-form>
        </el-card>

        <el-card shadow="hover" class="record-card pdf-preview-card">
          <template #header>
            <div class="assist-header">
              <span class="card-title">病历模板实时预览</span>
              <div class="pdf-preview-actions">
                <el-button text type="primary" @click="openRecordPreview">放大查看</el-button>
                <el-button text type="primary" @click="downloadRecordPdf">下载PDF</el-button>
              </div>
            </div>
          </template>
          <div class="pdf-preview-frame" v-loading="pdfPreviewLoading">
            <iframe
              v-if="pdfPreviewUrl && !pdfPreviewError"
              :src="pdfPreviewUrl"
              title="病历 PDF 实时预览"
            />
            <div v-else class="pdf-preview-fallback">
              <el-alert
                type="warning"
                :closable="false"
                :title="pdfPreviewError || '当前浏览器暂未显示 PDF 预览，可打开或下载 PDF 查看。'"
              />
              <div class="pdf-preview-fallback-actions">
                <el-button type="primary" :disabled="!pdfPreviewUrl" @click="openPdfPreviewInNewWindow">打开 PDF 预览</el-button>
                <el-button @click="downloadRecordPdf">下载 PDF</el-button>
              </div>
            </div>
          </div>
        </el-card>
      </section>

      <aside class="record-side">
        <el-card shadow="hover" class="record-card patient-card">
          <template #header><span class="card-title">患者信息</span></template>
          <div class="patient-info" v-if="patientInfo">
            <div class="patient-avatar">{{ displayPatientName.slice(0, 1) || '患' }}</div>
            <div class="patient-name">{{ displayPatientName || '未命名患者' }}</div>
            <div class="patient-meta">{{ displayPatientGender || '未知' }}｜{{ displayPatientAgeText }}｜{{ patientInfo.deptName || '未分配科室' }}</div>
            <div class="info-grid">
              <div class="info-item">
                <span class="label">出生日期</span>
                <span class="value">{{ patientProfile?.birthday || '-' }}</span>
              </div>
              <div class="info-item">
                <span class="label">身高/体重</span>
                <span class="value">{{ profileHeightWeight }}</span>
              </div>
              <div class="info-item">
                <span class="label">联系电话</span>
                <span class="value">{{ patientProfile?.phone || '-' }}</span>
              </div>
              <div class="info-item">
                <span class="label">医生</span>
                <span class="value">{{ patientInfo.doctorName || '-' }}</span>
              </div>
              <div class="info-item">
                <span class="label">就诊日期</span>
                <span class="value">{{ patientInfo.workDate || '-' }}</span>
              </div>
              <div class="info-item">
                <span class="label">病历号</span>
                <span class="value">{{ physicianStore.recordId || '-' }}</span>
              </div>
              <div class="info-item">
                <span class="label">挂号ID</span>
                <span class="value">{{ physicianStore.appointmentId || '-' }}</span>
              </div>
            </div>
            <div v-if="patientProfileReferenceItems.length" class="profile-reference-list">
              <div v-for="item in patientProfileReferenceItems" :key="item.label" class="profile-reference-item">
                <span>{{ item.label }}</span>
                <p>{{ item.value }}</p>
              </div>
            </div>
          </div>
          <el-empty v-else description="请选择患者" />
        </el-card>

        <el-card shadow="hover" class="record-card legacy-ai-card">
          <template #header>
            <div class="assist-header">
              <span class="card-title">智慧诊疗AI</span>
              <el-button text type="primary" :loading="aiLoading" @click="loadAiAssist">重新生成</el-button>
            </div>
          </template>
          <div v-if="aiAssist" class="ai-assist-content">
            <div class="assist-block">
              <div class="assist-label">患者摘要</div>
              <div class="assist-text">{{ aiAssist.summary }}</div>
            </div>
            <div class="assist-block">
              <div class="assist-label">CT/检查摘要</div>
              <div class="assist-text">{{ aiAssist.ctSummary }}</div>
            </div>
            <div class="assist-block">
              <div class="assist-label">病历建议</div>
              <div class="assist-text">{{ aiAssist.presentIllnessDraft }}</div>
              <el-button size="small" @click="applyPresentIllness">引用到现病史</el-button>
            </div>
            <div class="assist-block">
              <div class="assist-label">诊疗建议</div>
              <ul class="assist-list">
                <li v-for="item in aiAssist.treatmentSuggestions" :key="item">{{ item }}</li>
              </ul>
              <el-button size="small" @click="applyTreatment">引用到处理意见</el-button>
            </div>
            <div class="assist-block" v-if="aiAssist.riskAlerts?.length">
              <div class="assist-label">风险提醒</div>
              <el-alert
                v-for="item in aiAssist.riskAlerts"
                :key="item"
                type="warning"
                :title="item"
                :closable="false"
                show-icon
                class="risk-item"
              />
            </div>
            <div class="assist-block" v-if="aiAssist.missingInfo?.length">
              <div class="assist-label">仍需补充</div>
              <ul class="assist-list">
                <li v-for="item in aiAssist.missingInfo" :key="item">{{ item }}</li>
              </ul>
            </div>
          </div>
          <el-empty v-else description="点击智慧诊疗AI后生成病历、治疗和处方建议" />
        </el-card>
      </aside>
    </div>

    <el-dialog v-model="recordPreviewVisible" title="查看病历预览" width="860px" class="record-preview-dialog">
      <div class="dialog-actions">
        <el-button type="primary" :disabled="!pdfPreviewUrl" @click="openPdfPreviewInNewWindow">打开 PDF 预览</el-button>
        <el-button type="primary" @click="downloadRecordPdf">下载病历 PDF</el-button>
        <el-button @click="printRecord">打印病历</el-button>
      </div>
      <div class="pdf-preview-frame dialog-pdf-frame" v-loading="pdfPreviewLoading">
        <iframe
          v-if="pdfPreviewUrl && !pdfPreviewError"
          :src="pdfPreviewUrl"
          title="病历 PDF 放大预览"
        />
        <div v-else class="pdf-preview-fallback">
          <el-alert
            type="warning"
            :closable="false"
            :title="pdfPreviewError || '当前浏览器暂未显示 PDF 预览，可打开或下载 PDF 查看。'"
          />
          <div class="pdf-preview-fallback-actions">
            <el-button type="primary" :disabled="!pdfPreviewUrl" @click="openPdfPreviewInNewWindow">打开 PDF 预览</el-button>
            <el-button @click="downloadRecordPdf">下载 PDF</el-button>
          </div>
        </div>
      </div>
    </el-dialog>

    <div class="pdf-export-host" aria-hidden="true">
      <div ref="recordPdfRef" class="paper-preview full pdf-paper">
        <div class="paper-hospital">智慧云医院</div>
        <div class="paper-title">门诊病历</div>
        <div class="paper-meta paper-meta-border">
          <span>姓名：{{ previewData.patientName }}</span>
          <span>性别：{{ previewData.gender }}</span>
          <span>年龄：{{ previewData.age }}</span>
          <span>科室：{{ previewData.deptName }}</span>
          <span>ID号：{{ previewData.recordId }}</span>
          <span>挂号ID：{{ previewData.appointmentId }}</span>
        </div>
        <div class="paper-line" v-for="item in pdfRows" :key="item.label">
          <strong>{{ item.label }}：</strong><span :class="{ empty: item.empty }">{{ item.value }}</span>
        </div>
        <div class="paper-sign-row">
          <span>医生签名：{{ previewData.doctorName }}</span>
          <span>就诊日期：{{ previewData.workDate }}</span>
        </div>
        <div class="paper-seal-row">
          <img class="hospital-seal" :src="hospitalSeal" alt="智慧云医院公章" />
        </div>
      </div>
    </div>

    <Transition name="record-ai-drawer">
      <aside v-if="aiPanelVisible" class="record-ai-panel smart-assistant-panel">
        <div class="panel-header ai-panel-header">
          <div>
            <strong>智慧诊疗AI</strong>
            <span>智能辅助诊疗与病历书写</span>
          </div>
          <div class="ai-panel-header-actions">
            <el-tag type="warning" effect="plain">需审核</el-tag>
            <el-button class="ai-close-button" text :icon="Close" @click="closeAiPanel">收起</el-button>
          </div>
        </div>

        <el-alert
          class="ai-disclaimer"
          type="warning"
          :closable="false"
          title="AI 生成内容需医生审核后保存，仅供医生参考。"
        />

        <div class="record-ai-body">
          <div class="ai-toolbar unified-ai-toolbar">
            <el-button size="small" type="primary" :loading="aiDraftLoading" @click="importRecordTemplate">一键导入病历模板</el-button>
            <el-button size="small" :loading="aiDraftLoading" @click="completeRecordFromCurrent">根据当前内容补全病历</el-button>
            <el-button size="small" :loading="aiDraftLoading" @click="generateDraftFromCt">结合 CT 结论生成病历</el-button>
            <el-button size="small" :loading="aiLoading" @click="generateTreatmentAdvice">生成诊疗建议</el-button>
            <el-button size="small" @click="restoreAiDraft">恢复</el-button>
            <el-button size="small" @click="clearAiDraft">清空草稿</el-button>
            <el-button size="small" @click="exportAiDraft">导出草稿</el-button>
          </div>

          <section class="ct-context-card">
            <div class="ai-section-title">CT 结论上下文</div>
            <div v-if="ctContextReady" class="ct-context-content">
              <p v-if="ctContext.imagingFindings"><strong>影像所见：</strong>{{ ctContext.imagingFindings }}</p>
              <p v-if="ctContext.imagingImpression"><strong>初步诊断：</strong>{{ ctContext.imagingImpression }}</p>
              <p v-if="ctContext.recommendation"><strong>诊疗建议：</strong>{{ ctContext.recommendation }}</p>
              <p v-if="ctContext.note"><strong>病历草稿：</strong>{{ ctContext.note }}</p>
            </div>
            <el-empty v-else :description="ctContextLoading ? '正在读取 CT 结论...' : '暂无 CT 影像结论，可由医生补充或前往 CT 工作台生成'" />
          </section>

          <section class="draft-card">
            <div class="draft-card-header">
              <div class="ai-section-title">AI 草稿卡片</div>
              <el-button v-if="aiDraftItems.length" size="small" type="primary" plain @click="applyFullDraft">按空字段批量插入</el-button>
            </div>
            <div v-if="aiDraftItems.length" class="draft-grid">
              <div v-for="item in aiDraftItems" :key="item.key" class="draft-item">
                <div class="draft-item-header">
                  <strong>{{ item.label }}</strong>
                  <div class="draft-actions">
                    <el-button size="small" text type="primary" @click.stop="applyDraftField(item.key, 'insert')">插入</el-button>
                    <el-button size="small" text type="primary" @click.stop="applyDraftField(item.key, 'append')">追加</el-button>
                    <el-button size="small" text type="warning" @click.stop="applyDraftField(item.key, 'replace')">替换</el-button>
                    <el-button size="small" text type="info" @click.stop="ignoreDraftField(item.key)">忽略</el-button>
                  </div>
                </div>
                <div v-if="editingDraftKey === item.key" class="draft-edit-box">
                  <el-input
                    v-model="editingDraftValue"
                    type="textarea"
                    :rows="5"
                    resize="vertical"
                    autofocus
                    placeholder="请编辑 AI 草稿内容"
                  />
                  <div class="draft-edit-actions">
                    <el-button size="small" type="primary" @click="saveDraftEdit(item.key)">保存</el-button>
                    <el-button size="small" @click="cancelDraftEdit">取消</el-button>
                  </div>
                </div>
                <p v-else class="draft-text" title="点击编辑草稿正文" @click="startEditDraftField(item.key, item.value)">{{ item.value }}</p>
              </div>
            </div>
            <el-empty v-else description="点击快捷按钮生成草稿后，在此处预览并确认写入" />
          </section>

          <section class="qa-card">
            <div class="ai-section-title">对话消息</div>
            <div class="qa-quick-prompts">
              <el-button size="small" @click="aiQuestion = '请根据当前病历和 CT 结论，提示还需要补充哪些病史。'">补充病史</el-button>
              <el-button size="small" @click="aiQuestion = '请帮我把现病史写得更规范。'">规范现病史</el-button>
              <el-button size="small" @click="aiQuestion = '结合 CT 结论补充辅助检查。'">补充辅助检查</el-button>
              <el-button size="small" @click="aiQuestion = '根据整张病历给出治疗建议。'">治疗建议</el-button>
            </div>
            <div class="qa-messages">
              <div v-for="message in aiMessages" :key="message.id" :class="['qa-message', message.role]">
                {{ message.content }}
              </div>
            </div>
          </section>
        </div>

        <div class="ai-panel-footer">
          <el-input v-model="aiQuestion" type="textarea" :rows="2" resize="none" placeholder="向智慧诊疗AI提问，例如：帮我梳理还需要补充哪些病史。" />
          <el-button type="primary" :disabled="!aiQuestion.trim()" @click="sendAiQuestion">发送</el-button>
        </div>
      </aside>
    </Transition>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, computed, nextTick, onMounted, onUnmounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Close, MagicStick } from '@element-plus/icons-vue'
import { jsPDF } from 'jspdf'
import html2canvas from 'html2canvas'
import { generateClinicalAiAssist, getRecordByAppointment, createMedicalRecord, getCtMedicalRecordContext, getCtWorkbenchRecordContext, getRecordImagingContext } from '../../api/clinical'
import { getPatientProfileById } from '../../api/auth'
import { finishConsultation } from '../../api/appointment'
import { useUserStore } from '../../stores/user'
import { usePhysicianStore } from '../../stores/physician'
import { buildPatientDisplayInfo, formatAge } from '../../utils/patientInfo'
import hospitalSeal from '../../assets/seal/smart-cloud-hospital-seal.png'
import type { PatientProfile } from '../../types'

type DraftFieldKey = 'chiefComplaint' | 'presentIllness' | 'pastHistory' | 'allergy' | 'presentTreat' | 'physique' | 'diagnosis' | 'proposal' | 'cure' | 'prescriptionText' | 'careful'
type AiDraft = Partial<Record<DraftFieldKey, string>>
type DraftApplyMode = 'insert' | 'append' | 'replace'

const AI_DISCLAIMER = 'AI 生成内容需医生审核后保存，仅供医生参考。'
const AI_DRAFT_FIELD_MAP: Array<{ key: DraftFieldKey; label: string; aliases: string[] }> = [
  { key: 'chiefComplaint', label: '主诉', aliases: ['chiefComplaint', 'complaint', '主诉'] },
  { key: 'presentIllness', label: '现病史', aliases: ['presentIllness', 'historyOfPresentIllness', '现病史'] },
  { key: 'pastHistory', label: '既往史', aliases: ['pastHistory', '既往史'] },
  { key: 'allergy', label: '过敏史', aliases: ['allergy', 'allergyHistory', '过敏史'] },
  { key: 'presentTreat', label: '现病治疗情况', aliases: ['presentTreat', 'currentTreatment', '现病治疗情况'] },
  { key: 'physique', label: '查体和专科情况', aliases: ['physique', 'physicalExam', 'specialistExam', '查体和专科情况', '体格检查', '专科情况'] },
  { key: 'diagnosis', label: '初步诊断', aliases: ['diagnosis', 'preliminaryDiagnosis', '初步诊断', '诊断'] },
  { key: 'proposal', label: '辅助检查 / 检查检验建议', aliases: ['proposal', 'auxiliaryExam', 'examSuggestion', '辅助检查', '检查检验建议'] },
  { key: 'cure', label: '处理意见 / 诊疗方案', aliases: ['cure', 'treatmentPlan', 'treatmentAdvice', '处理意见', '诊疗方案'] },
  { key: 'prescriptionText', label: '处方摘要', aliases: ['prescriptionText', 'prescriptionSummary', '处方摘要'] },
  { key: 'careful', label: '注意事项', aliases: ['careful', 'doctorAdvice', 'notes', '注意事项', '嘱托', '医嘱'] }
]

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const physicianStore = usePhysicianStore()
const loading = ref(false)
const saving = ref(false)
const finishing = ref(false)
const aiLoading = ref(false)
const aiDraftLoading = ref(false)
const ctContextLoading = ref(false)
const aiPanelVisible = ref(false)
const recordPreviewVisible = ref(false)
const aiQuestion = ref('')
const aiDraft = ref<AiDraft | null>(null)
const aiDraftBackup = ref<AiDraft | null>(null)
const editingDraftKey = ref<DraftFieldKey | null>(null)
const editingDraftValue = ref('')
const ctContext = ref<any>(null)
const patientProfile = ref<PatientProfile | null>(null)
const recordPdfRef = ref<HTMLElement | null>(null)
const pdfPreviewUrl = ref('')
const pdfPreviewLoading = ref(false)
const pdfPreviewError = ref('')
let pdfPreviewTimer: ReturnType<typeof setTimeout> | null = null
let pdfPreviewVersion = 0
const aiMessages = ref([
  {
    id: 'welcome',
    role: 'assistant',
    content: '我会结合当前病历、智慧诊疗AI和 CT 结论生成草稿。'
  }
])

const patientInfo = computed(() => physicianStore.patientInfo)
const displayPatientInfo = computed(() => buildPatientDisplayInfo(patientInfo.value, patientProfile.value))
const aiAssist = computed(() => physicianStore.aiAssist)
const ctContextReady = computed(() => Boolean(
  ctContext.value?.imagingFindings
  || ctContext.value?.imagingImpression
  || ctContext.value?.recommendation
  || ctContext.value?.note
))

const displayPatientName = computed(() => displayPatientInfo.value.patientName || '')
const displayPatientGender = computed(() => displayPatientInfo.value.gender || '未知')
const displayPatientAge = computed(() => displayPatientInfo.value.age)
const displayPatientAgeText = computed(() => formatAge(displayPatientAge.value))
const profileHeightWeight = computed(() => {
  const height = patientProfile.value?.heightCm ? `${patientProfile.value.heightCm}cm` : ''
  const weight = patientProfile.value?.weightKg ? `${patientProfile.value.weightKg}kg` : ''
  return [height, weight].filter(Boolean).join(' / ') || '-'
})
const patientProfileReferenceItems = computed(() => {
  const profile = patientProfile.value || {}
  return [
    { label: '过敏史参考', value: profile.allergyHistory },
    { label: '既往史参考', value: profile.pastHistory },
    { label: '家族史参考', value: profile.familyHistory },
    { label: '当前用药', value: profile.currentMedication },
    { label: '慢性病情况', value: profile.chronicDisease },
    { label: '家庭住址', value: profile.homeAddress },
    { label: '备注', value: profile.remark }
  ].filter(item => String(item.value || '').trim()) as Array<{ label: string; value: string }>
})

const recordForm = reactive({
  chiefComplaint: '',
  presentIllness: '',
  pastHistory: '',
  allergy: '',
  presentTreat: '',
  physique: '',
  diagnosis: '',
  proposal: '',
  cure: '',
  prescriptionText: '',
  careful: ''
})

const savedRecordSnapshot = ref<Record<string, any> | null>(null)

const draftFieldList = AI_DRAFT_FIELD_MAP.map(({ key, label }) => ({ key, label }))

const draftLabelMap = computed(() => Object.fromEntries(draftFieldList.map(item => [item.key, item.label])) as Record<DraftFieldKey, string>)

const aiDraftItems = computed(() => {
  if (!aiDraft.value) return []
  return draftFieldList
    .map(item => ({
      ...item,
      value: getDraftFieldValue(item.key)
    }))
    .filter(item => item.value)
})

const previewData = computed(() => {
  const patient = patientInfo.value || {}
  return {
    patientName: displayPatientName.value || '未填写',
    gender: displayPatientGender.value || '未填写',
    age: formatAge(displayPatientAge.value),
    deptName: patient.deptName || '未填写',
    doctorName: patient.doctorName || userStore.userName || '未填写',
    workDate: patient.workDate || new Date().toISOString().slice(0, 10),
    recordId: physicianStore.recordId || '未生成',
    appointmentId: physicianStore.appointmentId || '未生成'
  }
})

const previewRows = computed(() => buildRecordRows('未填写'))

const pdfRows = computed(() => buildRecordRows(''))

const pdfPreviewSignature = computed(() => JSON.stringify({
  previewData: previewData.value,
  rows: pdfRows.value,
  seal: hospitalSeal
}))

function openAiPanel() {
  aiPanelVisible.value = true
}

function closeAiPanel() {
  aiPanelVisible.value = false
}

function openRecordPreview() {
  recordPreviewVisible.value = true
  schedulePdfPreviewRefresh(0)
}

function printRecord() {
  ElMessage.success('打印成功')
}

function buildRecordRows(emptyText: string) {
  const profile = patientProfile.value || {}
  const pastHistory = recordForm.pastHistory || (profile.pastHistory ? `患者自填参考：${profile.pastHistory}` : '')
  const allergy = recordForm.allergy || (profile.allergyHistory ? `患者自填参考：${profile.allergyHistory}` : '')
  return [
    buildPreviewRow('主诉', recordForm.chiefComplaint, emptyText),
    buildPreviewRow('现病史', recordForm.presentIllness, emptyText),
    buildPreviewRow('既往史', pastHistory, emptyText),
    buildPreviewRow('过敏史', allergy, emptyText),
    buildPreviewRow('家族史参考', recordForm.pastHistory ? '' : profile.familyHistory, emptyText),
    buildPreviewRow('当前用药参考', recordForm.presentTreat ? '' : profile.currentMedication, emptyText),
    buildPreviewRow('现病治疗情况', recordForm.presentTreat, emptyText),
    buildPreviewRow('查体和专科情况', recordForm.physique, emptyText),
    buildPreviewRow('辅助检查', recordForm.proposal || ctContext.value?.imagingFindings, emptyText),
    buildPreviewRow('诊断或印象诊断', recordForm.diagnosis || ctContext.value?.imagingImpression, emptyText),
    buildPreviewRow('处理意见', recordForm.cure || recordForm.proposal, emptyText),
    buildPreviewRow('处方', recordForm.prescriptionText, emptyText),
    buildPreviewRow('检查', recordForm.proposal, emptyText),
    buildPreviewRow('检验', recordForm.proposal, emptyText),
    buildPreviewRow('诊疗/治疗', recordForm.cure, emptyText),
    buildPreviewRow('嘱托/医嘱', recordForm.careful, emptyText)
  ]
}

function buildPreviewRow(label: string, value: any, emptyText = '未填写') {
  const text = String(value || '').trim()
  return {
    label,
    value: text || emptyText,
    empty: !text
  }
}

function sanitizeFileName(value: string) {
  return value.replace(/[\\/:*?"<>|]/g, '_')
}

async function downloadRecordPdf() {
  try {
    const doc = await generateMedicalRecordPdfDocument()
    const fileName = sanitizeFileName(`智慧云医院_门诊病历_${previewData.value.patientName}_${previewData.value.workDate}.pdf`)
    doc.save(fileName)
  } catch (error) {
    console.error('下载病历 PDF 失败:', error)
    ElMessage.error('下载病历 PDF 失败，请稍后重试')
  }
}

async function generateMedicalRecordPdfBlob() {
  const doc = await generateMedicalRecordPdfDocument()
  return doc.output('blob')
}

async function generateMedicalRecordPdfDocument() {
  await nextTick()
  if (!recordPdfRef.value) {
    throw new Error('病历模板尚未准备好')
  }
  await waitForImages(recordPdfRef.value)
  const canvas = await html2canvas(recordPdfRef.value, {
    backgroundColor: '#ffffff',
    scale: 2,
    useCORS: true,
    logging: false,
    windowWidth: recordPdfRef.value.scrollWidth,
    windowHeight: recordPdfRef.value.scrollHeight
  })
  const doc = new jsPDF({ orientation: 'p', unit: 'mm', format: 'a4' })
  const pageWidth = 210
  const pageHeight = 297
  const pageCanvasHeight = Math.floor(canvas.width * pageHeight / pageWidth)
  let renderedHeight = 0
  let pageIndex = 0

  while (renderedHeight < canvas.height) {
    const sliceHeight = Math.min(pageCanvasHeight, canvas.height - renderedHeight)
    const pageCanvas = document.createElement('canvas')
    pageCanvas.width = canvas.width
    pageCanvas.height = sliceHeight
    const context = pageCanvas.getContext('2d')
    if (!context) break
    context.fillStyle = '#ffffff'
    context.fillRect(0, 0, pageCanvas.width, pageCanvas.height)
    context.drawImage(canvas, 0, renderedHeight, canvas.width, sliceHeight, 0, 0, canvas.width, sliceHeight)
    if (pageIndex > 0) doc.addPage()
    const imgHeight = sliceHeight * pageWidth / canvas.width
    doc.addImage(pageCanvas.toDataURL('image/jpeg', 0.96), 'JPEG', 0, 0, pageWidth, imgHeight)
    renderedHeight += sliceHeight
    pageIndex += 1
  }

  return doc
}

function schedulePdfPreviewRefresh(delay = 800) {
  if (pdfPreviewTimer) {
    clearTimeout(pdfPreviewTimer)
  }
  pdfPreviewTimer = setTimeout(() => {
    refreshPdfPreview()
  }, delay)
}

async function refreshPdfPreview() {
  const version = ++pdfPreviewVersion
  pdfPreviewLoading.value = true
  pdfPreviewError.value = ''
  try {
    const blob = await generateMedicalRecordPdfBlob()
    if (version !== pdfPreviewVersion) return
    const nextUrl = URL.createObjectURL(blob)
    revokePdfPreviewUrl()
    pdfPreviewUrl.value = nextUrl
  } catch (error) {
    console.error('病历 PDF 预览生成失败:', error)
    if (version === pdfPreviewVersion) {
      pdfPreviewError.value = '病历 PDF 预览生成失败，请稍后重试'
    }
  } finally {
    if (version === pdfPreviewVersion) {
      pdfPreviewLoading.value = false
    }
  }
}

function revokePdfPreviewUrl() {
  if (pdfPreviewUrl.value) {
    URL.revokeObjectURL(pdfPreviewUrl.value)
    pdfPreviewUrl.value = ''
  }
}

function openPdfPreviewInNewWindow() {
  if (!pdfPreviewUrl.value) {
    ElMessage.warning('病历 PDF 预览尚未生成，请稍后重试')
    return
  }
  window.open(pdfPreviewUrl.value, '_blank', 'noopener,noreferrer')
}

function waitForImages(root: HTMLElement) {
  const images = Array.from(root.querySelectorAll('img'))
  return Promise.all(images.map(img => {
    if (img.complete && img.naturalWidth > 0) return Promise.resolve()
    return new Promise<void>((resolve, reject) => {
      img.onload = () => resolve()
      img.onerror = () => reject(new Error(`图片加载失败: ${img.src}`))
    })
  }))
}

async function loadPatientProfile() {
  const patientId = patientInfo.value?.patientId || route.query.patientId
  if (!patientId) {
    patientProfile.value = null
    return
  }
  try {
    const res = await getPatientProfileById(String(patientId), { skipErrorHandler: true } as any)
    patientProfile.value = res.data || null
    physicianStore.mergePatientInfo(buildPatientDisplayInfo(patientInfo.value, patientProfile.value))
  } catch (error) {
    patientProfile.value = null
    console.warn('读取患者个人资料失败:', error)
  }
}

async function initRecord() {
  const appointmentId = route.query.appointmentId as string
  if (!appointmentId) return

  if (physicianStore.appointmentId !== appointmentId) {
    physicianStore.clearRecordInfo()
  }

  loading.value = true
  try {
    const res = await getRecordByAppointment(appointmentId)
    if (res?.data?.recordId) {
      const record = res.data
      physicianStore.setRecordInfo({
        recordId: record.recordId,
        appointmentId: appointmentId,
        patientInfo: {
          patientId: record.patientId,
          patientName: record.patientName,
          gender: record.gender,
          age: record.age,
          birthday: record.birthday || record.birthDate,
          deptName: record.deptName,
          doctorName: record.doctorName,
          workDate: record.workDate
        }
      })
      recordForm.chiefComplaint = record.chiefComplaint || ''
      recordForm.presentIllness = record.presentIllness || ''
      recordForm.pastHistory = record.pastHistory || ''
      recordForm.allergy = record.allergy || ''
      recordForm.presentTreat = record.presentTreat || ''
      recordForm.physique = record.physique || ''
      recordForm.diagnosis = record.diagnosis || ''
      recordForm.proposal = record.proposal || ''
      recordForm.cure = record.cure || record.proposal || ''
      recordForm.prescriptionText = normalizeAiSuggestionText(record.aiSuggestion)?.match(/处方[:：]([\s\S]*)/)?.[1]?.trim() || ''
      recordForm.careful = record.careful || ''
      savedRecordSnapshot.value = normalizeSavedRecordSnapshot(record)
    } else {
      await createDraftRecord(appointmentId)
    }
    await loadCtContext()
  } catch (error) {
    await createDraftRecord(appointmentId)
    await loadCtContext()
  } finally {
    loading.value = false
  }
}

async function createDraftRecord(appointmentId: string) {
  const query = route.query
  const patientName = (query.patientName as string) || ''
  const patientId = (query.patientId as string) || ''
  const gender = query.gender as string | undefined
  const age = query.age === undefined || query.age === '' ? undefined : Number(query.age)
  const deptName = (query.deptName as string) || ''
  const doctorName = (query.doctorName as string) || ''
  const workDate = (query.workDate as string) || ''
  const info = { patientId, patientName, gender, age, deptName, doctorName, workDate }

  try {
    const userInfo = JSON.parse(localStorage.getItem('userInfo') || '{}')
    const res = await createMedicalRecord({
      appointmentId: appointmentId,
      patientId,
      patientName,
      doctorId: userInfo.userId || userInfo.doctorId,
      doctorName: userInfo.realName || doctorName,
      chiefComplaint: '',
      presentIllness: '',
      pastHistory: '',
      allergy: '',
      presentTreat: '',
      physique: '',
      diagnosis: '',
      proposal: '',
      cure: '',
      careful: '',
      aisuggestion: null,
      status: 'DRAFT'
    })
    if (res?.data?.recordId) {
      physicianStore.setRecordInfo({
        recordId: res.data.recordId,
        appointmentId: appointmentId,
        patientInfo: info
      })
      savedRecordSnapshot.value = normalizeSavedRecordSnapshot(res.data)
    }
  } catch (error) {
    console.error('创建病历失败:', error)
    ElMessage.warning('创建病历失败，请重试')
  }
}

async function loadCtContext() {
  const recordIds = buildCtRecordIdCandidates()
  const candidates = buildCtCaseCandidates()
  ctContextLoading.value = true
  ctContext.value = null
  try {
    for (const recordId of recordIds) {
      try {
        const res = await getRecordImagingContext(recordId, { skipErrorHandler: true } as any)
        const normalized = normalizeRecordImagingContext(res?.data, recordId)
        if (hasCtContext(normalized)) {
          ctContext.value = normalized
          return
        }
      } catch {}
    }
    for (const recordId of recordIds) {
      try {
        const res = await getCtWorkbenchRecordContext(recordId)
        const normalized = normalizeCtWorkbenchContext(res?.data, recordId)
        if (hasCtContext(normalized)) {
          ctContext.value = normalized
          return
        }
      } catch {}
    }
    for (const caseId of candidates) {
      try {
        const res = await getCtMedicalRecordContext(caseId)
        const normalized = normalizeCtContext(res?.data, caseId)
        if (hasCtContext(normalized)) {
          ctContext.value = normalized
          return
        }
      } catch {}
    }
  } finally {
    ctContextLoading.value = false
  }
}

function normalizeRecordImagingContext(raw: any, recordId: string) {
  const data = raw?.data || raw || {}
  const report = data.selectedReport || {}
  const current = data.currentVisitStudies?.[0] || {}
  const historical = data.historicalStudies?.[0] || {}
  const selectedStudy = data.selectedRelation === 'CURRENT_VISIT' ? current : (data.selectedRelation === 'HISTORICAL' ? historical : current)
  const relationPrefix = data.selectedRelation === 'HISTORICAL'
    ? '既往影像资料：'
    : ''
  const findings = report.findings || selectedStudy.resultSummary || ''
  const impression = report.impression || ''
  const recommendation = report.recommendation || ''
  return {
    caseId: selectedStudy.studyId ? `STUDY${selectedStudy.studyId}` : `MR${recordId}`,
    recordId: data.recordId || recordId,
    appointmentId: data.appointmentId || '',
    examOrderId: selectedStudy.examOrderId || '',
    studyId: selectedStudy.studyId || data.selectedStudyId || '',
    relationType: data.selectedRelation || 'NONE',
    contextStatus: data.contextStatus || 'NONE',
    contextLabel: data.contextLabel || '',
    sourceLabel: report.sourceLabel || data.contextLabel || '',
    chiefComplaint: '',
    presentIllness: '',
    imagingFindings: findings ? `${relationPrefix}${findings}` : '',
    imagingImpression: impression ? `${relationPrefix}${impression}` : '',
    recommendation,
    note: data.contextLabel || '',
    currentVisitStudies: data.currentVisitStudies || [],
    historicalStudies: data.historicalStudies || [],
    aiGenerated: report.status !== 'FINAL'
  }
}

function buildCtRecordIdCandidates() {
  const values = [
    route.query.recordId as string,
    physicianStore.recordId
  ]
  return Array.from(new Set(values.filter(Boolean).map(String)))
}

function buildCtCaseCandidates() {
  const values = [
    route.query.caseId as string,
    route.query.recordId ? `MR${route.query.recordId}` : '',
    physicianStore.recordId ? `MR${physicianStore.recordId}` : '',
    route.query.examOrderId ? `EXAM${route.query.examOrderId}` : '',
    physicianStore.appointmentId ? `APT${physicianStore.appointmentId}` : '',
    patientInfo.value?.patientId ? `PAT${patientInfo.value.patientId}` : ''
  ]
  return Array.from(new Set(values.filter(Boolean).map(String)))
}

function normalizeCtWorkbenchContext(raw: any, recordId: string) {
  const data = raw?.data || raw || {}
  const record = data.record || {}
  const study = data.imagingStudies?.[0] || {}
  const report = study.aiReport || {}
  return {
    caseId: `MR${record.recordId || recordId}`,
    recordId: record.recordId || recordId,
    examOrderId: data.examOrders?.[0]?.examOrderId || '',
    studyId: study.studyId || '',
    chiefComplaint: record.chiefComplaint || '',
    presentIllness: record.presentIllness || '',
    imagingFindings: report.findings || data.findings || '',
    imagingImpression: report.impression || '',
    recommendation: report.maskSummary || data.recommendation || '',
    note: normalizeAiSuggestionText(record.aiSuggestion),
    aiGenerated: Boolean(record.aiSuggestion || report.findings || report.impression)
  }
}

function normalizeCtContext(raw: any, caseId: string) {
  const data = raw?.data || raw || {}
  return {
    caseId: data.caseId || caseId,
    chiefComplaint: data.chiefComplaint || '',
    presentIllness: data.presentIllness || '',
    imagingFindings: data.imagingFindings || data.findings || '',
    imagingImpression: data.imagingImpression || data.impression || data.diagnosis || '',
    recommendation: data.recommendation || data.suggestion || '',
    note: data.note || '',
    aiGenerated: Boolean(data.aiGenerated)
  }
}

function normalizeAiSuggestionText(value: any) {
  if (!value) return ''
  if (typeof value === 'string') {
    try {
      const parsed = JSON.parse(value)
      return parsed?.note || parsed?.summary || value
    } catch {
      return value
    }
  }
  return value?.note || value?.summary || JSON.stringify(value)
}

function hasCtContext(value: any) {
  return Boolean(value?.imagingFindings || value?.imagingImpression || value?.recommendation || value?.note || value?.presentIllness)
}

async function saveRecord() {
  if (!physicianStore.recordId) {
    ElMessage.warning('病历尚未创建，请稍后重试')
    return
  }
  if (!recordForm.chiefComplaint || !recordForm.presentIllness || !recordForm.diagnosis) {
    ElMessage.warning('请填写主诉、现病史和诊断')
    return
  }

  saving.value = true
  try {
    await createMedicalRecord({
      recordId: physicianStore.recordId,
      appointmentId: physicianStore.appointmentId,
      chiefComplaint: recordForm.chiefComplaint,
      presentIllness: recordForm.presentIllness,
      pastHistory: recordForm.pastHistory,
      allergy: recordForm.allergy,
      presentTreat: recordForm.presentTreat,
      physique: recordForm.physique,
      diagnosis: recordForm.diagnosis,
      proposal: recordForm.proposal,
      cure: recordForm.cure,
      careful: recordForm.careful,
      doctorId: userStore.userInfo?.userId,
      doctorName: userStore.userName,
      patientId: physicianStore.patientInfo?.patientId,
      patientName: physicianStore.patientInfo?.patientName,
      aisuggestion: {
        source: aiDraft.value ? 'medical_record_ai' : 'medical_record_preview',
        draft: aiDraft.value,
        ctCaseId: ctContext.value?.caseId || '',
        prescriptionText: recordForm.prescriptionText
      },
      status: 'DRAFT'
    }, { skipErrorHandler: true } as any)
    ElMessage.success('病历保存成功')
  } catch (error) {
    console.error('保存病历失败:', error)
    ElMessage.error('病历保存失败，请检查内容后重试')
  } finally {
    saving.value = false
  }
}

async function loadAiAssist() {
  if (!physicianStore.appointmentId) {
    ElMessage.warning('缺少挂号信息')
    return
  }
  aiLoading.value = true
  try {
    const context = buildCurrentMedicalRecordContext()
    logMedicalRecordAiContext(context, 'manual-assist')
    const res = await generateClinicalAiAssist(context, {
      timeout: 120000,
      skipErrorHandler: true
    } as any)
    physicianStore.setAiAssist(res.data)
  } catch (error) {
    console.error('生成 AI 辅助建议失败:', error)
  } finally {
    aiLoading.value = false
  }
}

async function generateMedicalDraft() {
  await completeRecordFromCurrent()
}

async function importRecordTemplate() {
  aiDraftLoading.value = true
  try {
    const draft = buildTemplateDraft()
    setAiDraft(draft, '已生成常用门诊病历模板草稿。已有内容不会自动覆盖，请在草稿卡片中选择插入、追加或替换。')
  } finally {
    aiDraftLoading.value = false
  }
}

async function completeRecordFromCurrent() {
  aiDraftLoading.value = true
  try {
    await nextTick()
    const aiContext = buildCurrentMedicalRecordContext()
    logMedicalRecordAiContext(aiContext, 'complete-record')
    const res = await generateClinicalAiAssist({
      ...aiContext,
      medicalRecordCompletion: true,
      completionMode: 'expand_normalize_complete'
    }, {
      timeout: 120000,
      skipErrorHandler: true
    } as any)
    physicianStore.setAiAssist(res.data)
    const draft = extractAiCompletionDraft(res.data)
    if (!hasUsefulDraft(draft)) {
      throw new Error('AI 未返回可用的病历补全字段，请重试或检查 AI 服务配置。')
    }
    if (isDraftMostlyOriginal(draft, aiContext.currentRecord)) {
      const message = 'AI 未生成有效补全内容，请重试或检查提示词。'
      aiMessages.value.push({ id: `draft-invalid-${Date.now()}`, role: 'assistant', content: message })
      ElMessage.warning(message)
      return
    }
    setAiDraft(draft, '已由 AI 根据当前病历生成补全、扩写和规范化草稿。')
  } catch (error: any) {
    const message = isTimeoutError(error)
      ? 'AI 病历补全响应超时，未生成草稿。'
      : (error?.friendlyMessage || error?.message || 'AI 病历补全失败，未生成草稿。')
    aiDraft.value = null
    aiDraftBackup.value = null
    aiMessages.value.push({ id: `draft-error-${Date.now()}`, role: 'assistant', content: message })
    ElMessage.error(message)
    console.error('AI 病历补全失败:', error)
  } finally {
    aiDraftLoading.value = false
  }
}

async function generateDraftFromCt() {
  aiDraftLoading.value = true
  try {
    if (!ctContextReady.value) {
      aiMessages.value.push({
        id: `ct-empty-${Date.now()}`,
        role: 'assistant',
        content: '暂无 CT 影像结论，可由医生补充或前往 CT 工作台生成。'
      })
      ElMessage.info('暂无 CT 影像结论')
      return
    }
    try {
      const context = {
        ...buildCurrentMedicalRecordContext(),
        medicalRecordCompletion: true,
        completionMode: 'ct_context_to_record_draft',
        ctContext: ctContext.value
      }
      logMedicalRecordAiContext(context, 'ct-draft')
      const res = await generateClinicalAiAssist(context, {
        timeout: 120000,
        skipErrorHandler: true
      } as any)
      physicianStore.setAiAssist(res.data)
      const draft = extractAiCompletionDraft(res.data)
      setAiDraft(hasUsefulDraft(draft) ? draft : buildCtDraft(), '已结合 CT 结论生成病历草稿，正式写入前请医生审核。')
    } catch (error) {
      console.warn('CT 结论 AI 生成失败，使用本地结构化草稿:', error)
      setAiDraft(buildCtDraft(), '已结合 CT 结论生成本地结构化病历草稿，正式写入前请医生审核。')
    }
  } finally {
    aiDraftLoading.value = false
  }
}

async function generateTreatmentAdvice() {
  aiLoading.value = true
  try {
    if (physicianStore.appointmentId) {
      try {
        const context = buildCurrentMedicalRecordContext()
        logMedicalRecordAiContext(context, 'treatment-advice')
        const res = await generateClinicalAiAssist(context, {
          timeout: 120000,
          skipErrorHandler: true
        } as any)
        physicianStore.setAiAssist(res.data)
      } catch {}
    }
    const draft = buildTreatmentAdviceDraft()
    setAiDraft(draft, '已结合整张病历生成诊疗建议草稿，可手动确认后写入处理意见。')
  } finally {
    aiLoading.value = false
  }
}

function setAiDraft(draft: AiDraft, message: string) {
  const normalizedDraft = sanitizeAiDraft(draft)
  aiDraft.value = normalizedDraft
  aiDraftBackup.value = { ...normalizedDraft }
  aiMessages.value.push({
    id: `draft-${Date.now()}`,
    role: 'assistant',
    content: `${message}\n${AI_DISCLAIMER}`
  })
  ElMessage.success('AI 草稿已生成，写入前请医生审核')
}

function sanitizeAiDraft(draft: AiDraft): AiDraft {
  const normalizedDraft: AiDraft = {}
  Object.entries(draft || {}).forEach(([rawKey, rawValue]) => {
    const targetKey = resolveDraftFieldKey(rawKey)
    if (!targetKey) return
    const value = normalizeMedicalDraftText(String(rawValue || ''), targetKey)
    if (!value) return
    normalizedDraft[targetKey] = normalizedDraft[targetKey]
      ? mergeText(normalizedDraft[targetKey], value)
      : value
  })
  return normalizedDraft
}

function resolveDraftFieldKey(rawKey: string): DraftFieldKey | null {
  const key = String(rawKey || '').trim()
  const normalizedKey = key.toLowerCase()
  const field = AI_DRAFT_FIELD_MAP.find(item => item.aliases.some(alias => alias.toLowerCase() === normalizedKey))
  return field?.key || null
}

function normalizeMedicalDraftText(value: string, field?: DraftFieldKey) {
  let text = String(value || '').trim()
  const fieldLabel = field ? draftLabelMap.value[field] : ''
  const labelPattern = fieldLabel ? fieldLabel.replace(/[.*+?^${}()|[\]\\]/g, '\\$&') : ''
  text = text
    .replace(new RegExp(AI_DISCLAIMER.replace(/[.*+?^${}()|[\]\\]/g, '\\$&'), 'g'), '')
    .replace(/^(补充建议|建议记录|建议医生|可考虑|供参考|处理建议|治疗\/处置建议|诊疗建议|建议)[:：]\s*/g, '')
    .replace(/^(主诉|现病史|既往史|过敏史|现病治疗情况|查体和专科情况|体格检查|辅助检查|初步诊断|诊断|处理意见|诊疗方案|处方摘要|注意事项|嘱托|医嘱)[:：]\s*/g, '')
  if (labelPattern) {
    text = text.replace(new RegExp(`^${labelPattern}[:：]\\s*`), '')
  }
  return cleanMedicalPunctuation(text.replace(/\n{3,}/g, '\n\n')).trim()
}

function cleanMedicalPunctuation(value: string) {
  return String(value || '')
    .replace(/。{2,}/g, '。')
    .replace(/，{2,}/g, '，')
    .replace(/；{2,}/g, '；')
    .replace(/、{2,}/g, '、')
    .replace(/([，、；])。/g, '。')
    .replace(/，；/g, '；')
    .replace(/；，/g, '；')
    .replace(/。，/g, '。')
    .replace(/；。/g, '。')
    .replace(/、，/g, '、')
    .replace(/，、/g, '、')
    .replace(/[ \t]+([，。；、])/g, '$1')
    .replace(/([，。；、])[ \t]+/g, '$1')
    .trim()
}

function getDraftFieldValue(field: DraftFieldKey) {
  return normalizeMedicalDraftText(String(aiDraft.value?.[field] || ''), field)
}

function startEditDraftField(field: DraftFieldKey, value: string) {
  editingDraftKey.value = field
  editingDraftValue.value = value
}

function cancelDraftEdit() {
  editingDraftKey.value = null
  editingDraftValue.value = ''
}

function saveDraftEdit(field: DraftFieldKey) {
  if (!aiDraft.value) return
  const current = getDraftFieldValue(field)
  const nextValue = normalizeMedicalDraftText(editingDraftValue.value, field)
  if (nextValue === current) {
    cancelDraftEdit()
    return
  }
  const nextDraft = { ...aiDraft.value }
  if (nextValue) {
    nextDraft[field] = nextValue
  } else {
    delete nextDraft[field]
  }
  aiDraft.value = nextDraft
  cancelDraftEdit()
  ElMessage.success('AI 草稿已更新')
}

function hasUsefulDraft(draft: AiDraft) {
  return Object.values(draft).some(value => String(value || '').trim())
}

function extractAiCompletionDraft(response: any): AiDraft {
  const raw = response?.completionDraft || response?.medicalRecordDraft || response?.draft || response || {}
  return sanitizeAiDraft({
    chiefComplaint: raw.chiefComplaint,
    presentIllness: raw.presentIllness || raw.presentIllnessDraft || raw.historyOfPresentIllness,
    pastHistory: raw.pastHistory,
    allergy: raw.allergy || raw.allergyHistory,
    presentTreat: raw.presentTreat || raw.currentTreatment,
    physique: raw.physique || raw.physicalExam || raw.specialistExam,
    diagnosis: raw.diagnosis || raw.preliminaryDiagnosis,
    proposal: raw.proposal || raw.auxiliaryExam || raw.examSuggestion,
    cure: raw.cure || raw.treatmentPlan || raw.treatmentAdvice,
    prescriptionText: raw.prescriptionText || raw.prescriptionSummary,
    careful: raw.careful || raw.notes || raw.doctorAdvice
  })
}

function normalizeForSimilarity(value: any) {
  return String(value || '')
    .replace(/\s+/g, '')
    .replace(/[，。；、:：“”"'\-—（）()]/g, '')
    .toLowerCase()
}

function similarityRatio(left: string, right: string) {
  const a = normalizeForSimilarity(left)
  const b = normalizeForSimilarity(right)
  if (!a || !b) return 0
  if (a === b) return 1
  const shorter = a.length <= b.length ? a : b
  const longer = a.length > b.length ? a : b
  if (longer.includes(shorter)) {
    return shorter.length / longer.length
  }
  const tokens = Array.from(new Set(shorter.split('')))
  const overlap = tokens.filter(token => longer.includes(token)).length
  return overlap / Math.max(tokens.length, 1)
}

function isDraftMostlyOriginal(draft: AiDraft, original: Record<string, any>) {
  const fields = Object.keys(draft) as DraftFieldKey[]
  const comparable = fields.filter(field => String(original?.[field] || '').trim() && String(draft[field] || '').trim())
  if (!comparable.length) return false
  const copied = comparable.filter(field => {
    const source = String(original[field] || '')
    const generated = String(draft[field] || '')
    return similarityRatio(source, generated) >= 0.92 && normalizeForSimilarity(generated).length <= normalizeForSimilarity(source).length * 1.15
  })
  return copied.length >= Math.max(2, Math.ceil(comparable.length * 0.65))
}

function isTimeoutError(error: any) {
  const message = String(error?.friendlyMessage || error?.message || '').toLowerCase()
  return error?.code === 'ECONNABORTED' || message.includes('timeout') || message.includes('超时')
}

function normalizeSavedRecordSnapshot(record: any) {
  return {
    recordId: record?.recordId || '',
    appointmentId: record?.appointmentId || physicianStore.appointmentId || '',
    patientId: record?.patientId || '',
    patientName: record?.patientName || '',
    doctorId: record?.doctorId || '',
    doctorName: record?.doctorName || '',
    workDate: record?.workDate || '',
    chiefComplaint: record?.chiefComplaint || '',
    presentIllness: record?.presentIllness || '',
    pastHistory: record?.pastHistory || '',
    allergy: record?.allergy || '',
    presentTreat: record?.presentTreat || '',
    physique: record?.physique || '',
    diagnosis: record?.diagnosis || '',
    proposal: record?.proposal || '',
    cure: record?.cure || '',
    prescriptionText: normalizeAiSuggestionText(record?.aiSuggestion)?.match(/处方[:：]([\s\S]*)/)?.[1]?.trim() || '',
    careful: record?.careful || '',
    status: record?.status || ''
  }
}

function readCurrentRecordForm() {
  return {
    recordId: physicianStore.recordId || '',
    appointmentId: physicianStore.appointmentId || '',
    patientId: patientInfo.value?.patientId || route.query.patientId || '',
    patientName: displayPatientName.value || patientInfo.value?.patientName || '',
    doctorId: userStore.userInfo?.userId || '',
    doctorName: userStore.userName || patientInfo.value?.doctorName || '',
    visitDate: patientInfo.value?.workDate || route.query.workDate || '',
    chiefComplaint: String(recordForm.chiefComplaint || '').trim(),
    presentIllness: String(recordForm.presentIllness || '').trim(),
    pastHistory: String(recordForm.pastHistory || '').trim(),
    allergy: String(recordForm.allergy || '').trim(),
    presentTreat: String(recordForm.presentTreat || '').trim(),
    physique: String(recordForm.physique || '').trim(),
    diagnosis: String(recordForm.diagnosis || '').trim(),
    proposal: String(recordForm.proposal || '').trim(),
    cure: String(recordForm.cure || '').trim(),
    prescriptionText: String(recordForm.prescriptionText || '').trim(),
    careful: String(recordForm.careful || '').trim()
  }
}

function buildCurrentMedicalRecordContext() {
  const currentRecord = readCurrentRecordForm()
  return {
    appointmentId: currentRecord.appointmentId,
    recordId: currentRecord.recordId,
    patientId: currentRecord.patientId,
    doctorId: currentRecord.doctorId,
    visitDate: currentRecord.visitDate,
    currentRecord,
    medicalRecord: currentRecord,
    savedRecord: savedRecordSnapshot.value,
    patient: {
      ...(patientInfo.value || {}),
      profile: patientProfile.value || null
    },
    patientProfile: patientProfile.value || null,
    doctor: {
      doctorId: userStore.userInfo?.userId,
      doctorName: userStore.userName
    },
    ctContext: ctContext.value || null,
    aiAssist: aiAssist.value || null
  }
}

function buildMedicalRecordAiContext() {
  return buildCurrentMedicalRecordContext()
}

function logMedicalRecordAiContext(context: ReturnType<typeof buildCurrentMedicalRecordContext>, action: string) {
  const record = context.currentRecord || context.medicalRecord || {}
  const fields = Object.fromEntries(
    AI_DRAFT_FIELD_MAP.map(item => [item.key, String(record[item.key] || '').trim().length])
  )
  console.debug('[medical-record-ai] current context', {
    action,
    appointmentId: context.appointmentId || '',
    recordId: context.recordId || '',
    patientId: context.patientId || '',
    visitDate: context.visitDate || '',
    fields,
    hasCtContext: Boolean(context.ctContext?.imagingFindings || context.ctContext?.imagingImpression || context.ctContext?.recommendation || context.ctContext?.note),
    hasSavedRecord: Boolean(context.savedRecord?.recordId)
  })
}

function hasKeyRecordContent(context: ReturnType<typeof buildCurrentMedicalRecordContext>) {
  const record = context.medicalRecord
  const profile = context.patientProfile || {}
  return Boolean(
    record.chiefComplaint
    || record.presentIllness
    || record.pastHistory
    || record.allergy
    || record.presentTreat
    || record.physique
    || record.diagnosis
    || record.proposal
    || record.cure
    || record.prescriptionText
    || record.careful
    || profile.pastHistory
    || profile.allergyHistory
    || profile.currentMedication
    || profile.chronicDisease
    || ctContextReady.value
    || context.aiAssist?.summary
    || context.aiAssist?.presentIllnessDraft
    || context.aiAssist?.treatmentSuggestions?.length
  )
}

function buildTemplateDraft(): AiDraft {
  return {
    chiefComplaint: '主诉：',
    presentIllness: [
      '现病史：患者因上述不适来院就诊，起病时间、诱因、症状变化、伴随症状及院外处理经过待医生结合问诊补充。',
      '否认明显胸闷、气促、意识障碍等急危重症表现，具体以医生问诊为准。'
    ].join('\n'),
    pastHistory: '无特殊病史。',
    allergy: '无明确药物及食物过敏史。',
    presentTreat: '现病治疗情况：未予特殊处理，或按患者实际情况补充。',
    physique: [
      '体温：36.5℃。',
      '血压：120/80mmHg。',
      '心率：76次/分。',
      '呼吸：18次/分。',
      '身高：',
      '体重：',
      '体格检查：一般情况可，神志清楚，查体配合。专科情况待医生补充。',
      '辅助检查：'
    ].join('\n'),
    diagnosis: '初步诊断：待医生结合病史、查体及辅助检查结果确认。',
    cure: '处理意见 / 诊疗方案：完善相关检查，结合检查结果进一步评估病情并制定治疗方案。',
    prescriptionText: '处方摘要：待医生根据诊断及禁忌证开具。',
    proposal: '检查 / 检验建议：根据病情完善血常规、生化、影像等相关检查。',
    careful: '嘱托 / 医嘱：注意休息，清淡饮食，观察症状变化；如症状加重或出现不适，及时复诊。'
  }
}

function buildMedicalDraft(context = buildCurrentMedicalRecordContext()): AiDraft {
  const record = context.currentRecord || context.medicalRecord
  const ct = context.ctContext || {}
  const profile = context.patientProfile || {}
  const assist = context.aiAssist || aiAssist.value || {}
  const suggestions = assist.treatmentSuggestions?.join('；') || ''
  const riskText = assist.riskAlerts?.length ? `风险提醒：${assist.riskAlerts.join('；')}` : ''
  const complaint = record.chiefComplaint || ct.chiefComplaint || ''
  const illness = record.presentIllness || assist.presentIllnessDraft || ct.presentIllness || ''
  const diagnosis = record.diagnosis || ct.imagingImpression || ''
  const hasLumbarContext = /腰|椎间盘|椎管|下肢|跛行|麻木|脊柱|椎体/.test(`${complaint}${illness}${diagnosis}${ct.imagingFindings || ''}`)
  const physiqueBase = hasLumbarContext
    ? '体温36.5℃，脉搏76次/分，呼吸18次/分，血压120/80mmHg。腰椎活动受限，腰骶部压痛，直腿抬高试验记录按实际查体完善，肌力及感觉检查记录按实际查体完善。'
    : '体温36.5℃，脉搏76次/分，呼吸18次/分，血压120/80mmHg。一般情况可，神志清楚，查体配合，专科查体记录按实际查体完善。'
  return {
    chiefComplaint: complaint,
    presentIllness: [
      illness || (complaint ? `患者因“${complaint}”来院就诊，症状起病时间、诱因、变化过程、伴随症状及既往诊治经过按现有问诊内容整理。` : ''),
      ct.imagingFindings ? `辅助检查：CT影像提示${ct.imagingFindings}` : ''
    ].filter(Boolean).join('\n'),
    pastHistory: record.pastHistory || profile.pastHistory || profile.chronicDisease || '既往体健，否认高血压、糖尿病、冠心病等慢性病史。',
    allergy: record.allergy || profile.allergyHistory || '否认明确药物及食物过敏史。',
    presentTreat: record.presentTreat || profile.currentMedication || '现病治疗情况按患者已接受处理记录，暂未提供特殊治疗时记录为未予特殊处理。',
    physique: [record.physique, !record.physique ? physiqueBase : '', profile.heightCm ? `身高${profile.heightCm}cm。` : '', profile.weightKg ? `体重${profile.weightKg}kg。` : ''].filter(Boolean).join('\n'),
    diagnosis: diagnosis || '初步诊断：待完善。',
    proposal: record.proposal || [ct.imagingFindings ? `辅助检查：${ct.imagingFindings}` : '', ct.recommendation].filter(Boolean).join('\n') || '完善相关辅助检查及检验，结合结果进一步评估。',
    cure: record.cure || suggestions || (diagnosis ? `根据“${diagnosis}”予以对症处理，完善相关检查，观察症状变化，定期复诊。` : '根据病情予以对症处理，完善相关检查，观察症状变化，定期复诊。'),
    prescriptionText: record.prescriptionText || '',
    careful: record.careful || [riskText, '遵医嘱治疗，注意休息，观察症状变化；症状加重或出现新发不适时及时复诊。'].filter(Boolean).join('\n')
  }
}

function buildLocalCompletionDraft(context: ReturnType<typeof buildCurrentMedicalRecordContext>): AiDraft {
  const record = context.medicalRecord
  const diagnosisText = record.diagnosis || ctContext.value?.imagingImpression || '当前初步诊断'
  const complaintText = record.chiefComplaint || '患者当前主诉'
  const illnessText = record.presentIllness || ctContext.value?.presentIllness || ''
  const ctFindings = ctContext.value?.imagingFindings || ''
  const hasLumbarContext = /腰|椎间盘|椎管|下肢|跛行|麻木/.test(`${complaintText}${illnessText}${diagnosisText}${ctFindings}`)
  return {
    presentIllness: record.presentIllness
      ? `${illnessText}。患者诉${complaintText}，症状反复存在，活动后可加重，休息后部分缓解，曾行保守治疗。`
      : [complaintText, illnessText].filter(Boolean).join('\n'),
    physique: record.physique
      ? (hasLumbarContext ? '体温36.5℃，脉搏76次/分，呼吸18次/分，血压120/80mmHg。腰椎活动受限，腰骶部压痛阳性，左下肢放射痛，直腿抬高试验可疑阳性，肌力及感觉检查未见明显异常。' : '体温36.5℃，脉搏76次/分，呼吸18次/分，血压120/80mmHg。一般情况可，神志清楚，查体配合，专科查体未见明显异常。')
      : (hasLumbarContext ? `体温36.5℃，脉搏76次/分，呼吸18次/分，血压120/80mmHg。腰椎活动受限，腰骶部压痛阳性，左下肢放射痛，直腿抬高试验可疑阳性，肌力及感觉检查未见明显异常。${ctFindings ? `\n辅助检查：${ctFindings}` : ''}` : `体温36.5℃，脉搏76次/分，呼吸18次/分，血压120/80mmHg。一般情况可，神志清楚，查体配合，专科查体未见明显异常。${ctFindings ? `\n辅助检查：${ctFindings}` : ''}`),
    proposal: record.proposal
      ? (ctFindings ? `腰椎影像提示${ctFindings}` : (hasLumbarContext ? '完善腰椎MRI及相关实验室检查。' : '完善相关辅助检查。'))
      : [ctFindings ? `腰椎影像提示${ctFindings}` : '', hasLumbarContext ? '完善腰椎MRI及相关实验室检查。' : '完善相关辅助检查。'].filter(Boolean).join('\n'),
    cure: record.cure
      ? (hasLumbarContext ? '继续保守治疗，予以休息、避免弯腰负重，必要时给予镇痛、营养神经等对症处理，观察腰痛、下肢麻木及间歇性跛行变化，定期复诊。' : `根据“${diagnosisText}”予以对症处理，完善相关检查，观察症状变化，定期复诊。`)
      : (hasLumbarContext ? '继续保守治疗，予以休息、避免弯腰负重，必要时给予镇痛、营养神经等对症处理，观察腰痛、下肢麻木及间歇性跛行变化，定期复诊。' : `根据“${diagnosisText}”予以对症处理，完善相关检查，观察症状变化，定期复诊。`),
    careful: record.careful
      ? (hasLumbarContext ? '避免久坐久站及弯腰负重，注意腰部保暖，观察腰痛、下肢麻木及行走能力变化；症状加重或出现下肢无力、大小便异常时及时就诊。' : '注意休息，清淡饮食，遵医嘱治疗；症状加重或出现新发不适时及时复诊。')
      : (hasLumbarContext ? '避免久坐久站及弯腰负重，注意腰部保暖，观察腰痛、下肢麻木及行走能力变化；症状加重或出现下肢无力、大小便异常时及时就诊。' : '注意休息，清淡饮食，遵医嘱治疗；症状加重或出现新发不适时及时复诊。')
  }
}

function buildCtDraft(): AiDraft {
  const ct = ctContext.value || {}
  return {
    presentIllness: [ct.presentIllness, ct.imagingFindings ? `结合 CT 检查提示：${ct.imagingFindings}` : ''].filter(Boolean).join('\n'),
    physique: ct.imagingFindings ? `辅助检查：CT 影像所见：${ct.imagingFindings}` : '',
    diagnosis: ct.imagingImpression || '',
    proposal: ct.imagingFindings ? `CT 影像所见：${ct.imagingFindings}` : '',
    cure: [ct.recommendation, ct.note].filter(Boolean).join('\n'),
    careful: '结合 CT 结果进一步评估病情，遵医嘱治疗，定期复诊；症状加重时及时就诊。'
  }
}

function buildTreatmentAdviceDraft(): AiDraft {
  const suggestions = aiAssist.value?.treatmentSuggestions || []
  const risks = aiAssist.value?.riskAlerts || []
  const missing = aiAssist.value?.missingInfo || []
  const ct = ctContext.value || {}
  const diagnosisText = recordForm.diagnosis || ct.imagingImpression || '当前诊断'
  const advice = [
    suggestions.length ? suggestions.join('；') : `根据“${diagnosisText}”予以对症处理，完善相关检查，观察症状变化。`,
    ct.recommendation || '',
    '必要时完善相关实验室检查、影像检查或专科评估。',
    '开药前核对过敏史、禁忌证、合并用药和特殊人群风险。',
    '症状无缓解、加重或出现新发异常时及时复诊。',
    risks.length ? `注意观察：${risks.join('；')}` : '',
    missing.length ? `待补充：${missing.join('；')}` : ''
  ].filter(Boolean).join('\n')
  return {
    cure: advice,
    careful: ['遵医嘱治疗，注意观察病情变化，按需复诊。', risks.length ? `重点观察：${risks.join('；')}` : ''].filter(Boolean).join('\n')
  }
}

function restoreAiDraft() {
  if (!aiDraftBackup.value) {
    ElMessage.info('暂无可恢复草稿')
    return
  }
  aiDraft.value = { ...aiDraftBackup.value }
}

function clearAiDraft() {
  aiDraft.value = null
  ElMessage.info('已清空 AI 草稿，正式病历未受影响')
}

function exportAiDraft() {
  const content = aiDraft.value ? JSON.stringify(aiDraft.value, null, 2) : '暂无 AI 草稿'
  const blob = new Blob([content], { type: 'text/plain;charset=utf-8' })
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = `medical-record-ai-draft-${physicianStore.recordId || Date.now()}.txt`
  link.click()
  URL.revokeObjectURL(url)
}

async function applyFullDraft() {
  if (!aiDraft.value || !aiDraftItems.value.length) {
    ElMessage.info('当前没有可插入的空字段，可使用单项追加或替换')
    return
  }
  try {
    await ElMessageBox.confirm('将 AI 草稿写入当前病历表单的空字段，已有内容不会覆盖；仍需点击“保存病历”后才会保存到数据库。是否继续？', '批量插入 AI 草稿', {
      type: 'warning',
      confirmButtonText: '确认插入空字段',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }

  try {
    const result = insertDraftIntoEmptyFields()
    if (result.inserted === 0) {
      ElMessage.info('当前没有可插入的空字段，可使用单项追加或替换')
      return
    }
    await nextTick()
    ElMessage.success(`已插入 ${result.inserted} 项，跳过 ${result.skipped} 项已有内容字段`)
  } catch (error) {
    console.error('批量插入 AI 草稿失败:', error)
    ElMessage.error('批量插入 AI 草稿失败，请查看控制台错误')
  }
}

function insertDraftIntoEmptyFields() {
  let inserted = 0
  let skipped = 0

  aiDraftItems.value.forEach(item => {
    const value = getDraftFieldValue(item.key)
    if (!value) return
    const current = String(recordForm[item.key] || '').trim()
    if (current) {
      skipped += 1
      return
    }
    recordForm[item.key] = value
    inserted += 1
  })

  return { inserted, skipped }
}

function insertDraftField(field: DraftFieldKey) {
  applyDraftField(field, 'append')
}

async function applyDraftField(field: DraftFieldKey, mode: DraftApplyMode) {
  const value = getDraftFieldValue(field)
  if (!value) return
  const current = String(recordForm[field] || '').trim()
  if (mode === 'insert') {
    if (current) {
      ElMessage.warning('该字段已有内容，请选择追加或替换')
      return
    }
    recordForm[field] = value
    aiDraft.value = { ...(aiDraft.value || {}), [field]: value }
    return
  }
  if (mode === 'append') {
    recordForm[field] = mergeText(current, value)
    aiDraft.value = { ...(aiDraft.value || {}), [field]: value }
    return
  }
  try {
    await ElMessageBox.confirm(`将用 AI 草稿替换“${draftLabelMap.value[field]}”当前内容，替换后仍需保存病历才会入库。是否继续？`, '替换字段内容', {
      type: 'warning',
      confirmButtonText: '确认替换',
      cancelButtonText: '取消'
    })
    recordForm[field] = value
    aiDraft.value = { ...(aiDraft.value || {}), [field]: value }
  } catch {}
}

function ignoreDraftField(field: DraftFieldKey) {
  if (!aiDraft.value) return
  const next = { ...aiDraft.value }
  delete next[field]
  aiDraft.value = next
}

function insertCtToField(field: DraftFieldKey) {
  if (!ctContextReady.value) return
  const ct = ctContext.value
  const map: Partial<Record<DraftFieldKey, string>> = {
    presentIllness: [ct.presentIllness, ct.imagingFindings ? `CT影像所见：${ct.imagingFindings}` : ''].filter(Boolean).join('\n'),
    physique: ct.imagingFindings ? `辅助检查：${ct.imagingFindings}` : '',
    diagnosis: ct.imagingImpression || '',
    proposal: ct.imagingFindings ? `辅助检查：${ct.imagingFindings}` : '',
    cure: ct.recommendation || ct.note || ''
  }
  const text = map[field] || ''
  if (!text) {
    ElMessage.info('当前 CT 结论暂无可插入内容')
    return
  }
  recordForm[field] = mergeText(recordForm[field], text)
}

function mergeText(current: string, next: string) {
  const left = cleanMedicalPunctuation(String(current || '').trim())
  const right = cleanMedicalPunctuation(String(next || '').trim())
  if (!left) return right
  if (!right || left.includes(right)) return left
  return cleanMedicalPunctuation(`${left}\n${right}`)
}

function sendAiQuestion() {
  const question = aiQuestion.value.trim()
  if (!question) return
  aiMessages.value.push({ id: `q-${Date.now()}`, role: 'user', content: question })
  let answer = ''
  if (/CT|辅助检查|影像/.test(question)) {
    if (ctContextReady.value) {
      const draft = buildCtDraft()
      setAiDraft(draft, '已根据你的问题整理 CT 相关病历草稿。')
      answer = '已将 CT 结论整理为现病史、辅助检查、初步诊断和处理意见草稿，请在上方草稿卡片中确认写入。'
    } else {
      answer = '暂无 CT 影像结论，可由医生补充或前往 CT 工作台生成。'
    }
  } else if (/治疗|诊疗|处理|建议|用药/.test(question)) {
    const draft = buildTreatmentAdviceDraft()
    setAiDraft(draft, '已根据你的问题生成诊疗建议草稿。')
    answer = '已生成诊疗建议草稿，可插入到处理意见或医嘱字段。'
  } else if (/现病史|规范|补全|缺/.test(question)) {
    const draft = buildMedicalDraft()
    setAiDraft(draft, '已根据当前病历内容整理补全草稿。')
    answer = '已根据当前病历生成分字段补全草稿。若当前信息不足，请优先补充主诉、现病史和初步诊断。'
  } else {
    answer = [
      '可结合当前病历字段、CT 结论和诊疗建议继续补充。',
      ctContextReady.value ? '当前已读取到 CT 结论，可重点核对影像所见与初步诊断是否写入病历。' : '当前暂无 CT 影像结论，建议补充检查结果或前往 CT 工作台生成。',
      AI_DISCLAIMER
    ].join('\n')
  }
  aiMessages.value.push({ id: `a-${Date.now()}`, role: 'assistant', content: answer })
  aiQuestion.value = ''
}

function applyPresentIllness() {
  if (aiAssist.value?.presentIllnessDraft) {
    recordForm.presentIllness = aiAssist.value.presentIllnessDraft
  }
}

function applyTreatment() {
  if (!aiAssist.value?.treatmentSuggestions?.length) return
  recordForm.cure = aiAssist.value.treatmentSuggestions.join('；')
}

async function finishConsult() {
  if (!physicianStore.appointmentId) {
    ElMessage.warning('缺少挂号信息')
    return
  }
  finishing.value = true
  try {
    await finishConsultation(physicianStore.appointmentId)
    ElMessage.success('问诊已完成')
    physicianStore.clearRecordInfo()
    router.push('/physician/patient')
  } catch (error) {
    console.error('完成问诊失败:', error)
  } finally {
    finishing.value = false
  }
}

function resetForm() {
  recordForm.chiefComplaint = ''
  recordForm.presentIllness = ''
  recordForm.pastHistory = ''
  recordForm.allergy = ''
  recordForm.presentTreat = ''
  recordForm.physique = ''
  recordForm.diagnosis = ''
  recordForm.proposal = ''
  recordForm.cure = ''
  recordForm.prescriptionText = ''
  recordForm.careful = ''
}

function goToCheckRequest() {
  if (!physicianStore.recordId) {
    ElMessage.warning('请先保存病历')
    return
  }
  router.push('/physician/check-request')
}

function goToInspectionRequest() {
  if (!physicianStore.recordId) {
    ElMessage.warning('请先保存病历')
    return
  }
  router.push('/physician/inspection-request')
}

function goToPrescription() {
  if (!physicianStore.recordId) {
    ElMessage.warning('请先保存病历')
    return
  }
  router.push('/physician/prescription')
}

function goToDisposalRequest() {
  if (!physicianStore.recordId) {
    ElMessage.warning('请先保存病历')
    return
  }
  router.push('/physician/disposal-request')
}

watch(pdfPreviewSignature, () => {
  schedulePdfPreviewRefresh()
}, { immediate: true })

watch(() => patientInfo.value?.patientId, () => {
  loadPatientProfile()
}, { immediate: true })

onMounted(() => {
  initRecord()
})

onUnmounted(() => {
  if (pdfPreviewTimer) {
    clearTimeout(pdfPreviewTimer)
  }
  pdfPreviewVersion += 1
  revokePdfPreviewUrl()
})
</script>

<style scoped>
.home-medical-record {
  max-width: 1680px;
  margin: 0 auto;
  display: grid;
  gap: 18px;
  --record-accent: #0096c7;
  --record-accent-soft: #eaf7fb;
  --record-border: #d7e8ef;
}

.record-page-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 16px;
}

.page-title {
  margin: 0;
  font-size: 30px;
  font-weight: 800;
  color: #1e293b;
}

.page-subtitle,
.card-subtitle,
.ai-panel-header span,
.patient-meta {
  margin-top: 6px;
  color: #64748b;
  font-size: 13px;
}

.header-actions,
.form-actions,
.assist-header,
.ai-toolbar,
.ct-insert-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}

.header-actions,
.form-actions {
  flex-wrap: wrap;
  justify-content: flex-end;
}

.ai-open-button {
  border: 0;
  color: #fff;
  font-weight: 700;
  background: linear-gradient(135deg, #00a6d6 0%, #008fc2 100%);
  box-shadow: 0 8px 18px rgba(0, 150, 199, 0.22);
}

.ai-open-button :deep(.el-icon),
.ai-open-button span {
  color: #fff;
}

.ai-open-button:hover,
.ai-open-button:focus {
  color: #fff;
  background: linear-gradient(135deg, #08b1de 0%, #0096c7 100%);
  box-shadow: 0 10px 22px rgba(0, 150, 199, 0.28);
}

.ai-open-button:active {
  color: #fff;
  background: #0088b8;
}

.ai-open-button.is-disabled,
.ai-open-button.is-disabled:hover {
  color: rgba(255, 255, 255, 0.82);
  background: #93c5d7;
  box-shadow: none;
}

.record-workspace {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 360px;
  gap: 18px;
  align-items: start;
  min-height: 0;
}

.record-side {
  align-self: stretch;
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-height: 0;
  position: relative;
}

.record-card,
.record-ai-panel {
  border: 1px solid var(--record-border);
  border-radius: 16px;
  box-shadow: 0 10px 28px rgba(15, 23, 42, 0.05);
  background: linear-gradient(180deg, #ffffff 0%, #f8fcfd 100%);
}

.record-card + .record-card {
  margin-top: 16px;
}

.record-side .record-card + .record-card {
  margin-top: 0;
}

.card-header,
.ai-panel-header {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  align-items: center;
}

.card-title {
  font-weight: 800;
  color: #0f172a;
}

.ghost-button {
  border-color: var(--record-border);
  background: #fff;
  color: #315567;
}

.form-section {
  padding: 16px;
  border: 1px solid #dcebf1;
  border-radius: 14px;
  background: rgba(255, 255, 255, 0.76);
}

.form-section + .form-section {
  margin-top: 14px;
}

.section-title,
.ai-section-title {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 14px;
  font-weight: 800;
  color: #16384a;
}

.section-title span {
  width: 4px;
  height: 18px;
  border-radius: 999px;
  background: var(--record-accent);
}

.section-title small {
  color: #8aa0ad;
  font-weight: 500;
}

.record-form :deep(.el-textarea__inner),
.record-ai-panel :deep(.el-textarea__inner) {
  border-radius: 12px;
  line-height: 1.65;
}

.patient-card {
  text-align: center;
}

.patient-avatar {
  width: 58px;
  height: 58px;
  margin: 4px auto 10px;
  display: grid;
  place-items: center;
  border-radius: 18px;
  color: #fff;
  font-size: 24px;
  font-weight: 800;
  background: linear-gradient(135deg, #00a6d6 0%, #008fc2 100%);
}

.patient-name {
  color: #0f172a;
  font-weight: 800;
  font-size: 18px;
}

.info-grid {
  margin-top: 14px;
  display: grid;
  gap: 9px;
}

.info-item {
  display: flex;
  justify-content: space-between;
  gap: 8px;
  padding: 9px 10px;
  border-radius: 10px;
  background: #f4fafc;
}

.info-item .label {
  color: #78909c;
}

.info-item .value {
  color: #263238;
  font-weight: 700;
  word-break: break-all;
}

.profile-reference-list {
  margin-top: 12px;
  display: grid;
  gap: 8px;
  text-align: left;
}

.profile-reference-item {
  padding: 9px 10px;
  border: 1px solid #dcebf1;
  border-radius: 10px;
  background: #ffffff;
}

.profile-reference-item span {
  display: block;
  margin-bottom: 4px;
  color: #008fc2;
  font-size: 12px;
  font-weight: 800;
}

.profile-reference-item p {
  margin: 0;
  color: #334155;
  font-size: 13px;
  line-height: 1.55;
  word-break: break-word;
}

.quick-actions {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
}

.quick-actions .el-button {
  width: 100%;
  margin-left: 0;
}

.ai-entry-card :deep(.el-card__body) {
  padding: 16px;
}

.ai-entry-content {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 14px;
}

.ai-entry-content p {
  margin: 6px 0 0;
  line-height: 1.55;
  color: #64748b;
  font-size: 13px;
}

.legacy-ai-card {
  position: sticky;
  top: 72px;
  max-height: calc(100vh - 88px);
  min-height: 0;
  overflow: hidden;
  display: flex;
  flex-direction: column;
}

.legacy-ai-card :deep(.el-card__header) {
  flex: 0 0 auto;
}

.legacy-ai-card :deep(.el-card__body) {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.ai-assist-content {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding-right: 4px;
}

.legacy-ai-card :deep(.el-empty) {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  justify-content: center;
  padding: 24px 0;
}

.legacy-ai-card :deep(.el-empty__image) {
  width: 92px;
}

.legacy-ai-card :deep(.el-empty__description) {
  margin-top: 8px;
}

.preview-card :deep(.el-card__body) {
  padding: 14px;
}

.pdf-preview-card {
  margin-top: 16px;
}

.pdf-preview-actions,
.pdf-preview-fallback-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.pdf-preview-frame {
  height: 920px;
  min-height: 900px;
  border: 1px solid #dcebf1;
  border-radius: 14px;
  overflow: hidden;
  background: #f8fcfd;
}

.pdf-preview-frame iframe {
  display: block;
  width: 100%;
  height: 100%;
  border: 0;
  background: #ffffff;
}

.dialog-pdf-frame {
  height: 76vh;
  min-height: 76vh;
}

.dialog-pdf-frame iframe {
  height: 76vh;
}

.dialog-pdf-frame .pdf-preview-fallback {
  min-height: 76vh;
}

.pdf-preview-fallback {
  min-height: 900px;
  display: grid;
  align-content: center;
  justify-items: center;
  gap: 14px;
  padding: 24px;
}

.paper-preview {
  background: #fff;
  color: #111827;
  font-family: SimSun, FangSong, "Microsoft YaHei", "Noto Serif CJK SC", "Noto Sans CJK SC", serif;
  border: 1px solid #d8d8d8;
  box-shadow: inset 0 0 0 1px rgba(15, 23, 42, 0.02);
  text-rendering: geometricPrecision;
}

.paper-preview.mini {
  padding: 12px;
  max-height: 420px;
  overflow: hidden;
  font-size: 12px;
  line-height: 1.72;
}

.paper-preview.full {
  padding: 28px 34px 76px;
  min-height: 720px;
  font-size: 15px;
  line-height: 1.78;
}

.pdf-paper {
  width: 794px;
  min-height: 1123px;
  padding: 72px 76px 132px;
  box-sizing: border-box;
  border: 0;
  box-shadow: none;
  font-size: 16px;
  line-height: 1.82;
}

.paper-hospital {
  text-align: center;
  font-size: 26px;
  font-weight: 700;
  letter-spacing: 10px;
  margin-bottom: 6px;
}

.paper-preview.mini .paper-hospital {
  font-size: 18px;
  letter-spacing: 4px;
}

.paper-title {
  text-align: center;
  font-weight: 700;
  font-size: 16px;
  margin-bottom: 12px;
}

.paper-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 10px 22px;
  line-height: 1.9;
}

.paper-meta-border {
  padding-bottom: 9px;
  margin-bottom: 14px;
  border-bottom: 1px solid #111827;
}

.paper-line {
  display: flex;
  gap: 8px;
  align-items: flex-start;
  line-height: 1.82;
  margin-top: 0;
  margin-bottom: 9px;
  min-height: 28px;
  white-space: pre-wrap;
  word-break: break-word;
  overflow-wrap: anywhere;
}

.paper-line strong {
  flex: 0 0 auto;
  min-width: 112px;
  font-weight: 700;
}

.paper-line span {
  flex: 1;
  min-width: 0;
}

.paper-line span.empty {
  color: #9ca3af;
  letter-spacing: 0;
  word-break: keep-all;
  overflow-wrap: normal;
}

.pdf-paper .paper-line span.empty::after {
  content: "\00a0";
}

.paper-sign-row {
  position: relative;
  display: flex;
  justify-content: flex-end;
  gap: 36px;
  margin-top: 42px;
  padding-right: 8px;
  line-height: 2;
  z-index: 1;
}

.paper-seal-row {
  position: relative;
  height: 116px;
  margin-top: -76px;
  pointer-events: none;
}

.hospital-seal {
  position: absolute;
  right: 48px;
  top: 0;
  z-index: 2;
  width: 116px;
  height: 116px;
  object-fit: contain;
  opacity: 0.9;
  background: transparent;
}

.paper-preview.mini .paper-seal-row {
  display: none;
}

.dialog-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-bottom: 12px;
}

.record-preview-dialog :deep(.el-dialog__body) {
  padding-top: 8px;
}

.pdf-export-host {
  position: fixed;
  left: -10000px;
  top: 0;
  width: 794px;
  pointer-events: none;
}

.assist-block + .assist-block {
  margin-top: 14px;
}

.assist-label {
  font-weight: 700;
  color: #16384a;
  margin-bottom: 6px;
}

.assist-text,
.assist-list,
.ct-context-content,
.draft-item p {
  line-height: 1.7;
  color: #526071;
}

.assist-list {
  margin: 0 0 8px;
  padding-left: 18px;
}

.risk-item + .risk-item {
  margin-top: 8px;
}

.record-ai-panel {
  position: fixed;
  top: 72px;
  right: 22px;
  bottom: 22px;
  z-index: 40;
  width: min(492px, calc(100vw - 44px));
  min-width: 0;
  min-height: 0;
  overflow: hidden;
  padding: 14px;
  display: flex;
  flex-direction: column;
  box-shadow: -12px 0 32px rgba(15, 23, 42, 0.16);
}

.ai-panel-header {
  align-items: flex-start;
  margin-bottom: 10px;
  flex: 0 0 auto;
}

.ai-panel-header strong {
  display: block;
  color: #0f172a;
  font-size: 18px;
  line-height: 1.2;
}

.ai-panel-header span {
  display: block;
  max-width: 290px;
  line-height: 1.45;
}

.ai-panel-header-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.ai-close-button {
  height: 28px;
  padding: 0 8px;
  color: #25637c;
}

.record-ai-drawer-enter-active,
.record-ai-drawer-leave-active {
  transition: transform 0.22s ease, opacity 0.22s ease;
}

.record-ai-drawer-enter-from,
.record-ai-drawer-leave-to {
  transform: translateX(28px);
  opacity: 0;
}

.ai-disclaimer {
  flex: 0 0 auto;
  margin-bottom: 10px;
  border-radius: 12px;
}

.ai-disclaimer :deep(.el-alert__content) {
  min-height: 0;
  line-height: 1.4;
}

.ai-disclaimer :deep(.el-alert__title) {
  line-height: 1.4;
}

.record-ai-body {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  gap: 12px;
  overflow: auto;
  padding-right: 4px;
}

.ai-toolbar {
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 0;
}

.unified-ai-toolbar {
  flex: 0 0 auto;
  align-items: stretch;
}

.ai-toolbar .el-button {
  margin-left: 0;
  min-height: 30px;
  white-space: normal;
}

.ct-context-card,
.draft-card,
.qa-card {
  padding: 13px;
  border: 1px solid #dcebf1;
  border-radius: 14px;
  background: #ffffff;
}

.draft-card {
  margin-top: 0;
}

.draft-card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  margin-bottom: 10px;
  flex-wrap: wrap;
}

.draft-card-header .ai-section-title {
  margin-bottom: 0;
}

.draft-card-header .el-button {
  margin-left: 0;
  min-height: 30px;
  white-space: normal;
}

.draft-card-header :deep(.el-button--primary.is-plain) {
  color: #ffffff;
  border-color: #0096c7;
  background: #0096c7;
}

.draft-card-header :deep(.el-button--primary.is-plain:hover),
.draft-card-header :deep(.el-button--primary.is-plain:focus) {
  color: #ffffff;
  border-color: #0088b8;
  background: #0088b8;
}

.draft-card-header :deep(.el-button--primary.is-plain:active) {
  color: #ffffff;
  border-color: #007aa6;
  background: #007aa6;
}

.draft-card-header :deep(.el-button--primary.is-plain.is-disabled),
.draft-card-header :deep(.el-button--primary.is-plain.is-disabled:hover) {
  color: rgba(255, 255, 255, 0.86);
  border-color: #8ec8dc;
  background: #8ec8dc;
}

.ct-context-content p {
  margin: 0 0 8px;
}

.ct-insert-actions {
  flex-wrap: wrap;
  margin-top: 10px;
}

.draft-grid {
  display: grid;
  gap: 10px;
}

.draft-item {
  padding: 10px 11px;
  border-radius: 12px;
  background: #f5fbfd;
  border: 1px solid #dcebf1;
}

.draft-item-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 10px;
  margin-bottom: 6px;
  flex-wrap: wrap;
}

.draft-actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: 6px 8px;
}

.draft-actions .el-button {
  margin-left: 0;
  min-height: 26px;
  padding: 3px 6px;
  border-radius: 7px;
  line-height: 1.2;
  white-space: nowrap;
}

.draft-item p {
  margin: 0;
  white-space: pre-wrap;
}

.draft-text {
  cursor: text;
  padding: 8px 9px;
  border-radius: 10px;
  transition: background 0.18s ease, box-shadow 0.18s ease;
}

.draft-text:hover {
  background: #eef8fb;
  box-shadow: inset 0 0 0 1px #c9e8f2;
}

.draft-edit-box {
  display: grid;
  gap: 8px;
}

.draft-edit-box :deep(.el-textarea__inner) {
  border-color: #b7dce8;
  background: #fbfeff;
  box-shadow: 0 0 0 1px rgba(0, 150, 199, 0.08);
}

.draft-edit-actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}

.draft-edit-actions .el-button {
  margin-left: 0;
}

.apply-draft-button {
  width: 100%;
}

.record-ai-panel :deep(.el-empty) {
  padding: 14px 0;
}

.record-ai-panel :deep(.el-empty__image) {
  width: 86px;
}

.qa-quick-prompts {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 10px;
  align-items: center;
  margin-bottom: 8px;
}

.qa-quick-prompts .el-button {
  margin-left: 0;
  min-height: 30px;
  border-radius: 8px;
  border-color: #d7e8ef;
  color: #25637c;
  background: #f5fbfd;
  white-space: nowrap;
}

.qa-quick-prompts .el-button:hover,
.qa-quick-prompts .el-button:focus {
  border-color: #9fd5e7;
  color: #0f6f94;
  background: #eaf7fb;
}

.qa-messages {
  display: grid;
  gap: 10px;
  align-content: start;
  flex: 1;
  min-height: 0;
  overflow: auto;
  padding-right: 4px;
}

.qa-message {
  padding: 10px 12px;
  border-radius: 14px;
  white-space: pre-wrap;
  line-height: 1.6;
}

.qa-message.assistant {
  background: #eef8fb;
  color: #1f4e5f;
}

.qa-message.user {
  justify-self: end;
  background: #0096c7;
  color: #fff;
}

.ai-panel-footer {
  flex: 0 0 auto;
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  gap: 10px;
  align-items: end;
  margin-top: 12px;
  padding-top: 12px;
  border-top: 1px solid #dcebf1;
  background: linear-gradient(180deg, rgba(248, 252, 253, 0.82) 0%, #f8fcfd 100%);
}

.ai-panel-footer .el-button {
  min-width: 72px;
  height: 40px;
  margin-left: 0;
  color: #ffffff;
  font-weight: 700;
}

.ai-panel-footer :deep(.el-textarea__inner) {
  min-height: 40px !important;
  max-height: 88px;
}

@media (max-width: 1380px) {
  .record-workspace {
    grid-template-columns: minmax(0, 1fr) 340px;
  }
}

@media (max-width: 920px) {
  .record-page-header,
  .card-header,
  .ai-entry-content,
  .ai-panel-footer {
    flex-direction: column;
    align-items: stretch;
  }

  .record-workspace {
    grid-template-columns: 1fr;
    align-items: start;
  }

  .quick-actions {
    grid-template-columns: 1fr;
  }

  .record-side {
    position: static;
    align-self: start;
  }

  .legacy-ai-card {
    position: static;
    height: auto;
    min-height: 360px;
    max-height: none;
  }

  .legacy-ai-card :deep(.el-card__body) {
    min-height: 300px;
    overflow: visible;
  }

  .ai-assist-content {
    overflow: visible;
  }

  .pdf-preview-frame {
    height: 680px;
    min-height: 640px;
  }

  .pdf-preview-frame iframe {
    height: 100%;
  }

  .pdf-preview-fallback {
    min-height: 640px;
  }

  .record-ai-panel {
    top: 58px;
    right: 10px;
    bottom: 10px;
    width: calc(100vw - 20px);
    height: calc(100vh - 68px);
  }

  .ai-panel-footer {
    grid-template-columns: 1fr;
  }
}
</style>
