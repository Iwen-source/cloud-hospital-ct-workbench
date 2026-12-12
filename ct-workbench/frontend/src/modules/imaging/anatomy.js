export const ANATOMY_TYPES = {
  BRAIN: 'brain',
  LUNG: 'lung',
  LUMBAR: 'lumbar',
  CERVICAL_SPINE: 'cervical-spine',
  THORACIC_SPINE: 'thoracic-spine',
  OTHER_BONE: 'other-bone',
  ABDOMEN: 'abdomen',
  PELVIS: 'pelvis',
  SOFT_TISSUE: 'soft-tissue',
  UNKNOWN: 'unknown'
}

const KEYWORDS = {
  brain: ['脑部', '颅脑', '头颅', '头部', '脑', 'brain', 'head', 'cranial', 'skull', 'cq500'],
  lung: ['肺部', '肺', '胸部', '胸腔', '胸廓', 'lung', 'lungs', 'chest', 'thorax', 'pulmonary'],
  lumbar: ['腰骶椎', '腰骶', '腰椎', 'l spine', 'lumbar spine', 'lumbar', 'lumbosacral'],
  cervical: ['颈椎', 'c spine', 'cervical spine', 'cervical'],
  thoracic: ['胸椎', 't spine', 'thoracic spine', 'thoracic'],
  bone: ['骨骼', '椎体', '四肢', '关节', '骨', 'bone', 'skeletal', 'vertebra', 'vertebral'],
  abdomen: ['腹部', '腹腔', 'abdomen', 'abdominal'],
  pelvis: ['盆腔', '骨盆', 'pelvis', 'pelvic'],
  soft: ['软组织', 'soft tissue', 'soft-tissue']
}

export const DEFAULT_PRESET_BY_ANATOMY = {
  brain: 'brain',
  lung: 'lung',
  lumbar: 'lumbarBone',
  'cervical-spine': 'bone',
  'thoracic-spine': 'bone',
  'other-bone': 'bone',
  abdomen: 'softTissue',
  pelvis: 'softTissue',
  'soft-tissue': 'softTissue'
}

export const LUMBAR_ONLY_WINDOW_PRESETS = ['lumbarBone', 'strongBone', 'lumbarSoft', 'disc']

function includesKeyword(text, keywords) {
  return keywords.some((keyword) => text.includes(keyword.toLowerCase()))
}

function normalizeOne(value) {
  const normalized = String(value || '').toLowerCase().replace(/[_-]+/g, ' ')
  if (!normalized.trim()) return ANATOMY_TYPES.UNKNOWN

  if (includesKeyword(normalized, KEYWORDS.lumbar)) return ANATOMY_TYPES.LUMBAR
  if (includesKeyword(normalized, KEYWORDS.cervical)) return ANATOMY_TYPES.CERVICAL_SPINE
  if (includesKeyword(normalized, KEYWORDS.thoracic)) return ANATOMY_TYPES.THORACIC_SPINE
  if (includesKeyword(normalized, KEYWORDS.brain)) return ANATOMY_TYPES.BRAIN
  if (includesKeyword(normalized, KEYWORDS.lung)) return ANATOMY_TYPES.LUNG
  if (includesKeyword(normalized, KEYWORDS.abdomen)) return ANATOMY_TYPES.ABDOMEN
  if (includesKeyword(normalized, KEYWORDS.pelvis)) return ANATOMY_TYPES.PELVIS
  if (includesKeyword(normalized, KEYWORDS.soft)) return ANATOMY_TYPES.SOFT_TISSUE
  if (includesKeyword(normalized, KEYWORDS.bone) || normalized.includes('spine') || normalized.includes('脊柱')) {
    return ANATOMY_TYPES.OTHER_BONE
  }
  return ANATOMY_TYPES.UNKNOWN
}

export function normalizeAnatomy(input) {
  if (Array.isArray(input)) {
    for (const item of input) {
      const anatomy = normalizeOne(item)
      if (anatomy !== ANATOMY_TYPES.UNKNOWN) return anatomy
    }
    return ANATOMY_TYPES.UNKNOWN
  }
  return normalizeOne(input)
}

export function defaultPresetForAnatomy(anatomy, fallback = '') {
  return DEFAULT_PRESET_BY_ANATOMY[anatomy] || fallback
}

export function isLumbarAnatomy(anatomy) {
  return anatomy === ANATOMY_TYPES.LUMBAR
}
