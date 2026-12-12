<template>
  <div class="doctor-manage">
    <h2 class="page-title">医生管理</h2>

    <el-card shadow="hover" class="dashboard-card">
      <template #header>
        <div class="card-header">
          <span>医生列表</span>
          <div class="header-actions">
            <el-select
              v-model="filterDeptId"
              placeholder="全部科室"
              clearable
              style="width: 180px"
              @change="handleFilter"
            >
              <el-option
                v-for="dept in deptList"
                :key="dept.deptId"
                :label="dept.deptName"
                :value="dept.deptId"
              />
            </el-select>
            <el-input
              v-model="keyword"
              placeholder="搜索医生姓名"
              clearable
              style="width: 200px"
              :prefix-icon="Search"
              @input="handleFilter"
            />
          </div>
        </div>
      </template>

      <el-table :data="filteredDoctors" stripe v-loading="loading" empty-text="暂无医生数据">
        <el-table-column prop="doctorId" label="医生ID" width="80" />
        <el-table-column prop="doctorName" label="姓名" width="100" />
        <el-table-column prop="title" label="职称" width="120">
          <template #default="{ row }">
            <el-tag :type="titleTagType(row.title)" size="small" effect="plain">
              {{ row.title }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="deptName" label="所属科室" width="150" />
        <el-table-column label="操作" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" size="small" @click="viewSchedule(row)">
              <el-icon><Calendar /></el-icon> 查看排班
            </el-button>
            <el-button size="small" @click="viewDetail(row)">
              <el-icon><InfoFilled /></el-icon> 详情
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog v-model="detailVisible" title="医生详情" width="500px">
      <el-descriptions :column="2" border v-if="currentDoctor">
        <el-descriptions-item label="医生ID">{{ currentDoctor.doctorId }}</el-descriptions-item>
        <el-descriptions-item label="姓名">{{ currentDoctor.doctorName }}</el-descriptions-item>
        <el-descriptions-item label="职称">{{ currentDoctor.title }}</el-descriptions-item>
        <el-descriptions-item label="科室">{{ currentDoctor.deptName }}</el-descriptions-item>
        <el-descriptions-item label="手机号">{{ currentDoctor.phone || '-' }}</el-descriptions-item>
        <el-descriptions-item label="科室ID">{{ currentDoctor.deptId }}</el-descriptions-item>
      </el-descriptions>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
        <el-button type="primary" @click="viewSchedule(currentDoctor!)">查看排班</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { Search, Calendar, InfoFilled } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { getDoctorList, getDeptList } from '../../api/appointment'
import type { Doctor, Department } from '../../types'

const router = useRouter()
const loading = ref(false)
const doctorList = ref<Doctor[]>([])
const deptList = ref<Department[]>([])
const keyword = ref('')
const filterDeptId = ref<string>('')
const detailVisible = ref(false)
const currentDoctor = ref<Doctor | null>(null)

const filteredDoctors = computed(() => {
  let list = doctorList.value
  if (filterDeptId.value) {
    list = list.filter(d => d.deptId === filterDeptId.value)
  }
  if (keyword.value.trim()) {
    const kw = keyword.value.trim().toLowerCase()
    list = list.filter(d => d.doctorName.toLowerCase().includes(kw))
  }
  return list
})

function titleTagType(title: string) {
  const map: Record<string, string> = {
    '主任医师': 'danger',
    '副主任医师': 'warning',
    '主治医师': 'primary',
    '住院医师': 'info'
  }
  return map[title] || 'info'
}

function handleFilter() {}

async function loadData() {
  loading.value = true
  try {
    const [doctorRes, deptRes] = await Promise.all([
      getDoctorList(),
      getDeptList()
    ])
    doctorList.value = doctorRes?.data || []
    deptList.value = deptRes?.data || []
  } catch {
    ElMessage.warning('后端未启动，显示占位数据')
    doctorList.value = [
      { doctorId: '2001', doctorName: '李医生', title: '副主任医师', deptId: '101', deptName: '骨科' },
      { doctorId: '2002', doctorName: '王医生', title: '主任医师', deptId: '102', deptName: '心血管内科' }
    ]
  } finally {
    loading.value = false
  }
}

function viewSchedule(row: Doctor) {
  router.push({ path: '/admin/schedules', query: { doctorId: row.doctorId, doctorName: row.doctorName } })
}

function viewDetail(row: Doctor) {
  currentDoctor.value = row
  detailVisible.value = true
}

onMounted(loadData)
</script>

<style scoped>
.doctor-manage {
  max-width: 1200px;
}
.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.header-actions {
  display: flex;
  gap: 12px;
}
</style>
