/* 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
import {test} from 'node:test'
import assert from 'node:assert/strict'
import {amendment} from '../src/execution/execution.mjs'

const item={state:'PAUSED',plan:10,done:4,issues:2,date:'2030-03-04'}
const form={action:'REPLAN',note:'调整需求数量',plan:'8',date:'2030-03-05'}
/** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
function body(part={},task={},rev=2) {
  return amendment({...form,...part},{...item,...task},rev,'2030-03-03')
}
test('变更明细绑定版本与当前业务量，日期与数量仅在调整时提交',()=>{
  assert.deepEqual(body(),{action:'REPLAN',revision:2,expectedDone:4,expectedIssues:2,expectedState:'PAUSED',
    date:'2030-03-05',plan:8,note:'调整需求数量'})
  assert.equal(body({action:'RESUME'}).plan,undefined)
  assert.equal(body({action:'PAUSE'},{state:'RUNNING'}).date,undefined)
})
test('不能跳过暂停、更改已结束任务或无变更重复提交',()=>{
  for (const state of ['COMPLETED','RELEASED','RUNNING'])assert.throws(()=>body({},{state}))
  for (const action of ['PAUSE','DELETE','constructor','__proto__',''])assert.throws(()=>body({action}))
  assert.throws(()=>body({plan:10,date:item.date}))
  assert.equal(body({plan:10}).plan,10)
})
test('其他格式的业务量、无效日期和未说明原因不应提交',()=>{
  for(const plan of ['3','4','4.1',true,'6e0',2147483648,'012'])assert.throws(()=>body({plan}))
  for(const date of ['2030-02-29','2030-13-01','2030-03-02','2201-01-01',''])assert.throws(()=>body({date}))
  for(const note of ['     ','    客户   ','原因\n不详','!？！。','字'.repeat(201)])assert.throws(()=>body({note}))
  for(const rev of ['2',-1,1.2,false])assert.throws(()=>body({}, {},rev))
})
