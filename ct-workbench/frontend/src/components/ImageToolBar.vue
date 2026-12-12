<template>
  <section class="image-toolbar" :class="{ collapsed: store.toolbarCollapsed }">
    <div class="image-toolbar-header">
      <div>
        <strong>影像工具栏</strong>
        <span v-if="!store.toolbarCollapsed">{{ toolStatusText }}</span>
      </div>
      <el-button size="small" text :icon="store.toolbarCollapsed ? Expand : Fold" @click="store.toggleToolbarCollapsed">
        {{ store.toolbarCollapsed ? '展开' : '收起' }}
      </el-button>
    </div>

    <div v-if="!store.toolbarCollapsed" class="image-toolbar-body">
      <button
        v-for="item in lumbarToolbarItems"
        :key="item.preset"
        class="toolbar-tool"
        :class="{ active: store.windowPreset === item.preset }"
        @click="applyPreset(item.preset, item.label)"
      >
        <el-icon><Grid /></el-icon>
        <span>{{ item.label }}</span>
      </button>

      <template v-if="store.isSpineStudy">
        <button class="toolbar-tool" :class="{ active: store.autoCropEnabled }" @click="setSpineFocus('spine')">
          <el-icon><Aim /></el-icon>
          <span>脊柱自动定位</span>
        </button>
        <button class="toolbar-tool" :class="{ active: store.spineFocusMode === 'full' }" @click="setSpineFocus('full')">
          <el-icon><FullScreen /></el-icon>
          <span>完整视野</span>
        </button>
        <button class="toolbar-tool" :class="{ active: store.showSegmentationOverlay }" :disabled="!store.hasSpineOverlay" @click="toggleSpineOverlay">
          <el-icon><Grid /></el-icon>
          <span>椎体分割叠加</span>
        </button>
        <button class="toolbar-tool" :disabled="!store.vertebraCenters.length" @click="store.focusNextVertebra(-1)">
          <el-icon><Rank /></el-icon>
          <span>上一椎体</span>
        </button>
        <button class="toolbar-tool" :disabled="!store.vertebraCenters.length" @click="store.focusNextVertebra(1)">
          <el-icon><Rank /></el-icon>
          <span>下一椎体</span>
        </button>
        <button class="toolbar-tool" :class="{ active: store.spineFocusMode === 'vertebra' }" :disabled="!store.currentVertebra" @click="store.focusCurrentVertebra">
          <el-icon><Pointer /></el-icon>
          <span>{{ store.currentVertebra?.name || '单椎体聚焦' }}</span>
        </button>
        <button class="toolbar-tool utility-tool" @click="resetSpineView">
          <el-icon><Fold /></el-icon>
          <span>重置腰椎</span>
        </button>
      </template>

      <template v-for="item in directToolbarItems" :key="item.key">
        <el-popover v-if="item.key === 'layout'" placement="bottom-start" trigger="click" width="260">
          <template #reference>
            <button class="toolbar-tool" :class="{ active: layoutActive }">
              <el-icon><Grid /></el-icon>
              <span>布局</span>
            </button>
          </template>
          <div class="layout-menu">
            <button
              v-for="layout in layoutOptions"
              :key="layout.value"
              :class="{ active: store.viewerLayoutMode === layout.value }"
              @click="selectLayout(layout)"
            >
              <strong>{{ layout.label }}</strong>
              <span>{{ layout.description }}</span>
            </button>
          </div>
        </el-popover>

        <button
          v-else
          class="toolbar-tool"
          :class="{ active: isToolbarItemActive(item), 'utility-tool': item.group === 'utility' }"
          @click="runToolItem(item)"
        >
          <el-icon><component :is="iconFor(item.key)" /></el-icon>
          <span>{{ displayLabel(item) }}</span>
        </button>
      </template>

      <el-dropdown v-if="moreItems.length" trigger="click" @command="handleMoreCommand">
        <button class="toolbar-tool">
          <el-icon><MoreFilled /></el-icon>
          <span>更多</span>
        </button>
        <template #dropdown>
          <el-dropdown-menu>
            <el-dropdown-item v-for="item in moreItems" :key="item.key" :command="item.key">
              {{ displayLabel(item) }}
            </el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>
    </div>
  </section>
