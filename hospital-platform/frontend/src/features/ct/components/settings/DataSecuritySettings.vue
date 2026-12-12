<template>
  <section class="settings-panel narrow">
    <div class="settings-panel-header">
      <div>
        <h2>数据与安全</h2>
        <p>管理 AI 辅助分析前的数据保护策略和临时记录清理。</p>
      </div>
      <el-button type="primary" @click="save">保存设置</el-button>
    </div>

    <div class="setting-card-list">
      <label class="setting-line">
        <span>
          <strong>允许 AI 服务使用脱敏后的病例信息</strong>
          <small>开启前请确认符合本地数据使用规范。不会发送本地绝对路径、真实身份信息。</small>
        </span>
        <el-switch v-model="form.allowExternalAiWithDeidentifiedContext" />
      </label>
      <label class="setting-line locked">
        <span>
          <strong>发送前隐藏工作站路径信息</strong>
          <small>此项强制开启，避免包含本机文件路径。</small>
        </span>
        <el-switch v-model="form.anonymizeLocalPathBeforeAiRequest" disabled />
      </label>
      <label class="setting-line">
        <span>
          <strong>保存 AI 对话记录</strong>
          <small>默认不保存长期记录。</small>
        </span>
        <el-switch v-model="form.saveAiChatHistory" />
      </label>
    </div>

    <div class="danger-zone">
      <h3>危险操作</h3>
      <p>这些操作只清理当前浏览器中的临时记录，不会删除影像数据或 AI 服务配置。</p>
      <el-button type="danger" plain @click="settings.clearAiChatCache()">清空本地 AI 对话缓存</el-button>
      <el-button type="danger" plain @click="clearDrafts">清空病历草稿缓存</el-button>
    </div>
  </section>
</template>

<script setup>
import { reactive } from 'vue'
import { ElMessageBox } from 'element-plus'
import { useSettingsStore } from '../../stores/settings'

const settings = useSettingsStore()
const form = reactive({ ...settings.dataSecuritySettings, anonymizeLocalPathBeforeAiRequest: true })

function save() {
  settings.saveDataSecuritySettings(form)
}

async function clearDrafts() {
  await ElMessageBox.confirm('确认清空本地病历草稿缓存？该操作不可撤销。', '清空确认', {
    confirmButtonText: '清空',
    cancelButtonText: '取消',
    type: 'warning',
    confirmButtonClass: 'el-button--danger'
  })
  settings.clearRecordDraftCache()
}
</script>
