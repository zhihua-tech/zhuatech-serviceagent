/* Copyright 2026 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ */
import {createRouter,createWebHistory} from 'vue-router';import LoginView from '../views/LoginView.vue';import ShopfloorDashboard from '../views/shopfloor/ShopfloorDashboard.vue';import OperationReport from '../views/shopfloor/OperationReport.vue';import AdminDashboard from '../views/admin/AdminDashboard.vue';import WorkOrderList from '../views/admin/WorkOrderList.vue';import ModulePage from '../views/ModulePage.vue'

import ExecutionWorkspace from '../execution/ExecutionWorkspace.vue'
const demo=import.meta.env.VITE_DEMO_MODE==='true'

/** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
function screen(path,component,mode,topic){
  return {
    path,
    component:demo?component:ExecutionWorkspace,
    props:demo ? (route => ({mode,module:route.params.module})) : {mode,topic}
  }
}
const routes=[
  {path:'/',redirect:'/login'},
  {path:'/login',component:LoginView},
  screen('/shopfloor',ShopfloorDashboard,'shopfloor','summary'),
  screen('/shopfloor/report',OperationReport,'shopfloor','report'),
  screen('/shopfloor/:module',ModulePage,'shopfloor','list'),
  screen('/admin',AdminDashboard,'admin','summary'),
  screen('/admin/work-orders',WorkOrderList,'admin','list'),
  screen('/admin/:module',ModulePage,'admin','list'),
  {path:'/:pathMatch(.*)*',redirect:'/login'}
]
const router=createRouter({history:createWebHistory(),routes})
router.beforeEach(to=>{
  if(to.path==='/login'||demo)return true
  const token=localStorage.getItem('zhuatech-serviceagent-token')
  if(!token||token==='demo-token')return '/login'
  try {
    const identity=JSON.parse(localStorage.getItem('zhuatech-serviceagent-user')||'null')
    if(!identity?.role)return '/login'
    if (to.path.startsWith('/admin') && identity.role==='DOMAIN_USER')return '/shopfloor'
    if (to.path.startsWith('/shopfloor') && !['DOMAIN_USER','ADMIN'].includes(identity.role))return '/admin'
    return true
  } catch {return '/login'}
})
export default router