</template>

<script setup>
import { computed } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  Aim,
  Brush,
  Connection,
  Delete,
  Document,
  EditPen,
  Expand,
  Fold,
  FullScreen,
  Grid,
  InfoFilled,
  Link,
  MoreFilled,
  Pointer,
  QuestionFilled,
  Rank
} from '@element-plus/icons-vue'
import { IMAGE_TOOL_DEFINITIONS } from '../modules/tools/imageToolConfig'
import { useWorkstationStore } from '../stores/workstation'

const store = useWorkstationStore()

const allLumbarToolbarItems = [
  { preset: 'lumbarBone', label: '腰椎骨窗' },
  { preset: 'strongBone', label: '强骨窗' },
  { preset: 'lumbarSoft', label: '腰椎软窗' },
  { preset: 'disc', label: '椎间盘窗' }
]
const lumbarToolbarItems = computed(() => (store.isSpineStudy ? allLumbarToolbarItems : []))

const layoutOptions = [
  { value: 'diagnostic', label: '2x2 默认布局', description: '轴位、冠状位、矢状位、联动控制与 3D Volume' },
  { value: 'singleView', label: '主图布局', description: '仅显示最后操作的轴位视图，适合测量和细看' },
  { value: 'masterDetail', label: '矢状位主图 + 辅图', description: '脊柱模式下 Sagittal 为主图，轴位和冠状位作为辅图' },
  { value: 'triView', label: '三视图布局', description: '显示 Axial / Coronal / Sagittal，隐藏 3D 预览' },
  { value: 'quadView', label: '四宫格布局', description: 'Axial / Coronal / Sagittal / 3D 四宫格显示' }
]

const aiPanelOpenDirectKeys = ['layout', 'measure', 'annotation', 'angle', 'cobb', 'roi', 'text', 'brush', 'arrow', 'eraser', 'sync', 'link']
const toolMessages = {
  measure: '测量模式：在影像上点击两点生成距离线',
  annotation: '标注模式：点击影像添加标注点',
  angle: '角度模式：依次点击三点，中间点作为顶点',
  cobb: 'Cobb 角测量：请依次点击四个点，前两点确定第一条参考线，后两点确定第二条参考线',
  roi: 'ROI 模式：拖拽矩形区域，当前先统计面积，HU 统计待接入',
  text: '文本模式：点击影像添加文字备注',
  brush: '画笔模式：按住鼠标自由绘制路径',
  arrow: '箭头模式：点击起点和终点绘制箭头',
  eraser: '橡皮模式：点击最近的标注将其删除，双击清除当前视图'
}
const iconMap = {
  layout: Grid,
  measure: Aim,
  annotation: EditPen,
  angle: Rank,
  cobb: Rank,
  roi: FullScreen,
  text: Document,
  brush: Brush,
  arrow: Pointer,
  eraser: Delete,
  sync: Connection,
  link: Link,
  resetView: Fold,
  clearViewport: Delete,
  clearCase: Delete,
  screenshot: Document,
  imageInfo: InfoFilled,
  aiOverlay: Aim,
  shortcuts: QuestionFilled
}

const layoutActive = computed(() => store.viewerLayoutMode !== 'diagnostic')
const enabledItems = computed(() => IMAGE_TOOL_DEFINITIONS
  .filter((item) => store.isImageToolEnabled(item.key))
  .sort((a, b) => a.priority - b.priority))
const directToolbarItems = computed(() => {
  if (!store.assistantPanelVisible) return enabledItems.value
  return enabledItems.value.filter((item) => aiPanelOpenDirectKeys.includes(item.key))
})
const moreItems = computed(() => {
  if (!store.assistantPanelVisible) return []
  const directKeys = new Set(directToolbarItems.value.map((item) => item.key))
  return enabledItems.value.filter((item) => !directKeys.has(item.key))
})
const toolStatusText = computed(() => {
  const tool = IMAGE_TOOL_DEFINITIONS.find((item) => item.key === store.activeImageTool)
  if (tool) return `当前工具：${tool.label}`
  return `${store.syncEnabled ? '同步开启' : '同步关闭'} / ${store.linkEnabled ? '联动开启' : '联动关闭'}`
})

