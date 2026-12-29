export const SLOT_OPTIONS = [
  { value: 'MORNING', label: '上午 09:00—12:00' },
  { value: 'AFTERNOON', label: '下午 14:00—17:00' },
  { value: 'EVENING', label: '晚上 18:00—21:00' },
]

export const ROLE_LABELS = {
  USER: '普通用户',
  ADMIN: '管理员',
}

export function homePathForRole(role) {
  return role === 'ADMIN' ? '/admin' : '/booking'
}
