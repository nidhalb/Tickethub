<script setup>
import { user } from '../user'

const me = user.me
</script>

<template>
  <h1>Mon profil</h1>
  <div class="card">
    <p><b>Nom :</b> {{ me.name }}</p>
    <p><b>Identifiant :</b> {{ me.username }}</p>
    <p><b>Email :</b> {{ me.email }}</p>
    <p><b>Rôle :</b> {{ me.roles.join(', ') }}</p>
    <p v-if="me.businessRole"><b>Rôle métier :</b> {{ me.businessRole }}</p>
    <p v-if="me.team"><b>Équipe :</b> {{ me.team.name }}</p>
    <p v-if="me.permissions.length"><b>Permissions :</b> {{ me.permissions.join(', ') }}</p>
  </div>
</template>
