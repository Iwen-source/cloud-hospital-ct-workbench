<template>
  <main class="workspace imaging-workspace">
    <section class="study-hero">
      <div>
        <h1>{{ store.selectedCase?.id || '未选择病例' }}</h1>
      </div>
      <div class="hero-tags">
        <el-tag type="success" v-if="store.volumeInfo">
          {{ store.volumeInfo.shape.join(' x ') }} / {{ store.volumeInfo.pixelType }}
        </el-tag>
        <el-tag :type="store.pythonReady ? 'success' : 'warning'">
          {{ store.pythonReady ? '影像服务正常' : '影像服务未连接' }}
        </el-tag>
      </div>
    </section>

    <ImageToolBar />
    <ViewportGrid />
    <BottomInsightPanel />
    <el-alert v-if="store.statusText" class="status-alert" :title="store.statusText" type="success" show-icon />
  </main>
</template>

<script setup>
import { useWorkstationStore } from '../../stores/workstation'
import BottomInsightPanel from '../BottomInsightPanel.vue'
import ImageToolBar from '../ImageToolBar.vue'
import ViewportGrid from '../ViewportGrid.vue'

const store = useWorkstationStore()
</script>
