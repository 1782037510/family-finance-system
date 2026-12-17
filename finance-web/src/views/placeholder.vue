<script setup lang="ts">
import { useRoute } from 'vue-router'

const route = useRoute()
</script>

<template>
  <div class="card placeholder">
    <el-empty :description="`「${route.meta.title}」页面正在建设中`">
      <el-text type="info">后端接口已就绪，前端页面将在后续阶段补齐</el-text>
    </el-empty>
  </div>
</template>

<style scoped>
.placeholder {
  min-height: 400px;
  display: flex;
  align-items: center;
  justify-content: center;
}
</style>
