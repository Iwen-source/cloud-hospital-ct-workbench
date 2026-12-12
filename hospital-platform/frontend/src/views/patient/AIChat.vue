<template>
  <div class="ai-chat-page">
    <h2 class="page-title">AI导诊</h2>
    <TriageAssistantPanel />
  </div>
</template>

<script setup lang="ts">
import TriageAssistantPanel from './TriageAssistantPanel.vue'
</script>

<style scoped>
.ai-chat-page {
  max-width: 960px;
}

.ai-chat-page :deep(.triage-panel) {
  min-height: calc(100vh - 220px);
}
</style>
