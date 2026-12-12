<template>
  <section class="bottom-insights">
    <div class="insight-card">
      <div class="card-title">结构化标注</div>
      <div class="insight-card-body">
        <el-table :data="store.selectedCase?.consensus || []" size="small" height="178">
          <el-table-column prop="labelCn" label="征象" min-width="96" />
          <el-table-column prop="positiveVotes" label="阳性数" width="72" />
          <el-table-column label="共识" width="72">
            <template #default="{ row }">
              <el-tag :type="row.positive ? 'danger' : 'info'" size="small">{{ row.positive ? '阳性' : '阴性' }}</el-tag>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </div>
    <div class="insight-card">
      <div class="card-title">预测概率</div>
      <div class="insight-card-body">
        <div ref="chartEl" class="chart"></div>
      </div>
    </div>
    <div class="insight-card">
      <div class="card-title">灰度直方图</div>
      <div class="insight-card-body">
        <img v-if="histogramObjectUrl" class="histogram-img" :src="histogramObjectUrl" alt="HU histogram" />
      </div>
    </div>
    <ToolboxPanel />
  </section>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import * as echarts from 'echarts'
import { fetchObjectUrl, imageUrl, isRequestCanceled } from '../api/client'
import { useWorkstationStore } from '../stores/workstation'
import ToolboxPanel from './ToolboxPanel.vue'

const store = useWorkstationStore()
const chartEl = ref(null)
const histogramObjectUrl = ref('')
let chart = null
let chartResizeObserver = null
let activeHistogramObjectUrl = ''
let histogramAbortController = null
let histogramTimer = null
let histogramRequestId = 0

const histogramUrl = computed(() => {
  if (!store.pythonReady || !store.currentInputPath || !store.volumeInfo?.shape) return ''
  return imageUrl(store.pythonBase, '/api/volume/histogram.png', {
    inputPath: store.currentInputPath,
    plane: 'axial',
    index: store.zIndex,
    filterMode: store.filterMode,
    variance: store.variance
  })
})

async function resolveHistogramUrl(url) {
  const requestId = ++histogramRequestId
  histogramAbortController?.abort('histogram-changed')
  histogramAbortController = new AbortController()
  if (activeHistogramObjectUrl) {
    URL.revokeObjectURL(activeHistogramObjectUrl)
    activeHistogramObjectUrl = ''
  }
  histogramObjectUrl.value = ''
  if (!url) return
  await new Promise((resolve) => {
    if (histogramTimer) window.clearTimeout(histogramTimer)
    histogramTimer = window.setTimeout(resolve, 350)
  })
  if (requestId !== histogramRequestId) return
  try {
    const objectUrl = await fetchObjectUrl(url, 'image/png', {
      signal: histogramAbortController.signal,
      requestKey: `histogram:${url}`,
      requestGroup: 'ct-python-histogram'
    })
    if (requestId !== histogramRequestId) {
      URL.revokeObjectURL(objectUrl)
      return
    }
    activeHistogramObjectUrl = objectUrl
    histogramObjectUrl.value = activeHistogramObjectUrl
  } catch (error) {
    if (isRequestCanceled(error)) return
    console.warn('[ct] histogram fetch failed', { url, status: error?.response?.status, message: error?.message })
  }
}

function renderChart() {
  nextTick(() => {
    if (!chartEl.value || !store.selectedCase) return
    chart = chart || echarts.init(chartEl.value)
    const entries = Object.entries(store.selectedCase.probabilities || {})
    chart.setOption({
      grid: { top: 18, right: 18, bottom: 34, left: 42 },
      tooltip: {},
      xAxis: { type: 'category', data: entries.map(([key]) => key), axisLabel: { rotate: 35, color: '#64748b' } },
      yAxis: { type: 'value', min: 0, max: 1, axisLabel: { color: '#64748b' }, splitLine: { lineStyle: { color: '#e5eaf0' } } },
      series: [{ type: 'bar', data: entries.map(([, value]) => value), itemStyle: { color: '#0ea5a4', borderRadius: [4, 4, 0, 0] } }]
    })
    chart.resize()
  })
}

watch(() => store.selectedCase, renderChart)
watch(() => store.assistantPanelVisible, () => setTimeout(() => chart?.resize(), 260))
watch(histogramUrl, resolveHistogramUrl, { immediate: true })

onMounted(() => {
  renderChart()
  chartResizeObserver = new ResizeObserver(() => chart?.resize())
  if (chartEl.value) chartResizeObserver.observe(chartEl.value)
  window.addEventListener('resize', renderChart)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', renderChart)
  if (histogramTimer) window.clearTimeout(histogramTimer)
  histogramAbortController?.abort('histogram-unmount')
  chartResizeObserver?.disconnect()
  chart?.dispose()
  if (activeHistogramObjectUrl) {
    URL.revokeObjectURL(activeHistogramObjectUrl)
  }
})
</script>
