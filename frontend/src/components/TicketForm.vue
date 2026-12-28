<script setup>
import { reactive, ref, watch } from 'vue'
import { api } from '../api'

const PRIORITIES = { LOW: 'Basse', NORMAL: 'Normale', HIGH: 'Haute', CRITICAL: 'Critique' }

const props = defineProps({
  teams: Array
})
const emit = defineEmits(['submit', 'cancel'])

const form = reactive({ title: '', description: '', priority: 'NORMAL', teamId: null })
const error = ref('')
const suggestion = ref(null)
let userChosePriority = false
let timer = null

watch(() => [form.title, form.description], () => {
  clearTimeout(timer)
  if (!form.title.trim()) {
    suggestion.value = null
    return
  }
  timer = setTimeout(askSuggestion, 600)
})

async function askSuggestion() {
  try {
    suggestion.value = await api('POST', '/tickets/suggest', { title: form.title, description: form.description })
  } catch {
    suggestion.value = { message: 'suggestion indisponible' }
  }
  if (suggestion.value.priority && !userChosePriority) {
    form.priority = suggestion.value.priority
  }
}

function submit() {
  if (!form.title.trim() || !form.description.trim()) {
    error.value = 'Le titre et la description sont obligatoires.'
    return
  }
  if (form.title.length > 120) {
    error.value = 'Le titre ne doit pas dépasser 120 caractères.'
    return
  }
  if (props.teams && !form.teamId) {
    error.value = "Choisissez l'équipe."
    return
  }
  error.value = ''
  emit('submit', { ...form })
}
</script>

<template>
  <form class="card" @submit.prevent="submit">
    <h2>Nouveau ticket</h2>
    <label>Titre <input v-model="form.title" maxlength="120" /></label>
    <label>Description <textarea v-model="form.description" rows="4"></textarea></label>
    <label>
      Priorité
      <select v-model="form.priority" @change="userChosePriority = true">
        <option v-for="(label, value) in PRIORITIES" :key="value" :value="value">{{ label }}</option>
      </select>
    </label>
    <p v-if="suggestion" class="hint">
      <template v-if="suggestion.priority">
        Priorité suggérée : {{ PRIORITIES[suggestion.priority] }} ({{ Math.round(suggestion.confidence * 100) }} %)
        – mots : {{ suggestion.topWords.join(', ') }}
      </template>
      <template v-else-if="suggestion.message">Suggestion indisponible</template>
      <template v-else>Pas de suggestion pour ce texte</template>
    </p>
    <label v-if="teams">
      Équipe
      <select v-model="form.teamId">
        <option v-for="team in teams" :key="team.id" :value="team.id">{{ team.name }}</option>
      </select>
    </label>
    <p v-if="error" class="error">{{ error }}</p>
    <button type="submit">Créer</button>
    <button type="button" @click="emit('cancel')">Annuler</button>
  </form>
</template>
