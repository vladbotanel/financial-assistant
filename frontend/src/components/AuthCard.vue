<script setup>
defineProps({ title: String, subtitle: String })
</script>

<template>
  <div class="auth-page">
    <v-card class="auth-card pa-2" elevation="3">
      <div class="d-flex align-center pa-4 pb-0">
        <v-avatar color="primary" size="44" class="mr-3"><v-icon>mdi-finance</v-icon></v-avatar>
        <div>
          <div class="text-h6 font-weight-bold">{{ title }}</div>
          <div class="text-body-2 text-medium-emphasis">{{ subtitle }}</div>
        </div>
      </div>
      <v-card-text><slot /></v-card-text>
    </v-card>
  </div>
</template>

<style scoped>
.auth-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 24px;
}
.auth-card {
  width: 100%;
  max-width: 420px;
}
</style>
