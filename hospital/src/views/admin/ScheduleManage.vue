<template>
  <div class="schedule-manage-page">
    <div class="page-header">
      <div>
        <h2 class="page-title">排班管理</h2>
        <p class="page-subtitle">上方周排班表用于快速查看一周各科室排班，下方保留原有排班列表做精细管理。</p>
      </div>
    </div>

    <div class="assistant-floating-rail">
      <div class="assistant-floating-layer">
        <Transition name="assistant-float">
          <div
            v-if="assistantVisible"
            ref="assistantPanelRef"
            :class="['assistant-card', 'assistant-card--floating', { 'assistant-card--dragging': assistantPanel.dragging }]"
            :style="assistantPanelStyle"
          >
            <template v-if="assistantContentReady">
              <div class="assistant-header" @pointerdown="startAssistantDrag">
                <div>
                  <div class="assistant-title">排班AI助手</div>
                  <div class="assistant-subtitle">自然语言生成建议，确认后才会保存</div>
                </div>
                <el-button size="small" class="assistant-collapse-button" @pointerdown.stop @click="closeAssistant">收起</el-button>
              </div>

              <div class="assistant-shortcuts">
                <el-button size="small" class="assistant-shortcut-button" :disabled="aiBusy" @click="runShortcut('generate-week')">一键生成本周排班</el-button>
                <el-button size="small" class="assistant-shortcut-button" :disabled="aiBusy" @click="runShortcut('generate-dept')">按科室生成排班</el-button>
                <el-button size="small" class="assistant-shortcut-button" :disabled="aiBusy" @click="runShortcut('check-conflict')">检查排班冲突</el-button>
                <el-button size="small" class="assistant-shortcut-button" :disabled="aiBusy" @click="runShortcut('optimize-quota')">优化号源分配</el-button>
                <el-button size="small" class="assistant-shortcut-button" :disabled="aiBusy" @click="runShortcut('reorder-week')">调整排班顺序</el-button>
                <el-button size="small" class="assistant-shortcut-button assistant-shortcut-button--wide" :disabled="aiBusy" @click="runShortcut('clear-draft')">清空本周未确认排班</el-button>
              </div>

              <div :class="['assistant-body', { 'assistant-body--with-drafts': assistantDrafts.length }]">
                <el-alert
                  v-if="assistantStatus"
                  :title="assistantStatus"
                  :type="assistantStatusType"
                  :closable="false"
                  show-icon
                  class="assistant-alert"
                />

                <div ref="assistantScrollRef" class="assistant-conversation">
                  <div v-for="(message, index) in assistantMessages" :key="`${message.role}-${index}`" :class="['assistant-message', message.role]">
                    <div class="assistant-avatar">
                      <el-avatar
                        :size="32"
                        :icon="message.role === 'assistant' ? MagicStick : UserFilled"
                        :style="message.role === 'assistant' ? { background: 'linear-gradient(135deg, #00a6d6 0%, #008fc2 100%)' } : { background: '#e8f4fb', color: '#25637c' }"
                      />
                    </div>
                    <div class="assistant-message-main">
                      <div class="assistant-bubble">{{ message.content }}</div>
                    </div>
                  </div>
                </div>

                <div v-if="assistantDrafts.length" class="assistant-draft">
                  <div class="assistant-section-title">
                    <span>待确认排班建议</span>
                    <span>{{ assistantDrafts.length }} 条</span>
                  </div>
                  <div class="assistant-draft-list">
                    <div v-for="(item, index) in assistantDrafts" :key="`${item.doctorId}-${item.workDate}-${item.timeSlot}-${index}`" class="assistant-draft-item">
                      <div class="assistant-draft-main">
                        <div class="assistant-draft-title">{{ item.deptName }}｜{{ item.doctorName }}</div>
                        <div class="assistant-draft-meta">
                          {{ item.weekDay || resolveWeekday(item.workDate) }} {{ item.workDate.slice(5) }} {{ item.timeSlotDesc }}
                        </div>
                        <div class="assistant-draft-meta">
                          {{ item.registName || '未配置号别' }}｜{{ item.registFee ? `¥${item.registFee}` : '费用待定' }}｜总号源 {{ item.totalQuota }}
                        </div>
                      </div>
                    </div>
                  </div>
                </div>
              </div>

              <div v-if="assistantDrafts.length" class="assistant-draft-actions">
                <el-button class="draft-save-secondary" :loading="saving" @click="confirmSaveAssistantDraft('KEEP_EXISTING')">保留现有排班</el-button>
                <el-button type="primary" :loading="saving" @click="confirmSaveAssistantDraft('MERGE')">合并新增空白时段</el-button>
              </div>

              <div class="assistant-input">
                <el-input
                  v-model="assistantInput"
                  type="textarea"
                  :rows="4"
                  :disabled="aiBusy"
                  resize="none"
                  placeholder="例如：帮我给下周口腔修复科安排医生；本周每天上午至少安排两名内科医生；检查周一上午哪些科室没有医生。"
                  @keyup.ctrl.enter="sendAssistantMessage"
                />
                <div class="assistant-input-actions">
                  <span class="assistant-input-hint">支持自然语言生成建议，不会直接覆盖正式排班。</span>
                  <el-button type="primary" :loading="aiLoading" :disabled="aiBusy || !assistantInput.trim()" @click="sendAssistantMessage">
                    发送
                  </el-button>
                </div>
              </div>
            </template>
            <div v-else class="assistant-skeleton">
              <div class="assistant-skeleton-block assistant-skeleton-block--title"></div>
              <div class="assistant-skeleton-block"></div>
              <div class="assistant-skeleton-block"></div>
              <div class="assistant-skeleton-block assistant-skeleton-block--large"></div>
            </div>
          </div>
        </Transition>
      </div>
    </div>

    <div class="page-layout">
      <div class="main-column">
        <el-card shadow="hover" class="dashboard-card week-card">
          <template #header>
            <div class="card-header">
              <div class="header-group">
                <span>周排班表</span>
                <span class="header-desc">{{ currentWeekRangeText }}</span>
              </div>
              <div class="header-actions">
                <el-button class="ghost-button" @click="switchWeek(-1)">上一周</el-button>
                <el-button class="ghost-button" @click="goCurrentWeek">本周</el-button>
                <el-button class="ghost-button" @click="switchWeek(1)">下一周</el-button>
                <el-button type="primary" class="assistant-entry-button" @click="toggleAssistant">
                  <el-icon><MagicStick /></el-icon> {{ assistantVisible ? '收起AI助手' : 'AI排班助手' }}
                </el-button>
              </div>
            </div>
          </template>

          <div class="filter-bar">
            <el-select v-model="filters.deptId" clearable placeholder="按科室筛选" class="filter-control">
              <el-option v-for="dept in deptOptions" :key="dept.deptId" :label="dept.deptName" :value="dept.deptId" />
            </el-select>
            <el-select v-model="filters.doctorId" clearable filterable placeholder="按医生筛选" class="filter-control">
              <el-option
                v-for="doctor in filteredDoctorOptions"
                :key="doctor.doctorId"
                :label="`${doctor.doctorName}｜${doctor.deptName}`"
                :value="doctor.doctorId"
              />
            </el-select>
            <el-date-picker
              v-model="filterDateRange"
              type="daterange"
              value-format="YYYY-MM-DD"
              range-separator="至"
              start-placeholder="开始日期"
              end-placeholder="结束日期"
              class="filter-control filter-range"
            />
            <el-select v-model="filters.timeSlot" clearable placeholder="按上午/下午筛选" class="filter-control">
              <el-option label="上午" value="MORNING" />
              <el-option label="下午" value="AFTERNOON" />
            </el-select>
            <el-select v-model="filters.registName" clearable placeholder="按号别筛选" class="filter-control">
              <el-option v-for="item in registNameOptions" :key="item" :label="item" :value="item" />
            </el-select>
            <el-button type="primary" @click="openCreateDialog">
              <el-icon><Plus /></el-icon> 手动新增排班
            </el-button>
            <el-button class="ghost-button" @click="resetFilters">重置筛选</el-button>
            <el-button type="primary" :loading="loading" @click="loadData({ force: true })">刷新</el-button>
          </div>

          <div v-if="loading" class="week-loading">正在同步本周排班数据...</div>

          <div class="week-table-wrap">
            <table class="week-table">
              <thead>
                <tr>
                  <th class="dept-column">科室</th>
                  <th v-for="column in weekColumns" :key="column.key" :class="['time-column', { 'current-time-column': column.isCurrent }]">
                    <div class="time-head">{{ column.weekday }}</div>
                    <div class="time-date">{{ column.displayDate }}</div>
                    <div class="time-slot">{{ column.slotLabel }}</div>
                  </th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="row in weekTableRows" :key="row.deptId">
                  <td class="dept-cell">{{ row.deptName }}</td>
                  <td
                    v-for="cell in row.cells"
                    :key="cell.key"
                    :class="['schedule-cell', { active: isActiveCell(row.deptId, cell.date, cell.timeSlot), 'current-time-cell': cell.isCurrent }]"
                    @click="focusCell(row.deptId, cell.date, cell.timeSlot)"
                  >
                    <div v-if="cell.items.length" class="doctor-list">
                      <button
                        v-for="item in cell.items"
                        :key="item.scheduleId"
                        type="button"
                        :class="['doctor-chip', `doctor-chip--${item.titleTag}`]"
                        @click.stop="focusDoctorFromCell(item)"
                      >
                        <div class="doctor-chip-head">
                          <div class="doctor-chip-name">{{ item.doctorName }}</div>
                          <el-tag :type="item.titleTag" size="small" effect="plain">
                            {{ item.doctorTitleText }}
                          </el-tag>
                        </div>
                        <div class="doctor-chip-meta">{{ item.registName || '未配置号别' }}</div>
                        <div class="doctor-chip-quota">剩余 {{ item.remainQuota }}/总 {{ item.totalQuota }}</div>
                      </button>
                    </div>
                    <div v-else class="empty-cell">暂无排班</div>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>
        </el-card>

        <el-card shadow="hover" class="dashboard-card list-card">
          <template #header>
            <div class="card-header">
              <div class="header-group header-group-compact">
                <span>排班列表</span>
                <span class="header-desc">当前显示 {{ pagedScheduleList.length }} 条，共 {{ sortedScheduleList.length }} 条排班</span>
              </div>
            </div>
          </template>

          <div class="list-filter-bar">
            <el-input
              v-model="listFilters.keyword"
              clearable
              placeholder="搜索排班ID / 医生 / 科室 / 职称 / 号别"
              class="list-keyword"
              @keyup.enter="applyListSearch"
            />
            <el-select v-model="listFilters.deptName" clearable filterable placeholder="科室筛选" class="list-filter-control">
              <el-option v-for="dept in listDeptNameOptions" :key="dept" :label="dept" :value="dept" />
            </el-select>
            <el-date-picker
              v-model="listDateRange"
              type="daterange"
              value-format="YYYY-MM-DD"
              range-separator="至"
              start-placeholder="开始日期"
              end-placeholder="结束日期"
              class="list-date-range"
            />
            <el-select v-model="listFilters.timeSlot" clearable placeholder="时段筛选" class="list-filter-control">
              <el-option label="上午" value="MORNING" />
              <el-option label="下午" value="AFTERNOON" />
              <el-option label="晚上" value="EVENING" />
            </el-select>
            <el-select v-model="listFilters.status" clearable placeholder="状态筛选" class="list-filter-control">
              <el-option label="可预约" value="ACTIVE" />
              <el-option label="已满" value="FULL" />
              <el-option label="停诊" value="CANCELLED" />
              <el-option label="已过期" value="EXPIRED" />
            </el-select>
            <el-button type="primary" @click="applyListSearch">查询</el-button>
            <el-button class="ghost-button" @click="resetListFilters">重置</el-button>
          </div>

          <div class="list-table-wrap">
            <el-table
              ref="listTableRef"
              :data="pagedScheduleList"
              stripe
              v-loading="loading"
              empty-text="暂无排班数据"
              class="schedule-list-table"
              :default-sort="{ prop: 'workDate', order: 'ascending' }"
              @sort-change="handleListSortChange"
            >
              <el-table-column type="index" label="#" width="64" :index="resolveListIndex" />
              <el-table-column prop="scheduleId" label="排班ID" min-width="170" sortable="custom" class-name="nowrap-cell" />
              <el-table-column prop="doctorName" label="医生" min-width="110" sortable="custom" />
              <el-table-column prop="doctorTitle" label="职称" min-width="120" sortable="custom" />
              <el-table-column prop="deptName" label="科室" min-width="120" sortable="custom" />
              <el-table-column prop="workDate" label="日期" min-width="120" sortable="custom" />
              <el-table-column prop="weekDay" label="星期" min-width="84" />
              <el-table-column prop="timeSlotDesc" label="时段" min-width="84" />
              <el-table-column prop="registName" label="号别" min-width="120" sortable="custom">
              <template #default="{ row }">
                <span>{{ row.registName || '-' }}</span>
              </template>
            </el-table-column>
              <el-table-column prop="registFee" label="费用" min-width="84" sortable="custom">
              <template #default="{ row }">
                <span>{{ row.registFee ? `¥${row.registFee}` : '-' }}</span>
              </template>
            </el-table-column>
              <el-table-column prop="totalQuota" label="总号源" min-width="96" sortable="custom" />
              <el-table-column prop="remainQuota" label="剩余" min-width="96" sortable="custom" />
              <el-table-column prop="status" label="状态" min-width="96">
              <template #default="{ row }">
                <el-tag :type="statusTagType(row.status)" size="small">
                  {{ statusLabel(row.status) }}
                </el-tag>
              </template>
            </el-table-column>
              <el-table-column label="操作" width="160" fixed="right">
              <template #default="{ row }">
                <el-button type="primary" size="small" @click="handleEdit(row)">编辑</el-button>
                <el-popconfirm title="确定删除该排班？" @confirm="handleDelete(row.scheduleId)">
                  <template #reference>
                    <el-button type="danger" size="small">删除</el-button>
                  </template>
                </el-popconfirm>
              </template>
            </el-table-column>
            </el-table>
          </div>

          <div class="list-pagination">
            <span class="pagination-total">共 {{ sortedScheduleList.length }} 条排班</span>
            <el-pagination
              v-model:current-page="listPagination.page"
              v-model:page-size="listPagination.pageSize"
              :page-sizes="[10, 20, 50, 100]"
              :total="sortedScheduleList.length"
              layout="sizes, prev, pager, next, jumper"
              background
              @size-change="handleListPageSizeChange"
              @current-change="handleListPageChange"
            />
          </div>
        </el-card>
      </div>
    </div>

    <el-dialog v-model="createDialog.visible" title="新增排班" width="580px">
      <el-form :model="createDialog.form" label-width="100px">
        <el-form-item label="选择医生" required>
          <el-select
            v-model="createDialog.form.doctorId"
            placeholder="请选择医生"
            style="width: 100%"
            filterable
            @change="onDoctorChange"
          >
            <el-option
              v-for="d in doctorOptions"
              :key="d.doctorId"
              :label="`${d.doctorName}（${d.deptName}）`"
              :value="d.doctorId"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="选择科室" required>
          <el-select
            v-model="createDialog.form.deptId"
            placeholder="请选择科室"
            style="width: 100%"
            filterable
            @change="onDeptChange"
          >
            <el-option
              v-for="d in deptOptions"
              :key="d.deptId"
              :label="d.deptName"
              :value="d.deptId"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="日期范围" required>
          <el-date-picker
            v-model="dateRange"
            type="daterange"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            value-format="YYYY-MM-DD"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="出诊星期">
          <el-checkbox-group v-model="createDialog.form.weekDays">
            <el-checkbox :value="1" label="周一" />
            <el-checkbox :value="2" label="周二" />
            <el-checkbox :value="3" label="周三" />
            <el-checkbox :value="4" label="周四" />
            <el-checkbox :value="5" label="周五" />
            <el-checkbox :value="6" label="周六" />
            <el-checkbox :value="7" label="周日" />
          </el-checkbox-group>
          <span class="form-hint">不选则全周生成</span>
        </el-form-item>
        <el-form-item label="时段" required>
          <el-select v-model="createDialog.form.timeSlot" placeholder="选择时段" style="width: 100%">
            <el-option label="上午" value="MORNING" />
            <el-option label="下午" value="AFTERNOON" />
            <el-option label="晚上" value="EVENING" />
          </el-select>
        </el-form-item>
        <el-form-item label="挂号级别" required v-if="createDialog.form.doctorType === 'OUTPATIENT'">
          <el-select
            v-model="createDialog.form.registLevelId"
            placeholder="请先选择医生"
            style="width: 100%"
            filterable
            :disabled="!createDialog.form.doctorTitle"
          >
            <el-option
              v-for="r in registLevelOptions"
              :key="r.id"
              :label="`${r.registName}（¥${r.registFee}）`"
              :value="r.id"
            />
          </el-select>
          <span v-if="createDialog.form.doctorTitle" class="form-hint">根据医生职称「{{ createDialog.form.doctorTitle }}」自动筛选</span>
        </el-form-item>
        <el-form-item label="每日号源" required v-if="createDialog.form.doctorType === 'OUTPATIENT'">
          <el-input-number v-model="createDialog.form.totalQuota" :min="1" :max="200" style="width: 100%" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createDialog.visible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleCreate">批量生成</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="editDialog.visible" title="编辑排班" width="480px">
      <el-form :model="editDialog.form" label-width="100px">
        <el-form-item label="工作日期" required>
          <el-date-picker
            v-model="editDialog.form.workDate"
            type="date"
            placeholder="选择日期"
            value-format="YYYY-MM-DD"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="时段" required>
          <el-select v-model="editDialog.form.timeSlot" placeholder="选择时段" style="width: 100%">
            <el-option label="上午" value="MORNING" />
            <el-option label="下午" value="AFTERNOON" />
            <el-option label="晚上" value="EVENING" />
          </el-select>
        </el-form-item>
        <el-form-item label="总号源" required>
          <el-input-number v-model="editDialog.form.totalQuota" :min="1" :max="200" style="width: 100%" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editDialog.visible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleUpdate">保存修改</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, shallowRef, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { MagicStick, Plus, UserFilled } from '@element-plus/icons-vue'
