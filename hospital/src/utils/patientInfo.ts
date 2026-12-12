export type PatientDisplayInfo = Record<string, any> & {
  patientName?: string
  gender?: '男' | '女' | '未知'
  birthday?: string | null
  birthDate?: string | null
  age?: number | null
}

function isBlank(value: unknown) {
  return value === null || value === undefined || String(value).trim() === ''
}

export function normalizeGender(value: unknown): '男' | '女' | '未知' {
  if (isBlank(value)) return '未知'
  const raw = String(value).trim()
  const normalized = raw.toLowerCase()
  if (['男', 'male', 'm', 'man', '1'].includes(normalized)) return '男'
  if (['女', 'female', 'f', 'woman', '2'].includes(normalized)) return '女'
  if (normalized === '0') return '男'
  return '未知'
}

export function parseBirthDate(value: unknown): Date | null {
  if (isBlank(value)) return null

  if (value instanceof Date) {
    return Number.isNaN(value.getTime()) ? null : value
  }

  if (typeof value === 'number' && Number.isFinite(value)) {
    const timestamp = value > 1_000_000_000_000 ? value : value * 1000
    const date = new Date(timestamp)
    return Number.isNaN(date.getTime()) ? null : date
  }

  const text = String(value).trim()
  if (/^\d+$/.test(text)) {
    return parseBirthDate(Number(text))
  }

  const normalized = text.replace(/\//g, '-').replace(' ', 'T')
  const datePart = normalized.match(/^(\d{4})-(\d{1,2})-(\d{1,2})/)
  if (datePart) {
    const year = Number(datePart[1])
    const month = Number(datePart[2])
    const day = Number(datePart[3])
    const date = new Date(year, month - 1, day)
    if (date.getFullYear() === year && date.getMonth() === month - 1 && date.getDate() === day) {
      return date
    }
  }

  const date = new Date(normalized)
  return Number.isNaN(date.getTime()) ? null : date
}

export function calculateAgeFromBirthDate(value: unknown): number | null {
  const birth = parseBirthDate(value)
  if (!birth) return null
  const today = new Date()
  let age = today.getFullYear() - birth.getFullYear()
  const monthDiff = today.getMonth() - birth.getMonth()
  if (monthDiff < 0 || (monthDiff === 0 && today.getDate() < birth.getDate())) {
    age -= 1
  }
  return age >= 0 ? age : null
}

function normalizeAge(value: unknown): number | null {
  if (isBlank(value)) return null
  const age = Number(value)
  return Number.isFinite(age) && age >= 0 ? Math.floor(age) : null
}

export function formatAge(value: unknown) {
  const age = normalizeAge(value)
  return age === null ? '未填写' : `${age}岁`
}

export function buildPatientDisplayInfo(base: any, detail?: any): PatientDisplayInfo {
  const patient = { ...(base || {}), ...(detail || {}) }
  const birthday = patient.birthDate || patient.birthday || null
  const ageFromBirthDate = calculateAgeFromBirthDate(birthday)
  return {
    ...patient,
    patientId: patient.patientId,
    patientName: patient.patientName || patient.realName || base?.patientName || '',
    gender: normalizeGender(patient.gender ?? patient.sex),
    birthday,
    birthDate: birthday,
    age: ageFromBirthDate ?? normalizeAge(patient.age)
  }
}
