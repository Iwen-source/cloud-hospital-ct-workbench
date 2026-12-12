import axios from 'axios'
import { attachRequestGuards, isRequestCanceled } from '../../../api/requestControl'

const gatewayBaseUrl = (import.meta.env.VITE_GATEWAY_BASE_URL || 'http://localhost:8080').replace(/\/$/, '')
const ctServiceBaseUrl = import.meta.env.VITE_CT_SERVICE_BASE_URL || `${gatewayBaseUrl}/api/v1/ct-service/api`
const pythonBaseUrl = import.meta.env.VITE_CT_PYTHON_BASE_URL || `${gatewayBaseUrl}/api/v1/ct-python`
const directPythonBaseUrl = import.meta.env.VITE_CT_PYTHON_DIRECT_BASE_URL || 'http://127.0.0.1:8018'
let currentPythonPublicBase = normalizePythonPublicBase(pythonBaseUrl)

export const backend = axios.create({
  baseURL: ctServiceBaseUrl.replace(/\/$/, ''),
  timeout: 20000
})

export const python = axios.create({
  baseURL: `${currentPythonPublicBase}/api`,
  timeout: 120000
})

const blobClient = axios.create({
  timeout: 30000
})

const inFlightObjectUrlRequests = new Map()

function sleep(ms, signal) {
  if (signal?.aborted) {
    return Promise.reject(new DOMException('Request aborted', 'AbortError'))
  }
  return new Promise((resolve, reject) => {
    const timer = window.setTimeout(resolve, ms)
    signal?.addEventListener('abort', () => {
      window.clearTimeout(timer)
      reject(new DOMException('Request aborted', 'AbortError'))
    }, { once: true })
  })
}

attachRequestGuards(backend, { group: 'ct-backend' })
attachRequestGuards(python, { group: 'ct-python' })
attachRequestGuards(blobClient, { group: 'ct-blob' })

backend.interceptors.request.use((config) => {
  const token = localStorage.getItem('token')
  if (token) {
    config.headers.Authorization = normalizeBearer(token)
  }
  return config
})

python.interceptors.request.use((config) => {
  const token = localStorage.getItem('token')
  if (token) {
    config.headers.Authorization = normalizeBearer(token)
  }
  return config
})

function normalizeBearer(token) {
  return String(token).startsWith('Bearer ') ? token : `Bearer ${token}`
}

export function normalizePythonPublicBase(url) {
  const raw = String(url || '').trim()
  const withHost = raw.startsWith('/') ? `${gatewayBaseUrl}${raw}` : raw
  return (withHost || pythonBaseUrl).replace(/\/+$/, '').replace(/\/api$/, '')
}

export function setPythonBase(url) {
  currentPythonPublicBase = normalizePythonPublicBase(url)
  python.defaults.baseURL = `${currentPythonPublicBase}/api`
  return currentPythonPublicBase
}

export function getPythonPublicBase() {
  return currentPythonPublicBase
}

export function pythonBaseCandidates(configuredUrl) {
  const candidates = [
    configuredUrl,
    pythonBaseUrl,
    directPythonBaseUrl,
    'http://localhost:8018'
  ]
    .filter(Boolean)
    .map(normalizePythonPublicBase)
  return [...new Set(candidates)]
}

export function imageUrl(baseUrl, path, params) {
  const query = new URLSearchParams()
  Object.entries(params).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== '') {
      query.set(key, value)
    }
  })
  return `${baseUrl.replace(/\/$/, '')}${path}?${query.toString()}`
}

export async function fetchObjectUrl(url, mimeType = '', options = {}) {
  const requestKey = options.requestKey || `${mimeType || 'blob'}|${url}`
  const existing = inFlightObjectUrlRequests.get(requestKey)
  if (existing) return existing

  const promise = fetchObjectUrlWithRetry(url, mimeType, options, requestKey)
    .finally(() => {
      if (inFlightObjectUrlRequests.get(requestKey) === promise) {
        inFlightObjectUrlRequests.delete(requestKey)
      }
    })
  inFlightObjectUrlRequests.set(requestKey, promise)
  return promise
}

async function fetchObjectUrlWithRetry(url, mimeType = '', options = {}, requestKey = url) {
  const token = localStorage.getItem('token')
  const maxRetries = Number.isFinite(Number(options.retries)) ? Number(options.retries) : 3
  for (let attempt = 0; attempt <= maxRetries; attempt += 1) {
    try {
      const response = await blobClient.get(url, {
        responseType: 'blob',
        headers: token ? { Authorization: normalizeBearer(token) } : {},
        signal: options.signal,
        timeout: options.timeout || 30000,
        dedupeKey: requestKey,
        requestGroup: options.requestGroup || 'ct-blob'
      })
      const blob = mimeType ? new Blob([response.data], { type: mimeType }) : response.data
      return URL.createObjectURL(blob)
    } catch (error) {
      if (isRequestCanceled(error) || error?.response?.status !== 429 || attempt >= maxRetries) {
        throw error
      }
      const retryAfterHeader = Number(error.response?.headers?.['retry-after'])
      const fallbackDelays = [300, 800, 1500]
      const delay = Number.isFinite(retryAfterHeader) && retryAfterHeader > 0
        ? Math.min(retryAfterHeader * 1000, 2000)
        : fallbackDelays[Math.min(attempt, fallbackDelays.length - 1)]
      await sleep(delay, options.signal)
    }
  }
  throw new Error('影像服务繁忙，请稍后重试')
}

export { isRequestCanceled }

export function unwrapResponse(payload) {
  if (payload && typeof payload === 'object') {
    if (Object.prototype.hasOwnProperty.call(payload, 'code')) {
      return payload.data
    }
    if (Object.prototype.hasOwnProperty.call(payload, 'success')) {
      return payload.data
    }
  }
  return payload
}

export function unwrapItems(payload) {
  const data = unwrapResponse(payload)
  if (Array.isArray(data)) {
    return { items: data, total: data.length }
  }
  if (data?.dataRoot && data?.items) {
    return { items: data.items, total: data.items.length, dataRoot: data.dataRoot }
  }
  if (data?.items) {
    return { items: data.items, total: data.total ?? data.items.length }
  }
  return { items: [], total: 0 }
}
