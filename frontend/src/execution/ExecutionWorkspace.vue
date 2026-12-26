<!-- 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 -->
<script setup>
import {ref, reactive, computed, onMounted, onBeforeUnmount, nextTick} from 'vue'
import {useRouter} from 'vue-router'
import {domain} from '../config/domain'
import {useAuthStore} from '../stores/auth'
import http from '../api/http'
import {amendment,movements,labels, roleNames, filters, filterArgs, writable, preparePlan, prepareReport, submissionKey, message, showTime} from './execution.mjs'
import './execution.css'

const toolSlot=ref(null)
const caseLabels={OPEN:'待处理', RETURNED:'已退回', PENDING:'待复核', CLOSED:'已办结'}
/** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
function sourceUrl(row) {
  const params=new URLSearchParams({no:row.no,unit:row.unitCode,task:String(row.id)})
  return '/operations.html?'+params.toString()+'#desk'
}
const props=defineProps({mode:{type:String,default:'admin'},topic:{type:String,default:''}})
const router=useRouter(), auth=useAuthStore()
const base='/execution/orders'
const form=reactive(filters())
const applied=ref(filters())
const queue=ref(null), view=ref(null), busy=ref(false), saving=ref(false), issue=ref(''), success=ref('')
const dialog=ref(null), drawer=ref(''), feedback=ref(''), uncertain=ref(false)
const creation=ref({}), entry=ref({}), receipt=ref(null), lastAttempt=ref(null)
const actor=computed(()=>queue.value?.user||auth.user?.username||'')
const field=computed(()=>queue.value?.role==='DOMAIN_USER'||props.mode==='shopfloor')
const items=computed(()=>queue.value?.items||[])
const stats=computed(()=>queue.value?.stats||{})
const pending=computed(()=>Math.max(0,Number(stats.value.planned||0)-Number(stats.value.done||0)))
const pages=computed(()=>Math.max(1,Math.ceil((stats.value.total||0)/(queue.value?.size||25))))
const details=computed(()=>view.value?.item)
const heading=computed(()=>props.topic==='report'?domain.reportAction:
  props.topic==='list'?domain.recordName+'台账':field.value?domain.fieldTitle:domain.adminTitle)
const indicators=computed(()=>[
  [domain.recordName+'数',stats.value.total||0,'其中已完成 '+(stats.value.finished||0)],
  [domain.planName,stats.value.planned||0,'尚余 '+pending.value+' '+domain.unitLabel],
  [domain.doneName,stats.value.done||0,stats.value.planned?'完成率 '+(100*stats.value.done/stats.value.planned).toFixed(1)+'%':'暂无计划量'],
  [domain.exceptionName,stats.value.issues||0,'单独累计，不抵扣计划量'],
  ['已逾期',stats.value.overdue||0,'截止日已过且未完成']
])
const options=computed(()=>Array.isArray(domain.steps)?domain.steps:[])
const home=computed(()=>queue.value?.role==='DOMAIN_USER'?'/shopfloor':'/admin')
const formatter=new Intl.NumberFormat('zh-CN')
let generation=0, controller=null
const initialSession=localStorage.getItem('zhuatech-serviceagent-token')

/** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
function leave() {
  generation++
  controller?.abort()
  queue.value=view.value=lastAttempt.value=receipt.value=null
  entry.value=creation.value={}
  issue.value=success.value=feedback.value=''
  if (dialog.value?.open)dialog.value.close()
  auth.logout()
  router.replace('/login')
}

/** 异步响应不能跨账号或跨页面回填。上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
async function api(path, payload, signal) {
  if (!initialSession || initialSession!==localStorage.getItem('zhuatech-serviceagent-token')) {
    leave()
    throw new Error('会话已变化，请重新登录')
  }
  try {
    const reply=await http.request({method:payload?'post':'get',url:base+path,signal,
      data:payload||undefined,timeout:15000})
    if (initialSession!==localStorage.getItem('zhuatech-serviceagent-token')) {
      leave()
      throw new Error('账号已变化，请重新登录')
    }
    if (!reply.data?.success) throw new Error(reply.data?.message||'服务返回无效')
    return reply.data.data
  } catch (error) {
    if (error.response?.status===401) leave()
    throw error
  }
}

/** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
async function load(page=1, reset=true) {
  const seq=++generation
  controller?.abort()
  controller=new AbortController()
  busy.value=true; issue.value=''
  try {
    const filter=filterArgs({...(reset?form:applied.value),page})
    const args=new URLSearchParams(filter)
    const data=await api('?'+args.toString(),null,controller.signal)
    if (seq!==generation) return
    if (!data.items.length && page>1) return load(1,reset)
    queue.value=data
    applied.value=filter
  } catch (err) {
    if (seq===generation) {
      issue.value=message(err)
      if (err.response || !queue.value)queue.value=null
    }
  } finally {
    if (seq===generation)busy.value=false
  }
}

/** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
function reset() {
  Object.assign(form,filters())
  success.value=''
  return load()
}

/** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
function show(mode) {
  feedback.value=''
  drawer.value=mode
  if(!dialog.value.open)dialog.value.showModal()
  nextTick(()=>{dialog.value.scrollTop=0})
}

/** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
function close() {
  if(saving.value)return
  dialog.value.close()
  view.value=null
  changeForm.value=null
  changeResult.value=''
  drawer.value=''
  lastAttempt.value=null
  uncertain.value=false
  creation.value={}
  entry.value={}
}

/** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
function begin() {
  if (!queue.value?.mayPlan)return
  creation.value={record:'',subject:'',name:'',unit:queue.value.units.length===1?queue.value.units[0].code:'',
    date:queue.value.today,plan:'',version:''}
  show('plan')
}

/** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
async function create() {
  if(saving.value)return
  saving.value=true
  feedback.value=''
  try {
    const payload=preparePlan(creation.value)
    const result=await api('',payload)
    saving.value=false
    close()
    Object.assign(form,filters(),{q:payload.record})
    receipt.value=null
    success.value=payload.record+' 已下达'
    await load()
    await inspect(result.id)
  } catch (error) {
    feedback.value=message(error)
  } finally {saving.value=false}
}

/** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
async function inspect(id, index=1, editing=false) {
  if (saving.value || busy.value) return
  const seq=++generation
  controller?.abort()
  controller=new AbortController()
  issue.value=feedback.value=''
  busy.value=true
  try {
    const detail=await api('/'+id+'?page='+index,null,controller.signal)
    if(seq!==generation)return
    if (editing && (!detail.mayReport || !writable(detail.item))) {
      throw new Error('该任务状态已变化，请重新打开')
    }
    changeForm.value=null
    changeResult.value=''
    view.value=detail
    show(editing?'report':'detail')
    if (editing) newEntry()
  } catch (error) {
    if(seq===generation) {
      if(dialog.value.open) feedback.value=message(error)
      else issue.value=message(error)
    }
  } finally {if(seq===generation)busy.value=false}
}

/** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
function newEntry() {
  entry.value={step:'',good:'',issues:'0',note:''}
  uncertain.value=false
  lastAttempt.value=null
  show('report')
}

/** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
async function submit() {
  if(saving.value || !details.value || !view.value.mayReport)return
  const task=details.value
  feedback.value=''
  saving.value=true
  try {
    const payload=lastAttempt.value || {...prepareReport(entry.value,task,submissionKey()),revision:view.value.revision}
    lastAttempt.value=payload
    const result=await api('/'+task.id+'/reports',payload)
    receipt.value=result
    success.value=(result.replayed?'已找回原回执 · ':'提交成功 · ')+result.record
    saving.value=false
    close()
    await load(applied.value.page,false)
    if(queue.value)await inspect(task.id)
  } catch(error) {
    if (lastAttempt.value && (!error.response || error.response.status>=500)) {
      uncertain.value=true
      feedback.value='未收到结果。请保留原提交号重试，或关闭后核对历史记录：'+lastAttempt.value.key
    } else {
      lastAttempt.value=null
      uncertain.value=false
      feedback.value=message(error)
    }
  } finally {saving.value=false}
}

/** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
function switchSession(e) {
  if(e.key===null||e.key==='zhuatech-serviceagent-token') {
    generation++
    controller?.abort()
    if (dialog.value?.open)dialog.value.close()
    queue.value=view.value=lastAttempt.value=receipt.value=null
    entry.value=creation.value={}
    router.replace('/login')
  }
}
onMounted(()=>{
  const host=document.getElementById('zhuatech-practical-workbench')
  if(host&&toolSlot.value){
    toolSlot.value.hidden=false
    host.hidden=false
    toolSlot.value.append(host)
  }
  window.addEventListener('storage',switchSession)

  load()
})
onBeforeUnmount(()=>{
  const host=document.getElementById('zhuatech-practical-workbench')
  if(host&&host.parentNode===toolSlot.value){
    host.hidden=true
    document.body.appendChild(host)
  }
  generation++
  controller?.abort()
  window.removeEventListener('storage',switchSession)
})
const changeForm=ref(null), changeActions=ref(null), changeResult=ref('')
const olderRevision=computed(()=>view.value?.changes?.at(-1)?.revision||0)

/** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
function changeMode(action) {
  if (busy.value||saving.value)return
  feedback.value=changeResult.value=''
  if(!action) { changeForm.value=null; return }
  changeForm.value={action,note:'',plan:String(details.value.plan),date:details.value.date}
  nextTick(()=>changeActions.value?.querySelector('input')?.focus())
}

/** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
async function saveChange() {
  if(saving.value||busy.value||!view.value?.mayPlan||!changeForm.value)return
  const task=details.value, draft=changeForm.value
  saving.value=true
  feedback.value=''
  try {
    const body=amendment(draft,task,view.value.revision,queue.value.today)
    const saved=await api('/'+task.id+'/interventions',body)
    if(draft!==changeForm.value||!dialog.value?.open)return
    saving.value=false
    close()
    success.value=task.no+' · '+movements[body.action]+'已生效'
    await load(applied.value.page,false)
    if(queue.value) {
      await inspect(task.id)
      if(details.value?.id===task.id)changeResult.value='已保存变更记录 #'+saved.revision
    }
  } catch(err) {
    if(changeForm.value===draft)feedback.value=!err.response&&err.request?
      '未收到确认，请刷新详情核对最新状态。':message(err)
  } finally {saving.value=false}
}

/** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
async function moreChanges() {
  if(busy.value||saving.value||olderRevision.value<=1)return
  const current=view.value
  busy.value=true
  feedback.value=''
  try {
    const data=await api('/'+current.item.id+'/interventions?before='+olderRevision.value)
    if(view.value===current)current.changes.push(...data)
  } catch(err) {
    if(view.value===current)feedback.value=message(err)
  } finally{busy.value=false}
}

</script>

<template>
  <div class="ex-shell">
    <header>
      <div class="ex-brand"><b>{{domain.code}}</b><strong>{{domain.systemName}}</strong></div>
      <div class="ex-person"><span>{{actor}} · {{roleNames[queue?.role]||'核对身份'}}</span><button @click="leave">退出</button></div>
    </header>
    <div class="ex-body">
      <nav aria-label="业务导航">
        <strong>{{field?domain.fieldWorkspace:domain.workspace}}</strong>
        <router-link :to="home" active-class="" exact-active-class="is-current">工作总览</router-link>
        <router-link v-if="queue?.mayPlan||queue?.role==='QUALITY'"  to="/admin/work-orders" active-class="is-current">{{domain.recordName}}台账</router-link>
        <router-link v-if="queue?.mayReport" to="/shopfloor/report" active-class="is-current">{{domain.reportAction}}</router-link>
        <h3>核算与复核</h3>
        <a href="/operations.html">业务核算</a>
        <a href="/comparison.html">输入对照</a>
        <a href="/operations.html#desk">异常台账</a>
        <span ref="toolSlot" class="workbench-slot" hidden></span>
        <a class="ex-corp"  href="https://www.zhuatech.cn/" target="_blank" rel="noopener">知华科技</a>
      </nav>
      <main>
        <div class="ex-top">
          <div><small>{{ domain.code }} / 业务执行</small><h1>{{heading}}</h1></div>
          <div class="ex-controls">
            <button :disabled="busy" @click="load(queue?.page||1,false)">刷新</button>
            <button v-if="queue?.mayPlan" class="ex-primary" :disabled="busy" @click="begin">新建{{domain.recordName}}</button>
          </div>
        </div>
        <div v-if="success" role="status" class="ex-success">{{success}}
          <span v-if="receipt"> · 回执 {{receipt.key}}</span>
          <button @click="success='';receipt=null">收起</button>
        </div>
        <p v-if="issue" role="alert" class="ex-failure">{{issue}} <button @click="reset">重新加载</button></p>
        <div v-if="!queue" class="ex-empty">{{busy?'正在获取可见任务…':'当前无可展示的数据'}}</div>
        <template v-if="queue">
          <div class="ex-ledger">
            <div v-for="(m,i) in indicators" :key="i">
              <span>{{m[0]}}</span>
              <strong :class="{danger:i===4&&m[1]>0}">{{typeof m[1]==='number'?formatter.format(m[1]):m[1]}}</strong>
              <small>{{m[2]}}</small>
            </div>
          </div>
          <section class="ex-list">
            <div class="ex-title">
              <h2>{{domain.recordName}}明细</h2>
              <span>{{queue.today}} · {{queue.units.length}} 个可见部门</span>
            </div>
            <form class="ex-filters" @submit.prevent="load()">
              <input v-model.trim="form.q" aria-label="搜索编号、代码或名称" placeholder="编号、代码或名称" maxlength="96">
              <select v-model="form.unit" aria-label="部门">
                <option value="">全部可见部门</option>
                <option v-for="u in queue.units" :key="u.code" :value="u.code">{{u.name}}</option>
              </select>
              <select v-model="form.state" aria-label="状态">
                <option value="ALL">全部状态</option>
                <option v-for="(v,k) in labels" :key="k" :value="k">{{v}}</option>
              </select>
              <label>截止日 <input aria-label="开始日期" type="date" min="1900-01-01" max="2200-12-31" v-model="form.from"></label>
              <label>至 <input aria-label="结束日期" type="date" min="1900-01-01" max="2200-12-31" v-model="form.to"></label>
              <label><input type="checkbox" v-model="form.late">仅逾期</label>
              <button type="submit" :disabled="busy" class="ex-primary">查询</button>
              <button :disabled="busy" type="button" @click="reset">重置</button>
            </form>
            <div class="ex-table" :aria-busy="busy">
              <table>
                <thead><tr><th>{{domain.recordName}}编号</th><th>{{domain.itemName}}</th><th>{{domain.unitName}}</th>
                  <th>{{domain.planName}}</th><th>{{domain.doneName}}</th><th>{{domain.exceptionName}}</th>
                  <th>进度</th><th>截止日期</th><th>状态</th><th>操作</th></tr></thead>
                <tbody>
                  <tr v-for="r in items" :key="r.id">
                    <td><button class="ex-link" @click="inspect(r.id)">{{r.no}}</button><small>{{r.version||'—'}}</small></td>
                    <td><b>{{r.name}}</b><small>{{r.code}}</small></td>
                    <td>{{r.unit}}<small>{{r.team}}</small></td>
                    <td>{{formatter.format(r.plan)}}</td><td>{{formatter.format(r.done)}}</td><td>{{formatter.format(r.issues)}}</td>
                    <td><progress :value="r.progress" max="100"></progress> {{r.progress}}%</td>
                    <td :class="{danger:r.overdue}">{{r.date}}<small v-if="r.overdue" class="danger">已逾期</small></td>
                    <td><span class="ex-dot" :data-state="r.state">{{labels[r.state]}}</span></td>
                    <td><button class="ex-link" :disabled="busy" @click="inspect(r.id)">详情</button>
                      <button class="ex-link" v-if="queue.mayReport&&writable(r)" :disabled="busy" @click="inspect(r.id,1,true)">{{domain.reportAction}}</button>
                    </td>
                  </tr>
                  <tr v-if="!items.length"><td class="ex-empty" colspan="10">{{busy?'正在加载…':'没有符合条件的记录'}}</td></tr>
                </tbody>
              </table>
            </div>
            <div class="ex-pager">
              <span>共 {{stats.total}} 条 · 每页 {{queue.size}} 条</span>
              <button :disabled="queue.page<=1||busy" @click="load(queue.page-1,false)">上一页</button>
              <b>{{queue.page}} / {{pages}}</b>
              <button :disabled="queue.page>=pages||busy" @click="load(queue.page+1,false)">下一页</button>
            </div>
          </section>
        </template>
      </main>
    </div>

<dialog ref="dialog" class="ex-dialog" aria-labelledby="exec-title"
      @cancel.prevent="close" @close="drawer=''">
      <div class="ex-dialog-head">
        <h2 id="exec-title">{{drawer==='plan'?'新建'+domain.recordName:drawer==='report'?domain.reportAction:'任务详情'}} {{details?.no||''}}</h2>
        <button :disabled="saving||busy" @click="close">关闭</button>
      </div>
      <div class="ex-content">
        <div v-if="drawer==='plan'">
          <form class="ex-grid" @submit.prevent="create">
            <label>业务编号 *<input v-model.trim="creation.record" maxlength="32" placeholder="唯一业务编号" required></label>
            <label>{{domain.unitName}} *<select v-model="creation.unit" required>
              <option value="" disabled>选择所属部门</option>
              <option v-for="u in queue.units" :key="u.code" :value="u.code">{{u.name}} · {{u.code}}</option>
            </select></label>
            <label>业务代码 *<input v-model.trim="creation.subject" required maxlength="40"></label>
            <label>版本标识<input v-model.trim="creation.version" maxlength="40"></label>
            <label class="ex-wide">{{domain.itemName}} *<input v-model.trim="creation.name" required maxlength="120"></label>
            <label>{{domain.planName}}（{{domain.unitLabel}}） *<input v-model="creation.plan" type="text" inputmode="numeric" required maxlength="10"></label>
            <label>截止日期 *<input v-model="creation.date" type="date" :min="queue.today" max="2200-12-31" required></label>
            <p class="ex-wide">确认后生成已下达记录，所属部门可见。请核对计划数量和部门。</p>
            <div class="ex-footer ex-wide"><button type="button" @click="close" :disabled="saving">取消</button>
              <button class="ex-primary" :disabled="saving">{{saving?'正在创建…':'确认下达'}}</button></div>
          </form>
        </div>
        <template v-else-if="details">
          <h3>{{details.name}}</h3>
          <div class="ex-description">
            <span>{{details.code}}</span><span>{{details.unit}} · {{details.team}}</span>
            <span>{{labels[details.state]}}</span><span>截止 {{details.date}}</span>
          </div>
          <div class="ex-progress">
            <b>{{domain.doneName}} {{details.done}} / {{details.plan}}</b>
            <span>{{domain.exceptionName}} {{details.issues}}</span>
            <span>剩余 <b>{{details.plan-details.done}}</b> {{domain.unitLabel}}</span>
          </div>
          <form v-if="drawer==='report'" class="ex-grid" @submit.prevent="submit">
            <fieldset class="ex-wide ex-grid" :disabled="saving||uncertain">
              <label class="ex-wide">处理步骤 *
                <select v-model="entry.step" required>
                  <option value="" disabled>请选择处理步骤</option>
                  <option v-for="step in options" :key="step" :value="step">{{step}}</option>
                </select>
              </label>
              <label>本次{{domain.doneName}} *
                <input v-model.trim="entry.good" required type="text" inputmode="numeric" maxlength="10" :placeholder="'最多 '+(details.plan-details.done)">
              </label>
              <label>本次{{domain.exceptionName}} *
                <input v-model.trim="entry.issues" required type="text" inputmode="numeric" maxlength="10">
              </label>
              <label class="ex-wide">处理说明
                <textarea v-model="entry.note" rows="3" maxlength="200" :placeholder="domain.reportPlaceholder"></textarea>
              </label>
            </fieldset>
            <p class="ex-wide">本次完成量累加到进度，异常量单独统计。提交后将写入处理历史。</p>
            <div class="ex-footer ex-wide">
              <button type="button" :disabled="busy||saving" @click="inspect(details.id)">返回详情</button>
              <button type="submit" :disabled="saving||busy" class="ex-primary">
                {{saving?'提交中…':uncertain?'使用原提交号重试':'确认提交'}}
              </button>
            </div>
          </form>
          <template v-else>
<section class="ex-controls" v-if="view.revision || (view.mayPlan&&details.state!=='COMPLETED')" aria-label="执行变更">
              <div class="ex-title">
                <h3>执行变更 · {{view.revision}}</h3>
                <div v-if="view.mayPlan&&!changeForm">
                  <button v-if="writable(details)" :disabled="busy" @click="changeMode('PAUSE')">暂停执行</button>
                  <template v-if="details.state==='PAUSED'">
                    <button :disabled="busy" @click="changeMode('REPLAN')">调整计划</button>
                    <button :disabled="busy" class="ex-primary" @click="changeMode('RESUME')">恢复执行</button>
                  </template>
                </div>
              </div>
              <p v-if="changeResult" class="ex-success" role="status">{{changeResult}}</p>
              <form v-if="changeForm" class="ex-grid ex-adjust" ref="changeActions" @submit.prevent="saveChange">
                <p class="ex-wide" v-if="changeForm.action==='PAUSE'">暂停后，经办人暂时无法提交处理结果。</p>
                <p class="ex-wide" v-if="changeForm.action==='RESUME'">恢复后可继续提交，剩余 {{details.plan-details.done}} {{domain.unitLabel}}。</p>
                <template v-if="changeForm.action==='REPLAN'">
                  <label>计划量 *（已完成 {{details.done}}）
                    <input v-model.trim="changeForm.plan" required inputmode="numeric" maxlength="10" :disabled="saving">
                  </label>
                  <label>截止日期 *
                    <input v-model="changeForm.date" type="date" :min="queue.today" max="2200-12-31" required :disabled="saving">
                  </label>
                  <p class="ex-wide">保存后仍为暂停状态。确认新计划无误后，选择“恢复执行”。</p>
                </template>
                <label class="ex-wide">变更原因 *
                  <input v-model="changeForm.note" required minlength="4" maxlength="200" :disabled="saving" placeholder="请填写本次调整的业务原因">
                </label>
                <div class="ex-footer ex-wide">
                  <button type="button" :disabled="saving" @click="changeMode('')">取消</button>
                  <button class="ex-primary" type="submit" :disabled="busy||saving">{{saving?'保存中…':'确认'+movements[changeForm.action]}}</button>
                </div>
              </form>
              <ol class="ex-history" v-if="view.changes?.length">
                <li v-for="e in view.changes" :key="e.revision">
                  <div><b>#{{e.revision}}　{{movements[e.action]}}</b><small>{{e.actor}} · {{new Date(e.at).toLocaleString('zh-CN',{timeZone:'Asia/Shanghai',hour12:false})}}</small></div>
                  <p v-if="e.action==='REPLAN'">计划量 {{e.oldPlan}} → {{e.newPlan}}　截止日 {{e.oldDue}} → {{e.newDue}}</p>
                  <p v-else>{{labels[e.before]}} → {{labels[e.after]}}</p>
                  <p>{{e.note}}</p>
                </li>
              </ol>
              <button class="ex-link" v-if="olderRevision>1" :disabled="busy||saving" @click="moreChanges">查看更早变更</button>
            </section>

            <div class="ex-title">
              <h3>关联业务核算</h3>
              <a class="ex-link" :href="sourceUrl(details)" target="_blank" rel="noopener noreferrer">核对本单</a>
            </div>
            <div v-if="view.exceptions?.length" class="ex-related">
              <a v-for="c in view.exceptions" :key="c.ref"
                 :href="'/operations.html#desk/'+c.ref" target="_blank" rel="noopener noreferrer">
                <span>{{ c.asOf }} · {{caseLabels[c.state]}}</span>
                <span>{{c.owner}} · 截止 {{c.due}}</span>
                <span>版本 {{c.revision}}　查看异常</span>
              </a>
            </div>
            <p class="ex-hint" v-else>本部门此编号暂无可见异常</p>
            <p v-if="view.exceptions?.length===20" class="ex-hint">优先列出 20 条未办结和最近记录，完整历史请在异常台账查询。</p>

            <div class="ex-title">
              <h3>处理历史 · {{view.total}}</h3>
              <button v-if="!changeForm&&view.mayReport&&writable(details)" :disabled="busy" class="ex-primary" @click="newEntry">{{domain.reportAction}}</button>
            </div>
            <p v-if="receipt?.record===details.no" class="ex-success">提交已确认 · {{receipt.key}}</p>
            <p v-if="!view.total" class="ex-empty">暂无处理明细</p>
            <ol class="ex-history" v-else>
              <li v-for="e in view.events" :key="e.id">
                <div><b>{{e.step}}</b><small>{{e.who}} · {{showTime(e.time)}}</small></div>
                <p>{{domain.doneName}} +{{e.done}}　{{domain.exceptionName}} +{{e.issues}}</p>
                <p v-if="e.note">{{e.note}}</p>
              </li>
            </ol>
            <div v-if="!changeForm&&view.total>view.size" class="ex-pager">
              <button :disabled="busy||view.page===1" @click="inspect(details.id,view.page-1)">上一页</button>
              <b>第 {{view.page}} 页</b>
              <button :disabled="busy||view.page*view.size>=view.total" @click="inspect(details.id,view.page+1)">下一页</button>
            </div>
          </template>
        </template>
      </div>
      <div v-if="feedback" class="ex-failure" role="alert">{{feedback}}</div>
    </dialog>
  </div>
</template>
