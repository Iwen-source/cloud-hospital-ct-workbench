const DEFAULT_LIMIT = 36
const cache = new Map()

function cacheLimit() {
  const value = Number(import.meta.env?.VITE_CT_SLICE_OBJECT_URL_CACHE_LIMIT || DEFAULT_LIMIT)
  return Number.isFinite(value) ? Math.max(6, Math.min(120, Math.floor(value))) : DEFAULT_LIMIT
}

export function getCachedSliceObjectUrl(key) {
  const hit = cache.get(key)
  if (!hit) return ''
  cache.delete(key)
  cache.set(key, hit)
  return hit.url
}

export function putCachedSliceObjectUrl(key, url) {
  if (!key || !url) return
  const existing = cache.get(key)
  if (existing?.url && existing.url !== url) URL.revokeObjectURL(existing.url)
  cache.delete(key)
  cache.set(key, { url, createdAt: Date.now() })
  while (cache.size > cacheLimit()) {
    const oldestKey = cache.keys().next().value
    const oldest = cache.get(oldestKey)
    if (oldest?.url) URL.revokeObjectURL(oldest.url)
    cache.delete(oldestKey)
  }
}

export function releaseCachedSliceObjectUrl(key) {
  const item = cache.get(key)
  if (item?.url) URL.revokeObjectURL(item.url)
  cache.delete(key)
}

export function clearSliceObjectUrlCache() {
  for (const item of cache.values()) {
    if (item?.url) URL.revokeObjectURL(item.url)
  }
  cache.clear()
}

export function sliceObjectUrlCacheSize() {
  return cache.size
}
