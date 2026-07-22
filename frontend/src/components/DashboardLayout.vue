<template>
  <div class="root">
    <!-- 顶部标题区 -->
    <header class="top-bar">
      <h1>电子放行系统</h1>
      <div class="user-area">
        <span class="user-name">👤 {{ operator?.realName || '未知' }}</span>
        <span class="user-role">{{ operator?.role === 'ENGINEER' ? '机务' : '签派员' }}</span>
        <button class="logout-btn" @click="$emit('logout')">退出</button>
      </div>
    </header>

    <div class="body-wrap">
      <!-- 左侧菜单 -->
      <aside class="sidebar">
        <nav>
          <div
            v-for="m in menus" :key="m"
            :class="['menu-item', { active: active === m }]"
            @click="active = m"
          >{{ m }}</div>
        </nav>
      </aside>

      <!-- 右侧主内容 -->
      <main class="main-area">
        <Dashboard v-if="active === '仪表盘'" />
        <ReleaseMgr v-else-if="active === '放行管理'" :operator="operator" />
        <Records v-else-if="active === '放行记录'" />
        <FlightMgr v-else-if="active === '航班管理'" />
        <Settings v-else-if="active === '系统设置'" />
        <Placeholder v-else :name="active" />
      </main>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import ReleaseMgr from './ReleaseMgr.vue'
import Records from './Records.vue'
import FlightMgr from './FlightMgr.vue'
import Dashboard from './Dashboard.vue'
import Settings from './Settings.vue'

const props = defineProps({ operator: Object })
defineEmits(['logout'])

const menus = ['仪表盘', '放行管理', '放行记录', '航班管理', '系统设置']
const active = ref('放行管理')

// Placeholder component for non-implemented pages
const Placeholder = { props: ['name'], template: '<div class="ph"><h2>{{ name }}</h2><p>此页面暂未实现</p></div>' }
</script>

<style scoped>
.root { height: 100vh; display: flex; flex-direction: column; background: #0f172a; }

.top-bar {
  height: 64px; display: flex; align-items: center; justify-content: space-between; padding: 0 24px;
  background: linear-gradient(90deg, #0b1220 0%, #11203a 100%);
  border-bottom: 1px solid rgba(255,255,255,0.06);
}
.top-bar h1 { margin: 0; font-size: 18px; font-weight: 700; color: #f8fbff; }

.user-area { display: flex; align-items: center; gap: 14px; }
.user-name { color: #e8f2ff; font-weight: 600; font-size: 14px; }
.user-role { color: #7fc7ff; font-size: 12px; background: rgba(63,124,255,0.18); padding: 2px 10px; border-radius: 999px; }
.logout-btn {
  border: 1px solid rgba(255,255,255,0.2); background: rgba(255,255,255,0.06);
  color: #9fb7dd; border-radius: 6px; padding: 4px 14px; font-size: 12px; cursor: pointer;
}
.logout-btn:hover { background: rgba(255,100,100,0.15); color: #ff6b6b; border-color: rgba(255,100,100,0.3); }

.body-wrap { flex: 1; display: grid; grid-template-columns: 150px 1fr; gap: 16px; padding: 16px; overflow: hidden; }

.sidebar {
  background: linear-gradient(180deg, #071022, #0b1630);
  border-radius: 10px; padding: 16px; box-shadow: 0 2px 8px rgba(2,6,23,0.6);
}
.menu-item {
  padding: 12px 14px; margin-bottom: 6px; border-radius: 8px; cursor: pointer;
  color: #bcd6ff; transition: all 0.2s;
}
.menu-item:hover { background: rgba(255,255,255,0.04); }
.menu-item.active { background: rgba(63,124,255,0.22); color: #fff; font-weight: 600; }

.main-area {
  background: linear-gradient(180deg, #061428, #0a2036);
  border-radius: 10px; padding: 24px; box-shadow: 0 2px 12px rgba(1,6,20,0.6);
  overflow-y: auto;
}

.ph { color: #9fb7dd; }
.ph h2 { margin-bottom: 8px; }
</style>
