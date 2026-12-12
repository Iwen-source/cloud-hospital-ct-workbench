export type ToolId =
  | 'windowLevel'
  | 'panZoom'
  | 'measureDistance'
  | 'measureArea'
  | 'huSampler'
  | 'annotation'
  | 'aiOverlay'
  | 'compare'
  | 'mpr'
  | 'lesion'

export interface ToolContext {
  viewportId?: string
  plane?: string
  index?: number
  canvas?: HTMLCanvasElement | null
  image?: HTMLImageElement | null
  [key: string]: unknown
}

export interface ClinicalTool {
  id: ToolId
  label: string
  activate?: (ctx?: ToolContext) => void
  deactivate?: (ctx?: ToolContext) => void
  onPointerDown?: (event: PointerEvent, ctx?: ToolContext) => void
  onPointerMove?: (event: PointerEvent, ctx?: ToolContext) => void
  onPointerUp?: (event: PointerEvent, ctx?: ToolContext) => void
}

const createDefaultTool = (id: ToolId, label: string): ClinicalTool => ({
  id,
  label,
  activate: () => console.debug(`[ToolEngine] activate ${id}`),
  deactivate: () => console.debug(`[ToolEngine] deactivate ${id}`),
  onPointerDown: (event, ctx) => console.debug(`[ToolEngine] ${id} pointerdown`, pointerPayload(event, ctx)),
  onPointerMove: () => {},
  onPointerUp: (event, ctx) => console.debug(`[ToolEngine] ${id} pointerup`, pointerPayload(event, ctx))
})

function pointerPayload(event: PointerEvent, ctx?: ToolContext) {
  const rect = (event.currentTarget as HTMLElement | null)?.getBoundingClientRect()
  return {
    x: rect ? Math.round(event.clientX - rect.left) : event.clientX,
    y: rect ? Math.round(event.clientY - rect.top) : event.clientY,
    viewportId: ctx?.viewportId,
    plane: ctx?.plane,
    index: ctx?.index
  }
}

class ToolEngine {
  private registry = new Map<ToolId, ClinicalTool>()

  constructor() {
    this.register(createDefaultTool('windowLevel', '窗宽窗位'))
    this.register(createDefaultTool('panZoom', '缩放/平移'))
    this.register(createDefaultTool('measureDistance', '距离测量'))
    this.register(createDefaultTool('measureArea', '面积测量'))
    this.register(createDefaultTool('huSampler', 'HU采样'))
    this.register(createDefaultTool('annotation', '标注'))
    this.register(createDefaultTool('aiOverlay', 'AI叠加'))
    this.register(createDefaultTool('compare', '历史对比'))
    this.register(createDefaultTool('mpr', 'MPR/3D'))
    this.register(createDefaultTool('lesion', '病灶管理'))
  }

  register(tool: ClinicalTool) {
    this.registry.set(tool.id, tool)
  }

  getTool(id: ToolId | null) {
    return id ? this.registry.get(id) || null : null
  }

  activate(id: ToolId, ctx?: ToolContext) {
    this.getTool(id)?.activate?.(ctx)
  }

  deactivate(id: ToolId, ctx?: ToolContext) {
    this.getTool(id)?.deactivate?.(ctx)
  }

  onPointerDown(id: ToolId | null, event: PointerEvent, ctx?: ToolContext) {
    this.getTool(id)?.onPointerDown?.(event, ctx)
  }

  onPointerMove(id: ToolId | null, event: PointerEvent, ctx?: ToolContext) {
    this.getTool(id)?.onPointerMove?.(event, ctx)
  }

  onPointerUp(id: ToolId | null, event: PointerEvent, ctx?: ToolContext) {
    this.getTool(id)?.onPointerUp?.(event, ctx)
  }
}

export const toolEngine = new ToolEngine()

