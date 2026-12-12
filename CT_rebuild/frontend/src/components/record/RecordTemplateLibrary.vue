<template>
  <div class="record-template-library">
    <button
      v-for="template in templates"
      :key="template.id || template.templateName"
      type="button"
      @click="$emit('insert', template)"
    >
      <strong>{{ template.templateName }}</strong>
      <span>{{ template.content }}</span>
    </button>
  </div>
</template>

<script setup>
defineProps({
  templates: { type: Array, default: () => [] }
})

defineEmits(['insert'])
</script>
