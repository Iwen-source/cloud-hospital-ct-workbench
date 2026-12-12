import axios from 'axios'
import { ElMessage } from 'element-plus'
import router from '../router'
import { attachRequestGuards, isRequestCanceled } from './requestControl'

type ExtendedRequestConfig = {
  skipErrorHandler?: boolean
}

const request = axios.create({
  baseURL: '/api/v1',
  timeout: 30000,
  headers: {
    'Content-Type': 'application/json'
  }
})

attachRequestGuards(request, { group: 'hospital' })

let lastToast = {
  message: '',
  at: 0
}

function isDemoMode(): boolean {
  return localStorage.getItem('token') === 'demo_token_2024'
}

function isDev() {
  return typeof import.meta !== 'undefined' && Boolean(import.meta.env?.DEV)
}

function getFullRequestUrl(config: any) {
  const baseURL = config?.baseURL || ''
  const url = config?.url || ''
  if (/^https?:\/\//i.test(url)) {
    return url
  }
  const normalizedBase = baseURL.endsWith('/') ? baseURL.slice(0, -1) : baseURL
  const normalizedUrl = url.startsWith('/') ? url : `/${url}`
  return `${normalizedBase}${normalizedUrl}`
}

function classifyRequestError(error: any) {
  const status = error?.response?.status
  const responseMessage = error?.response?.data?.message
    || error?.response?.data?.error
    || error?.response?.data?.data?.message
    || error?.message

  if (isRequestCanceled(error)) {
    return ''
  }

  if (error?.code === 'ECONNABORTED' || String(error?.message || '').toLowerCase().includes('timeout')) {
    return '请求超时，请稍后重试'
  }

  if (status === 429 || error?.response?.data?.code === 429) {
    return responseMessage || '请求过于频繁，请稍后再试'
  }
  if (status === 400) {
    return responseMessage || '请求参数错误，请检查输入内容'
  }
  if (status === 401) {
    return responseMessage || '登录已失效，请重新登录'
  }
  if (status === 403) {
    return responseMessage || '当前账号无权限'
  }
  if (status === 404) {
    return responseMessage || '接口不存在'
  }
  if (status === 500) {
    return responseMessage || '服务器内部错误，请查看后端日志'
  }
  if (status === 502 || status === 503 || status === 504) {
    return responseMessage || '服务暂未就绪，请稍后重试'
  }

  if (error?.message === 'Network Error' || error?.code === 'ERR_NETWORK') {
    return '网络请求失败，请检查网关、跨域或代理配置'
  }

  if (!error?.response) {
    return '无法连接后端服务，请确认后端已启动'
  }

  return responseMessage || '请求失败，请稍后重试'
}

function emitDevErrorLog(error: any) {
  if (!isDev()) return
  if (isRequestCanceled(error)) return
  const config = error?.config || {}
  const payload = config?.data
  let safePayload = payload
  try {
    const parsed = typeof payload === 'string' ? JSON.parse(payload) : payload
    if (parsed && typeof parsed === 'object') {
      const cloned = { ...parsed }
      if ('password' in cloned) cloned.password = '***'
      if ('token' in cloned) cloned.token = '***'
      safePayload = cloned
    }
  } catch {
    safePayload = payload
  }
  console.error('[request:error]', {
    url: getFullRequestUrl(config),
    method: config?.method,
    params: safePayload,
    status: error?.response?.status,
    backendMessage: error?.response?.data?.message || error?.response?.data?.error,
    code: error?.code,
    message: error?.message
  })
}

export function getRequestErrorMessage(error: any) {
  return error?.friendlyMessage || classifyRequestError(error)
}

export function isRetryableRequestError(error: any) {
  const status = error?.response?.status
  return !error?.response || status === 502 || status === 503 || status === 504 || error?.code === 'ECONNABORTED' || error?.code === 'ERR_NETWORK'
}

request.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('token')
    if (token) {
      config.headers.Authorization = `Bearer ${token}`
    }
    return config
  },
  (error) => Promise.reject(error)
)

request.interceptors.response.use(
  (response) => {
    const res = response.data
    if (res.code !== 200 && res.code !== 0) {
      const derivedStatus = res.code === 429 ? 429 : (res.code === 401 ? 401 : response.status)
      const friendlyMessage = classifyRequestError({
        response: {
          status: derivedStatus,
          data: res
        },
        config: response.config
      })
      if (res.code === 401 || derivedStatus === 401) {
        localStorage.removeItem('token')
        localStorage.removeItem('userInfo')
        router.push('/login')
      }
      const enrichedError: any = new Error(res.message || friendlyMessage)
      enrichedError.response = {
        ...response,
        status: derivedStatus,
        data: res
      }
      enrichedError.config = response.config
      enrichedError.friendlyMessage = friendlyMessage
      emitDevErrorLog(enrichedError)
      if (
        friendlyMessage &&
        !isDemoMode() &&
        !(response.config as ExtendedRequestConfig)?.skipErrorHandler &&
        shouldShowToast(friendlyMessage)
      ) {
        ElMessage.error(friendlyMessage)
      }
      return Promise.reject(enrichedError)
    }
    return res
  },
  (error) => {
    const friendlyMessage = classifyRequestError(error)
    error.friendlyMessage = friendlyMessage
    emitDevErrorLog(error)
    if (error?.response?.status === 401) {
      localStorage.removeItem('token')
      localStorage.removeItem('userInfo')
      router.push('/login')
    }
    if (
      friendlyMessage &&
      !isDemoMode() &&
      !(error?.config as ExtendedRequestConfig)?.skipErrorHandler &&
      shouldShowToast(friendlyMessage)
    ) {
      ElMessage.error(friendlyMessage)
    }
    return Promise.reject(error)
  }
)

function shouldShowToast(message: string) {
  const now = Date.now()
  if (lastToast.message === message && now - lastToast.at < 1200) {
    return false
  }
  lastToast = { message, at: now }
  return true
}

export default request
