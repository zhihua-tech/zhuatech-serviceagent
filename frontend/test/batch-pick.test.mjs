/* 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
import test from 'node:test'
import assert from 'node:assert/strict'
import {flaggedPage,pickedRows} from '../public/desk-utils.js'
const records=[{id:'R1',amount:'55'},{id:'R2',amount:'73'},{id:'R3',amount:'33'}]
const rows=[{id:'R3',decision:'HOLD',reason:'暂不满足',amount:0},{id:'R2',decision:'REVIEW',reason:'业务复核'},{id:'R1',decision:'PASS'}]
test('仅允许选当前页的异常，按页内顺序从源快照取证',()=>{
 const result=flaggedPage({records},rows)
 assert.deepEqual(result.map(o=>o.record.id),['R3','R2'])
 assert.deepEqual(pickedRows(result,[true,false]),[records[2]])
 assert.equal(pickedRows(result,[true,true])[0].amount,'33')
 assert.equal(result[1].basis,'业务复核')
})
test('结果编号重复或过期，不能提交上次结果',()=>{
 assert.throws(()=>flaggedPage({records},[...rows,rows[0]]))
 assert.throws(()=>flaggedPage({records},[{id:'R99',decision:'HOLD'}]))
 assert.deepEqual(flaggedPage(null,rows),[])
 assert.throws(()=>pickedRows([],[]))
 assert.throws(()=>pickedRows(rows,[true]))
 assert.throws(()=>pickedRows(rows,['true',1,null]))
})
test('只提交明确勾选的记录，上限20条',()=>{
 const list=Array.from({length:21},(_,i)=>({record:{id:'Z'+i}}))
 assert.throws(()=>pickedRows(list,list.map(()=>true)))
 assert.equal(pickedRows(list,list.map((_,i)=>i<20)).length,20)
})