import { useRoute } from 'vue-router'
import { getRequestErrorMessage } from '../../api/request'
import {
  createAiScheduleDraft,
  createScheduleBatch,
  deleteSchedule,
  getDeptList,
  getDoctorList,
  getRegistLevelByTitle,
  getRegistLevelList,
  getScheduleList,
  saveAiScheduleDraft,
  updateSchedule
} from '../../api/appointment'
import type { Department, Doctor, RegistLevel, Schedule, ScheduleDraftItem } from '../../types'

type AssistantMessage = {
  role: 'assistant' | 'user'
  content: string
}

type AssistantDraftItem = ScheduleDraftItem & {
  weekDay?: string
  registName?: string
  registFee?: number
}

type AssistantDraftMergeMode = 'KEEP_EXISTING' | 'MERGE'

type WeekColumn = {
  key: string
  date: string
  weekday: string
  displayDate: string
  timeSlot: string
  slotLabel: string
  isCurrent: boolean
}

type ScheduleViewItem = Schedule & {
  doctorTitleText: string
  titleTag: string
  sortKey: string
}

type QuotaFieldResolution = {
  value: number
  fieldName: string
  missing: boolean
}

type WeekTableRow = Department & {
  cells: Array<{
    key: string
    date: string
    timeSlot: string
    isCurrent: boolean
    items: ScheduleViewItem[]
  }>
}

const route = useRoute()
const loading = ref(false)
const saving = ref(false)
const aiLoading = ref(false)
const scheduleList = shallowRef<Schedule[]>([])
const doctorOptions = shallowRef<Doctor[]>([])
const deptOptions = shallowRef<Department[]>([])
const registLevelOptions = shallowRef<RegistLevel[]>([])
const assistantScrollRef = ref<HTMLElement | null>(null)
const assistantPanelRef = ref<HTMLElement | null>(null)
const listTableRef = ref()
const assistantVisible = ref(false)
const assistantContentReady = ref(true)

const today = new Date()
const weekCursor = ref(getWeekStart(today))
const assistantInput = ref('')
const assistantStatus = ref('')
const assistantStatusType = ref<'info' | 'warning' | 'success'>('info')
const assistantDrafts = ref<AssistantDraftItem[]>([])
const assistantMessages = ref<AssistantMessage[]>([
  {
    role: 'assistant',
    content: '您好，我是排班AI助手。您可以让我生成本周排班、按科室补齐排班、检查冲突，或根据当前筛选范围给出优化建议。'
  }
])
const assistantPanel = reactive({
  x: 0,
  y: 88,
  side: 'right' as 'left' | 'right',
  dragging: false,
  positioned: false
})

const EMPTY_SCHEDULES: ScheduleViewItem[] = []
const LOW_QUOTA_RATIO_THRESHOLD = 0.3
let scheduleRequestPromise: Promise<void> | null = null
let referenceRequestPromise: Promise<void> | null = null
let scheduleLoaded = false
let referenceLoaded = false
let assistantRenderTimer: number | null = null
let assistantDragState: {
  pointerId: number
  offsetX: number
  offsetY: number
} | null = null
let assistantDragFrame: number | null = null
let pendingAssistantPosition: { x: number; y: number } | null = null

const filters = reactive({
  deptId: '',
  doctorId: '',
  timeSlot: '',
  registName: '',
  startDate: '',
  endDate: ''
})

const listFilters = reactive({
  keyword: '',
  deptName: '',
  startDate: '',
  endDate: '',
  timeSlot: '',
  status: ''
})

const listPagination = reactive({
  page: 1,
  pageSize: 20
})

const listSort = reactive({
  prop: 'workDate',
  order: 'ascending' as 'ascending' | 'descending' | ''
})

const activeCell = reactive({
  deptId: '',
  date: '',
  timeSlot: ''
})

const createDialog = reactive({
  visible: false,
  form: {
    doctorId: '',
    doctorName: '',
    doctorTitle: '',
    doctorType: '',
    deptId: '',
    deptName: '',
    startDate: '',
    endDate: '',
    weekDays: [1, 2, 3, 4, 5] as number[],
    timeSlot: 'MORNING' as string,
    totalQuota: 20,
    registLevelId: undefined as string | undefined
  }
})

const editDialog = reactive({
  visible: false,
  editId: '',
  form: {
    workDate: '',
    timeSlot: 'MORNING' as string,
    totalQuota: 20
  }
})

const dateRange = computed({
  get: () => {
    const { startDate, endDate } = createDialog.form
    return startDate && endDate ? [startDate, endDate] : []
  },
  set: (val: string[] | null) => {
    if (val) {
      createDialog.form.startDate = val[0] || ''
      createDialog.form.endDate = val[1] || ''
    } else {
      createDialog.form.startDate = ''
      createDialog.form.endDate = ''
    }
  }
})

const filterDateRange = computed({
  get: () => (filters.startDate && filters.endDate ? [filters.startDate, filters.endDate] : []),
  set: (val: string[] | null) => {
    if (val) {
      filters.startDate = val[0] || ''
      filters.endDate = val[1] || ''
    } else {
      filters.startDate = ''
      filters.endDate = ''
    }
  }
})

const listDateRange = computed({
  get: () => (listFilters.startDate && listFilters.endDate ? [listFilters.startDate, listFilters.endDate] : []),
  set: (val: string[] | null) => {
    if (val) {
      listFilters.startDate = val[0] || ''
      listFilters.endDate = val[1] || ''
    } else {
      listFilters.startDate = ''
      listFilters.endDate = ''
    }
  }
})

const weekStartText = computed(() => formatDate(weekCursor.value))
const weekEndText = computed(() => formatDate(addDays(weekCursor.value, 6)))
const currentWeekRangeText = computed(() => `${weekStartText.value} 至 ${weekEndText.value}`)
const aiBusy = computed(() => aiLoading.value || saving.value)
const assistantPanelStyle = computed(() => ({
  transform: `translate3d(${Math.round(assistantPanel.x)}px, ${Math.round(assistantPanel.y)}px, 0)`
}))

const weekColumns = computed<WeekColumn[]>(() => {
  const columns: WeekColumn[] = []
  const now = new Date()
  const currentDateText = formatDate(now)
  const currentTimeSlot = now.getHours() < 12 ? 'MORNING' : 'AFTERNOON'
  for (let index = 0; index < 7; index += 1) {
    const date = addDays(weekCursor.value, index)
    const dateText = formatDate(date)
    const displayDate = dateText.slice(5)
    const weekday = resolveWeekday(dateText)
    columns.push(
      { key: `${dateText}-MORNING`, date: dateText, weekday, displayDate, timeSlot: 'MORNING', slotLabel: '上午', isCurrent: dateText === currentDateText && currentTimeSlot === 'MORNING' },
      { key: `${dateText}-AFTERNOON`, date: dateText, weekday, displayDate, timeSlot: 'AFTERNOON', slotLabel: '下午', isCurrent: dateText === currentDateText && currentTimeSlot === 'AFTERNOON' }
    )
  }
  return columns
})

const filteredDoctorOptions = computed(() => {
  if (!filters.deptId) return doctorOptions.value
  return doctorOptions.value.filter(item => String(item.deptId) === String(filters.deptId))
})

const registNameOptions = computed(() =>
  Array.from(new Set(scheduleList.value.map(item => item.registName).filter(Boolean))).sort()
)

const listDeptNameOptions = computed(() =>
  Array.from(new Set(weekScheduleList.value.map(item => item.deptName).filter(Boolean))).sort((a, b) => a.localeCompare(b, 'zh-CN'))
)

const weekScheduleList = computed(() =>
  scheduleList.value.filter(item => isWithinWeek(item.workDate, weekCursor.value))
)

const filteredScheduleList = computed(() =>
  weekScheduleList.value.filter(item => {
    if (filters.deptId && String(item.deptId) !== String(filters.deptId)) return false
    if (filters.doctorId && String(item.doctorId) !== String(filters.doctorId)) return false
    if (filters.timeSlot && item.timeSlot !== filters.timeSlot) return false
    if (filters.registName && item.registName !== filters.registName) return false
    if (filters.startDate && item.workDate < filters.startDate) return false
    if (filters.endDate && item.workDate > filters.endDate) return false
    return true
  })
)

const searchedScheduleList = computed(() => {
  const keyword = listFilters.keyword.trim().toLowerCase()
  return weekScheduleList.value.filter(item => {
    const textFields = [
      item.scheduleId,
      item.doctorName,
      item.deptName,
      item.doctorTitle,
      item.workDate,
      item.timeSlotDesc,
      item.registName,
      statusLabel(item.status)
    ].map(value => String(value || '').toLowerCase())
    if (keyword && !textFields.some(value => value.includes(keyword))) return false
    if (filters.doctorId && String(item.doctorId) !== String(filters.doctorId)) return false
    if (listFilters.deptName && item.deptName !== listFilters.deptName) return false
    if (listFilters.startDate && item.workDate < listFilters.startDate) return false
    if (listFilters.endDate && item.workDate > listFilters.endDate) return false
    if (listFilters.timeSlot && item.timeSlot !== listFilters.timeSlot) return false
    if (listFilters.status && item.status !== listFilters.status) return false
    return true
  })
})

const sortedScheduleList = computed(() => {
  const source = [...searchedScheduleList.value]
  const order = listSort.order === 'descending' ? -1 : 1
  const prop = listSort.prop || 'workDate'
  source.sort((a, b) => {
    const result = compareScheduleValue(a, b, prop)
    if (result !== 0) return result * order
    const dateResult = compareScheduleValue(a, b, 'workDate')
    if (dateResult !== 0) return dateResult
    return compareScheduleValue(a, b, 'deptName')
  })
  return source
})

