<template>
  <div class="template-buttons">
    <el-button
      v-for="template in templates"
      :key="template.id || template.templateName"
      size="small"
      @click="$emit('insert', template)"
    >
      {{ template.templateName }}
    </el-button>
  </div>
</template>

<script setup>
defineProps({
  templates: { type: Array, default: () => [] }
})

defineEmits(['insert'])
</script>
