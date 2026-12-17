<script setup>
defineProps({
  title: String,
  value: String,
  icon: String,
  color: { type: String, default: 'primary' },
  subtitle: String,
})
</script>

<template>
  <v-card class="h-100">
    <v-card-text class="d-flex align-center">
      <v-avatar :color="color" variant="tonal" size="48" class="mr-4">
        <v-icon>{{ icon }}</v-icon>
      </v-avatar>
      <div>
        <div class="text-caption text-medium-emphasis">{{ title }}</div>
        <div class="text-h6 font-weight-bold">{{ value }}</div>
        <div v-if="subtitle" class="text-caption text-medium-emphasis">{{ subtitle }}</div>
      </div>
    </v-card-text>
  </v-card>
</template>
