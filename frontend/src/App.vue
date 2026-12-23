<script setup lang="ts">
import { RouterView } from 'vue-router'
</script>

<template>
  <RouterView :key="$route.path === '/write' ? $route.fullPath : $route.path" />
</template>