const pagedScheduleList = computed(() => {
  const start = (listPagination.page - 1) * listPagination.pageSize
  return sortedScheduleList.value.slice(start, start + listPagination.pageSize)
})

const scheduleDepartments = computed<Department[]>(() => {
  const deptMap = new Map<string, Department>()
  scheduleList.value.forEach(item => {
    const deptId = String(item.deptId || '')
    if (!deptId || deptMap.has(deptId)) return
    deptMap.set(deptId, {
      deptId,
      deptName: item.deptName || '未命名科室',
      deptCode: '',
      deptType: '',
      parentId: '',
      description: ''
    } as Department)
  })
  return Array.from(deptMap.values())
})

const normalizedScheduleList = computed<ScheduleViewItem[]>(() =>
  filteredScheduleList.value.map(item => {
    const doctorTitleText = resolveDoctorTitle(item) || '普通医生'
    return {
      ...item,
      doctorTitleText,
      titleTag: titleTagType(doctorTitleText),
      sortKey: `${doctorTitleText}${item.doctorName}`
    }
  })
)

const weekCellScheduleMap = computed(() => {
  const grouped = new Map<string, ScheduleViewItem[]>()
  normalizedScheduleList.value.forEach(item => {
    const key = buildCellKey(String(item.deptId), item.workDate, item.timeSlot)
    const bucket = grouped.get(key)
    if (bucket) {
      bucket.push(item)
    } else {
      grouped.set(key, [item])
    }
  })
  grouped.forEach(items => {
    items.sort((a, b) => a.sortKey.localeCompare(b.sortKey, 'zh-CN'))
  })
  return grouped
})

const visibleDepartments = computed(() => {
  const deptMap = new Map<string, Department>()
  deptOptions.value.forEach(item => {
    deptMap.set(String(item.deptId), item)
  })
  scheduleDepartments.value.forEach(item => {
    const deptId = String(item.deptId)
    if (!deptMap.has(deptId)) {
      deptMap.set(deptId, item)
    }
  })
  const departments = Array.from(deptMap.values())
  if (filters.deptId) {
    return departments.filter(item => String(item.deptId) === String(filters.deptId))
  }
  return departments
})

const weekTableRows = computed<WeekTableRow[]>(() =>
  visibleDepartments.value.map(dept => ({
    ...dept,
    cells: weekColumns.value.map(column => ({
      key: `${dept.deptId}-${column.key}`,
      date: column.date,
      timeSlot: column.timeSlot,
      isCurrent: column.isCurrent,
      items: weekCellScheduleMap.value.get(buildCellKey(String(dept.deptId), column.date, column.timeSlot)) || EMPTY_SCHEDULES
    }))
  }))
)

function getWeekStart(date: Date) {
  const result = new Date(date)
  const day = result.getDay() || 7
  result.setDate(result.getDate() - day + 1)
  result.setHours(0, 0, 0, 0)
  return result
}

function addDays(date: Date, days: number) {
  const next = new Date(date)
  next.setDate(next.getDate() + days)
  return next
}

function formatDate(date: Date) {
  const year = date.getFullYear()
  const month = `${date.getMonth() + 1}`.padStart(2, '0')
  const day = `${date.getDate()}`.padStart(2, '0')
  return `${year}-${month}-${day}`
}

function resolveWeekday(dateText: string) {
  const date = new Date(`${dateText}T00:00:00`)
  const weekdays = ['周日', '周一', '周二', '周三', '周四', '周五', '周六']
  return weekdays[date.getDay()]
}

function isWithinWeek(dateText: string, weekStart: Date) {
  const start = formatDate(weekStart)
  const end = formatDate(addDays(weekStart, 6))
  return dateText >= start && dateText <= end
}

function statusTagType(status: string) {
  const map: Record<string, string> = {
    ACTIVE: 'success',
    FULL: 'warning',
    CANCELLED: 'danger',
    EXPIRED: 'info'
  }
  return map[status] || 'info'
}

function statusLabel(status: string) {
  const map: Record<string, string> = {
    ACTIVE: '可预约',
    FULL: '已满',
    CANCELLED: '停诊',
    EXPIRED: '已过期'
  }
  return map[status] || status
}

function compareScheduleValue(a: Schedule, b: Schedule, prop: string) {
  const numericProps = new Set(['totalQuota', 'remainQuota', 'registFee'])
  const valueA = (a as any)[prop]
  const valueB = (b as any)[prop]
  if (prop === 'doctorTitle') {
    return resolveDoctorTitleRank(valueA) - resolveDoctorTitleRank(valueB)
  }
  if (prop === 'registName') {
    return resolveRegistNameRank(valueA) - resolveRegistNameRank(valueB)
  }
  if (numericProps.has(prop)) {
    return Number(valueA || 0) - Number(valueB || 0)
  }
  return String(valueA || '').localeCompare(String(valueB || ''), 'zh-CN', { numeric: true })
}

function resolveDoctorTitleRank(title?: string) {
  const text = String(title || '')
  if (text.includes('主任') && !text.includes('副主任')) return 1
  if (text.includes('副主任')) return 2
  if (text.includes('主治')) return 3
  return 4
}

function resolveRegistNameRank(registName?: string) {
  const text = String(registName || '')
  if (text.includes('主任')) return 1
  if (text.includes('专家')) return 2
  if (text.includes('普通')) return 3
  return 4
}

function applyListSearch() {
  listPagination.page = 1
}

function resetListFilters() {
  listFilters.keyword = ''
  listFilters.deptName = ''
  listFilters.startDate = ''
  listFilters.endDate = ''
  listFilters.timeSlot = ''
  listFilters.status = ''
  listSort.prop = 'workDate'
  listSort.order = 'ascending'
  listPagination.page = 1
}

function handleListSortChange({ prop, order }: { prop?: string; order?: 'ascending' | 'descending' | null }) {
  listSort.prop = prop || 'workDate'
  listSort.order = order || 'ascending'
  listPagination.page = 1
}

function handleListPageSizeChange(size: number) {
  listPagination.pageSize = size
  listPagination.page = 1
}

function handleListPageChange(page: number) {
  listPagination.page = page
}

function resolveListIndex(index: number) {
  return (listPagination.page - 1) * listPagination.pageSize + index + 1
}

function titleTagType(title?: string) {
  const map: Record<string, string> = {
    '主任医师': 'danger',
    '副主任医师': 'warning',
    '主治医师': 'primary',
    '住院医师': 'info'
  }
  return map[title || ''] || 'info'
}

function resolveDoctorTitle(item: Partial<Schedule> & Record<string, any>) {
  return item.doctorTitle || item.title || item.position || item.level || ''
}

function parseFiniteNumber(value: unknown) {
  if (value === null || value === undefined || value === '') return NaN
  const numericValue = typeof value === 'number' ? value : Number(String(value).trim())
  return Number.isFinite(numericValue) ? numericValue : NaN
}

function resolveNumericField(item: Record<string, any>, fieldNames: string[], fallback = 0): QuotaFieldResolution {
  for (const fieldName of fieldNames) {
    if (!Object.prototype.hasOwnProperty.call(item, fieldName)) continue
    const numericValue = parseFiniteNumber(item[fieldName])
    if (Number.isFinite(numericValue)) {
      return { value: numericValue, fieldName, missing: false }
    }
  }
  return { value: fallback, fieldName: '', missing: true }
}

function normalizeScheduleItem(item: Record<string, any>): Schedule {
  const workDate = String(item.workDate || item.work_date || '').slice(0, 10)
  const timeSlot = String(item.timeSlot || item.time_slot || '').toUpperCase()
  const totalQuotaResolution = resolveNumericField(item, ['totalQuota', 'total_quota', 'totalCount', 'total_count', 'quota', 'capacity', 'registQuota', 'regist_quota'])
  const totalQuota = totalQuotaResolution.value
  const remainQuotaResolution = resolveNumericField(item, ['remainQuota', 'remain_quota', 'remainingCount', 'remaining_count', 'remainCount', 'remain_count', 'availableCount', 'available_count', 'leftCount', 'left_count'], totalQuota)
  const remainQuota = remainQuotaResolution.value
  const normalized: Schedule & Record<string, any> = {
    scheduleId: String(item.scheduleId ?? item.schedule_id ?? ''),
    workDate,
    weekDay: item.weekDay || item.week_day || (workDate ? resolveWeekday(workDate) : ''),
    timeSlot,
    timeSlotDesc: item.timeSlotDesc || item.time_slot_desc || timeSlotLabel(timeSlot),
    totalQuota,
    remainQuota,
    status: item.status || 'ACTIVE',
    doctorId: String(item.doctorId ?? item.doctor_id ?? ''),
    doctorName: item.doctorName || item.doctor_name || '',
    doctorTitle: item.doctorTitle || item.doctor_title || item.title || '',
    deptId: String(item.deptId ?? item.dept_id ?? ''),
    deptName: item.deptName || item.dept_name || '',
    deptParentName: item.deptParentName || item.dept_parent_name || '',
    registLevelId: String(item.registLevelId ?? item.regist_level_id ?? ''),
    registName: item.registName || item.regist_name || '',
    registFee: Number(item.registFee ?? item.regist_fee ?? 0),
    quotaFieldMeta: {
      totalFieldName: totalQuotaResolution.fieldName,
      remainFieldName: remainQuotaResolution.fieldName,
      totalMissing: totalQuotaResolution.missing,
      remainMissing: remainQuotaResolution.missing
    }
  }
  return normalized
}

function extractScheduleList(payload: any): Schedule[] {
  const candidates = [
    payload?.data?.content,
    payload?.data?.records,
    payload?.data?.list,
    payload?.data,
    payload?.content,
    payload?.records,
    payload?.list,
    payload
  ]
  const rawList = candidates.find(Array.isArray) || []
  return rawList
    .map(item => normalizeScheduleItem(item))
    .filter(item => item.scheduleId && item.workDate && item.deptId && item.timeSlot)
}

function timeSlotLabel(timeSlot: string) {
  return timeSlot === 'MORNING' ? '上午' : timeSlot === 'AFTERNOON' ? '下午' : '晚上'
}

function buildCellKey(deptId: string, date: string, timeSlot: string) {
  return `${deptId}__${date}__${timeSlot}`
}

function isActiveCell(deptId: string, date: string, timeSlot: string) {
  return String(activeCell.deptId) === String(deptId) && activeCell.date === date && activeCell.timeSlot === timeSlot
}

function focusCell(deptId: string, date: string, timeSlot: string) {
  activeCell.deptId = String(deptId)
  activeCell.date = date
  activeCell.timeSlot = timeSlot
  filters.deptId = String(deptId)
  filters.doctorId = ''
  filters.timeSlot = timeSlot
  filters.startDate = date
  filters.endDate = date
  scrollToList()
}

function focusDoctorFromCell(item: Schedule) {
  activeCell.deptId = String(item.deptId)
  activeCell.date = ''
  activeCell.timeSlot = ''
  filters.deptId = String(item.deptId)
  filters.doctorId = String(item.doctorId)
  filters.timeSlot = ''
  filters.startDate = ''
  filters.endDate = ''
  listFilters.keyword = ''
  listFilters.deptName = ''
  listFilters.startDate = ''
  listFilters.endDate = ''
  listFilters.timeSlot = ''
  listFilters.status = ''
  listPagination.page = 1
  scrollToList()
}

function scrollToList() {
  nextTick(() => {
    const body = listTableRef.value?.$el as HTMLElement | undefined
    body?.scrollIntoView({ behavior: 'smooth', block: 'start' })
  })
}

function toggleAssistant() {
  if (assistantVisible.value) {
    closeAssistant()
    return
  }
  if (!assistantPanel.positioned) {
    snapAssistantToSide(assistantPanel.side)
  }
  assistantVisible.value = true
  nextTick(() => {
    ensureAssistantPanelPosition()
  })
  if (!assistantContentReady.value) {
    if (assistantRenderTimer != null) {
      window.clearTimeout(assistantRenderTimer)
    }
    assistantRenderTimer = window.setTimeout(() => {
      assistantContentReady.value = true
      assistantRenderTimer = null
    }, 40)
  }
}

function closeAssistant() {
  assistantVisible.value = false
  stopAssistantDrag()
}

function getAssistantViewportMargin() {
  return window.innerWidth <= 768 ? 16 : 24
}

function getAssistantLeftBoundary() {
  if (window.innerWidth <= 768) return getAssistantViewportMargin()
  const sidebar = document.querySelector('.sidebar') as HTMLElement | null
  const sidebarRight = sidebar?.getBoundingClientRect().right || 0
  return Math.max(sidebarRight + 16, getAssistantViewportMargin())
}

function getAssistantMinTop() {
  const header = document.querySelector('.header') as HTMLElement | null
  const headerBottom = header?.getBoundingClientRect().bottom || 56
  return Math.max(headerBottom + 16, window.innerWidth <= 768 ? 64 : 72)
}

function getAssistantPanelSize() {
  const rect = assistantPanelRef.value?.getBoundingClientRect()
  return {
    width: rect?.width || Math.min(window.innerWidth <= 1440 ? 390 : 420, window.innerWidth - getAssistantViewportMargin() * 2),
    height: rect?.height || Math.max(window.innerHeight - getAssistantMinTop() - getAssistantViewportMargin(), 360)
  }
}

function clampAssistantPosition(x: number, y: number) {
  const margin = getAssistantViewportMargin()
  const minX = getAssistantLeftBoundary()
  const minTop = getAssistantMinTop()
  const { width, height } = getAssistantPanelSize()
  const maxX = Math.max(minX, window.innerWidth - width - margin)
  const maxY = Math.max(minTop, window.innerHeight - height - margin)
  return {
    x: Math.min(Math.max(x, minX), maxX),
    y: Math.min(Math.max(y, minTop), maxY)
  }
}

