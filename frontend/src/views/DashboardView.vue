<script setup>
import { ref, onMounted } from 'vue'
import { api } from '../api'
import StatBars from '../components/StatBars.vue'

const STATUS_LABELS = { OPEN: 'Ouvert', IN_PROGRESS: 'En cours', DONE: 'Terminé' }

const stats = ref(null)
const error = ref('')

onMounted(async () => {
  try {
    stats.value = await api('GET', '/stats')
  } catch (e) {
    error.value = e.message
  }
})

function statusItems() {
  return Object.entries(stats.value.byStatus).map(([status, value]) => ({ label: STATUS_LABELS[status], value }))
}

function teamItems() {
  return stats.value.byTeam.map((team) => ({ label: team.teamName, value: team.ticketCount }))
}
</script>

<template>
  <h1>Tableau de bord</h1>
  <p v-if="error" class="error">{{ error }}</p>

  <template v-if="stats">
    <div class="counters">
      <div class="card counter">
        <span>Total</span>
        <strong>{{ stats.total }}</strong>
      </div>
      <div v-for="(value, status) in stats.byStatus" :key="status" class="card counter">
        <span>{{ STATUS_LABELS[status] }}</span>
        <strong>{{ value }}</strong>
      </div>
    </div>

    <StatBars title="Tickets par statut" :items="statusItems()" />
    <StatBars title="Tickets par équipe" :items="teamItems()" />

    <div class="card">
      <h2>Activité des agents</h2>
      <table>
        <thead>
          <tr><th>Agent</th><th>Équipe</th><th>Ouverts</th><th>En cours</th><th>Terminés</th></tr>
        </thead>
        <tbody>
          <tr v-for="agent in stats.agents" :key="agent.agentId">
            <td>{{ agent.agentName }}</td>
            <td>{{ agent.teamName }}</td>
            <td>{{ agent.open }}</td>
            <td>{{ agent.inProgress }}</td>
            <td>{{ agent.done }}</td>
          </tr>
        </tbody>
      </table>
    </div>
  </template>
</template>
