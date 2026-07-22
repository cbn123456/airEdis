const BASE = '/api'

async function request(url, options = {}) {
  const config = { headers: { 'Content-Type': 'application/json' }, ...options }
  if (config.body && typeof config.body === 'object') {
    config.body = JSON.stringify(config.body)
  }
  const res = await fetch(BASE + url, config)
  return res.json()
}

export default {
  // Auth
  login(engineerId, password) { return request('/auth/login', { method:'POST', body:{engineerId, password} }) },
  logout() { return request('/auth/logout', { method:'POST' }) },
  getCurrentOperator() { return request('/auth/current-operator') },

  // Flights
  getFlights() { return request('/flights') },
  addFlight(data) { return request('/flights/add', { method:'POST', body:data }) },
  getAircrafts() { return request('/aircrafts') },

  // Dispatch
  startDispatch(data) { return request('/dispatch/start', { method:'POST', body:data }) },
  confirmDispatch(dispatchId) { return request('/dispatch/confirm', { method:'POST', body:{dispatchId} }) },
  getRecords(limit = 50) { return request('/dispatch/records?limit=' + limit) },
  getDispatchDetail(dispatchId) { return request('/dispatch/detail?dispatchId=' + dispatchId) },

  // Sensors
  getSensorHistory(metric, minutes = 5) { return request('/sensor/history?metric=' + metric + '&minutes=' + minutes) },
  getLatestStatus() { return request('/status/latest') },

  // Admin
  adminLogin(pwd) { return request('/admin/login', { method:'POST', body:{password:pwd} }) },
  adminLogout() { return request('/admin/logout', { method:'POST' }) },
  adminGetUsers() { return request('/admin/users') },
  adminAddUser(u) { return request('/admin/users/add', { method:'POST', body:u }) },
  adminUpdateUser(u) { return request('/admin/users/update', { method:'POST', body:u }) },
  adminDeleteUser(userId) { return request('/admin/users/delete', { method:'POST', body:{userId} }) },

  getDispatchStats() { return request('/dispatch/stats') },
  health() { return request('/health') },
}
