import { createRouter, createWebHistory } from 'vue-router'

/**
 * 路由说明：
 * 菜单由后端 RBAC 返回并动态渲染（侧边栏），路由表按业务页面静态注册。
 * 未实现的页面统一走 placeholder，保证菜单点得动、不报错。
 */
const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/login',
      component: () => import('@/views/login/index.vue'),
      meta: { title: '登录', public: true }
    },
    {
      path: '/',
      component: () => import('@/layout/index.vue'),
      redirect: '/dashboard',
      children: [
        {
          path: 'dashboard',
          component: () => import('@/views/dashboard/index.vue'),
          meta: { title: '财务看板' }
        },
        {
          path: 'bill',
          component: () => import('@/views/bill/index.vue'),
          meta: { title: '收支账单' }
        },
        {
          path: 'category',
          component: () => import('@/views/category/index.vue'),
          meta: { title: '分类预算' }
        },
        {
          path: 'accountBook',
          component: () => import('@/views/accountBook/index.vue'),
          meta: { title: '账套管理' }
        },
        {
          path: 'reimbursement',
          component: () => import('@/views/reimbursement/index.vue'),
          meta: { title: '报销管理' }
        },
        {
          path: 'report',
          component: () => import('@/views/report/index.vue'),
          meta: { title: '报表统计' }
        },
        {
          path: 'system/user',
          component: () => import('@/views/system/user/index.vue'),
          meta: { title: '用户管理' }
        },
        {
          path: 'system/role',
          component: () => import('@/views/system/role/index.vue'),
          meta: { title: '角色管理' }
        },
        {
          path: 'system/log',
          component: () => import('@/views/system/log/index.vue'),
          meta: { title: '审计日志' }
        }
      ]
    },
    {
      path: '/:pathMatch(.*)*',
      redirect: '/dashboard'
    }
  ]
})

router.beforeEach((to) => {
  const token = localStorage.getItem('finance_token')
  if (!to.meta.public && !token) {
    return { path: '/login' }
  }
  if (to.path === '/login' && token) {
    return { path: '/dashboard' }
  }
  return true
})

export default router
