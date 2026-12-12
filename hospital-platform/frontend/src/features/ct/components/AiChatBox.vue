<template>
  <div class="chat-box imaging-chat">
    <div class="ai-model-row">
      <span>AI 模型</span>
      <el-select :model-value="ai.selectedModel" size="small" filterable @change="ai.setModel">
        <el-option v-for="model in ai.models" :key="model.id" :label="model.name" :value="model.id" />
      </el-select>
      <el-button size="small" text @click="ai.loadModels">刷新</el-button>
    </div>
    <div class="message-list">
      <div v-if="!ai.messages.length" class="ai-empty-state">
        <div class="empty-bot">AI</div>
        <strong>我可以结合当前 CT 页面数据回答问题</strong>
        <p>可读取病例、预测概率、结构化标注、窗宽窗位、切片位置、分割和伪影处理结果。</p>
        <div class="quick-card-grid">
          <button v-for="item in quickPrompts" :key="item" type="button" @click="draft(item)">{{ item }}</button>
        </div>
      </div>
      <div v-for="(message, index) in ai.messages" :key="index" class="message" :class="message.role">
        <p>{{ message.content }}</p>
      </div>
    </div>
    <div class="chat-input sticky-chat-input">
      <div class="quick-prompts">
        <el-button v-for="item in quickPrompts" :key="item" size="small" @click="draft(item)">{{ item }}</el-button>
      </div>
      <el-input v-model="input" type="textarea" :rows="3" placeholder="输入针对当前病例的问题" />
      <el-button type="primary" :loading="ai.loading" @click="send">发送</el-button>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useAiAssistantStore } from '../stores/aiAssistant'
import { useWorkstationStore } from '../stores/workstation'

const store = useWorkstationStore()
const ai = useAiAssistantStore()
const input = ref('')
const quickPrompts = ['异常风险', '判断依据', '重点切片', '伪影影响', '病历所见', '复查建议']

function draft(text) {
  const promptMap = {
    异常风险: '这个病例有哪些异常风险？',
    判断依据: '哪些依据支持这个判断？',
    重点切片: '哪些切片需要重点复核？',
    伪影影响: '是否可能受伪影影响？',
    病历所见: '帮我总结给病历使用的影像所见',
    复查建议: '帮我生成复查建议'
  }
  input.value = promptMap[text] || text
}

async function send() {
  const text = input.value
  input.value = ''
  await ai.sendMessage(store.buildAiPageContext(), text)
}
</script>
