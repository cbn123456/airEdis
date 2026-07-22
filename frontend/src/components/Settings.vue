<template>
  <div class="st">
    <div class="section-label">系统设置</div>

    <!-- 登录 -->
    <div class="login-card" v-if="!authed">
      <div class="card-hd">管理员登录</div>
      <div class="form-row">
        <input v-model="pwd" type="password" placeholder="请输入管理员密码" @keyup.enter="login" />
        <button class="btn primary" @click="login">登录</button>
      </div>
      <span class="err" v-if="errMsg">{{ errMsg }}</span>
    </div>

    <!-- 人员管理 -->
    <template v-else>
      <div class="toolbar">
        <span class="authed-tag">🔓 管理员已登录</span>
        <button class="btn" @click="logout">退出</button>
        <button class="btn primary" @click="openAdd">+ 添加人员</button>
      </div>

      <!-- 用户列表 -->
      <div class="table-card" v-if="users.length">
        <div class="row head">
          <span>ID</span><span>姓名</span><span>角色</span><span>执照号</span><span>手机</span><span>状态</span><span>操作</span>
        </div>
        <div class="row" v-for="u in users" :key="u.userId">
          <span>{{ u.userId }}</span>
          <span>{{ u.realName }}</span>
          <span>{{ u.role === 'ENGINEER' ? '机务' : '签派员' }}</span>
          <span>{{ u.engineerId }}</span>
          <span>{{ u.phone || '-' }}</span>
          <span :class="u.isActive===1 ? 'tag-ok' : 'tag-no'">{{ u.isActive===1 ? '启用' : '停用' }}</span>
          <span class="ops">
            <button class="btn mini" @click="openEdit(u)">编辑</button>
            <button class="btn mini danger" @click="delUser(u.userId)">删除</button>
          </span>
        </div>
      </div>
      <div class="empty" v-else>暂无人员数据</div>

      <!-- 编辑弹窗 -->
      <div class="modal-cover" v-if="showForm" @click.self="showForm=false">
        <div class="modal">
          <div class="card-hd">{{ editing ? '编辑人员' : '添加人员' }}</div>
          <div class="form-row"><label>姓名</label><input v-model="form.realName" placeholder="姓名" /></div>
          <div class="form-row"><label>角色</label>
            <select v-model="form.role"><option value="ENGINEER">机务 ENGINEER</option><option value="DISPATCHER">签派员 DISPATCHER</option></select>
          </div>
          <div class="form-row"><label>执照号</label><input v-model="form.engineerId" placeholder="如 ME-2024-003" /></div>
          <div class="form-row"><label>密码</label><input v-model="form.password" type="text" placeholder="登录密码" /></div>
          <div class="form-row"><label>手机</label><input v-model="form.phone" placeholder="手机号" /></div>
          <div class="form-row"><label>状态</label>
            <select v-model="form.isActive"><option :value="1">启用</option><option :value="0">停用</option></select>
          </div>
          <div class="btn-row">
            <button class="btn primary" @click="saveUser">保存</button>
            <button class="btn" @click="showForm=false">取消</button>
          </div>
          <span class="err" v-if="errMsg">{{ errMsg }}</span>
        </div>
      </div>
    </template>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import api from '../api/index.js'

const pwd = ref('')
const authed = ref(false)
const errMsg = ref('')
const users = ref([])
const showForm = ref(false)
const editing = ref(null)
const form = ref({})

async function login() {
  errMsg.value = ''
  const r = await api.adminLogin(pwd.value)
  if (r.success) { authed.value = true; await loadUsers() }
  else errMsg.value = r.message || '密码错误'
}
async function logout() { await api.adminLogout(); authed.value = false; users.value = [] }
async function loadUsers() {
  const r = await api.adminGetUsers()
  if (r.success) users.value = r.users || []
}

function openAdd() {
  editing.value = null
  form.value = { realName:'', role:'ENGINEER', engineerId:'', password:'123456', phone:'', isActive:1 }
  showForm.value = true
}
function openEdit(u) { editing.value = u; form.value = {...u}; showForm.value = true }

async function saveUser() {
  errMsg.value = ''
  const r = editing.value
    ? await api.adminUpdateUser(form.value)
    : await api.adminAddUser(form.value)
  if (r.success) { showForm.value = false; await loadUsers() }
  else errMsg.value = r.message || '保存失败'
}
async function delUser(id) {
  if (!confirm('确认删除用户 #' + id + '?')) return
  await api.adminDeleteUser(id)
  await loadUsers()
}
</script>

<style scoped>
.st { display: flex; flex-direction: column; gap: 20px; }
.section-label { font-size: 20px; font-weight: 700; color: #f8fbff; }

.login-card, .table-card { background: rgba(255,255,255,0.05); border: 1px solid rgba(255,255,255,0.08); border-radius: 12px; padding: 20px; }
.card-hd { color: #7fc7ff; font-size: 15px; font-weight: 600; margin-bottom: 16px; }
.form-row { display: flex; align-items: center; gap: 12px; margin-bottom: 10px; }
.form-row label { width: 55px; color: #bcd6ff; text-align: right; flex-shrink: 0; }
.form-row input, .form-row select { flex: 1; background: rgba(255,255,255,0.08); border: 1px solid rgba(255,255,255,0.14); color: #fff; padding: 8px 12px; border-radius: 6px; max-width: 320px; }
.form-row select option { background: #1a2540; color: #fff; }

.toolbar { display: flex; align-items: center; gap: 12px; margin-bottom: 4px; }
.authed-tag { color: #9be37c; font-weight: 600; }

.row { display: grid; grid-template-columns: 0.35fr 0.7fr 0.7fr 1fr 1fr 0.5fr 1fr; gap: 8px; padding: 10px; border-radius: 8px; align-items: center; }
.row.head { color: #9fb7dd; font-size: 12px; text-transform: uppercase; border-bottom: 1px solid rgba(255,255,255,0.08); }
.row:not(.head):hover { background: rgba(255,255,255,0.03); }
.mono { font-family: 'Cascadia Code', 'Fira Code', monospace; font-size: 13px; }
.tag-ok { color: #9be37c; } .tag-no { color: #ff6b6b; }
.ops { display: flex; gap: 6px; }

.btn { border: 1px solid rgba(255,255,255,0.16); background: rgba(255,255,255,0.04); color: #e8f2ff; border-radius: 999px; padding: 8px 18px; white-space: nowrap; cursor: pointer; }
.btn:hover { background: rgba(255,255,255,0.08); }
.btn.primary { background: #3f7cff; border-color: #3f7cff; }
.btn.mini { padding: 4px 12px; font-size: 12px; }
.btn.danger { border-color: rgba(255,100,100,0.4); color: #ff6b6b; }

.empty { text-align: center; padding: 30px; color: #6b8099; }

.modal-cover { position: fixed; inset: 0; background: rgba(0,0,0,0.6); display: flex; align-items: center; justify-content: center; z-index: 100; }
.modal { background: #142040; border: 1px solid rgba(255,255,255,0.1); border-radius: 14px; padding: 28px; width: 440px; max-width: 90vw; }
.btn-row { display: flex; gap: 10px; margin-top: 10px; }
.err { color: #ff6b6b; margin-left: 10px; }
</style>
