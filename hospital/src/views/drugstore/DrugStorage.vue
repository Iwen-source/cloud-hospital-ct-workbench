<template>
  <div class="drug-storage" v-loading="loading">
    <h2 class="page-title">药库管理</h2>

    <el-card shadow="hover" class="dashboard-card">
      <template #header>
        <div class="card-header">
          <span>药品库存</span>
          <div>
            <el-input v-model="searchKeyword" placeholder="搜索药品名称" style="width: 200px; margin-right: 10px" clearable @clear="loadDrugs" />
            <el-button type="primary" @click="openAddDialog" style="margin-right: 10px">添加药品</el-button>
            <el-button type="primary" :icon="Refresh" @click="loadDrugs">刷新</el-button>
          </div>
        </div>
      </template>

      <el-table :data="filteredDrugs" stripe empty-text="暂无药品">
        <el-table-column prop="drugId" label="药品ID" width="100" />
        <el-table-column prop="drugName" label="药品名称" width="150" />
        <el-table-column prop="specification" label="规格" width="120" />
        <el-table-column prop="unit" label="单位" width="80" />
        <el-table-column prop="price" label="单价" width="100">
          <template #default="{ row }">
            <span>¥{{ row.price?.toFixed(2) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="drugStock" label="库存" width="100">
          <template #default="{ row }">
            <span :class="{ 'low-stock': row.drugStock < 10 }">{{ row.drugStock }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="manufacturer" label="生产厂家" />
        <el-table-column label="处方药" width="100">
          <template #default="{ row }">
            <el-tag :type="row.sPrescription ? 'danger' : 'info'">
              {{ row.sPrescription ? '是' : '否' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="280" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" size="small" @click="openStockDialog(row, 'in')">入库</el-button>
            <el-button type="warning" size="small" @click="openStockDialog(row, 'out')">出库</el-button>
            <el-button type="info" size="small" @click="openEditDialog(row)">编辑</el-button>
            <el-button type="danger" size="small" @click="deleteDrug(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- 入库/出库弹窗 -->
    <el-dialog v-model="stockDialogVisible" :title="stockType === 'in' ? '药品入库' : '药品出库'" width="500px">
      <el-form :model="stockForm" label-width="100px">
        <el-form-item label="药品名称">
          <el-input :value="stockForm.drugName" disabled />
        </el-form-item>
        <el-form-item label="当前库存">
          <el-input :value="stockForm.currentStock" disabled />
        </el-form-item>
        <el-form-item :label="stockType === 'in' ? '入库数量' : '出库数量'" required>
          <el-input-number v-model="stockForm.quantity" :min="1" style="width: 100%" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="stockDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="confirmStock">确认</el-button>
      </template>
    </el-dialog>

    <!-- 添加/编辑药品弹窗 -->
    <el-dialog v-model="drugDialogVisible" :title="isEdit ? '编辑药品' : '添加药品'" width="600px">
      <el-form :model="drugForm" label-width="100px" :rules="drugRules" ref="drugFormRef">
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="药品名称" prop="drugName">
              <el-input v-model="drugForm.drugName" placeholder="请输入药品名称" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="规格" prop="specification">
              <el-input v-model="drugForm.specification" placeholder="请输入规格" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="单位" prop="unit">
              <el-input v-model="drugForm.unit" placeholder="请输入单位" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="单价" prop="price">
              <el-input-number v-model="drugForm.price" :min="0" :precision="2" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="库存" prop="drugStock">
              <el-input-number v-model="drugForm.drugStock" :min="0" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="生产厂家" prop="manufacturer">
              <el-input v-model="drugForm.manufacturer" placeholder="请输入生产厂家" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="处方药">
              <el-radio-group v-model="drugForm.sPrescription">
                <el-radio :value="true">是</el-radio>
                <el-radio :value="false">否</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="drugDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="confirmDrug">确认</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, computed, onMounted } from 'vue'
import { Refresh } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getDrugStocks, addDrug, deleteDrug as deleteDrugApi, updateDrugStock } from '../../api/clinical'

const loading = ref(false)
const submitting = ref(false)
const searchKeyword = ref('')
const drugs = ref<any[]>([])
const stockDialogVisible = ref(false)
const stockType = ref<'in' | 'out'>('in')
const drugDialogVisible = ref(false)
const isEdit = ref(false)
const drugFormRef = ref()

const stockForm = reactive({
  drugId: '',
  drugName: '',
  currentStock: 0,
  quantity: 1
})

const drugForm = reactive({
  drugId: '',
  drugName: '',
  specification: '',
  unit: '',
  price: 0,
  drugStock: 0,
  manufacturer: '',
  sPrescription: false
})

const drugRules = {
  drugName: [{ required: true, message: '请输入药品名称', trigger: 'blur' }],
  specification: [{ required: true, message: '请输入规格', trigger: 'blur' }],
  unit: [{ required: true, message: '请输入单位', trigger: 'blur' }],
  price: [{ required: true, message: '请输入单价', trigger: 'blur' }],
  drugStock: [{ required: true, message: '请输入库存', trigger: 'blur' }],
  manufacturer: [{ required: true, message: '请输入生产厂家', trigger: 'blur' }]
}

const filteredDrugs = computed(() => {
  if (!searchKeyword.value) return drugs.value
  const keyword = searchKeyword.value.toLowerCase()
  return drugs.value.filter(d => 
    d.drugName?.toLowerCase().includes(keyword)
  )
})

async function loadDrugs() {
  loading.value = true
  try {
    const res = await getDrugStocks()
    drugs.value = res?.data || []
  } catch (error) {
    console.error('加载药品列表失败:', error)
  } finally {
    loading.value = false
  }
}

function openStockDialog(row: any, type: 'in' | 'out') {
  stockForm.drugId = row.drugId
  stockForm.drugName = row.drugName
  stockForm.currentStock = row.drugStock
  stockForm.quantity = 1
  stockType.value = type
  stockDialogVisible.value = true
}

async function confirmStock() {
  submitting.value = true
  try {
    // 计算新库存
    const drug = drugs.value.find(d => d.drugId === stockForm.drugId)
    if (!drug) {
      ElMessage.error('药品不存在')
      return
    }
    
    let newStock = drug.drugStock
    if (stockType.value === 'in') {
      newStock += stockForm.quantity
    } else {
      if (stockForm.quantity > drug.drugStock) {
        ElMessage.error('出库数量不能大于当前库存')
        return
      }
      newStock -= stockForm.quantity
    }
    
    // 调用更新库存接口
    await updateDrugStock({
      ...drug,
      drugStock: newStock
    })
    
    ElMessage.success(stockType.value === 'in' ? '入库成功' : '出库成功')
    stockDialogVisible.value = false
    loadDrugs()
  } catch (error) {
    console.error('操作失败:', error)
  } finally {
    submitting.value = false
  }
}

function openAddDialog() {
  isEdit.value = false
  drugForm.drugId = ''
  drugForm.drugName = ''
  drugForm.specification = ''
  drugForm.unit = ''
  drugForm.price = 0
  drugForm.drugStock = 0
  drugForm.manufacturer = ''
  drugForm.sPrescription = false
  drugDialogVisible.value = true
}

function openEditDialog(row: any) {
  isEdit.value = true
  drugForm.drugId = row.drugId
  drugForm.drugName = row.drugName
  drugForm.specification = row.specification
  drugForm.unit = row.unit
  drugForm.price = row.price
  drugForm.drugStock = row.drugStock
  drugForm.manufacturer = row.manufacturer
  drugForm.sPrescription = row.sPrescription || false
  drugDialogVisible.value = true
}

async function confirmDrug() {
  if (!drugFormRef.value) return
  
  try {
    await drugFormRef.value.validate()
  } catch {
    return
  }

  submitting.value = true
  try {
    await addDrug(drugForm)
    ElMessage.success(isEdit.value ? '编辑成功' : '添加成功')
    drugDialogVisible.value = false
    loadDrugs()
  } catch (error) {
    console.error('操作失败:', error)
  } finally {
    submitting.value = false
  }
}

async function deleteDrug(row: any) {
  await ElMessageBox.confirm('确认删除该药品？', '提示', { type: 'warning' })
  
  try {
    await deleteDrugApi(row.drugId)
    ElMessage.success('删除成功')
    loadDrugs()
  } catch (error) {
    console.error('删除失败:', error)
  }
}

onMounted(() => {
  loadDrugs()
})
</script>

<style scoped>
.drug-storage { max-width: 1400px; }
.page-title { margin-bottom: 20px; font-size: 20px; font-weight: 600; color: var(--text-primary); }
.card-header { display: flex; justify-content: space-between; align-items: center; }
.low-stock { color: #f56c6c; font-weight: 600; }
</style>