function selectLayout(layout) {
  store.setViewerLayoutMode(layout.value)
  ElMessage.success(`已切换为${layout.label}`)
}

function applyPreset(preset, label) {
  store.applyWindowPreset(preset)
  ElMessage.success(`${label}已应用：WW ${store.ww} / WL ${store.wl}`)
}

function setSpineFocus(mode) {
  store.setSpineFocusMode(mode)
  ElMessage.success(mode === 'full' ? '已恢复完整视野' : '已定位到脊柱区域')
}

function toggleSpineOverlay() {
  store.toggleSegmentationOverlay()
  ElMessage.success(store.showSegmentationOverlay ? '椎体分割叠加已显示' : '椎体分割叠加已隐藏')
}

function resetSpineView() {
  store.resetSpineView()
  ElMessage.success('腰椎显示已重置')
}

function iconFor(key) {
  return iconMap[key] || Document
}

function displayLabel(item) {
  if (item.key === 'imageInfo') return store.showImageInfo ? '隐藏图像信息' : '显示图像信息'
  if (item.key === 'aiOverlay') return store.showAiOverlay ? '隐藏 AI 标注' : '显示 AI 标注'
  return item.label
}

function isToolbarItemActive(item) {
  if (item.kind === 'tool') return store.activeImageTool === item.key
  if (item.key === 'sync') return store.syncEnabled
  if (item.key === 'link') return store.linkEnabled
  return false
}

function activateTool(item) {
  store.setActiveImageTool(item.key)
  ElMessage.info(store.activeImageTool === item.key ? toolMessages[item.key] : '已退出当前影像工具')
}

function toggleSync() {
  store.toggleSyncEnabled()
  ElMessage.success(store.syncEnabled ? '同步已开启：窗宽窗位和视图状态将尽量保持一致' : '同步已关闭：各视图可独立观察')
}

function toggleLink() {
  store.toggleLinkEnabled()
  ElMessage.success(store.linkEnabled ? '三视图联动已开启' : '三视图联动已关闭，联动滑条已隐藏')
}

function runToolItem(item) {
  if (item.kind === 'tool') {
    activateTool(item)
  } else if (item.key === 'sync') {
    toggleSync()
  } else if (item.key === 'link') {
    toggleLink()
  } else if (item.key === 'resetView') {
    store.resetImageView()
    ElMessage.success('视图已重置')
  } else if (item.key === 'clearViewport') {
    store.clearCurrentViewportAnnotations()
    ElMessage.success('已清除当前视图标注')
  } else if (item.key === 'clearCase') {
    store.clearCurrentAnnotations()
    ElMessage.success('已清除当前病例全部标注')
  } else if (item.key === 'screenshot') {
    ElMessage.info('截图导出待接入')
  } else if (item.key === 'imageInfo') {
    store.toggleImageInfo()
    ElMessage.success(store.showImageInfo ? '已显示图像信息' : '已隐藏图像信息')
  } else if (item.key === 'aiOverlay') {
    store.toggleAiOverlay()
    ElMessage.success(store.showAiOverlay ? '已显示 AI 标注' : '已隐藏 AI 标注')
  } else if (item.key === 'shortcuts') {
    ElMessageBox.alert('测量：点击两点；角度：点击三点；Cobb：点击四点生成两条参考线夹角；ROI：拖拽矩形；画笔：按住拖动；橡皮：点击最近标注删除；Esc：退出沉浸式 3D。', '快捷键说明')
  }
}

function handleMoreCommand(command) {
  const item = enabledItems.value.find((tool) => tool.key === command)
  if (item) runToolItem(item)
}
</script>
