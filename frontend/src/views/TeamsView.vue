<script setup>
import { ref, reactive, onMounted } from 'vue'
import { api } from '../api'

const teams = ref([])
const pageInfo = ref(null)
const page = ref(0)
const search = ref('')
const error = ref('')

const newTeam = reactive({ name: '', description: '' })
const editing = ref(null)
const members = ref([])

async function loadTeams() {
  const params = new URLSearchParams({ page: page.value, size: 10, search: search.value })
  try {
    const data = await api('GET', '/teams?' + params)
    teams.value = data.content
    pageInfo.value = data.page
  } catch (e) {
    error.value = e.message
  }
}

function applySearch() {
  page.value = 0
  loadTeams()
}

function goToPage(number) {
  page.value = number
  loadTeams()
}

async function run(action) {
  error.value = ''
  try {
    await action()
    await loadTeams()
  } catch (e) {
    error.value = e.message
  }
}

function createTeam() {
  run(async () => {
    await api('POST', '/teams', { name: newTeam.name, description: newTeam.description })
    newTeam.name = ''
    newTeam.description = ''
  })
}

async function startEdit(team) {
  error.value = ''
  const detail = await api('GET', '/teams/' + team.id)
  members.value = detail.members.filter((member) => member.active)
  editing.value = {
    id: team.id,
    name: team.name,
    description: team.description,
    teamAdminId: team.teamAdmin?.id || null
  }
}

function saveEdit() {
  run(async () => {
    const { id, ...body } = editing.value
    await api('PUT', '/teams/' + id, body)
    editing.value = null
  })
}

function remove(team) {
  if (confirm(`Supprimer l'équipe « ${team.name} » ?`)) {
    run(() => api('DELETE', '/teams/' + team.id))
  }
}

onMounted(loadTeams)
</script>

<template>
  <h1>Équipes</h1>

  <form class="card" @submit.prevent="createTeam">
    <h2>Nouvelle équipe</h2>
    <label>Nom <input v-model="newTeam.name" required maxlength="100" /></label>
    <label>Description <textarea v-model="newTeam.description" rows="2"></textarea></label>
    <button type="submit">Créer</button>
  </form>

  <form v-if="editing" class="card" @submit.prevent="saveEdit">
    <h2>Modifier l'équipe</h2>
    <label>Nom <input v-model="editing.name" required maxlength="100" /></label>
    <label>Description <textarea v-model="editing.description" rows="2"></textarea></label>
    <label>
      Team Admin
      <select v-model="editing.teamAdminId">
        <option :value="null" disabled>Choisir un membre</option>
        <option v-for="member in members" :key="member.id" :value="member.id">{{ member.name }}</option>
      </select>
    </label>
    <button type="submit">Enregistrer</button>
    <button type="button" @click="editing = null">Annuler</button>
  </form>

  <div class="card filters">
    <input v-model="search" placeholder="Rechercher une équipe..." @keyup.enter="applySearch" />
    <button @click="applySearch">Rechercher</button>
  </div>

  <p v-if="error" class="error">{{ error }}</p>

  <div class="card table-wrap">
    <table>
      <thead>
        <tr><th>Nom</th><th>Team Admin</th><th>Membres</th><th>Tickets ouverts</th><th>Actions</th></tr>
      </thead>
      <tbody>
        <tr v-for="team in teams" :key="team.id">
          <td><RouterLink :to="'/teams/' + team.id">{{ team.name }}</RouterLink></td>
          <td>{{ team.teamAdmin?.name || '-' }}</td>
          <td>{{ team.memberCount }}</td>
          <td>{{ team.openTicketCount }}</td>
          <td class="actions">
            <button @click="startEdit(team)">Modifier</button>
            <button class="danger" @click="remove(team)">Supprimer</button>
          </td>
        </tr>
      </tbody>
    </table>
    <p v-if="teams.length === 0">Aucune équipe.</p>
  </div>

  <div v-if="pageInfo" class="pagination">
    <button :disabled="page === 0" @click="goToPage(page - 1)">Précédent</button>
    <span>Page {{ page + 1 }} / {{ Math.max(pageInfo.totalPages, 1) }}</span>
    <button :disabled="page + 1 >= pageInfo.totalPages" @click="goToPage(page + 1)">Suivant</button>
  </div>
</template>
