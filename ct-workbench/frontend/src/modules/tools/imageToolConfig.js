export const IMAGE_TOOL_DEFINITIONS = [
  { key: 'layout', label: '布局', description: '切换影像显示布局。', kind: 'layout', group: 'core', priority: 10 },
  { key: 'measure', label: '测量', description: '在影像上测量两点距离。', kind: 'tool', group: 'core', priority: 20 },
  { key: 'annotation', label: '标注', description: '添加图像标注点和编号。', kind: 'tool', group: 'core', priority: 30 },
  { key: 'angle', label: '角度', description: '三点测量两条线之间夹角。', kind: 'tool', group: 'secondary', priority: 40 },
  { key: 'cobb', label: 'Cobb', description: '通过两条参考线测量 Cobb 角。', kind: 'tool', group: 'secondary', priority: 50 },
  { key: 'roi', label: 'ROI', description: '绘制感兴趣区域并显示面积。', kind: 'tool', group: 'core', priority: 60 },
  { key: 'text', label: '文本', description: '在影像上添加文字备注。', kind: 'tool', group: 'secondary', priority: 70 },
  { key: 'brush', label: '画笔', description: '在影像上自由圈画重点区域。', kind: 'tool', group: 'core', priority: 80 },
  { key: 'arrow', label: '箭头', description: '添加箭头标记指向可疑区域。', kind: 'tool', group: 'core', priority: 90 },
  { key: 'eraser', label: '橡皮', description: '删除当前视图中的测量和标注。', kind: 'tool', group: 'core', priority: 100 },
  { key: 'sync', label: '同步', description: '同步或独立三视图窗宽窗位。', kind: 'toggle', group: 'core', priority: 110 },
  { key: 'link', label: '联动', description: '开启或关闭三轴位切片联动滑条。', kind: 'toggle', group: 'core', priority: 120 },
  { key: 'resetView', label: '重置视图', description: '重置窗宽窗位、切片和 3D 视图。', kind: 'action', group: 'utility', priority: 210 },
  { key: 'clearViewport', label: '清除当前视图标注', description: '只清除最后操作视图上的标注。', kind: 'action', group: 'utility', priority: 220 },
  { key: 'clearCase', label: '清除当前病例全部标注', description: '清除当前病例当前序列的全部标注。', kind: 'action', group: 'utility', priority: 230 },
  { key: 'screenshot', label: '导出截图', description: '导出当前影像截图。', kind: 'action', group: 'utility', priority: 240 },
  { key: 'imageInfo', label: '图像信息', description: '显示或隐藏图像窗宽窗位与 spacing 信息。', kind: 'action', group: 'utility', priority: 250 },
  { key: 'aiOverlay', label: 'AI 标注', description: '显示或隐藏 AI 叠加标注。', kind: 'action', group: 'utility', priority: 260 },
  { key: 'shortcuts', label: '快捷键说明', description: '查看影像工具操作说明。', kind: 'action', group: 'utility', priority: 270 }
]

export const DEFAULT_ENABLED_IMAGE_TOOLS = Object.fromEntries(IMAGE_TOOL_DEFINITIONS.map((tool) => [tool.key, true]))
