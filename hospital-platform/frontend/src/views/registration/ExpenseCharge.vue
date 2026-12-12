<template>
  <div class="expense-charge" v-loading="loading">
    <h2 class="page-title">收费</h2>

    <!-- 待收费列表 -->
    <el-card shadow="hover" class="dashboard-card">
      <template #header>
        <div class="card-header">
          <span>待收费列表</span>
          <el-button type="primary" :icon="Refresh" @click="loadPendingList">刷新</el-button>
        </div>
      </template>

      <el-table :data="pendingList" stripe empty-text="暂无待收费记录">
        <el-table-column prop="patientName" label="患者姓名" width="100" />
        <el-table-column prop="doctorName" label="医生" width="100" />
        <el-table-column prop="deptName" label="科室" width="120" />
        <el-table-column prop="workDate" label="看诊日期" width="120" />
        <el-table-column label="挂号费" width="120">
          <template #default="{ row }">
            <span>¥{{ row.registMoney?.toFixed(2) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="收费状态" width="200">
          <template #default="{ row }">
            <el-tag :type="row.registrationPaid ? 'success' : 'warning'" class="status-tag">
              挂号费: {{ row.registrationPaid ? '已收' : '待收' }}
            </el-tag>
            <el-tag :type="row.examinationPaid ? 'success' : 'warning'" class="status-tag">
              检查费: {{ row.examinationPaid ? '已收' : '待收' }}
            </el-tag>
            <el-tag :type="row.drugPaid ? 'success' : 'warning'" class="status-tag">
              药品费: {{ row.drugPaid ? '已收' : '待收' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="250" fixed="right">
          <template #default="{ row }">
            <el-button 
              v-if="!row.registrationPaid" 
              type="primary" 
              size="small" 
              @click="openPayDialog(row, 'REGISTRATION')"
            >
              收挂号费
            </el-button>
            <el-button 
              v-if="!row.examinationPaid" 
              type="success" 
              size="small" 
              @click="openPayDialog(row, 'EXAMINATION')"
            >
              收检查费
            </el-button>
            <el-button 
              v-if="!row.drugPaid" 
              type="warning" 
              size="small" 
              @click="openPayDialog(row, 'DRUG')"
            >
              收药品费
            </el-button>
            <el-button 
              type="info" 
              size="small" 
              @click="viewDetail(row)"
            >
              明细
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- 收费弹窗 -->
    <el-dialog v-model="payDialogVisible" title="收费" width="500px">
      <el-form :model="payForm" label-width="100px">
        <el-form-item label="患者姓名">
          <el-input :value="payForm.patientName" disabled />
        </el-form-item>
        <el-form-item label="收费类型">
          <el-input :value="payForm.settlementTypeName" disabled />
        </el-form-item>
        <el-form-item label="收费金额" required>
          <el-input-number v-model="payForm.amount" :min="0.01" :precision="2" style="width: 100%" />
        </el-form-item>
        <el-form-item label="支付方式" required>
          <el-select v-model="payForm.settlementMethod" placeholder="请选择支付方式" style="width: 100%">
            <el-option label="现金" value="CASH" />
            <el-option label="银行卡" value="CARD" />
            <el-option label="微信支付" value="WECHAT" />
            <el-option label="支付宝" value="ALIPAY" />
            <el-option label="医保卡" value="MEDICAL" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="payDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="payLoading" @click="handlePay">确认收费</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="paymentDialogVisible" title="收费确认" width="420px" align-center>
      <div class="payment-dialog">
        <img class="payment-image" :src="mockPaymentImage" alt="模拟收费二维码" />
        <div class="payment-info">
          <div class="payment-title">请确认{{ payForm.settlementTypeName }}金额</div>
          <div class="payment-amount">¥{{ paymentAmount }}</div>
        </div>
      </div>
      <template #footer>
        <el-button :disabled="payLoading" @click="paymentDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="payLoading" @click="confirmPay">确认</el-button>
      </template>
    </el-dialog>

    <!-- 费用明细弹窗 -->
    <el-dialog v-model="detailDialogVisible" title="费用明细" width="800px">
      <el-table :data="settlementRecords" stripe empty-text="暂无费用记录">
        <el-table-column prop="settlementTypeName" label="费用类型" width="120" />
        <el-table-column label="金额" width="120">
          <template #default="{ row }">
            <span :class="{ 'refund-amount': row.amount < 0 }">¥{{ row.amount?.toFixed(2) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="settlementMethodName" label="支付方式" width="120" />
        <el-table-column prop="settlementTime" label="结算时间" width="180" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.status === 'PAID' ? 'success' : 'danger'">
              {{ row.status === 'PAID' ? '已收费' : '已退费' }}
            </el-tag>
          </template>
        </el-table-column>
      </el-table>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted, computed } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import { 
  getPendingSettlements, 
  paySettlement, 
  getSettlementRecords 
} from '../../api/appointment'
import { useUserStore } from '../../stores/user'
import type { 
  PendingAppointment, 
  SettlementVO, 
  SettlementType, 
  SettlementMethod 
} from '../../types'
import mockPaymentImage from '../../assets/mock-registration-payment.svg'

const userStore = useUserStore()
const loading = ref(false)
const payLoading = ref(false)

// 待收费列表
const pendingList = ref<PendingAppointment[]>([])

// 收费弹窗相关
const payDialogVisible = ref(false)
const paymentDialogVisible = ref(false)
const payForm = reactive({
  appointmentId: 0,
  patientName: '',
  settlementType: '' as SettlementType,
  settlementTypeName: '',
  amount: 0,
  settlementMethod: '' as SettlementMethod
})

const paymentAmount = computed(() => Number(payForm.amount || 0).toFixed(2))

// 费用明细弹窗相关
const detailDialogVisible = ref(false)
const settlementRecords = ref<SettlementVO[]>([])

// 加载待收费列表
async function loadPendingList() {
  loading.value = true
  try {
    const res = await getPendingSettlements()
    pendingList.value = res?.data || []
  } catch (error) {
    console.error('加载待收费列表失败:', error)
  } finally {
    loading.value = false
  }
}

// 打开收费弹窗
function openPayDialog(row: PendingAppointment, type: SettlementType) {
  payForm.appointmentId = row.appointmentId
  payForm.patientName = row.patientName
  payForm.settlementType = type
  
  // 根据类型设置默认金额和名称
  switch (type) {
    case 'REGISTRATION':
      payForm.settlementTypeName = '挂号费'
      payForm.amount = row.registMoney
      break
    case 'EXAMINATION':
      payForm.settlementTypeName = '检查检验费'
      payForm.amount = 0
      break
    case 'DRUG':
      payForm.settlementTypeName = '药品费'
      payForm.amount = 0
      break
  }
  
  payForm.settlementMethod = '' as SettlementMethod
  payDialogVisible.value = true
}

// 处理收费
async function handlePay() {
  if (!payForm.amount || payForm.amount <= 0) {
    ElMessage.warning('请输入有效的收费金额')
    return
  }
  if (!payForm.settlementMethod) {
    ElMessage.warning('请选择支付方式')
    return
  }

  payDialogVisible.value = false
  paymentDialogVisible.value = true
}

// 确认模拟支付后提交收费
async function confirmPay() {
  payLoading.value = true
  try {
    await paySettlement({
      appointmentId: String(payForm.appointmentId),
      settlementType: payForm.settlementType,
      amount: payForm.amount,
      settlementMethod: payForm.settlementMethod,
      operatorId: userStore.userInfo?.userId
    })
    ElMessage.success('收费成功')
    paymentDialogVisible.value = false
    loadPendingList()
  } catch (error) {
    console.error('收费失败:', error)
  } finally {
    payLoading.value = false
  }
}

// 查看费用明细
async function viewDetail(row: PendingAppointment) {
  try {
    const res = await getSettlementRecords(row.appointmentId.toString())
    settlementRecords.value = res?.data || []
    detailDialogVisible.value = true
  } catch (error) {
    console.error('获取费用明细失败:', error)
  }
}

onMounted(() => {
  loadPendingList()
})
</script>

<style scoped>
.expense-charge { max-width: 1400px; }
.page-title { margin-bottom: 20px; font-size: 20px; font-weight: 600; color: var(--text-primary); }
.card-header { display: flex; justify-content: space-between; align-items: center; }
.status-tag { margin-right: 8px; margin-bottom: 4px; }
.refund-amount { color: #f56c6c; }
.payment-dialog { display: flex; flex-direction: column; align-items: center; gap: 16px; }
.payment-image {
  width: min(260px, 100%);
  aspect-ratio: 1;
  object-fit: contain;
  border: 1px solid #e5e7eb;
  border-radius: 8px;
  background: #f8fafc;
}
.payment-info { width: 100%; text-align: center; }
.payment-title { color: #606266; line-height: 1.5; }
.payment-amount { margin-top: 6px; color: #f56c6c; font-size: 24px; font-weight: 700; }
</style>
