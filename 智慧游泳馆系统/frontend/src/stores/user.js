import { reactive } from 'vue'
import { getMe, logout as logoutRequest } from '../api/auth'

const state = reactive({
  user: null,
  loaded: false,
})

let loadingPromise = null

async function ensureLoaded() {
  if (state.loaded) {
    return state.user
  }
  if (!loadingPromise) {
    loadingPromise = getMe()
      .then((user) => {
        state.user = user
        return user
      })
      .catch(() => {
        state.user = null
        return null
      })
      .finally(() => {
        state.loaded = true
        loadingPromise = null
      })
  }
  return loadingPromise
}

function setUser(user) {
  state.user = user
  state.loaded = true
}

function clearUser() {
  state.user = null
  state.loaded = true
  loadingPromise = null
}

async function logout() {
  try {
    await logoutRequest()
  } catch {
    // 即使服务端会话已经过期，本地也应当退出登录
  } finally {
    clearUser()
  }
}

export function useUserStore() {
  return {
    state,
    ensureLoaded,
    setUser,
    clearUser,
    logout,
  }
}
