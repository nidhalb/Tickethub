<script setup>
import { reactive, ref } from 'vue'

const props = defineProps({
  teams: Array
})
const emit = defineEmits(['submit', 'cancel'])

const form = reactive({ title: '', description: '', priority: 'NORMAL', teamId: null })
const error = ref('')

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
      <select v-model="form.priority">
        <option value="LOW">Basse</option>
        <option value="NORMAL">Normale</option>
        <option value="HIGH">Haute</option>
        <option value="CRITICAL">Critique</option>
      </select>
    </label>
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