function snapAssistantToSide(side: 'left' | 'right') {
  const margin = getAssistantViewportMargin()
  const { width } = getAssistantPanelSize()
  const targetX = side === 'left' ? getAssistantLeftBoundary() : window.innerWidth - width - margin
  const nextPosition = clampAssistantPosition(targetX, getAssistantMinTop())
  assistantPanel.x = nextPosition.x
  assistantPanel.y = nextPosition.y
  assistantPanel.side = side
  assistantPanel.positioned = true
}

function ensureAssistantPanelPosition() {
  if (!assistantVisible.value) return
  if (!assistantPanel.positioned) {
    snapAssistantToSide(assistantPanel.side)
    return
  }
  snapAssistantToSide(assistantPanel.side)
}

function startAssistantDrag(event: PointerEvent) {
  if (window.innerWidth <= 768 || event.button !== 0) return
  const panel = assistantPanelRef.value
  if (!panel) return
  const target = event.target as HTMLElement | null
  if (target?.closest('button, input, textarea, .el-select, .el-input, .el-textarea')) return
  const rect = panel.getBoundingClientRect()
  assistantDragState = {
    pointerId: event.pointerId,
    offsetX: event.clientX - rect.left,
    offsetY: event.clientY - rect.top
  }
  assistantPanel.dragging = true
  assistantPanel.positioned = true
  try {
    panel.setPointerCapture?.(event.pointerId)
  } catch {}
  window.addEventListener('pointermove', moveAssistantPanel)
  window.addEventListener('pointerup', endAssistantDrag)
  window.addEventListener('pointercancel', endAssistantDrag)
  event.preventDefault()
}

function moveAssistantPanel(event: PointerEvent) {
  if (!assistantDragState || event.pointerId !== assistantDragState.pointerId) return
  const nextPosition = clampAssistantPosition(
    event.clientX - assistantDragState.offsetX,
    event.clientY - assistantDragState.offsetY
  )
  pendingAssistantPosition = nextPosition
  if (assistantDragFrame == null) {
    assistantDragFrame = window.requestAnimationFrame(() => {
      if (pendingAssistantPosition) {
        assistantPanel.x = pendingAssistantPosition.x
        assistantPanel.y = pendingAssistantPosition.y
      }
      pendingAssistantPosition = null
      assistantDragFrame = null
    })
  }
}

function endAssistantDrag(event: PointerEvent) {
  if (assistantDragState && event.pointerId !== assistantDragState.pointerId) return
  flushAssistantDragPosition()
  const { width } = getAssistantPanelSize()
  const centerX = assistantPanel.x + width / 2
  const nextSide = centerX < window.innerWidth / 2 ? 'left' : 'right'
  stopAssistantDrag()
  snapAssistantToSide(nextSide)
}

function stopAssistantDrag() {
  if (assistantDragState && assistantPanelRef.value) {
    try {
      assistantPanelRef.value.releasePointerCapture?.(assistantDragState.pointerId)
    } catch {}
  }
  if (assistantDragFrame != null) {
    window.cancelAnimationFrame(assistantDragFrame)
    assistantDragFrame = null
  }
  pendingAssistantPosition = null
  assistantDragState = null
  assistantPanel.dragging = false
  window.removeEventListener('pointermove', moveAssistantPanel)
  window.removeEventListener('pointerup', endAssistantDrag)
  window.removeEventListener('pointercancel', endAssistantDrag)
}

function flushAssistantDragPosition() {
  if (!pendingAssistantPosition) return
  assistantPanel.x = pendingAssistantPosition.x
  assistantPanel.y = pendingAssistantPosition.y
  pendingAssistantPosition = null
  if (assistantDragFrame != null) {
    window.cancelAnimationFrame(assistantDragFrame)
    assistantDragFrame = null
  }
}

function onAssistantViewportResize() {
  nextTick(() => {
    if (assistantPanel.positioned) {
      snapAssistantToSide(assistantPanel.side)
    }
  })
}

function switchWeek(offset: number) {
  weekCursor.value = addDays(weekCursor.value, offset * 7)
  clearWeekAnchors()
}

function goCurrentWeek() {
  weekCursor.value = getWeekStart(new Date())
  clearWeekAnchors()
}

function clearWeekAnchors() {
  activeCell.deptId = ''
  activeCell.date = ''
  activeCell.timeSlot = ''
  filters.startDate = ''
  filters.endDate = ''
}

function resetFilters() {
  filters.deptId = ''
  filters.doctorId = ''
  filters.timeSlot = ''
  filters.registName = ''
  filters.startDate = ''
  filters.endDate = ''
  activeCell.deptId = ''
  activeCell.date = ''
  activeCell.timeSlot = ''
}

function onDoctorChange(doctorId: string) {
  const doctor = doctorOptions.value.find(item => String(item.doctorId) === String(doctorId))
  if (!doctor) return
  createDialog.form.doctorName = doctor.doctorName
  createDialog.form.deptName = doctor.deptName
  createDialog.form.deptId = doctor.deptId
  createDialog.form.doctorTitle = doctor.title
  createDialog.form.doctorType = doctor.doctorType || ''
  createDialog.form.registLevelId = undefined
  if (doctor.doctorType === 'OUTPATIENT') {
    loadRegistLevelOptions(doctor.title)
  } else {
    registLevelOptions.value = []
  }
}

function onDeptChange(deptId: string) {
  const dept = deptOptions.value.find(item => String(item.deptId) === String(deptId))
  if (dept) {
    createDialog.form.deptName = dept.deptName
  }
}

async function loadRegistLevelOptions(doctorTitle: string) {
  if (!doctorTitle) {
    registLevelOptions.value = []
    return
  }
  try {
    const res = await getRegistLevelByTitle(doctorTitle)
    registLevelOptions.value = res?.data || []
    if (registLevelOptions.value.length === 1) {
      createDialog.form.registLevelId = registLevelOptions.value[0].id
    }
  } catch {
    registLevelOptions.value = []
  }
}

async function loadReferenceData(force = false) {
  if (referenceLoaded && !force) return
  if (referenceRequestPromise) return referenceRequestPromise

  referenceRequestPromise = (async () => {
    const [doctorRes, deptRes, registRes] = await Promise.all([
      getDoctorList(),
      getDeptList(),
      getRegistLevelList()
    ])
    doctorOptions.value = doctorRes.data || []
    deptOptions.value = deptRes.data || []
    registLevelOptions.value = registRes.data || []
    referenceLoaded = true
  })()

  try {
    await referenceRequestPromise
  } finally {
    referenceRequestPromise = null
  }
}

async function loadScheduleData(force = false) {
  if (scheduleLoaded && !force) return
  if (scheduleRequestPromise) return scheduleRequestPromise

  scheduleRequestPromise = (async () => {
    const scheduleRes = await getScheduleList()
    scheduleList.value = extractScheduleList(scheduleRes)
    scheduleLoaded = true
  })()

  try {
    await scheduleRequestPromise
  } finally {
    scheduleRequestPromise = null
  }
}

function invalidateScheduleCache() {
  scheduleLoaded = false
}

async function loadData(options: { force?: boolean } = {}) {
  loading.value = true
  try {
    await Promise.all([
      loadReferenceData(options.force),
      loadScheduleData(options.force)
    ])
  } catch (error) {
    console.error(error)
  } finally {
    loading.value = false
  }
}

function openCreateDialog() {
  createDialog.visible = true
  createDialog.form = {
    doctorId: '',
    doctorName: '',
    doctorTitle: '',
    doctorType: '',
    deptId: '',
    deptName: '',
    startDate: '',
    endDate: '',
    weekDays: [1, 2, 3, 4, 5],
    timeSlot: 'MORNING',
    totalQuota: 20,
    registLevelId: undefined
  }
}

async function handleCreate() {
  const { doctorId, doctorName, doctorType, deptId, deptName, startDate, endDate, weekDays, timeSlot, totalQuota, registLevelId } = createDialog.form
  if (!doctorId) { ElMessage.warning('请选择医生'); return }
  if (!deptId) { ElMessage.warning('请选择科室'); return }
  if (!startDate || !endDate) { ElMessage.warning('请选择日期范围'); return }
  if (!weekDays.length) { ElMessage.warning('请选择至少一个出诊星期'); return }
  if (doctorType === 'OUTPATIENT' && !registLevelId) { ElMessage.warning('请选择挂号级别'); return }

  saving.value = true
  try {
    const res = await createScheduleBatch({
      doctorId,
      doctorName,
      deptId,
      deptName,
      startDate,
      endDate,
      weekDays: weekDays.join(','),
      timeSlot,
      totalQuota: doctorType === 'OUTPATIENT' ? totalQuota : 0,
      registLevelId: doctorType === 'OUTPATIENT' ? registLevelId : undefined
    })
    const result = res?.data
    ElMessage.success(result ? `批量生成完成：共创建 ${result.createdCount} 条，跳过 ${result.skippedCount} 条` : '排班创建成功')
    createDialog.visible = false
    invalidateScheduleCache()
    await loadData({ force: true })
  } catch (error) {
    console.error(error)
  } finally {
    saving.value = false
  }
}

function handleEdit(row: Schedule) {
  editDialog.editId = row.scheduleId
  editDialog.form = {
    workDate: row.workDate,
    timeSlot: row.timeSlot,
    totalQuota: Number(row.totalQuota)
  }
  editDialog.visible = true
}

async function handleUpdate() {
  saving.value = true
  try {
    await updateSchedule(editDialog.editId, editDialog.form)
    ElMessage.success('排班已更新')
    editDialog.visible = false
    invalidateScheduleCache()
    await loadData({ force: true })
  } catch (error) {
    console.error(error)
  } finally {
    saving.value = false
  }
}

async function handleDelete(scheduleId: string) {
  try {
    await deleteSchedule(scheduleId)
    ElMessage.success('排班已删除')
    invalidateScheduleCache()
    await loadData({ force: true })
  } catch (error) {
    console.error(error)
  }
}

function setAssistantStatus(message: string, type: 'info' | 'warning' | 'success' = 'info') {
  assistantStatus.value = message
  assistantStatusType.value = type
}

function appendAssistantMessage(role: 'assistant' | 'user', content: string) {
  assistantMessages.value.push({ role, content })
  nextTick(() => {
    const target = assistantScrollRef.value
    if (target) {
      target.scrollTop = target.scrollHeight
    }
  })
}

async function runShortcut(type: 'generate-week' | 'generate-dept' | 'check-conflict' | 'optimize-quota' | 'reorder-week' | 'clear-draft') {
  if (aiLoading.value) {
    setAssistantStatus('排班建议仍在生成中，请稍候。', 'info')
    return
  }
  if (type === 'generate-week') {
    appendAssistantMessage('assistant', '正在基于当前周范围生成排班建议，请稍候。')
    await generateAssistantDraft({ mode: 'backend', prompt: '一键生成本周排班' })
    return
  }
  if (type === 'generate-dept') {
    if (!filters.deptId) {
      setAssistantStatus('请先在左侧选择科室筛选，再使用“按科室生成排班”。', 'warning')
      appendAssistantMessage('assistant', '当前未选定科室，请先在左侧筛选栏中选择一个科室。')
      return
    }
    const dept = deptOptions.value.find(item => String(item.deptId) === String(filters.deptId))
    appendAssistantMessage('assistant', `正在为「${dept?.deptName || '当前科室'}」生成本周排班建议。`)
    await generateAssistantDraft({ mode: 'backend', prompt: `按科室生成排班:${dept?.deptName || ''}` })
    return
  }
  if (type === 'check-conflict') {
    appendAssistantMessage('assistant', buildConflictReport())
    setAssistantStatus('已完成当前周排班冲突检查。', 'success')
    return
  }
  if (type === 'optimize-quota') {
    optimizeQuotaDrafts()
    return
  }
  if (type === 'reorder-week') {
    appendAssistantMessage('assistant', '正在根据当前周与上一周排班差异生成轮换调整方案，请稍候。')
    reorderWeekDrafts()
    return
  }
  assistantDrafts.value = []
  setAssistantStatus('已清空本周未确认排班建议。', 'info')
  appendAssistantMessage('assistant', '已清空当前未确认的排班建议，不会影响正式排班。')
}

async function sendAssistantMessage() {
  if (aiLoading.value) {
    setAssistantStatus('排班建议仍在生成中，请稍候。', 'info')
    return
  }
  const prompt = assistantInput.value.trim()
  if (!prompt) return
  appendAssistantMessage('user', prompt)
  assistantInput.value = ''

  if (prompt.includes('检查') && prompt.includes('冲突')) {
    appendAssistantMessage('assistant', buildConflictReport(prompt))
    setAssistantStatus('已完成排班冲突检查。', 'success')
    return
  }

  if (prompt.includes('没有医生') || prompt.includes('无人排班')) {
    appendAssistantMessage('assistant', buildEmptyScheduleReport(prompt))
    setAssistantStatus('已检查当前周缺岗情况。', 'success')
    return
  }

  if (prompt.includes('优化') && (prompt.includes('号源') || prompt.includes('分配'))) {
    optimizeQuotaDrafts()
    return
  }

  if (prompt.includes('清空') && prompt.includes('未确认')) {
    assistantDrafts.value = []
    appendAssistantMessage('assistant', '已清空当前未确认排班建议。')
    setAssistantStatus('已清空本周未确认排班建议。', 'info')
    return
  }

  await generateAssistantDraft({ mode: 'hybrid', prompt })
}

function parseWeekFromPrompt(prompt: string) {
  let baseWeek = new Date(weekCursor.value)
  if (prompt.includes('下周')) {
    baseWeek = addDays(baseWeek, 7)
  } else if (prompt.includes('上周')) {
    baseWeek = addDays(baseWeek, -7)
  } else if (prompt.includes('本周')) {
    baseWeek = getWeekStart(new Date())
  }
  return {
    startDate: formatDate(baseWeek),
    endDate: formatDate(addDays(baseWeek, 6))
  }
}

