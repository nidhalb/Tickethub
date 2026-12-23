<script setup>
import { reactive, ref } from 'vue'

const props = defineProps({
  member: Object,
  canChooseRole: Boolean
})
const emit = defineEmits(['submit', 'cancel'])

const isNew = !props.member
const [firstName, ...rest] = (props.member?.name || '').split(' ')

const form = reactive({
  username: '',
  email: '',
  firstName: props.member ? firstName : '',
  lastName: props.member ? rest.join(' ') : '',
  appRole: props.member?.appRole || 'AGENT',
  businessRole: props.member?.businessRole || 'SUPPORT',
  canDeleteTickets: props.member?.canDeleteTickets || false
})
const error = ref('')

function submit() {
  const required = isNew ? [form.username, form.email, form.firstName, form.lastName] : [form.firstName, form.lastName]
  if (required.some((value) => !value.trim())) {
    error.value = 'Tous les champs sont obligatoires.'
    return
  }
  error.value = ''
  emit('submit', { ...form })
}
</script>

<template>
  <form class="card" @submit.prevent="submit">
    <h2>{{ isNew ? 'Ajouter un membre' : 'Modifier ' + member.name }}</h2>
    <template v-if="isNew">
      <label>Identifiant <input v-model="form.username" maxlength="50" /></label>
      <label>Email <input v-model="form.email" type="email" /></label>
    </template>
    <label>Prénom <input v-model="form.firstName" maxlength="70" /></label>
    <label>Nom <input v-model="form.lastName" maxlength="70" /></label>
    <label v-if="canChooseRole">
      Rôle applicatif
      <select v-model="form.appRole">
        <option value="AGENT">Agent</option>
        <option value="TEAM_ADMIN">Team Admin</option>
      </select>
    </label>
    <label>
      Rôle métier
      <select v-model="form.businessRole">
        <option value="TECHNICIAN">Technicien</option>
        <option value="SUPPORT">Support</option>
        <option value="ANALYST">Analyste</option>
      </select>
    </label>
    <label class="checkbox">
      <input v-model="form.canDeleteTickets" type="checkbox" /> Peut supprimer des tickets
    </label>
    <p v-if="error" class="error">{{ error }}</p>
    <button type="submit">{{ isNew ? 'Ajouter' : 'Enregistrer' }}</button>
    <button type="button" @click="emit('cancel')">Annuler</button>
  </form>
</template>
