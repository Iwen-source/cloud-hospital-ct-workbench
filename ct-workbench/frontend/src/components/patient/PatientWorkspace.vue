<template>
  <main class="workspace patient-workspace">
    <section class="patient-directory">
      <div class="patient-directory__header">
        <div>
          <h2>患者资料中心</h2>
          <p>按患者聚合病历、检查申请、影像 Study 与序列。</p>
        </div>
        <el-button :icon="Refresh" @click="reloadPatients">刷新</el-button>
      </div>

      <div class="patient-search-panel">
        <el-input v-model="store.patientSearch.keyword" placeholder="姓名 / 患者ID / 病历号 / 检查号 / 部位" clearable @keyup.enter="reloadPatients" />
        <div class="patient-filter-row">
          <el-input v-model="store.patientSearch.bodyPart" placeholder="检查部位" clearable @keyup.enter="reloadPatients" />
          <el-select v-model="store.patientSearch.sourceType" clearable placeholder="数据格式">
            <el-option label="DICOM" value="dicom" />
            <el-option label="NIfTI" value="nifti" />
          </el-select>
        </div>
        <div class="patient-filter-row">
          <el-date-picker
            v-model="store.patientSearch.dateRange"
            type="daterange"
            value-format="YYYY-MM-DD"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            clearable
          />
          <el-button type="primary" :icon="Search" @click="reloadPatients">检索</el-button>
        </div>
      </div>

      <div v-loading="store.patientLoading" class="patient-list">
        <button
          v-for="patient in store.patients"
          :key="patient.patientId"
          class="patient-list-item"
          :class="{ active: String(patient.patientId) === String(store.activePatientId) }"
          type="button"
          @click="selectPatient(patient.patientId)"
        >
          <span class="patient-list-item__top">
            <strong>{{ patient.patientName || '未命名患者' }}</strong>
            <el-tag size="small" effect="light">{{ patient.status || '未录入' }}</el-tag>
          </span>
          <span class="patient-list-item__meta">ID {{ patient.patientId }}</span>
          <span class="patient-list-item__meta">
            {{ display(patient.gender) }} / {{ patient.age ? `${patient.age}岁` : display(patient.birthday) }}
          </span>
          <span class="patient-list-item__meta">
            最近：{{ display(patient.latestStudyDate) }} · {{ display(patient.latestBodyPart) }}
          </span>
          <span class="patient-list-item__stats">
            <em>{{ patient.recordCount || 0 }}份病历</em>
            <em>{{ patient.imagingStudyCount || 0 }}次影像</em>
          </span>
        </button>
        <el-empty v-if="!store.patientLoading && !store.patients.length" description="暂无匹配患者" :image-size="72" />
      </div>

      <el-pagination
        small
        layout="total, prev, pager, next"
        :total="store.patientsTotal"
        :page-size="store.patientSize"
        v-model:current-page="store.patientPage"
        @current-change="store.searchPatients"
      />
    </section>

    <section class="patient-detail-area">
      <el-alert v-if="store.patientError" type="error" :closable="false" :title="store.patientError" show-icon>
        <template #default>
          <el-button size="small" @click="reloadPatients">重新加载</el-button>
        </template>
      </el-alert>

      <el-empty v-if="!store.selectedPatient && !store.patientLoading" description="请选择患者查看详情" />

      <template v-if="store.selectedPatient">
        <section class="patient-profile">
          <div class="patient-profile__main">
            <div class="patient-avatar large">
              <el-icon><User /></el-icon>
            </div>
            <div>
              <h2>{{ store.selectedPatient.patientName }}</h2>
              <p>
                患者ID：{{ store.selectedPatient.patientId }}
                <span v-if="store.selectedPatient.caseNumber"> · 病例号：{{ store.selectedPatient.caseNumber }}</span>
              </p>
              <div class="patient-tags">
                <el-tag>{{ display(store.selectedPatient.gender) }}</el-tag>
                <el-tag type="info">{{ store.selectedPatient.age ? `${store.selectedPatient.age}岁` : display(store.selectedPatient.birthday) }}</el-tag>
                <el-tag type="success">{{ store.selectedPatient.imagingStudyCount || 0 }}次影像</el-tag>
                <el-tag type="warning">{{ store.selectedPatient.recordCount || 0 }}份病历</el-tag>
                <el-tag v-if="store.selectedPatient.sourceType" type="info">{{ store.selectedPatient.sourceType }}</el-tag>
              </div>
            </div>
          </div>
          <dl class="patient-info-grid">
            <div><dt>手机号</dt><dd>{{ display(store.selectedPatient.phone) }}</dd></div>
            <div><dt>身份证</dt><dd>{{ display(store.selectedPatient.idCardNo) }}</dd></div>
            <div><dt>血型</dt><dd>{{ display(store.selectedPatient.bloodType) }}</dd></div>
            <div><dt>出生日期</dt><dd>{{ display(store.selectedPatient.birthday) }}</dd></div>
            <div><dt>过敏史</dt><dd>{{ display(store.selectedPatient.allergyHistory) }}</dd></div>
            <div><dt>既往史</dt><dd>{{ display(store.selectedPatient.pastHistory) }}</dd></div>
            <div><dt>当前诊断/问题</dt><dd>{{ display(store.selectedPatient.currentDiagnosis) }}</dd></div>
            <div><dt>最近检查</dt><dd>{{ display(store.selectedPatient.latestStudyDate) }}</dd></div>
          </dl>
        </section>

        <el-tabs v-model="activeTab" class="patient-tabs">
          <el-tab-pane label="历史病历" name="records">
            <div class="timeline-list">
              <article v-for="record in store.patientRecords" :key="record.recordId" class="history-card">
                <header>
                  <div>
                    <h3>MR{{ record.recordId }}</h3>
                    <p>{{ display(record.updatedAt || record.createdAt) }} · {{ display(record.doctorName) }}</p>
                  </div>
                  <el-tag>{{ display(record.status) }}</el-tag>
                </header>
                <dl class="history-grid">
                  <div><dt>主诉</dt><dd>{{ display(record.chiefComplaint) }}</dd></div>
                  <div><dt>现病史</dt><dd>{{ display(record.presentIllness) }}</dd></div>
                  <div><dt>既往史</dt><dd>{{ display(record.pastHistory) }}</dd></div>
                  <div><dt>初步诊断</dt><dd>{{ display(record.diagnosis) }}</dd></div>
                  <div><dt>处理意见</dt><dd>{{ display(record.proposal || record.cure) }}</dd></div>
                  <div><dt>关联检查</dt><dd>{{ record.imagingStudies?.length || 0 }} 次</dd></div>
                </dl>
                <div class="history-actions">
                  <el-button
                    v-for="study in record.imagingStudies || []"
                    :key="study.studyId"
                    size="small"
                    :icon="View"
                    @click="enterStudy(study)"
                  >
                    查看 {{ display(study.bodyPart || study.studyDescription) }}
                  </el-button>
                  <span v-if="!(record.imagingStudies || []).length" class="muted">暂无关联影像</span>
                </div>
              </article>
              <el-empty v-if="!store.patientRecords.length" description="暂无历史病历" />
            </div>
          </el-tab-pane>

          <el-tab-pane label="历史影像" name="imaging">
            <el-table
              :data="store.patientImagingStudies"
              row-key="studyId"
              size="small"
              class="patient-study-table"
            >
              <el-table-column type="expand">
                <template #default="{ row }">
                  <div class="series-panel">
                    <el-table :data="row.series || []" size="small" row-key="seriesUid">
                      <el-table-column prop="seriesUid" label="Series UID" min-width="160" />
                      <el-table-column prop="seriesDescription" label="序列名称" min-width="160" />
                      <el-table-column prop="sourceType" label="格式" width="80" />
                      <el-table-column prop="imageCount" label="图像数" width="86" />
                      <el-table-column label="数据角色" width="120">
                        <template #default="{ row: series }">
                          <el-tag :type="series.isOriginalCt ? 'success' : 'warning'" size="small">
                            {{ series.isOriginalCt ? '原始CT' : roleText(series.dataRole) }}
                          </el-tag>
                        </template>
                      </el-table-column>
                      <el-table-column prop="dataPathLabel" label="数据状态/路径" min-width="220">
                        <template #default="{ row: series }">
                          {{ display(series.dataStatus) }}<span v-if="series.dataPathLabel"> · {{ series.dataPathLabel }}</span>
                        </template>
                      </el-table-column>
                      <el-table-column label="可加载" width="86">
                        <template #default="{ row: series }">
                          <el-tag :type="series.canLoad ? 'success' : 'danger'" size="small">{{ series.canLoad ? '是' : '否' }}</el-tag>
                        </template>
                      </el-table-column>
                    </el-table>
                  </div>
                </template>
              </el-table-column>
              <el-table-column prop="studyId" label="Study" width="140" />
              <el-table-column prop="examOrderId" label="检查申请" width="140" />
              <el-table-column prop="studyDate" label="检查日期" width="150" />
              <el-table-column prop="modality" label="模态" width="70" />
              <el-table-column prop="bodyPart" label="部位" width="100" />
              <el-table-column prop="itemName" label="检查名称" min-width="150" />
              <el-table-column prop="sourceType" label="格式" width="80" />
              <el-table-column label="序列/图像" width="110">
                <template #default="{ row }">{{ row.seriesCount || 0 }} / {{ row.imageCount || 0 }}</template>
              </el-table-column>
              <el-table-column label="状态" width="130">
                <template #default="{ row }">
                  <el-tag size="small">{{ display(row.status) }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column label="AI/报告" width="150">
                <template #default="{ row }">
                  <span>{{ row.aiStatus || '未分析' }} · {{ row.reportStatus || '未生成' }}</span>
                </template>
              </el-table-column>
              <el-table-column label="操作" width="110" fixed="right">
                <template #default="{ row }">
                  <el-button type="primary" size="small" :icon="View" @click="enterStudy(row)">进入阅片</el-button>
                </template>
              </el-table-column>
            </el-table>
            <el-empty v-if="!store.patientImagingStudies.length" description="暂无历史影像" />
          </el-tab-pane>
        </el-tabs>
      </template>
    </section>
  </main>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { Refresh, Search, User, View } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { useWorkstationStore } from '../../stores/workstation'

const store = useWorkstationStore()
const activeTab = ref('records')

function display(value) {
  if (value === undefined || value === null || value === '') return '未录入'
  return value
}

function roleText(role) {
  if (role === 'segmentation') return '分割/标签'
  if (role === 'preview') return '预览图'
  if (role === 'original') return '原始CT'
  return '派生数据'
}

async function reloadPatients() {
  store.patientPage = 1
  try {
    await store.searchPatients()
  } catch {
    ElMessage.error('患者列表加载失败')
  }
}

async function selectPatient(patientId) {
  try {
    await store.loadPatientDetail(patientId)
  } catch {
    ElMessage.error('患者详情加载失败')
  }
}

async function enterStudy(study) {
  try {
    await store.openPatientStudy(study)
    ElMessage.success(`已进入 Study ${study.studyId}`)
  } catch {
    ElMessage.error('进入阅片失败')
  }
}

onMounted(async () => {
  if (!store.patients.length) {
    await store.searchPatients().catch(() => {})
  } else if (store.activePatientId && !store.selectedPatient) {
    await store.loadPatientDetail(store.activePatientId, { silent: true }).catch(() => {})
  }
})
</script>
