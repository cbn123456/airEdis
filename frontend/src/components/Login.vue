<template>
  <div class="login-root">
    <div class="login-card">
      <div class="login-header">
        <div class="login-icon">🛫</div>
        <h1>airEdis</h1>
        <p>飞机机轮温度检测与电子放行系统 v3.0</p>
      </div>
      <div class="login-form">
        <div class="form-group"><label>执照号</label><input v-model="engineerId" placeholder="如 ME-2024-001" @keyup.enter="doLogin" autofocus /></div>
        <div class="form-group"><label>密码</label><input v-model="password" type="password" placeholder="请输入密码" @keyup.enter="doLogin" /></div>
        <button class="login-btn" @click="doLogin" :disabled="loading">{{ loading ? '登录中...' : '登 录' }}</button>
        <div class="login-error" v-if="errMsg">{{ errMsg }}</div>
        <div class="login-hint">默认: ME-2024-001 / 123456</div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import api from '../api/index.js'
const emit = defineEmits(['login-success'])
const engineerId = ref(''), password = ref(''), loading = ref(false), errMsg = ref('')
async function doLogin() {
  errMsg.value = ''; if (!engineerId.value.trim() || !password.value) { errMsg.value = '请填写完整'; return }
  loading.value = true
  try {
    const r = await api.login(engineerId.value.trim(), password.value)
    if (r.success) { localStorage.setItem('airEdis_operator', JSON.stringify(r.operator)); emit('login-success', r.operator) }
    else errMsg.value = r.message || '登录失败'
  } catch (e) { errMsg.value = '网络错误' }
  loading.value = false
}
</script>

<style scoped>
.login-root { height:100vh; display:flex; align-items:center; justify-content:center; background:linear-gradient(135deg,#0a0f1e,#0f172a 40%,#0d1b3e) }
.login-card { width:420px; max-width:90vw; background:rgba(255,255,255,0.04); border:1px solid rgba(255,255,255,0.08); border-radius:16px; padding:48px 40px 36px; box-shadow:0 8px 32px rgba(0,0,0,0.4) }
.login-header { text-align:center; margin-bottom:36px }
.login-icon { font-size:48px; margin-bottom:12px }
.login-header h1 { margin:0 0 8px; font-size:24px; font-weight:700; color:#f8fbff }
.login-header p { margin:0; color:#7fc7ff; font-size:14px }
.form-group { margin-bottom:18px }
.form-group label { display:block; color:#9fb7dd; font-size:13px; margin-bottom:6px }
.form-group input { width:100%; padding:12px 16px; background:rgba(255,255,255,0.06); border:1px solid rgba(255,255,255,0.14); border-radius:8px; color:#fff; font-size:15px; box-sizing:border-box }
.form-group input:focus { outline:none; border-color:#3f7cff }
.login-btn { width:100%; padding:13px; background:#3f7cff; border:none; border-radius:8px; color:#fff; font-size:16px; font-weight:600; cursor:pointer; margin-top:6px }
.login-btn:disabled { background:#555; cursor:not-allowed }
.login-error { color:#ff6b6b; text-align:center; margin-top:14px; font-size:14px }
.login-hint { color:#4a5d80; text-align:center; margin-top:20px; font-size:12px }
</style>
