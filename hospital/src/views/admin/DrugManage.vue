<template>
  <div class="drug-manage">
    <h2 class="page-title">药品管理</h2>

    <el-card shadow="hover" class="dashboard-card">
      <template #header>
        <div style="display: flex; justify-content: space-between; align-items: center">
          <span>药品库存</span>
          <el-button type="primary" @click="openAddDialog">
            <el-icon><Plus /></el-icon> 添加药品
          </el-button>
        </div>
      </template>

      <el-table :data="drugList" stripe v-loading="loading" empty-text="暂无药品数据">
        <el-table-column prop="drugId" label="药品ID" width="80" />
        <el-table-column prop="drugName" label="药品名称" width="160" />
        <el-table-column prop="specification" label="规格" width="120" />
        <el-table-column prop="unit" label="单位" width="80" />
        <el-table-column prop="drugStock" label="库存" width="80">
          <template #default="{ row }">
            <el-tag :type="row.drugStock > 50 ? 'success' : row.drugStock > 10 ? 'warning' : 'danger'" size="small">
              {{ row.drugStock }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="price" label="单价(元)" width="100">
          <template #default="{ row }">
            ¥{{ row.price?.toFixed(2) }}
          </template>
        </el-table-column>
        <el-table-column prop="manufacturer" label="生产厂商" min-width="200" show-overflow-tooltip />
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link size="small" @click="handleEdit(row)">编辑</el-button>
            <el-popconfirm title="确定删除该药品？" @confirm="handleDelete(row.drugId)">
              <template #reference>
                <el-button type="danger" link size="small">删除</el-button>
              </template>
            </el-popconfirm>
          </template>
        </el-table-column>
      </el-table>

      <div style="margin-top: 16px; text-align: right">
        <el-pagination
          v-model:current-page="page"
          :page-size="size"
          :total="total"
          layout="prev, pager, next"
          @current-change="loadData"
        />
      </div>
    </el-card>

    <!-- 新增/编辑药品对话框 -->
    <el-dialog
      v-model="addDialog.visible"
      :title="addDialog.isEdit ? '编辑药品' : '添加药品'"
      width="550px"
    >
      <el-form :model="addDialog.form" label-width="110px">
        <el-form-item label="药品名称" required>
          <el-input v-model="addDialog.form.drugName" placeholder="请输入药品名称" />
        </el-form-item>
        <el-form-item label="规格">
          <el-input v-model="addDialog.form.specification" placeholder="如：10mg/片" />
        </el-form-item>
        <el-form-item label="单位">
          <el-input v-model="addDialog.form.unit" placeholder="如：盒、瓶、罐" />
        </el-form-item>
        <el-form-item label="库存数量" required>
          <el-input-number v-model="addDialog.form.drugStock" :min="0" :max="99999" style="width: 100%" />
        </el-form-item>
        <el-form-item label="单价(元)" required>
          <el-input-number v-model="addDialog.form.price" :min="0" :precision="2" :step="0.1" style="width: 100%" />
        </el-form-item>
        <el-form-item label="生产厂商">
          <el-input v-model="addDialog.form.manufacturer" placeholder="请输入生产厂商" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="addDialog.visible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSave">
          {{ addDialog.isEdit ? '保存修改' : '添加药品' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { getDrugStocks, addDrug, updateDrugStock, deleteDrug } from '../../api/clinical'
import type { DrugItem } from '../../types'

const loading = ref(false)
const saving = ref(false)
const drugList = ref<DrugItem[]>([])
const page = ref(1)
const size = ref(10)
const total = ref(0)

const addDialog = reactive({
  visible: false,
  isEdit: false,
  form: {
    drugId: '',
    drugName: '',
    specification: '',
    unit: '',
    drugStock: 0,
    price: 0,
    manufacturer: ''
  }
})

async function loadData() {
  loading.value = true
  try {
    const res = await getDrugStocks(page.value, size.value)
    const data = res.data
    if (Array.isArray(data)) {
      drugList.value = data
      total.value = data.length
    } else if (data?.content) {
      drugList.value = data.content
      total.value = data.total || data.content.length
    } else if (data?.drugId) {
      drugList.value = [data]
      total.value = 1
    } else {
      drugList.value = []
    }
  } catch (err) {
    console.error(err)
  } finally {
    loading.value = false
  }
}

function openAddDialog() {
  addDialog.isEdit = false
  addDialog.form = { drugId: '', drugName: '', specification: '', unit: '', drugStock: 0, price: 0, manufacturer: '' }
  addDialog.visible = true
}

function handleEdit(row: DrugItem) {
  addDialog.isEdit = true
  addDialog.form = { ...row }
  addDialog.visible = true
}

async function handleSave() {
  saving.value = true
  try {
    if (addDialog.isEdit) {
      await updateDrugStock(addDialog.form)
      ElMessage.success('药品信息已更新')
    } else {
      await addDrug(addDialog.form)
      ElMessage.success('药品已添加')
    }
    addDialog.visible = false
    loadData()
  } catch (err) {
    console.error(err)
  } finally {
    saving.value = false
  }
}

async function handleDelete(drugId: string) {
  try {
    await deleteDrug(drugId)
    ElMessage.success('药品已删除')
    loadData()
  } catch (err) {
    console.error(err)
  }
}

onMounted(loadData)
</script>

<style scoped>
.drug-manage {
  max-width: 1200px;
}
</style>
