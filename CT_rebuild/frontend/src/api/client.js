import axios from 'axios'

const apiBaseUrl = import.meta.env.VITE_API_BASE_URL || ''
const apiPrefix = import.meta.env.VITE_API_PREFIX || '/api'
const pythonBaseUrl = import.meta.env.VITE_PYTHON_BASE_URL || 'http://127.0.0.1:8018'

export const backend = axios.create({
  baseURL: apiBaseUrl ? `${apiBaseUrl.replace(/\/$/, '')}${apiPrefix}` : apiPrefix,
  timeout: 20000
})

export const python = axios.create({
  baseURL: `${pythonBaseUrl.replace(/\/$/, '')}/api`,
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

backend.interceptors.request.use((config) => {
  const token = localStorage.getItem('token')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

export function setPythonBase(url) {
  python.defaults.baseURL = `${url.replace(/\/$/, '')}/api`
}

export function isRequestCanceled(error) {
  return axios.isCancel?.(error) || error?.code === 'ERR_CANCELED' || error?.name === 'CanceledError' || error?.name === 'AbortError'
}

export async function fetchObjectUrl(url, mimeType = '', options = {}) {
  const requestKey = options.requestKey || `${mimeType || 'blob'}|${url}`
  const existing = inFlightObjectUrlRequests.get(requestKey)
  if (existing) return existing

  const promise = fetchObjectUrlWithRetry(url, mimeType, options)
    .finally(() => {
      if (inFlightObjectUrlRequests.get(requestKey) === promise) {
        inFlightObjectUrlRequests.delete(requestKey)
      }
    })
  inFlightObjectUrlRequests.set(requestKey, promise)
  return promise
}

async function fetchObjectUrlWithRetry(url, mimeType = '', options = {}) {
  const token = localStorage.getItem('token')
  const maxRetries = Number.isFinite(Number(options.retries)) ? Number(options.retries) : 3
  for (let attempt = 0; attempt <= maxRetries; attempt += 1) {
    try {
      const response = await blobClient.get(url, {
        responseType: 'blob',
        headers: token ? { Authorization: `Bearer ${token}` } : {},
        signal: options.signal,
        timeout: options.timeout || 30000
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

export function imageUrl(baseUrl, path, params) {
  const query = new URLSearchParams()
  Object.entries(params).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== '') {
      query.set(key, value)
    }
  })
  return `${baseUrl.replace(/\/$/, '')}${path}?${query.toString()}`
}