function parsePromptToDraft(prompt: string) {
  const { startDate, endDate } = parseWeekFromPrompt(prompt)
  const matchedDepts = deptOptions.value.filter(item => prompt.includes(item.deptName))
  const matchedDeptIds = matchedDepts.map(item => item.deptId)
  const dayKeywords = ['周一', '周二', '周三', '周四', '周五', '周六', '周日']
  const matchedDay = dayKeywords.find(item => prompt.includes(item))
  const dayIndex = matchedDay ? dayKeywords.indexOf(matchedDay) : -1
  const targetDate = dayIndex >= 0 ? formatDate(addDays(new Date(`${startDate}T00:00:00`), dayIndex)) : ''
  const targetTimeSlot = prompt.includes('下午') ? 'AFTERNOON' : prompt.includes('上午') ? 'MORNING' : ''
  const countMatch = prompt.match(/至少安排(\d+)名|安排(\d+)名|增加(\d+)名/)
  const count = countMatch ? Number(countMatch[1] || countMatch[2] || countMatch[3] || 1) : prompt.includes('两名') ? 2 : 1
  const additionalDoctors = prompt.includes('增加') || prompt.includes('补充') ? count : 0
  const minDoctors = prompt.includes('至少') || prompt.includes('安排') ? count : 1
  const preferExpert = prompt.includes('专家号') || prompt.includes('主任医师号')
  return { startDate, endDate, matchedDeptIds, targetDate, targetTimeSlot, minDoctors, additionalDoctors, preferExpert }
}

async function generateAssistantDraft(options: { mode: 'backend' | 'hybrid'; prompt: string }) {
  aiLoading.value = true
  const parsed = parsePromptToDraft(options.prompt)
  const requestedDeptIds = parsed.matchedDeptIds.length ? parsed.matchedDeptIds : (filters.deptId ? [filters.deptId] : [])
  const minDoctorsPerSlot = Math.max(parsed.minDoctors, 1)

  try {
    if (options.mode === 'backend') {
      const res = await createAiScheduleDraft({
        startDate: weekStartText.value,
        endDate: weekEndText.value,
        deptIds: requestedDeptIds,
        minDoctorsPerSlot: 1
      })
      applyBackendDraftResult(res.data, options.prompt)
      return
    }

    const localDraft = buildLocalDraft(parsed)
    if (localDraft.length) {
      assistantDrafts.value = localDraft
      appendAssistantMessage('assistant', `已根据“${options.prompt}”生成 ${localDraft.length} 条排班建议，请确认后保存。`)
      setAssistantStatus('已生成待确认排班建议。', 'success')
      return
    }

    const res = await createAiScheduleDraft({
      startDate: parsed.startDate,
      endDate: parsed.endDate,
      deptIds: requestedDeptIds,
      minDoctorsPerSlot
    })
    applyBackendDraftResult(res.data, options.prompt)
  } catch (error) {
    console.error(error)
    const fallbackDraft = buildLocalDraft(parsed, {
      allowAllDepartments: true,
      minDoctorsPerSlot,
      dateRange: options.mode === 'backend'
        ? { startDate: weekStartText.value, endDate: weekEndText.value }
        : { startDate: parsed.startDate, endDate: parsed.endDate }
    })
    const errorMessage = getRequestErrorMessage(error)
    if (fallbackDraft.length) {
      assistantDrafts.value = fallbackDraft
      const message = errorMessage.includes('AI')
        ? `AI 服务暂不可用，已使用本地规则生成 ${fallbackDraft.length} 条排班建议。`
        : `接口请求异常，已使用本地规则生成 ${fallbackDraft.length} 条排班建议。`
      setAssistantStatus(message, 'warning')
      appendAssistantMessage('assistant', `${message} 请管理员确认后保存。`)
      return
    }
    setAssistantStatus(errorMessage || '排班建议生成失败，请稍后重试。', 'warning')
    appendAssistantMessage('assistant', errorMessage || '当前无法生成排班建议，请稍后重试。')
  } finally {
    aiLoading.value = false
  }
}

function buildLocalDraft(
  parsed: ReturnType<typeof parsePromptToDraft>,
  options: {
    allowAllDepartments?: boolean
    minDoctorsPerSlot?: number
    dateRange?: { startDate: string; endDate: string }
  } = {}
) {
  const fallbackDateRange = options.dateRange || { startDate: parsed.startDate, endDate: parsed.endDate }
  const explicitDeptIds = parsed.matchedDeptIds.length ? parsed.matchedDeptIds : (filters.deptId ? [filters.deptId] : [])
  const targetDeptIds = explicitDeptIds.length
    ? explicitDeptIds
    : options.allowAllDepartments
      ? visibleDepartments.value.map(item => String(item.deptId))
      : []
  if (!targetDeptIds.length) return []

  const rangeDates = buildDateRange(fallbackDateRange.startDate, fallbackDateRange.endDate)
  const drafts: AssistantDraftItem[] = []
  const candidateSchedules = weekScheduleList.value
  const targetDates = parsed.targetDate ? [parsed.targetDate] : rangeDates
  const targetSlots = parsed.targetTimeSlot ? [parsed.targetTimeSlot] : ['MORNING', 'AFTERNOON']
  const minDoctorsPerSlot = options.minDoctorsPerSlot || parsed.minDoctors

  targetDeptIds.forEach(deptId => {
    const dept = deptOptions.value.find(item => String(item.deptId) === String(deptId))
    const deptDoctors = doctorOptions.value.filter(item => String(item.deptId) === String(deptId))
    targetDates.forEach(date => {
      targetSlots.forEach(slot => {
        const currentCell = candidateSchedules.filter(item =>
          String(item.deptId) === String(deptId) && item.workDate === date && item.timeSlot === slot
        )
        const needCount = parsed.additionalDoctors > 0
          ? parsed.additionalDoctors
          : Math.max(minDoctorsPerSlot - currentCell.length, 0)
        if (needCount <= 0) return

        const existingDoctorIds = new Set(currentCell.map(item => String(item.doctorId)))
        const sameSlotDoctorIds = new Set(candidateSchedules
          .filter(item => item.workDate === date && item.timeSlot === slot)
          .map(item => String(item.doctorId)))

        const availableDoctors = deptDoctors
          .filter(item => !existingDoctorIds.has(String(item.doctorId)))
          .filter(item => !sameSlotDoctorIds.has(String(item.doctorId)))
          .filter(item => !parsed.preferExpert || item.title.includes('主任') || item.title.includes('副主任'))

        availableDoctors.slice(0, needCount).forEach(doctor => {
          const matchedLevel = resolveRegistLevel(doctor.title)
          drafts.push({
            doctorId: String(doctor.doctorId),
            doctorName: doctor.doctorName,
            doctorTitle: doctor.title,
            doctorType: doctor.doctorType,
            deptId: String(deptId),
            deptName: dept?.deptName || doctor.deptName,
            workDate: date,
            weekDay: resolveWeekday(date),
            timeSlot: slot,
            timeSlotDesc: timeSlotLabel(slot),
            totalQuota: matchedLevel?.registQuota || (doctor.title.includes('主任') ? 24 : doctor.title.includes('副主任') ? 20 : 16),
            registLevelId: matchedLevel?.id ? Number(matchedLevel.id) : undefined,
            registName: matchedLevel?.registName,
            registFee: matchedLevel?.registFee,
            reason: '根据当前科室、时段缺口、医生职称和现有排班自动补齐。'
          })
        })
      })
    })
  })

  return drafts
}

function buildDateRange(startDate: string, endDate: string) {
  const dates: string[] = []
  if (!startDate || !endDate) return dates
  for (let current = new Date(`${startDate}T00:00:00`); current <= new Date(`${endDate}T00:00:00`); current = addDays(current, 1)) {
    dates.push(formatDate(current))
  }
  return dates
}

function resolveRegistLevel(title?: string) {
  if (!title) return null
  return registLevelOptions.value.find(item =>
    title.includes('主任')
      ? item.registName.includes('主任') || item.registName.includes('专家')
      : title.includes('副主任')
        ? item.registName.includes('专家')
        : item.registName.includes('普通')
  ) || registLevelOptions.value[0] || null
}

function applyBackendDraftResult(payload: any, prompt: string) {
  const drafts = ((payload?.draftSchedules || []) as AssistantDraftItem[]).map(item => ({
    ...item,
    weekDay: resolveWeekday(item.workDate),
    registName: item.registName || resolveRegistLevel(item.doctorTitle)?.registName,
    registFee: item.registFee || resolveRegistLevel(item.doctorTitle)?.registFee
  }))
  assistantDrafts.value = drafts
  if (payload?.summary) {
    appendAssistantMessage('assistant', `针对“${prompt}”：${payload.summary}`)
  } else {
    appendAssistantMessage('assistant', `已生成 ${drafts.length} 条排班建议，请确认后保存。`)
  }
  if (payload?.warnings?.length) {
    appendAssistantMessage('assistant', `需要关注：${payload.warnings.join('；')}`)
  }
  if (payload?.unmetDemands?.length) {
    appendAssistantMessage('assistant', `未满足项：${payload.unmetDemands.join('；')}`)
  }
  if (payload?.available === false) {
    setAssistantStatus(payload.message || 'AI 排班暂不可用，已使用本地规则生成排班建议。', 'warning')
  } else {
    setAssistantStatus('已生成待确认排班建议。', 'success')
  }
}

function buildConflictReport(prompt = '') {
  const targetDay = ['周一', '周二', '周三', '周四', '周五', '周六', '周日'].find(item => prompt.includes(item))
  const targetTimeSlot = prompt.includes('下午') ? 'AFTERNOON' : prompt.includes('上午') ? 'MORNING' : ''
  const source = filteredScheduleList.value.filter(item => {
    if (targetDay && item.weekDay !== targetDay && resolveWeekday(item.workDate) !== targetDay) return false
    if (targetTimeSlot && item.timeSlot !== targetTimeSlot) return false
    return true
  })

  const grouped = new Map<string, Schedule[]>()
  source.forEach(item => {
    const key = `${item.doctorId}-${item.workDate}-${item.timeSlot}`
    const bucket = grouped.get(key) || []
    bucket.push(item)
    grouped.set(key, bucket)
  })

  const conflicts = Array.from(grouped.values())
    .filter(items => new Set(items.map(item => item.deptId)).size > 1)
    .map(items => `${items[0].doctorName} 在 ${items[0].workDate} ${items[0].timeSlotDesc} 同时出现在 ${items.map(item => item.deptName).join('、')}`)

  const invalids = source
    .filter(item => !item.totalQuota || item.registFee == null || !item.registName)
    .map(item => `${item.doctorName}（${item.deptName} ${item.workDate} ${item.timeSlotDesc}）存在号别、费用或号源缺失`)

  if (!conflicts.length && !invalids.length) {
    return '当前周排班未发现明显冲突。系统允许同一科室同一时段多名医生同时在岗，这类情况不会被判定为冲突。'
  }

  return ['已完成冲突检查。', ...conflicts, ...invalids].join('\n')
}

function buildEmptyScheduleReport(prompt = '') {
  const targetDay = ['周一', '周二', '周三', '周四', '周五', '周六', '周日'].find(item => prompt.includes(item))
  const targetTimeSlot = prompt.includes('下午') ? 'AFTERNOON' : prompt.includes('上午') ? 'MORNING' : ''
  const columns = weekColumns.value.filter(item => {
    if (targetDay && item.weekday !== targetDay) return false
    if (targetTimeSlot && item.timeSlot !== targetTimeSlot) return false
    return true
  })
  const missing: string[] = []
  visibleDepartments.value.forEach(dept => {
    columns.forEach(column => {
      const items = weekCellScheduleMap.value.get(buildCellKey(String(dept.deptId), column.date, column.timeSlot)) || EMPTY_SCHEDULES
      if (!items.length) {
        missing.push(`${dept.deptName}：${column.weekday} ${column.displayDate} ${column.slotLabel} 暂无排班`)
      }
    })
  })
  return missing.length ? `检查结果如下：\n${missing.join('\n')}` : '当前筛选范围内，每个对应时段都已有排班。'
}

function buildQuotaSuggestion() {
  const lowRemain = filteredScheduleList.value
    .filter(item => item.totalQuota > 0)
    .map(item => ({
      ...item,
      ratio: item.remainQuota / item.totalQuota
    }))
    .sort((a, b) => a.ratio - b.ratio)
    .slice(0, 5)

  if (!lowRemain.length) {
    return '当前周暂无可用于分析的号源数据。'
  }

  return [
    '以下排班剩余号源偏低，可优先考虑增加号源或补充同科室医生：',
    ...lowRemain.map(item => `${item.deptName}｜${item.doctorName}｜${item.workDate} ${item.timeSlotDesc}｜剩余 ${item.remainQuota}/${item.totalQuota}`)
  ].join('\n')
}

function optimizeQuotaDrafts() {
  const result = buildQuotaOptimizationDrafts()
  logQuotaOptimizationDebug(result)
  if (!result.drafts.length) {
    assistantDrafts.value = []
    const message = result.analysisReason
      || (result.unmetDemands.length
        ? `已检查当前周号源分配，但暂无可补充排班建议。${result.unmetDemands.slice(0, 3).join('；')}`
        : '当前周号源分配较均衡，暂无需要补充的排班建议。')
    appendAssistantMessage('assistant', message)
    setAssistantStatus(message, 'info')
    return
  }

  assistantDrafts.value = result.drafts
  const lines = [
    `已根据当前周剩余号源和医生排班情况生成 ${result.drafts.length} 条补充排班建议，请确认后保存。`,
    ...result.summary.slice(0, 5)
  ]
  if (result.unmetDemands.length) {
    lines.push(`未满足项：${result.unmetDemands.slice(0, 3).join('；')}`)
  }
  appendAssistantMessage('assistant', lines.join('\n'))
  setAssistantStatus('已生成待确认的号源补充排班建议。', 'success')
}

