<script setup>
import { ref, onMounted } from 'vue'
import { api } from '../api'
import { user, hasRole } from '../user'
import MemberForm from '../components/MemberForm.vue'

const props = defineProps({ id: String })

const APP_ROLES = { AGENT: 'Agent', TEAM_ADMIN: 'Team Admin' }
const BUSINESS_ROLES = { TECHNICIAN: 'Technicien', SUPPORT: 'Support', ANALYST: 'Analyste' }

const isSuperUser = hasRole('super_user')
const teamId = props.id || user.me.team.id

const team = ref(null)
const adding = ref(false)
const editing = ref(null)
const error = ref('')

async function loadTeam() {
  try {
    team.value = await api('GET', '/teams/' + teamId)
  } catch (e) {
    error.value = e.message
  }
}

function canManage(member) {
  return member.id !== user.me.id && (isSuperUser || member.appRole === 'AGENT')
}

async function run(action) {
  error.value = ''
  try {
    await action()
    adding.value = false
    editing.value = null
    await loadTeam()
  } catch (e) {
    error.value = e.message
  }
}

function addMember(form) {
  run(() => api('POST', '/users', { ...form, teamId: Number(teamId) }))
}

async function startEdit(member) {
  error.value = ''
  adding.value = false
  editing.value = await api('GET', '/users/' + member.id)
}

function saveMember(form) {
  const { username, email, ...body } = form
  run(() => api('PUT', '/users/' + editing.value.id, { ...body, teamId: Number(teamId) }))
}

function removeMember(member) {
  if (confirm(`Retirer ${member.name} de l'équipe ? Son compte sera désactivé.`)) {
    run(() => api('DELETE', '/users/' + member.id))
  }
}

onMounted(loadTeam)
</script>

<template>
  <p v-if="error" class="error">{{ error }}</p>

  <template v-if="team">
    <h1>Équipe {{ team.name }}</h1>
    <div class="card">
      <p>{{ team.description }}</p>
      <p><b>Team Admin :</b> {{ team.teamAdmin?.name || '-' }}</p>
    </div>

    <button v-if="!adding && !editing" @click="adding = true">Ajouter un membre</button>
    <MemberForm v-if="adding" :can-choose-role="isSuperUser" @submit="addMember" @cancel="adding = false" />
    <MemberForm v-if="editing" :key="editing.id" :member="editing" :can-choose-role="isSuperUser"
      @submit="saveMember" @cancel="editing = null" />

    <div class="card table-wrap">
      <h2>Membres</h2>
      <table>
        <thead>
          <tr><th>Nom</th><th>Email</th><th>Rôle</th><th>Rôle métier</th><th>Actions</th></tr>
        </thead>
        <tbody>
          <tr v-for="member in team.members" :key="member.id">
            <td>{{ member.name }}</td>
            <td>{{ member.email }}</td>
            <td>{{ APP_ROLES[member.appRole] }}</td>
            <td>{{ BUSINESS_ROLES[member.businessRole] || '-' }}</td>
            <td class="actions">
              <template v-if="canManage(member)">
                <button @click="startEdit(member)">Modifier</button>
                <button class="danger" @click="removeMember(member)">Retirer</button>
              </template>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
  </template>
</template>
