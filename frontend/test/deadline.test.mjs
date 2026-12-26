/* 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
import {test} from 'node:test'
import assert from 'node:assert/strict'
import {deadlineTotals} from '../public/desk-utils.js'

const all={OVERDUE:6,TODAY:7,NEXT3:8,LATER:10,ARCHIVED:22}
test('期限分组覆盖全部可见记录，统计与一页显示数量无关',()=>{
 const summary=deadlineTotals(all,53)
 assert.equal(summary.ALL,53)
 assert.equal(summary.TODAY,7)
 assert.equal(summary.ARCHIVED,22)
 assert.throws(()=>deadlineTotals(all,20))
 assert.equal(deadlineTotals({OVERDUE:0,TODAY:0,NEXT3:0,LATER:0,ARCHIVED:0},0).ALL,0)
})
test('缺少分类、越界、类型错误均不回退到零',()=>{
 for(const value of ['7',true,null,undefined,-1,7.2,Infinity])assert.throws(()=>deadlineTotals({...all,TODAY:value},53))
 assert.throws(()=>deadlineTotals(null,0))
 assert.throws(()=>deadlineTotals(all,'53'))
 assert.throws(()=>deadlineTotals({...all,OVERDUE:Number.MAX_SAFE_INTEGER},Number.MAX_SAFE_INTEGER+47))
})