function buildQuotaOptimizationDrafts() {
  const pressureSlots = findQuotaPressureSlots()
  const drafts: AssistantDraftItem[] = []
  const summary: string[] = []
  const unmetDemands: string[] = []
  const draftDoctorSlotKeys = new Set<string>()
  const workload = buildDoctorWorkloadMap()

  if (!weekScheduleList.value.length) {
    return {
      drafts,
      summary,
      unmetDemands,
      pressureSlots,
      analysisReason: `当前周（${weekStartText.value} 至 ${weekEndText.value}）没有排班数据，无法判断号源是否均衡。请先生成或切换到有排班的周。`
    }
  }

  if (!pressureSlots.length) {
    return {
      drafts,
      summary,
      unmetDemands,
      pressureSlots,
      analysisReason: ''
    }
  }

  pressureSlots.forEach(slot => {
    const currentSchedules = weekScheduleList.value.filter(item =>
      String(item.deptId) === String(slot.deptId) && item.workDate === slot.workDate && item.timeSlot === slot.timeSlot
    )
    const sameSlotDoctorIds = new Set(weekScheduleList.value
      .filter(item => item.workDate === slot.workDate && item.timeSlot === slot.timeSlot)
      .map(item => String(item.doctorId)))
    const deptDoctors = doctorOptions.value
      .filter(doctor => String(doctor.deptId) === String(slot.deptId))
      .filter(doctor => !sameSlotDoctorIds.has(String(doctor.doctorId)))
      .filter(doctor => !draftDoctorSlotKeys.has(buildDoctorSlotKey(String(doctor.doctorId), slot.workDate, slot.timeSlot)))
      .sort((a, b) => {
        const workloadDiff = (workload.get(String(a.doctorId)) || 0) - (workload.get(String(b.doctorId)) || 0)
        if (workloadDiff !== 0) return workloadDiff
        return a.doctorName.localeCompare(b.doctorName, 'zh-CN')
      })

    const needCount = Math.max(slot.needCount, 1)
    if (!deptDoctors.length) {
      unmetDemands.push(`${slot.deptName} ${slot.weekDay} ${slot.workDate.slice(5)} ${slot.timeSlotDesc} 号源紧张，但该科室暂无可补充医生`)
      return
    }

    deptDoctors.slice(0, needCount).forEach(doctor => {
      const doctorSlotKey = buildDoctorSlotKey(String(doctor.doctorId), slot.workDate, slot.timeSlot)
      if (draftDoctorSlotKeys.has(doctorSlotKey)) return
      const matchedLevel = resolveRegistLevel(doctor.title)
      const totalQuota = matchedLevel?.registQuota || (doctor.title.includes('主任') ? 24 : doctor.title.includes('副主任') ? 20 : 16)
      drafts.push({
        doctorId: String(doctor.doctorId),
        doctorName: doctor.doctorName,
        doctorTitle: doctor.title,
        doctorType: doctor.doctorType,
        deptId: String(slot.deptId),
        deptName: slot.deptName || doctor.deptName,
        workDate: slot.workDate,
        weekDay: slot.weekDay,
        timeSlot: slot.timeSlot,
        timeSlotDesc: slot.timeSlotDesc,
        totalQuota,
        registLevelId: matchedLevel?.id ? Number(matchedLevel.id) : undefined,
        registName: matchedLevel?.registName,
        registFee: matchedLevel?.registFee,
        reason: slot.hasMissingRemain
          ? '当前时段存在剩余号源字段缺失的排班，按风险时段补充同科室医生。'
          : `当前时段剩余 ${slot.remainQuota}/${slot.totalQuota}，同科室补充医生缓解号源压力。`
      })
      draftDoctorSlotKeys.add(doctorSlotKey)
      workload.set(String(doctor.doctorId), (workload.get(String(doctor.doctorId)) || 0) + 1)
    })

    const added = drafts.filter(item =>
      String(item.deptId) === String(slot.deptId) && item.workDate === slot.workDate && item.timeSlot === slot.timeSlot
    ).length
    if (added > 0) {
      const quotaText = slot.hasMissingRemain ? '存在剩余号源字段缺失' : `剩余 ${slot.remainQuota}/${slot.totalQuota}`
      summary.push(`${slot.deptName}｜${slot.weekDay} ${slot.workDate.slice(5)} ${slot.timeSlotDesc}｜当前 ${currentSchedules.length} 名医生，${quotaText}，建议补充 ${added} 名`)
    }
  })

  const analysisReason = !drafts.length && unmetDemands.length
    ? `已发现 ${pressureSlots.length} 个低号源时段，但暂无可补充排班建议。${unmetDemands.slice(0, 3).join('；')}`
    : ''
  return { drafts, summary, unmetDemands, pressureSlots, analysisReason }
}

function reorderWeekDrafts() {
  const result = buildReorderWeekDrafts()
  if (!result.drafts.length) {
    assistantDrafts.value = []
    const message = result.unmetDemands.length
      ? `已完成当前周与上一周排班对比，相似度 ${Math.round(result.similarity * 100)}%，但暂无可保存的轮换建议。${result.unmetDemands.slice(0, 3).join('；')}`
      : result.message
    appendAssistantMessage('assistant', message)
    setAssistantStatus(message, 'info')
    return
  }

  assistantDrafts.value = result.drafts
  const lines = [
    `当前周与上一周排班相似度约 ${Math.round(result.similarity * 100)}%，${result.highlySimilar ? '相似度偏高，' : ''}已生成 ${result.drafts.length} 条同科室轮换调整建议。`,
    ...result.summary.slice(0, 6)
  ]
  if (result.unmetDemands.length) {
    lines.push(`未满足项：${result.unmetDemands.slice(0, 3).join('；')}`)
  }
  appendAssistantMessage('assistant', lines.join('\n'))
  setAssistantStatus('已生成待确认的轮换调整排班建议。', 'success')
}

function buildReorderWeekDrafts() {
  const currentSchedules = weekScheduleList.value
  const previousStart = formatDate(addDays(weekCursor.value, -7))
  const previousEnd = formatDate(addDays(weekCursor.value, -1))
  const previousSchedules = scheduleList.value.filter(item => item.workDate >= previousStart && item.workDate <= previousEnd)
  const drafts: AssistantDraftItem[] = []
  const summary: string[] = []
  const unmetDemands: string[] = []
  const draftDoctorSlotKeys = new Set<string>()
  const workload = buildDoctorWorkloadMap()

  if (!currentSchedules.length) {
    return {
      drafts,
      summary,
      unmetDemands,
      similarity: 0,
      highlySimilar: false,
      message: `当前周（${weekStartText.value} 至 ${weekEndText.value}）暂无排班，无法生成轮换调整建议。`
    }
  }

  const previousKeySet = new Set(previousSchedules.map(item => buildRelativeScheduleKey(item, previousStart)))
  const matchedCount = currentSchedules.filter(item => previousKeySet.has(buildRelativeScheduleKey(item, weekStartText.value))).length
  const similarity = previousSchedules.length ? matchedCount / Math.max(currentSchedules.length, 1) : 0
  const highlySimilar = previousSchedules.length > 0 && similarity >= 0.7

  const grouped = new Map<string, Schedule[]>()
  currentSchedules.forEach(item => {
    const key = buildCellKey(String(item.deptId), item.workDate, item.timeSlot)
    const bucket = grouped.get(key) || []
    bucket.push(item)
    grouped.set(key, bucket)
  })

  const slots = Array.from(grouped.values()).sort((a, b) => {
    const aMatched = countPreviousMatches(a, previousStart)
    const bMatched = countPreviousMatches(b, previousStart)
    if (aMatched !== bMatched) return bMatched - aMatched
    return `${a[0].workDate}${a[0].timeSlot}${a[0].deptName}`.localeCompare(`${b[0].workDate}${b[0].timeSlot}${b[0].deptName}`, 'zh-CN')
  })

  if (!previousSchedules.length) {
    unmetDemands.push('未获取到上一周排班，已改用当前周同科室医生本地轮换规则。')
  }

  for (const slotSchedules of slots) {
    if (drafts.length >= 12) break
    const template = slotSchedules[0]
    const previousSameSlotDoctorIds = new Set(previousSchedules
      .filter(item =>
        String(item.deptId) === String(template.deptId)
        && getDateOffset(item.workDate, previousStart) === getDateOffset(template.workDate, weekStartText.value)
        && item.timeSlot === template.timeSlot
      )
      .map(item => String(item.doctorId)))
    const currentSameSlotDoctorIds = new Set(currentSchedules
      .filter(item => item.workDate === template.workDate && item.timeSlot === template.timeSlot)
      .map(item => String(item.doctorId)))
    const deptDoctors = doctorOptions.value
      .filter(doctor => String(doctor.deptId) === String(template.deptId))
      .filter(doctor => !currentSameSlotDoctorIds.has(String(doctor.doctorId)))
      .filter(doctor => !draftDoctorSlotKeys.has(buildDoctorSlotKey(String(doctor.doctorId), template.workDate, template.timeSlot)))
      .sort((a, b) => {
        const previousDiff = Number(previousSameSlotDoctorIds.has(String(a.doctorId))) - Number(previousSameSlotDoctorIds.has(String(b.doctorId)))
        if (previousDiff !== 0) return previousDiff
        const titleDiff = resolveDoctorTitleRank(a.title) - resolveDoctorTitleRank(b.title)
        if (titleDiff !== 0) return titleDiff
        const workloadDiff = (workload.get(String(a.doctorId)) || 0) - (workload.get(String(b.doctorId)) || 0)
        if (workloadDiff !== 0) return workloadDiff
        return a.doctorName.localeCompare(b.doctorName, 'zh-CN')
      })

    if (deptDoctors.length < 1) {
      unmetDemands.push(`${template.deptName} ${resolveWeekday(template.workDate)} ${template.workDate.slice(5)} ${timeSlotLabel(template.timeSlot)} 暂无可轮换医生`)
      continue
    }

    const doctor = deptDoctors[0]
    const matchedLevel = resolveRegistLevel(doctor.title)
    const totalQuota = matchedLevel?.registQuota || template.totalQuota || (doctor.title.includes('主任') ? 24 : doctor.title.includes('副主任') ? 20 : 16)
    const doctorSlotKey = buildDoctorSlotKey(String(doctor.doctorId), template.workDate, template.timeSlot)
    drafts.push({
      doctorId: String(doctor.doctorId),
      doctorName: doctor.doctorName,
      doctorTitle: doctor.title,
      doctorType: doctor.doctorType,
      deptId: String(template.deptId),
      deptName: template.deptName || doctor.deptName,
      workDate: template.workDate,
      weekDay: resolveWeekday(template.workDate),
      timeSlot: template.timeSlot,
      timeSlotDesc: timeSlotLabel(template.timeSlot),
      totalQuota,
      registLevelId: matchedLevel?.id ? Number(matchedLevel.id) : Number(template.registLevelId) || undefined,
      registName: matchedLevel?.registName || template.registName,
      registFee: matchedLevel?.registFee || template.registFee,
      reason: previousSchedules.length
        ? '当前周与上一周同科室同日同时段排班相似，补充同科室医生参与轮换。'
        : '无法获取上一周排班，按当前周同科室医生工作量生成轮换补充。'
    })
    draftDoctorSlotKeys.add(doctorSlotKey)
    workload.set(String(doctor.doctorId), (workload.get(String(doctor.doctorId)) || 0) + 1)
    summary.push(`${template.deptName}｜${resolveWeekday(template.workDate)} ${template.workDate.slice(5)} ${timeSlotLabel(template.timeSlot)}｜建议补充 ${doctor.doctorName} 参与轮换`)
  }

  return {
    drafts,
    summary,
    unmetDemands,
    similarity,
    highlySimilar,
    message: previousSchedules.length
      ? `当前周与上一周排班相似度约 ${Math.round(similarity * 100)}%，暂未发现需要强制轮换的时段。`
      : '未获取到上一周排班，且当前周暂无可补充的同科室轮换医生。'
  }
}

function buildRelativeScheduleKey(item: Schedule, rangeStart: string) {
  return `${item.deptId}__${getDateOffset(item.workDate, rangeStart)}__${item.timeSlot}__${item.doctorId}`
}

function countPreviousMatches(slotSchedules: Schedule[], previousStart: string) {
  const previousKeySet = new Set(scheduleList.value
    .filter(item => item.workDate >= previousStart && item.workDate <= formatDate(addDays(weekCursor.value, -1)))
    .map(item => buildRelativeScheduleKey(item, previousStart)))
  return slotSchedules.filter(item => previousKeySet.has(buildRelativeScheduleKey(item, weekStartText.value))).length
}

function getDateOffset(dateText: string, rangeStart: string) {
  const date = new Date(`${dateText}T00:00:00`)
  const start = new Date(`${rangeStart}T00:00:00`)
  return Math.round((date.getTime() - start.getTime()) / 86400000)
}

