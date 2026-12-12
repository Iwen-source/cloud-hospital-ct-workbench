<template>
  <div class="ai-assistant">
    <h2 class="page-title">AI辅助诊断</h2>

    <el-row :gutter="20">
      <el-col :span="12">
        <el-card shadow="hover" class="dashboard-card">
          <template #header>
            <span><el-icon><MagicStick /></el-icon> AI诊断建议</span>
          </template>
          <el-form :model="diagnosisForm" label-width="100px">
            <el-form-item label="症状描述">
              <el-input
                v-model="diagnosisForm.symptoms"
                type="textarea"
                :rows="4"
                placeholder="请详细描述患者症状..."
              />
            </el-form-item>
            <el-form-item label="检查结果">
              <el-input
                v-model="diagnosisForm.examResults"
                type="textarea"
                :rows="3"
                placeholder="输入相关检查结果..."
              />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="aiLoading" @click="getAISuggest">
                <el-icon><MagicStick /></el-icon> 获取AI建议
              </el-button>
              <el-button @click="clearForm">清空</el-button>
            </el-form-item>
          </el-form>
        </el-card>
      </el-col>

      <el-col :span="12">
        <el-card shadow="hover" class="dashboard-card" style="min-height: 400px">
          <template #header>
            <span>AI建议结果</span>
          </template>
          <div v-if="!aiSuggestion.length && !aiLoading" class="empty-hint">
            <el-empty description="输入症状和检查结果获取AI诊断建议" />
          </div>
          <div v-if="aiLoading" style="text-align: center; padding: 40px">
            <el-icon class="is-loading" :size="32"><Loading /></el-icon>
            <p style="margin-top: 16px; color: #909399">AI正在分析...</p>
          </div>
          <div v-for="(item, idx) in aiSuggestion" :key="idx" class="suggestion-item">
            <div class="suggestion-icon">
              <el-avatar :size="28" :style="{ background: ['#023e8a','#0077b6','#0096c7','#00b4d8'][idx % 4] }">
                {{ idx + 1 }}
              </el-avatar>
            </div>
            <div class="suggestion-text">{{ item }}</div>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <!-- AI对话 -->
    <el-card shadow="hover" class="dashboard-card" style="margin-top: 20px">
      <template #header>
        <span>AI医学问答</span>
      </template>
      <div class="ai-chat-box" ref="chatRef">
        <div v-for="(msg, idx) in chatMessages" :key="idx" :class="['chat-msg', msg.role.toLowerCase()]">
          <div class="chat-msg-label">
            <el-tag size="small" :type="msg.role === 'USER' ? '' : 'primary'" round>
              {{ msg.role === 'USER' ? '我' : 'AI' }}
            </el-tag>
          </div>
          <div class="chat-msg-content">{{ msg.content }}</div>
        </div>
        <div v-if="chatLoading" class="chat-msg assistant">
          <div class="chat-msg-label"><el-tag size="small" type="primary" round>AI</el-tag></div>
          <div class="chat-msg-content"><el-icon class="is-loading"><Loading /></el-icon> 正在回答...</div>
        </div>
      </div>
      <div class="chat-input-row">
        <el-input v-model="chatInput" placeholder="输入医学问题..." @keyup.enter="sendChat" />
        <el-button type="primary" :disabled="!chatInput.trim() || chatLoading" @click="sendChat">发送</el-button>
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted, nextTick } from 'vue'
import { ElMessage } from 'element-plus'
import { getAIDiagnosisSuggest, sendAIChat } from '../../api/clinical'

const aiLoading = ref(false)
const chatLoading = ref(false)
const aiSuggestion = ref<string[]>([])
const chatInput = ref('')
const chatRef = ref<HTMLElement | null>(null)

const diagnosisForm = reactive({
  symptoms: '',
  examResults: ''
})

interface ChatMsg {
  role: string
  content: string
}
const chatMessages = ref<ChatMsg[]>([])

async function getAISuggest() {
  if (!diagnosisForm.symptoms.trim()) {
    ElMessage.warning('请输入症状描述')
    return
  }
  aiLoading.value = true
  try {
    const res = await getAIDiagnosisSuggest({
      symptoms: diagnosisForm.symptoms,
      examResults: diagnosisForm.examResults
    })
    aiSuggestion.value = res.data?.suggestions || []
  } catch (err) {
    ElMessage.error('AI服务暂时不可用')
    console.error(err)
  } finally {
    aiLoading.value = false
  }
}

function clearForm() {
  diagnosisForm.symptoms = ''
  diagnosisForm.examResults = ''
  aiSuggestion.value = []
}

async function sendChat() {
  const text = chatInput.value.trim()
  if (!text || chatLoading.value) return

  chatMessages.value.push({ role: 'USER', content: text })
  chatInput.value = ''
  chatLoading.value = true

  try {
    const res = await sendAIChat({ question: text, sessionId: 0, stream: false })
    if (res.data) {
      chatMessages.value.push({ role: 'ASSISTANT', content: res.data.answer })
    }
    await scrollToBottom()
  } catch (err) {
    ElMessage.error('AI服务暂时不可用')
    chatMessages.value.push({ role: 'ASSISTANT', content: '抱歉，AI服务暂时不可用，请稍后再试。' })
    console.error(err)
  } finally {
    chatLoading.value = false
  }
}

async function scrollToBottom() {
  await nextTick()
  if (chatRef.value) {
    chatRef.value.scrollTop = chatRef.value.scrollHeight
  }
}
</script>

<style scoped>
.ai-assistant {
  max-width: 1200px;
}
.empty-hint {
  padding: 60px 0;
}
.suggestion-item {
  display: flex;
  gap: 12px;
  padding: 12px 0;
  border-bottom: 1px solid #ade8f4;
}
.suggestion-item:last-child {
  border-bottom: none;
}
.suggestion-icon {
  flex-shrink: 0;
}
.suggestion-text {
  font-size: 14px;
  line-height: 1.8;
  color: #303133;
}
.ai-chat-box {
  max-height: 300px;
  overflow-y: auto;
  padding: 12px;
  background: #f0f8fb;
  border-radius: 6px;
  margin-bottom: 12px;
}
.chat-msg {
  margin-bottom: 12px;
}
.chat-msg-label {
  margin-bottom: 4px;
}
.chat-msg-content {
  font-size: 14px;
  line-height: 1.6;
  color: #303133;
  padding: 8px 12px;
  background: #fff;
  border-radius: 6px;
  border: 1px solid #ebeef5;
}
.chat-msg.user .chat-msg-content {
  background: #caf0f8;
  border-color: #ade8f4;
}
.chat-input-row {
  display: flex;
  gap: 12px;
}
</style>
