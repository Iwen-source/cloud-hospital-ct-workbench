import axios from 'axios'

type GuardedConfig = {
  requestGroup?: string
  dedupeKey?: string
  __requestKey?: string
  __requestGroup?: string
  signal?: AbortSignal
}

type GuardOptions = {
  group: string
}

const groupControllers = new Map<string, Map<string, AbortController>>()

function stableStringify(value: unknown): string {
  if (value === null || value === undefined) return ''
  if (typeof value !== 'object') return String(value)
  if (Array.isArray(value)) {
    return `[${value.map((item) => stableStringify(item)).join(',')}]`
  }
  const entries = Object.entries(value as Record<string, unknown>)
    .filter(([, item]) => item !== undefined)
    .sort(([a], [b]) => a.localeCompare(b))
  return `{${entries.map(([key, item]) => `${key}:${stableStringify(item)}`).join(',')}}`
}

export function isRequestCanceled(error: any) {
  return axios.isCancel(error) || error?.code === 'ERR_CANCELED' || error?.name === 'CanceledError'
}

function ensureGroup(group: string) {
  if (!groupControllers.has(group)) {
    groupControllers.set(group, new Map())
  }
  return groupControllers.get(group)!
}

function cleanupRequest(config?: GuardedConfig) {
  const group = config?.__requestGroup
  const key = config?.__requestKey
  if (!group || !key) return
  const controllers = groupControllers.get(group)
  if (!controllers) return
  controllers.delete(key)
  if (!controllers.size) {
    groupControllers.delete(group)
  }
}

function buildRequestKey(config: any) {
  if (config?.dedupeKey) return String(config.dedupeKey)
  const method = String(config?.method || 'get').toUpperCase()
  const url = `${config?.baseURL || ''}${config?.url || ''}`
  const params = stableStringify(config?.params)
  const data = typeof config?.data === 'string' ? config.data : stableStringify(config?.data)
  return `${method}:${url}?${params}::${data}`
}

export function attachRequestGuards(instance: any, options: GuardOptions) {
  instance.interceptors.request.use((config: GuardedConfig) => {
    const requestGroup = config.requestGroup || options.group
    const requestKey = buildRequestKey(config)
    const controllers = ensureGroup(requestGroup)

    const previous = controllers.get(requestKey)
    if (previous) {
      previous.abort('superseded')
      controllers.delete(requestKey)
    }

    const controller = new AbortController()
    if (config.signal) {
      const externalSignal = config.signal
      if (externalSignal.aborted) {
        controller.abort((externalSignal as any).reason)
      } else {
        externalSignal.addEventListener('abort', () => controller.abort((externalSignal as any).reason), { once: true })
      }
    }

    config.signal = controller.signal
    config.__requestGroup = requestGroup
    config.__requestKey = requestKey
    controllers.set(requestKey, controller)
    return config
  })

  instance.interceptors.response.use(
    (response: any) => {
      cleanupRequest(response?.config)
      return response
    },
    (error: any) => {
      cleanupRequest(error?.config)
      return Promise.reject(error)
    }
  )

  return instance
}

export function cancelRequestGroup(group: string) {
  const controllers = groupControllers.get(group)
  if (!controllers) return
  controllers.forEach((controller) => controller.abort('group-cancelled'))
  groupControllers.delete(group)
}