function findQuotaPressureSlots() {
  const grouped = new Map<string, {
    deptId: string
    deptName: string
    workDate: string
    weekDay: string
    timeSlot: string
    timeSlotDesc: string
    totalQuota: number
    remainQuota: number
    scheduleCount: number
    lowQuotaScheduleCount: number
    hasMissingRemain: boolean
    remainFieldNames: Set<string>
    totalFieldNames: Set<string>
  }>()

  weekScheduleList.value.forEach(item => {
    if (!item.totalQuota) return
    const key = buildCellKey(String(item.deptId), item.workDate, item.timeSlot)
    const quotaFieldMeta = (item as any).quotaFieldMeta || {}
    const current = grouped.get(key) || {
      deptId: String(item.deptId),
      deptName: item.deptName,
      workDate: item.workDate,
      weekDay: item.weekDay || resolveWeekday(item.workDate),
      timeSlot: item.timeSlot,
      timeSlotDesc: item.timeSlotDesc || timeSlotLabel(item.timeSlot),
      totalQuota: 0,
      remainQuota: 0,
      scheduleCount: 0,
      lowQuotaScheduleCount: 0,
      hasMissingRemain: false,
      remainFieldNames: new Set<string>(),
      totalFieldNames: new Set<string>()
    }
    const totalQuota = parseFiniteNumber(item.totalQuota)
    const remainQuota = parseFiniteNumber(item.remainQuota)
    const safeTotalQuota = Number.isFinite(totalQuota) ? totalQuota : 0
    const safeRemainQuota = Number.isFinite(remainQuota) ? remainQuota : 0
    const scheduleRatio = safeTotalQuota > 0 ? safeRemainQuota / safeTotalQuota : 1
    current.totalQuota += safeTotalQuota
    current.remainQuota += safeRemainQuota
    current.scheduleCount += 1
    if (quotaFieldMeta.totalFieldName) current.totalFieldNames.add(quotaFieldMeta.totalFieldName)
    if (quotaFieldMeta.remainFieldName) current.remainFieldNames.add(quotaFieldMeta.remainFieldName)
    if (quotaFieldMeta.remainMissing) current.hasMissingRemain = true
    if (safeTotalQuota > 0 && (safeRemainQuota === 0 || scheduleRatio <= LOW_QUOTA_RATIO_THRESHOLD || quotaFieldMeta.remainMissing)) {
      current.lowQuotaScheduleCount += 1
    }
    grouped.set(key, current)
  })

  return Array.from(grouped.values())
    .map(slot => {
      const ratio = slot.totalQuota > 0 ? slot.remainQuota / slot.totalQuota : 1
      const needByQuota = slot.hasMissingRemain || slot.remainQuota === 0 || ratio <= LOW_QUOTA_RATIO_THRESHOLD || slot.lowQuotaScheduleCount > 0
      const needByStaff = slot.scheduleCount < 2 && ratio <= 0.5
      const needCount = ratio <= 0.15 || slot.remainQuota === 0 || slot.lowQuotaScheduleCount > 1 ? 2 : 1
      return { ...slot, ratio, needByQuota, needByStaff, needCount }
    })
    .filter(slot => slot.needByQuota || slot.needByStaff)
    .sort((a, b) => {
      if (a.ratio !== b.ratio) return a.ratio - b.ratio
      if (a.remainQuota !== b.remainQuota) return a.remainQuota - b.remainQuota
      return `${a.workDate}${a.timeSlot}${a.deptName}`.localeCompare(`${b.workDate}${b.timeSlot}${b.deptName}`, 'zh-CN')
    })
    .slice(0, 8)
}

function logQuotaOptimizationDebug(result: ReturnType<typeof buildQuotaOptimizationDrafts>) {
  const quotaFields = new Map<string, number>()
  weekScheduleList.value.forEach(item => {
    const fieldName = (item as any).quotaFieldMeta?.remainFieldName || 'missing'
    quotaFields.set(fieldName, (quotaFields.get(fieldName) || 0) + 1)
  })
  const lowQuotaScheduleCount = weekScheduleList.value.filter(item => {
    const totalQuota = parseFiniteNumber(item.totalQuota)
    const remainQuota = parseFiniteNumber(item.remainQuota)
    const hasMissingRemain = Boolean((item as any).quotaFieldMeta?.remainMissing)
    if (!Number.isFinite(totalQuota) || totalQuota <= 0) return false
    if (hasMissingRemain) return true
    if (!Number.isFinite(remainQuota)) return true
    return remainQuota === 0 || remainQuota / totalQuota <= LOW_QUOTA_RATIO_THRESHOLD
  }).length
  console.info('[ScheduleManage] optimize quota analysis', {
    weekStart: weekStartText.value,
    weekEnd: weekEndText.value,
    totalScheduleCount: scheduleList.value.length,
    currentWeekScheduleCount: weekScheduleList.value.length,
    analyzedScheduleCount: weekScheduleList.value.filter(item => item.totalQuota > 0).length,
    lowQuotaScheduleCount,
    pressureSlotCount: result.pressureSlots.length,
    generatedDraftCount: result.drafts.length,
    remainQuotaFields: Object.fromEntries(quotaFields)
  })
}

function buildDoctorWorkloadMap() {
  const workload = new Map<string, number>()
  weekScheduleList.value.forEach(item => {
    const doctorId = String(item.doctorId)
    workload.set(doctorId, (workload.get(doctorId) || 0) + 1)
  })
  return workload
}

function buildDoctorSlotKey(doctorId: string, workDate: string, timeSlot: string) {
  return `${doctorId}__${workDate}__${timeSlot}`
}

async function confirmSaveAssistantDraft(mergeMode: AssistantDraftMergeMode) {
  if (!assistantDrafts.value.length) {
    ElMessage.warning('当前没有待确认的排班建议')
    return
  }
  const isKeepExisting = mergeMode === 'KEEP_EXISTING'
  const message = isKeepExisting
    ? `将保存 ${assistantDrafts.value.length} 条待确认建议中不冲突的新排班，不覆盖已有排班。`
    : `将把 ${assistantDrafts.value.length} 条待确认建议合并到当前周空白或号源不足时段，不覆盖同一医生同日同时段已有排班。`
  try {
    await ElMessageBox.confirm(message, isKeepExisting ? '确认保留现有排班并保存？' : '确认合并新增空白时段？', {
      confirmButtonText: '确认执行',
      cancelButtonText: '取消',
      type: isKeepExisting ? 'info' : 'warning',
      autofocus: false
    })
  } catch {
    return
  }
  await saveAssistantDraft(mergeMode)
}

async function saveAssistantDraft(mergeMode: AssistantDraftMergeMode) {
  saving.value = true
  try {
    const res = await saveAiScheduleDraft({
      mergeMode,
      draftSchedules: assistantDrafts.value
    })
    ElMessage.success(`AI 排班建议已保存：新增 ${res.data?.savedCount || 0} 条，跳过 ${res.data?.skippedCount || 0} 条`)
    appendAssistantMessage('assistant', `已确认保存 ${res.data?.savedCount || 0} 条排班建议。`)
    assistantDrafts.value = []
    invalidateScheduleCache()
    await loadData({ force: true })
  } catch (error) {
    console.error(error)
    ElMessage.error(getRequestErrorMessage(error) || 'AI 排班建议保存失败，待确认建议已保留')
  } finally {
    saving.value = false
  }
}

watch(
  () => [
    listFilters.keyword,
    listFilters.deptName,
    listFilters.startDate,
    listFilters.endDate,
    listFilters.timeSlot,
    listFilters.status
  ],
  () => {
    listPagination.page = 1
  }
)

watch(
  () => sortedScheduleList.value.length,
  (total) => {
    const maxPage = Math.max(1, Math.ceil(total / listPagination.pageSize))
    if (listPagination.page > maxPage) {
      listPagination.page = maxPage
    }
  }
)

onMounted(async () => {
  window.addEventListener('resize', onAssistantViewportResize)
  await loadData()
  const doctorId = route.query.doctorId
  if (doctorId) {
    filters.doctorId = String(doctorId)
    const doctor = doctorOptions.value.find(item => String(item.doctorId) === String(doctorId))
    if (doctor) {
      filters.deptId = String(doctor.deptId)
    }
  }
})

onBeforeUnmount(() => {
  stopAssistantDrag()
  window.removeEventListener('resize', onAssistantViewportResize)
  if (assistantRenderTimer != null) {
    window.clearTimeout(assistantRenderTimer)
    assistantRenderTimer = null
  }
})
</script>

