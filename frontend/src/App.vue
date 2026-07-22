<script setup>
import { ref, onMounted } from 'vue'
import Login from './components/Login.vue'
import DashboardLayout from './components/DashboardLayout.vue'

const loggedIn = ref(false)
const currentUser = ref(null)

onMounted(() => {
  const saved = localStorage.getItem('airEdis_operator')
  if (saved) {
    try { currentUser.value = JSON.parse(saved); loggedIn.value = true }
    catch (e) { localStorage.removeItem('airEdis_operator') }
  }
})

function onLoginSuccess(op) { currentUser.value = op; loggedIn.value = true }
function onLogout() { localStorage.removeItem('airEdis_operator'); currentUser.value = null; loggedIn.value = false }
</script>

<template>
  <Login v-if="!loggedIn" @login-success="onLoginSuccess" />
  <DashboardLayout v-else :operator="currentUser" @logout="onLogout" />
</template>
