/* 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
import {test} from 'node:test'
import assert from 'node:assert/strict'
import {filters,filterArgs,writable,prepareReport,preparePlan,submissionKey,showTime,labels} from '../src/execution/execution.mjs'

const base={id:23,state:'RUNNING',plan:15,done:10,issues:3}
const row={step:' 问题澄清 ',good:'5',issues:'2',note:' 凭证编号 QA-10 '}
const key='2eac77f8-6f6a-42fb-b849-a9f071b8f0d5'

test('按剩余量校验，固定原进度和状态，保留可重试请求号',()=>{
  const data=prepareReport(row,base,key)
  assert.equal(data.good,5)
  assert.equal(data.issues,2)
  assert.equal(data.key,key)
  assert.equal(data.expectedDone,base.done)
  assert.equal(data.expectedIssues,base.issues)
  assert.equal(data.expectedState,base.state)
  assert.deepEqual(prepareReport({...row},base,key),data)
  assert.throws(()=>prepareReport(row,{...base,done:11},key))
  assert.equal(base.done,10)
})
test('暂停和完成任务不允许反馈',()=>{
  for(const state of ['PAUSED','COMPLETED','UNKNOWN','']){
    assert.equal(writable({...base,state}),false)
    assert.throws(()=>prepareReport(row,{...base,state},key))
  }
  assert.ok(writable({...base,state:'RELEASED'}))
  assert.ok(!writable({...base,done:15}))
  assert.equal(Object.keys(labels).length,4)
})
test('异常量和完成量使用不同校验，拒绝小数、负值及整数溢出',()=>{
  for(const good of [0,-1,1.9,'0x2','2e1','5.0',6,'01','',null,'  ']) {
    assert.throws(()=>prepareReport({...row,good},base,key))
  }
  assert.equal(prepareReport({...row,issues:'0'},base,key).issues,0)
  assert.throws(()=>prepareReport(row,{...base,issues:2147483647},key))
  assert.throws(()=>prepareReport({...row,issues:-1},base,key))
  assert.throws(()=>prepareReport({...row,step:' '},base,key))
  assert.throws(()=>prepareReport({...row,note:'字'.repeat(201)},base,key))
})
test('计划编号归一化，不允许丢失业务代码或归属',()=>{
  const value={record:'   aa-51 ',subject:'T-R',name:'样例记录',plan:'12',date:'2026-10-24',unit:'TEAM',version:'  '}
  assert.equal(preparePlan(value).record,'AA-51')
  assert.equal(preparePlan(value).plan,12)
  for(const k of ['unit','subject','name','record','date','plan']) assert.throws(()=>preparePlan({...value,[k]:''}))
  assert.throws(()=>preparePlan({...value,plan:'2147483648'}))
})
test('区间和页码校验，不采纳前端伪造账号和权限',()=>{
  const query=filterArgs({...filters(),q:'  ABC  ',actor:'admin',mayReport:true})
  assert.equal(query.q,'ABC')
  assert.equal('actor'in query,false)
  assert.equal('mayReport'in query,false)
  assert.throws(()=>filterArgs({...filters(),from:'2026-06-02',to:'2026-05-09'}))
  assert.throws(()=>filterArgs({...filters(),page:0}))
  assert.equal(showTime(null),'—')
})
test('一次业务提交一个请求号',()=>{
  const ids=new Set(Array.from({length:100},()=>submissionKey()))
  assert.equal(ids.size,100)
  for(const k of ids)assert.match(k,/^[a-f0-9-]{36}$/)
})
