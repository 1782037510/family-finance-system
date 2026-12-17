<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useUserStore } from '@/stores/user'
import MenuItem from './MenuItem.vue'

const store = useUserStore()
const router = useRouter()
const route = useRoute()

const activeMenu = computed(() => route.path)
const pageTitle = computed(() => (route.meta.title as string) || '')

// 窄屏（笔记本分屏、平板）自动收起侧栏文字，只留图标，保证内容区不被挤没
const narrow = ref(false)
const asideWidth = computed(() => (narrow.value ? '64px' : '220px'))

function syncWidth() {
  narrow.value = window.innerWidth < 900
}

onMounted(() => {
  syncWidth()
  window.addEventListener('resize', syncWidth)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', syncWidth)
})

async function handleCommand(command: string) {
  if (command !== 'logout') return
  try {
    await ElMessageBox.confirm('确定要退出登录吗？', '提示', { type: 'warning' })
  } catch {
    return
  }
  await store.logout()
  ElMessage.success('已退出登录')
  router.push('/login')
}
</script>

<template>
  <el-container class="layout">
    <el-aside :width="asideWidth" class="aside">
      <div class="logo" role="img" aria-label="家庭财务系统">
        <el-icon><Wallet /></el-icon>
        <span v-show="!narrow">家庭财务系统</span>
      </div>
      <el-menu
        :default-active="activeMenu"
        router
        :collapse="narrow"
        :collapse-transition="false"
        background-color="#1f2d3d"
        text-color="#c0c4cc"
        active-text-color="#409eff"
        class="menu"
        aria-label="主导航"
      >
        <MenuItem v-for="menu in store.menus" :key="menu.id" :menu="menu" />
      </el-menu>
    </el-aside>

    <el-container>
      <el-header class="header">
        <span class="page-title">{{ pageTitle }}</span>
        <el-dropdown @command="handleCommand">
          <span class="user-info" role="button" tabindex="0" aria-label="用户菜单，可退出登录">
            <el-icon><UserFilled /></el-icon>
            {{ store.nickname }}
            <el-tag size="small" type="info" class="role-tag">{{ store.roleName }}</el-tag>
            <el-icon><ArrowDown /></el-icon>
          </span>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item command="logout">退出登录</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </el-header>

      <el-main class="main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<style scoped>
.layout {
  height: 100%;
}

.aside {
  background-color: #1f2d3d;
  display: flex;
  flex-direction: column;
}

.logo {
  height: 60px;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  color: #fff;
  font-size: 17px;
  font-weight: 600;
  border-bottom: 1px solid #2c3e50;
}

.menu {
  border-right: none;
  flex: 1;
  overflow-y: auto;
}

.header {
  background: #fff;
  display: flex;
  align-items: center;
  justify-content: space-between;
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.06);
  padding: 0 20px;
}

.page-title {
  font-size: 17px;
  font-weight: 600;
  color: #303133;
}

.user-info {
  display: flex;
  align-items: center;
  gap: 6px;
  cursor: pointer;
  color: #303133;
  outline: none;
}

.role-tag {
  margin: 0 4px;
}

.main {
  padding: 16px;
  background: #f5f7fa;
  overflow-y: auto;
}
</style>
