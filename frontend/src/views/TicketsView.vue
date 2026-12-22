<script setup>
import { ref, reactive, onMounted } from 'vue'
import { api } from '../api'
import { user, hasRole, hasPermission } from '../user'
import TicketForm from '../components/TicketForm.vue'

const STATUS = { OPEN: 'Ouvert', IN_PROGRESS: 'En cours', DONE: 'Terminé' }
const PRIORITY = { LOW: 'Basse', NORMAL: 'Normale', HIGH: 'Haute', CRITICAL: 'Critique' }
const NEXT_STATUS = { OPEN: 'IN_PROGRESS', IN_PROGRESS: 'DONE', DONE: 'IN_PROGRESS' }

const isSuperUser = hasRole('super_user')
const isAgent = hasRole('agent')
const canDelete = hasPermission('tickets.delete')

const filters = reactive({ search: '', status: '', priority: '', teamId: '', assigneeId: '', sort: 'createdAt,desc' })
const page = ref(0)
const tickets = ref([])
const pageInfo = ref(null)
const teams = ref([])
const agents = ref([])
const showForm = ref(false)
const error = ref('')

async function loadTickets() {
  const params = new URLSearchParams({ page: page.value, size: 10, sort: filters.sort })
  for (const key of ['search', 'status', 'priority', 'teamId', 'assigneeId']) {
    if (filters[key]) params.append(key, filters[key])
  }
  try {
    const data = await api('GET', '/tickets?' + params)
    tickets.value = data.content
    pageInfo.value = data.page
  } catch (e) {
    error.value = e.message
  }
}

function applyFilters() {
  page.value = 0
  loadTickets()
}

function goToPage(number) {
  page.value = number
  loadTickets()
}

async function run(action) {
  error.value = ''
  try {
    await action()
    await loadTickets()
  } catch (e) {
    error.value = e.message
  }
}

function createTicket(form) {
  run(async () => {
    await api('POST', '/tickets', { ...form, teamId: isSuperUser ? form.teamId : null })
    showForm.value = false
  })
}

function changeStatus(ticket) {
  run(() => api('PATCH', `/tickets/${ticket.id}/status`, { status: NEXT_STATUS[ticket.status] }))
}

function assign(ticket, agentId) {
  if (agentId) {
    run(() => api('PATCH', `/tickets/${ticket.id}/assign`, { agentId: Number(agentId) }))
  }
}

function remove(ticket) {
  if (confirm(`Supprimer le ticket « ${ticket.title} » ?`)) {
    run(() => api('DELETE', `/tickets/${ticket.id}`))
  }
}

function agentsOf(ticket) {
  return agents.value.filter((agent) => agent.teamName === ticket.team.name)
}

onMounted(async () => {
  const stats = await api('GET', '/stats')
  agents.value = isSuperUser ? stats.agents : stats.agents.filter((a) => a.teamName === user.me.team.name)
  if (isSuperUser) {
    const data = await api('GET', '/teams?size=100')
    teams.value = data.content
  }
  loadTickets()
})
</script>

<template>
  <h1>Tickets</h1>

  <button v-if="!showForm" @click="showForm = true">Nouveau ticket</button>
  <TicketForm v-else :teams="isSuperUser ? teams : null" @submit="createTicket" @cancel="showForm = false" />

  <div class="card filters">
    <input v-model="filters.search" placeholder="Rechercher..." @keyup.enter="applyFilters" />
    <select v-model="filters.status" @change="applyFilters">
      <option value="">Tous les statuts</option>
      <option v-for="(label, value) in STATUS" :key="value" :value="value">{{ label }}</option>
    </select>
    <select v-model="filters.priority" @change="applyFilters">
      <option value="">Toutes les priorités</option>
      <option v-for="(label, value) in PRIORITY" :key="value" :value="value">{{ label }}</option>
    </select>
    <select v-if="isSuperUser" v-model="filters.teamId" @change="applyFilters">
      <option value="">Toutes les équipes</option>
      <option v-for="team in teams" :key="team.id" :value="team.id">{{ team.name }}</option>
    </select>
    <select v-model="filters.assigneeId" @change="applyFilters">
      <option value="">Tous les agents</option>
      <option v-for="agent in agents" :key="agent.agentId" :value="agent.agentId">{{ agent.agentName }}</option>
    </select>
    <select v-model="filters.sort" @change="applyFilters">
      <option value="createdAt,desc">Plus récents</option>
      <option value="createdAt,asc">Plus anciens</option>
      <option value="title,asc">Titre</option>
      <option value="status,asc">Statut</option>
      <option value="priority,asc">Priorité</option>
    </select>
    <button @click="applyFilters">Rechercher</button>
  </div>

  <p v-if="error" class="error">{{ error }}</p>

  <div class="card table-wrap">
    <table>
      <thead>
        <tr><th>Titre</th><th>Équipe</th><th>Statut</th><th>Priorité</th><th>Agent</th><th>Actions</th></tr>
      </thead>
      <tbody>
        <tr v-for="ticket in tickets" :key="ticket.id">
          <td>{{ ticket.title }}</td>
          <td>{{ ticket.team.name }}</td>
          <td>{{ STATUS[ticket.status] }}</td>
          <td>{{ PRIORITY[ticket.priority] }}</td>
          <td>
            <button v-if="isAgent && !ticket.assignee" @click="assign(ticket, user.me.id)">Me l'assigner</button>
            <select v-else-if="!isAgent" :value="ticket.assignee?.id || ''" @change="assign(ticket, $event.target.value)">
              <option value="" disabled>Choisir</option>
              <option v-for="agent in agentsOf(ticket)" :key="agent.agentId" :value="agent.agentId">{{ agent.agentName }}</option>
            </select>
            <span v-else>{{ ticket.assignee.name }}</span>
          </td>
          <td class="actions">
            <button @click="changeStatus(ticket)">→ {{ STATUS[NEXT_STATUS[ticket.status]] }}</button>
            <button v-if="canDelete" class="danger" @click="remove(ticket)">Supprimer</button>
          </td>
        </tr>
      </tbody>
    </table>
    <p v-if="tickets.length === 0">Aucun ticket.</p>
  </div>

  <div v-if="pageInfo" class="pagination">
    <button :disabled="page === 0" @click="goToPage(page - 1)">Précédent</button>
    <span>Page {{ page + 1 }} / {{ Math.max(pageInfo.totalPages, 1) }} ({{ pageInfo.totalElements }} tickets)</span>
    <button :disabled="page + 1 >= pageInfo.totalPages" @click="goToPage(page + 1)">Suivant</button>
  </div>
</template>
