import { createRouter, createWebHistory } from 'vue-router'
import type { RouteRecordRaw } from 'vue-router'

// 导入组件
import Login from '../views/Login.vue'
import Register from '../views/Register.vue'
import Home from '../views/Home.vue'
import Bookshelf from '../views/Bookshelf.vue'
import BookDetail from '../views/BookDetail.vue'
import BookReader from '../views/BookReader.vue'
import Community from '../views/Community.vue'
import PostDetail from '../views/PostDetail.vue'
import Profile from '../views/Profile.vue'
import Search from '../views/Search.vue'
import Seckill from '../views/Seckill.vue'
import SeckillDetail from '../views/SeckillDetail.vue'
import Feed from '../views/Feed.vue'
import Settings from '../views/Settings.vue'

// 路由配置
const routes: Array<RouteRecordRaw> = [
  {
    path: '/',
    redirect: '/home'
  },
  {
    path: '/login',
    name: 'Login',
    component: Login,
    meta: { requiresAuth: false }
  },
  {
    path: '/register',
    name: 'Register',
    component: Register,
    meta: { requiresAuth: false }
  },
  {
    path: '/home',
    name: 'Home',
    component: Home,
    meta: { requiresAuth: true }
  },
  {
    path: '/bookshelf',
    name: 'Bookshelf',
    component: Bookshelf,
    meta: { requiresAuth: true }
  },
  {
    path: '/book/:id',
    name: 'BookDetail',
    component: BookDetail,
    meta: { requiresAuth: true }
  },
  {
    path: '/reader/:id',
    name: 'BookReader',
    component: BookReader,
    meta: { requiresAuth: true }
  },
  {
    path: '/community',
    name: 'Community',
    component: Community,
    meta: { requiresAuth: true }
  },
  {
    path: '/post/:id',
    name: 'PostDetail',
    component: PostDetail,
    meta: { requiresAuth: true }
  },
  {
    path: '/profile/:id?',
    name: 'Profile',
    component: Profile,
    meta: { requiresAuth: true }
  },
  {
    path: '/search',
    name: 'Search',
    component: Search,
    meta: { requiresAuth: true }
  },
  {
    path: '/seckill',
    name: 'Seckill',
    component: Seckill,
    meta: { requiresAuth: true }
  },
  {
    path: '/seckill/:id',
    name: 'SeckillDetail',
    component: SeckillDetail,
    meta: { requiresAuth: true }
  },
  {
    path: '/feed',
    name: 'Feed',
    component: Feed,
    meta: { requiresAuth: true }
  },
  {
    path: '/settings',
    name: 'Settings',
    component: Settings,
    meta: { requiresAuth: true }
  }
]

// 创建路由实例
const router = createRouter({
  history: createWebHistory(),
  routes
})

// 路由守卫
router.beforeEach((to, from, next) => {
  const token = localStorage.getItem('booksphere_token')
  
  // 检查是否需要认证
  if (to.meta.requiresAuth && !token) {
    next('/login')
    return
  }
  
  // 如果已登录，访问登录/注册页则跳转到首页
  if ((to.name === 'Login' || to.name === 'Register') && token) {
    next('/home')
    return
  }
  
  next()
})

export default router