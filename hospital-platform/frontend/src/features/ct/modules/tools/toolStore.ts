import { defineStore } from 'pinia'
import { toolEngine, type ToolId } from './ToolEngine'

interface ToolState {
  activeTool: ToolId | null
}

export const useToolStore = defineStore('toolSystem', {
  state: (): ToolState => ({
    activeTool: null
  }),
  actions: {
    setActiveTool(toolId: ToolId | null) {
      if (this.activeTool === toolId) {
        if (this.activeTool) {
          toolEngine.deactivate(this.activeTool)
        }
        this.activeTool = null
        return
      }

      if (this.activeTool) {
        toolEngine.deactivate(this.activeTool)
      }

      this.activeTool = toolId

      if (toolId) {
        toolEngine.activate(toolId)
      }
    }
  }
})

export type { ToolId }

