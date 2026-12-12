<template>
  <main class="workspace tools-workspace">
    <section class="settings-panel tools-management-panel">
      <div class="settings-panel-header">
        <div>
          <h2>影像工具管理</h2>
          <p>控制哪些工具显示在影像工作台顶部工具栏中。关闭后，该工具不会出现在工具栏或更多菜单里。</p>
        </div>
        <el-button @click="resetTools">恢复默认</el-button>
      </div>

      <el-table :data="tools" empty-text="暂无工具">
        <el-table-column prop="label" label="工具名称" min-width="150" />
        <el-table-column prop="description" label="说明" min-width="360" show-overflow-tooltip />
        <el-table-column label="分组" width="110">
          <template #default="{ row }">{{ groupLabel(row.group) }}</template>
        </el-table-column>
        <el-table-column label="显示" width="100">
          <template #default="{ row }">
            <el-switch :model-value="store.isImageToolEnabled(row.key)" @change="(value) => store.setImageToolEnabled(row.key, value)" />
          </template>
        </el-table-column>
      </el-table>

      <div class="settings-note">
        <strong>显示规则</strong>
        <p>右侧 AI 面板关闭时，已启用工具会尽量直接展开；右侧 AI 面板打开时，低频工具会自动收纳到“更多”。</p>
      </div>
    </section>
  </main>
</template>

<script setup>
import { computed } from 'vue'
import { ElMessage } from 'element-plus'
import { IMAGE_TOOL_DEFINITIONS } from '../modules/tools/imageToolConfig'
import { useWorkstationStore } from '../stores/workstation'

const store = useWorkstationStore()
const tools = computed(() => [...IMAGE_TOOL_DEFINITIONS].sort((a, b) => a.priority - b.priority))

function groupLabel(group) {
  return {
    core: '核心',
    secondary: '次常用',
    utility: '低频'
  }[group] || group
}

function resetTools() {
  store.resetImageToolSettings()
  ElMessage.success('影像工具显示配置已恢复默认')
}
</script>
