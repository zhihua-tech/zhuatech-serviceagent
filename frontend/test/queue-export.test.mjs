/* 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
import test from 'node:test'
import assert from 'node:assert/strict'
import {csvField,checkedExport,exportCsv,downloadAllowed} from '../public/desk-utils.js'

const bands={TODAY:22,NEXT3:6,OVERDUE:4,LATER:8,ARCHIVED:3}
const sample={user:'quality',role:'QUALITY',today:'2031-01-01',size:20,total:43,matched:43,bands}
const fixtures=Array.from({length:43},(_,i)=>({
 ticket:{id:'LOCAL-'+i,state:'OPEN',severity:i%2?'HOLD':'REVIEW',record:'R-'+i,
   unit:'A',revision:7,asOf:'2031-01-01',due:'2031-01-03',owner:'经办人',secret:'private-evidence'},overdue:false
}))
function at(i){return {...sample,rows:fixtures.slice((i-1)*20,i*20)}}
test('跨页按原顺序逐页核对，不使用预览缓存',async()=>{
  const calls=[]
  const data=await checkedExport(sample,async i=>{calls.push(i);return at(i)})
  assert.deepEqual(calls,[1,2,3,1,2,3])
  assert.deepEqual(data,fixtures)
  const body=exportCsv(data,{OPEN:'待处理'})
  assert.equal(body.split('\r\n').length,45)
  assert.equal(body.codePointAt(0),0xfeff)
  assert.ok(body.includes('"R-42"'))
  assert.ok(!body.includes('private-evidence'))
})
test('分组、可见数量、日期、身份和版本改变均不能输出',async()=>{
  for(const change of [{user:'other'},{role:'DOMAIN_USER'},{matched:48},{total:99},{size:12},
   {today:'2031-01-02'},{bands:{...bands,TODAY:16}},{rows:[]}, {rows:[fixtures[0],fixtures[0],fixtures[1]]}]){
   await assert.rejects(checkedExport(sample,async i=>i===3?{...at(i),...change}:at(i)))
  }
  let count=0
  await assert.rejects(checkedExport(sample,async i=>{
    const data=at(i)
    if(++count===5)data.rows[0]={ticket:{...data.rows[0].ticket,revision:8}}
    return data
  }))
  await assert.rejects(checkedExport(sample,async i=>{if(i===2)throw new Error('会话已失效');return at(i)}),/会话已失效/)
})
test('未授权、空结果、超过上限时不触发列表查询',async()=>{
  let touched=false
  assert.ok(downloadAllowed('ADMIN') && downloadAllowed('QUALITY'))
  for(const bad of [{role:'DOMAIN_USER'},{role:'DOMAIN_OPERATOR'},{role:'UNKNOWN'},{total:0},{total:501},{size:0},{total:1.1}]){
    await assert.rejects(checkedExport({...sample,...bad},()=>{touched=true}))
  }
  assert.equal(touched,false)
})
test('Excel 敏感前缀、长编号、换行、引号与多语文本按单元格转义',()=>{
 for(const s of ['=1+1','-1','+SUM(A1)',' @dept','\t=5','\u200b=1','＝1','０００１２３','01234','1234567890999999']){
   if(s!=='０００１２３')assert.ok(csvField(s).startsWith('"\''))
 }
 assert.equal(csvField('知华,"AI"\r\n任务'),'"知华,""AI""  任务"')
 assert.equal(csvField(null),'""')
 assert.throws(()=>exportCsv([{ticket:{state:'UNKNOWN'}}],{OPEN:'处理中'}))
})
