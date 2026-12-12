<template>
  <section class="settings-panel narrow">
    <div class="settings-panel-header">
      <div>
        <h2>影像显示设置</h2>
        <p>设置 CT 阅片默认窗宽窗位、滤波器、结果模式和布局。保存后会同步到当前工作台显示参数。</p>
      </div>
      <el-button type="primary" @click="save">保存设置</el-button>
    </div>

    <el-form label-position="top" class="settings-form">
      <el-form-item label="默认窗宽窗位">
        <el-radio-group v-model="form.windowPreset">
          <el-radio-button label="brain">脑窗 WW 80 / WL 40</el-radio-button>
          <el-radio-button label="bone">骨窗 WW 2000 / WL 500</el-radio-button>
          <el-radio-button label="soft">软组织窗 WW 400 / WL 40</el-radio-button>
          <el-radio-button label="custom">自定义</el-radio-button>
        </el-radio-group>
      </el-form-item>
      <div v-if="form.windowPreset === 'custom'" class="form-grid two">
        <el-form-item label="自定义 WW">
          <el-input-number v-model="form.customWw" :min="1" :max="6000" />
        </el-form-item>
        <el-form-item label="自定义 WL">
          <el-input-number v-model="form.customWl" :min="-2000" :max="2000" />
        </el-form-item>
      </div>

      <div class="form-grid two">
        <el-form-item label="默认滤波器">
          <el-select v-model="form.filterMode">
            <el-option label="高斯" value="gaussian" />
            <el-option label="中值" value="median" />
            <el-option label="不滤波" value="none" />
          </el-select>
        </el-form-item>
        <el-form-item label="默认结果模式">
          <el-select v-model="form.resultMode">
            <el-option label="原图" value="normal" />
            <el-option label="边缘" value="edge" />
            <el-option label="阈值" value="threshold" />
          </el-select>
        </el-form-item>
      </div>

      <el-form-item label="默认影像布局">
        <el-radio-group v-model="form.layoutMode">
          <el-radio-button label="diagnostic">主轴位 + 双 MPR + 大 3D</el-radio-button>
          <el-radio-button label="quad">2×2 四宫格</el-radio-button>
          <el-radio-button label="axial">仅轴位</el-radio-button>
        </el-radio-group>
      </el-form-item>

      <div class="setting-card-list">
        <label class="setting-line">
          <span><strong>默认使用交互 3D</strong><small>打开病例后优先使用交互式三维视图。</small></span>
          <el-switch v-model="form.viewerMode" active-value="trame" inactive-value="plotly" />
        </label>
        <label class="setting-line">
        <span><strong>自动加载 3D</strong><small>打开检查后自动准备三维预览。</small></span>
          <el-switch v-model="form.autoLoad3d" />
        </label>
        <label class="setting-line">
          <span><strong>显示 3D 最大化按钮</strong><small>保留大屏阅片时的三维沉浸入口。</small></span>
          <el-switch v-model="form.show3dMaximize" />
        </label>
        <label class="setting-line">
          <span><strong>切片联动</strong><small>多平面阅片时保持定位同步。</small></span>
          <el-switch v-model="form.linkedSlices" />
        </label>
      </div>
    </el-form>
  </section>
</template>

<script setup>
import { reactive } from 'vue'
import { useSettingsStore } from '../../stores/settings'
import { useWorkstationStore } from '../../stores/workstation'

const settings = useSettingsStore()
const workstation = useWorkstationStore()
const form = reactive({ ...settings.imageDisplaySettings })

function save() {
  settings.saveImageDisplaySettings(form)
  const presets = {
    brain: [80, 40],
    bone: [2000, 500],
    soft: [400, 40],
    custom: [form.customWw, form.customWl]
  }
  const [ww, wl] = presets[form.windowPreset]
  workstation.windowPreset = form.windowPreset
  workstation.ww = ww
  workstation.wl = wl
  workstation.filterMode = form.filterMode
  workstation.resultMode = form.resultMode
  workstation.viewerLayoutMode = form.layoutMode
  workstation.viewerMode = form.viewerMode
}
</script>