<style scoped>
.schedule-manage-page {
  display: grid;
  gap: 10px;
  position: relative;
  --schedule-accent: #eaf5f8;
  --schedule-accent-strong: #d9edf3;
  --schedule-border: #d7e5ec;
  --schedule-panel: linear-gradient(180deg, #ffffff 0%, #f7fbfc 100%);
}

.page-header {
  padding-top: 0;
}

.page-title {
  position: relative;
  display: inline-block;
  margin: 0;
  padding-bottom: 0;
  border-bottom: none;
  font-size: 34px;
  font-weight: 800;
  color: #1e293b;
}

.page-title::after {
  content: '';
  display: block;
  width: 148px;
  height: 3px;
  margin-top: 10px;
  border-radius: 999px;
  background: var(--primary);
}

.page-subtitle {
  margin: 10px 0 0;
  color: #64748b;
  line-height: 1.5;
}

.page-layout {
  position: relative;
}

.main-column {
  display: grid;
  gap: 18px;
  min-width: 0;
}

.dashboard-card {
  border-radius: 18px;
  border-color: var(--schedule-border);
  box-shadow: 0 10px 30px rgba(15, 23, 42, 0.05);
}

.card-header,
.header-actions,
.assistant-header,
.assistant-shortcuts,
.assistant-input-actions,
.assistant-draft-actions,
.filter-bar {
  display: flex;
  align-items: center;
  gap: 10px;
}

.card-header,
.assistant-header {
  justify-content: space-between;
}

.header-group {
  display: flex;
  align-items: baseline;
  gap: 12px;
  flex-wrap: wrap;
}

.header-group-compact {
  gap: 10px 14px;
}

.header-desc,
.assistant-subtitle,
.assistant-input-hint {
  color: #64748b;
  font-size: 13px;
}

.ghost-button {
  border-color: var(--schedule-border);
  background: rgba(255, 255, 255, 0.92);
  color: var(--text-secondary);
}

.ghost-button:hover,
.ghost-button:focus-visible {
  color: var(--primary);
  border-color: rgba(0, 150, 199, 0.35);
  background: #f8fcfd;
}

.filter-bar {
  flex-wrap: wrap;
  margin-bottom: 18px;
  padding: 14px;
  border: 1px solid var(--schedule-border);
  border-radius: 16px;
  background: var(--schedule-panel);
}

.assistant-entry-button {
  flex-shrink: 0;
  color: #fff;
  border-color: var(--primary);
  background: var(--primary);
}

.assistant-entry-button:hover,
.assistant-entry-button:focus-visible {
  color: #fff;
  border-color: var(--primary-hover);
  background: var(--primary-hover);
}

.filter-control {
  width: 180px;
}

.filter-range {
  width: 280px;
}

.week-card :deep(.el-card__header) {
  background: linear-gradient(135deg, #f5fafb 0%, #edf6f8 100%);
}

.week-loading {
  margin-bottom: 12px;
  padding: 10px 14px;
  border-radius: 12px;
  background: rgba(234, 245, 248, 0.9);
  color: #486273;
  font-size: 13px;
}

.week-table-wrap {
  overflow-x: auto;
  padding-bottom: 6px;
  border-radius: 18px;
}

.week-table {
  width: 100%;
  min-width: 2240px;
  border-collapse: separate;
  border-spacing: 0;
  table-layout: fixed;
  border: 1px solid var(--schedule-border);
  border-radius: 18px;
  overflow: hidden;
  background: #fff;
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.8);
}

.week-table th,
.week-table td {
  border-right: 1px solid var(--schedule-border);
  border-bottom: 1px solid var(--schedule-border);
}

.week-table thead th {
  position: sticky;
  top: 0;
  z-index: 4;
}

.week-table th:last-child,
.week-table td:last-child {
  border-right: none;
}

.week-table tr:last-child td {
  border-bottom: none;
}

.dept-column,
.time-column {
  background: linear-gradient(180deg, #edf7fa 0%, #dfeef4 100%);
  color: #244252;
  padding: 14px 10px;
  text-align: center;
  font-weight: 700;
}

.dept-column {
  width: 138px;
  position: sticky;
  left: 0;
  z-index: 5;
}

.time-column {
  min-width: 150px;
  width: 150px;
}

.time-column.current-time-column {
  background: linear-gradient(180deg, #dff5fb 0%, #cbeef8 100%);
  color: #0f5d76;
  box-shadow: inset 0 0 0 2px rgba(0, 150, 199, 0.18);
}

.time-head {
  font-size: 16px;
}

.time-date,
.time-slot {
  font-size: 12px;
  margin-top: 4px;
}

.dept-cell {
  position: sticky;
  left: 0;
  z-index: 2;
  background: linear-gradient(180deg, #fbfdfe 0%, #f4f9fb 100%);
  font-weight: 700;
  color: #1f2937;
  text-align: center;
  padding: 16px 10px;
}

.schedule-cell {
  background: #fff;
  padding: 12px 10px;
  vertical-align: top;
  min-width: 150px;
  min-height: 128px;
  cursor: pointer;
  transition: background-color 0.18s ease, box-shadow 0.18s ease;
}

.schedule-cell.current-time-cell {
  background: #f1fbfe;
}

.schedule-cell:hover {
  background: #f8fcfd;
}

.schedule-cell.current-time-cell:hover {
  background: #eaf8fc;
}

.schedule-cell.active {
  background: #f2fafc;
  box-shadow: inset 0 0 0 2px rgba(0, 150, 199, 0.35);
}

.doctor-list {
  display: grid;
  gap: 8px;
  min-width: 0;
  max-height: 240px;
  overflow-y: auto;
}

.doctor-chip {
  display: block;
  width: 100%;
  min-width: 0;
  border: 1px solid var(--schedule-border);
  background: linear-gradient(180deg, #ffffff 0%, #f8fbfc 100%);
  border-radius: 14px;
  padding: 10px 11px;
  text-align: left;
  cursor: pointer;
  box-shadow: 0 6px 18px rgba(15, 23, 42, 0.04);
  white-space: normal;
}

.doctor-chip-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px;
}

.doctor-chip:hover {
  border-color: rgba(0, 150, 199, 0.3);
  background: #f1f8fa;
}

.doctor-chip--danger {
  border-color: rgba(229, 62, 62, 0.26);
  background: linear-gradient(180deg, #fff 0%, #fff7f7 100%);
}

.doctor-chip--warning {
  border-color: rgba(214, 158, 46, 0.28);
  background: linear-gradient(180deg, #fff 0%, #fffaf0 100%);
}

.doctor-chip--primary {
  border-color: rgba(0, 150, 199, 0.28);
  background: linear-gradient(180deg, #fff 0%, #f4fbfe 100%);
}

.doctor-chip--info {
  border-color: rgba(113, 128, 150, 0.24);
  background: linear-gradient(180deg, #fff 0%, #f8fafc 100%);
}

.doctor-chip-name {
  font-size: 14px;
  font-weight: 700;
  color: #0f172a;
  line-height: 1.4;
  word-break: break-word;
}

.doctor-chip-meta,
.doctor-chip-quota {
  margin-top: 4px;
  color: #526071;
  font-size: 12px;
  line-height: 1.45;
  word-break: break-word;
}

.empty-cell {
  min-height: 108px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #94a3b8;
  font-size: 13px;
}

.assistant-floating-layer {
  position: relative;
  z-index: 20;
  width: min(420px, calc(100vw - 72px));
  display: flex;
  justify-content: flex-end;
  pointer-events: none;
}

.assistant-floating-rail {
  position: fixed;
  top: 88px;
  right: 0;
  left: 0;
  z-index: 20;
  height: 0;
  display: flex;
  justify-content: flex-end;
  pointer-events: none;
  padding-right: 24px;
}

.assistant-card {
  position: fixed;
  left: 0;
  top: 0;
  z-index: 21;
  width: min(420px, calc(100vw - 72px));
  border-radius: 24px;
  background:
    radial-gradient(circle at 18% 0%, rgba(0, 166, 214, 0.08) 0, rgba(0, 166, 214, 0) 34%),
    linear-gradient(180deg, #ffffff 0%, #f7fbfc 58%, #f4fafc 100%);
  display: flex;
  flex-direction: column;
  height: calc(100vh - 112px);
  min-height: 0;
  max-height: calc(100vh - 112px);
  border: 1px solid rgba(183, 215, 228, 0.88);
  box-shadow: 0 22px 60px rgba(15, 23, 42, 0.14), 0 3px 12px rgba(0, 150, 199, 0.08);
  padding: 22px;
  overflow: hidden;
  pointer-events: auto;
  transform-origin: right top;
  will-change: transform, opacity;
  backdrop-filter: blur(6px);
  transition: transform 0.2s cubic-bezier(0.22, 1, 0.36, 1), box-shadow 0.18s ease, opacity 0.18s ease;
}

.assistant-card--floating {
  margin-left: 0;
}

.assistant-card--dragging {
  opacity: 0.96;
  box-shadow: 0 30px 76px rgba(15, 23, 42, 0.2), 0 6px 18px rgba(0, 150, 199, 0.12);
  transition: box-shadow 0.16s ease, opacity 0.16s ease;
}

.assistant-header {
  flex: 0 0 auto;
  cursor: move;
  user-select: none;
  touch-action: none;
  padding: 2px;
  margin: -2px;
  border-radius: 16px;
}

.assistant-header:active {
  cursor: grabbing;
}

.assistant-header .assistant-collapse-button {
  cursor: pointer;
}

.assistant-title {
  font-size: 19px;
  font-weight: 800;
  color: #0f172a;
  letter-spacing: 0.01em;
}

.assistant-subtitle {
  margin-top: 3px;
}

.assistant-collapse-button,
.assistant-shortcut-button {
  border-color: rgba(184, 211, 224, 0.95);
  background: rgba(255, 255, 255, 0.9);
  color: #315567;
  box-shadow: 0 2px 8px rgba(15, 23, 42, 0.03);
}

.assistant-collapse-button {
  flex-shrink: 0;
  border-radius: 10px;
  padding: 8px 13px;
}

.assistant-collapse-button:hover,
.assistant-collapse-button:focus-visible,
.assistant-shortcut-button:hover,
.assistant-shortcut-button:focus-visible {
  color: var(--primary);
  border-color: rgba(0, 150, 199, 0.4);
  background: #f5fbfe;
}

.assistant-alert {
  flex: 0 0 auto;
  border-radius: 14px;
}

.assistant-shortcuts {
  flex: 0 0 auto;
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 9px;
  margin: 18px 0 14px;
}

.assistant-shortcuts .assistant-shortcut-button {
  width: 100%;
  min-height: 34px;
  margin-left: 0;
  border-radius: 11px;
  font-weight: 600;
}

.assistant-shortcut-button--wide {
  grid-column: 1 / -1;
}

.assistant-body {
  flex: 1 1 auto;
  min-height: 0;
  display: flex;
  flex-direction: column;
  gap: 12px;
  overflow: hidden;
}

.assistant-conversation {
  flex: 1 1 0;
  min-height: 0;
  overflow-y: auto;
  display: grid;
  align-content: start;
  gap: 12px;
  padding: 12px 10px 12px 0;
  margin: 0 -4px 0 0;
  scrollbar-gutter: stable;
}

.assistant-body--with-drafts .assistant-conversation {
  flex: 0 1 34%;
  min-height: 92px;
}

.assistant-message {
  display: flex;
  gap: 10px;
  align-items: flex-start;
  max-width: 100%;
}

.assistant-message.user {
  flex-direction: row-reverse;
  justify-self: end;
  width: 92%;
}

.assistant-avatar {
  flex: 0 0 auto;
  padding-top: 2px;
}

.assistant-bubble {
  white-space: pre-wrap;
  background: linear-gradient(180deg, #f4fbfe 0%, #edf6fa 100%);
  color: #1e293b;
  line-height: 1.72;
  border-radius: 18px 18px 18px 6px;
  padding: 12px 15px;
  border: 1px solid rgba(197, 222, 232, 0.92);
  box-shadow: 0 6px 18px rgba(15, 23, 42, 0.04);
  word-break: break-word;
}

.assistant-message.user .assistant-bubble {
  color: #ffffff;
  border-color: rgba(0, 150, 199, 0.16);
  background: linear-gradient(135deg, #0aa4d1 0%, #078abb 100%);
  border-radius: 18px 18px 6px 18px;
  box-shadow: 0 8px 20px rgba(0, 150, 199, 0.18);
}

.assistant-message-main {
  flex: 1;
  min-width: 0;
}

.assistant-draft {
  flex: 1 1 0;
  min-height: 120px;
  display: flex;
  flex-direction: column;
  border: 1px solid rgba(205, 225, 234, 0.95);
  border-radius: 18px;
  padding: 13px;
  overflow: hidden;
  background: rgba(255, 255, 255, 0.72);
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.85);
}

.assistant-section-title {
  flex: 0 0 auto;
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-weight: 700;
  color: #0f172a;
  margin-bottom: 10px;
  font-size: 14px;
}

.assistant-draft-list {
  flex: 1 1 auto;
  min-height: 0;
  display: grid;
  align-content: start;
  gap: 9px;
  overflow-y: auto;
  padding-right: 2px;
}

.assistant-draft-item {
  border: 1px solid rgba(208, 228, 236, 0.95);
  border-radius: 15px;
  padding: 11px 12px;
  background: linear-gradient(180deg, #ffffff 0%, #f7fbfd 100%);
  box-shadow: 0 5px 14px rgba(15, 23, 42, 0.035);
}

.assistant-draft-title {
  font-weight: 700;
  color: #0f172a;
  line-height: 1.45;
}

.assistant-draft-meta {
  margin-top: 5px;
  color: #64748b;
  font-size: 12px;
  line-height: 1.5;
}

.assistant-draft-actions {
  flex: 0 0 auto;
  flex-wrap: nowrap;
  gap: 9px;
  margin-top: 12px;
  padding: 12px;
  border: 1px solid rgba(205, 225, 234, 0.9);
  border-radius: 16px;
  background: rgba(255, 255, 255, 0.82);
  box-shadow: 0 6px 18px rgba(15, 23, 42, 0.04);
}

.assistant-draft-actions .el-button {
  flex: 1 1 0;
  border-radius: 12px;
  font-weight: 700;
  margin-left: 0;
}

.draft-save-secondary {
  color: #315567;
  border-color: rgba(184, 211, 224, 0.95);
  background: rgba(255, 255, 255, 0.94);
}

.draft-save-secondary:hover,
.draft-save-secondary:focus-visible {
  color: var(--primary);
  border-color: rgba(0, 150, 199, 0.42);
  background: #f5fbfe;
}

.assistant-input {
  flex: 0 0 auto;
  border-top: 1px solid rgba(205, 225, 234, 0.9);
  padding-top: 13px;
  margin-top: auto;
  background: linear-gradient(180deg, rgba(247, 251, 252, 0) 0%, rgba(247, 251, 252, 0.96) 26%);
}

.assistant-input :deep(.el-textarea__inner) {
  min-height: 86px !important;
  border-radius: 14px;
  color: #1e293b;
  line-height: 1.58;
  box-shadow: 0 0 0 1px rgba(199, 221, 231, 0.95) inset;
  background: rgba(255, 255, 255, 0.96);
}

.assistant-input :deep(.el-textarea__inner::placeholder) {
  color: #9aa9b7;
}

.assistant-input-actions {
  justify-content: space-between;
  margin-top: 10px;
  gap: 12px;
}

.assistant-input-actions .el-button {
  min-width: 72px;
  border-radius: 12px;
  font-weight: 700;
}

.assistant-input-actions .el-button.is-disabled {
  color: #ffffff;
  border-color: #b7dcf7;
  background: #9fcdf0;
}

.assistant-input-hint {
  flex: 1;
  line-height: 1.45;
}

.assistant-skeleton {
  display: grid;
  gap: 12px;
}

.assistant-skeleton-block {
  height: 44px;
  border-radius: 14px;
  background: linear-gradient(90deg, #eef5f7 0%, #f7fbfc 50%, #eef5f7 100%);
  background-size: 200% 100%;
  animation: assistantSkeletonShimmer 1.2s linear infinite;
}

.assistant-skeleton-block--title {
  height: 66px;
}

.assistant-skeleton-block--large {
  height: 220px;
}

.list-card :deep(.el-card__header) {
  background: #fff;
}

.list-card :deep(.el-card__body) {
  padding: 16px 24px 20px;
}

.list-filter-bar {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
  margin-bottom: 14px;
  padding: 14px;
  border: 1px solid var(--schedule-border);
  border-radius: 16px;
  background: var(--schedule-panel);
}

.list-keyword {
  width: 320px;
}

.list-filter-control {
  width: 160px;
}

.list-date-range {
  width: 280px;
}

.list-table-wrap {
  width: 100%;
  overflow-x: auto;
  border-radius: 14px;
}

.schedule-list-table {
  width: 100%;
  min-width: 1360px;
}

.schedule-list-table :deep(.el-table__header th) {
  background: #eef8fb;
  color: #334155;
  font-weight: 700;
}

.schedule-list-table :deep(.el-table__cell .cell) {
  white-space: nowrap;
}

.schedule-list-table :deep(.nowrap-cell .cell) {
  font-variant-numeric: tabular-nums;
  letter-spacing: 0.01em;
}

.list-pagination {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  margin-top: 16px;
  padding-top: 14px;
  border-top: 1px solid #e5edf3;
}

.pagination-total {
  color: #64748b;
  font-size: 13px;
}

.week-card :deep(.el-select__wrapper),
.week-card :deep(.el-input__wrapper),
.assistant-card :deep(.el-select__wrapper),
.assistant-card :deep(.el-input__wrapper) {
  border-radius: 12px;
  box-shadow: 0 0 0 1px rgba(215, 229, 236, 0.95) inset;
}

.form-hint {
  font-size: 12px;
  color: #909399;
  margin-left: 8px;
}

@media (max-width: 1440px) {
  .assistant-floating-rail,
  .assistant-floating-layer,
  .assistant-card {
    width: min(390px, calc(100vw - 56px));
  }
}

@media (max-width: 1100px) {
  .assistant-floating-rail,
  .assistant-floating-layer {
    width: min(390px, calc(100vw - 48px));
  }

  .assistant-floating-rail {
    top: 76px;
    padding-right: 16px;
  }

  .assistant-card {
    width: min(390px, calc(100vw - 48px));
    min-height: 0;
    max-height: calc(100vh - 96px);
    height: calc(100vh - 96px);
  }
}

@media (max-width: 768px) {
  .page-title {
    font-size: 28px;
  }

  .filter-control,
  .filter-range,
  .list-keyword,
  .list-filter-control,
  .list-date-range {
    width: 100%;
  }

  .assistant-input-actions,
  .card-header,
  .assistant-header {
    align-items: stretch;
    flex-direction: column;
  }

  .assistant-shortcuts {
    grid-template-columns: 1fr;
  }

  .assistant-floating-rail,
  .assistant-floating-layer {
    width: calc(100vw - 32px);
  }

  .assistant-floating-rail {
    top: 64px;
    padding-right: 0;
  }

  .assistant-card {
    width: calc(100vw - 32px);
  }

  .assistant-card {
    padding: 16px;
    min-height: 0;
    height: calc(100vh - 96px);
    max-height: calc(100vh - 96px);
  }

  .assistant-draft-actions {
    flex-direction: column;
    align-items: stretch;
  }

  .assistant-message.user {
    width: 100%;
  }
}

.assistant-float-enter-active,
.assistant-float-leave-active {
  transition: opacity 0.22s ease, transform 0.24s cubic-bezier(0.22, 1, 0.36, 1);
}

.assistant-float-enter-from,
.assistant-float-leave-to {
  opacity: 0;
  transform: translateX(18px) scale(0.985);
}

.assistant-float-enter-to,
.assistant-float-leave-from {
  opacity: 1;
  transform: translateX(0) scale(1);
}

@keyframes assistantSkeletonShimmer {
  from {
    background-position: 200% 0;
  }
  to {
    background-position: -200% 0;
  }
}
</style>
