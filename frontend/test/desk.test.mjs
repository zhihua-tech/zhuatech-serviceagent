/* 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
import {test} from 'node:test';
import assert from 'node:assert/strict';
import {draft,diff,splitEvidence,bodyFor,pages} from '../public/desk-utils.js';

const initial = {"id": "ITEM-001", "backlog": "100", "incoming": "80", "minutesPerCase": "10", "agents": "5", "minutesPerAgent": "300", "reservedPct": "10"};
const repaired = {"id": "ITEM-001", "backlog": "100", "incoming": "80", "minutesPerCase": "10", "agents": "9", "minutesPerAgent": "300", "reservedPct": "10"};

test('保留原始凭据，修正时不覆盖业务编号和口径',()=>{
  const changes=Object.fromEntries(Object.entries(repaired).filter(([k,v])=>v!==initial[k]));
  const copy=structuredClone(initial);
  assert.deepEqual(draft(copy,changes,['reservedPct']),repaired);
  assert.deepEqual(copy,initial);
  for(const key of ['id','reservedPct','decision','toString']) {
    assert.throws(()=>draft(initial,{[key]:'5'},['reservedPct']));
  }
});
test('差异与同版本留痕精确对应，不把退回说明当成证据',()=>{
  const events=[{revision:0,evidence:{input:initial}},{revision:1,evidence:{input:repaired}},{revision:2}];
  const pair=splitEvidence(events);
  assert.equal(pair.opened.input,initial);
  assert.equal(pair.current.input,repaired);
  const changes=diff(Object.keys(initial).map(key=>({key})),initial,repaired);
  assert.ok(changes.some(f=>f.changed));
  assert.equal(changes.find(f=>f.key==='id').changed,false);
  assert.throws(()=>splitEvidence([events[0],events[2]]));
  assert.throws(()=>splitEvidence([]));
});
test('复核不提交客户端指标，严格检查版本和备注',()=>{
  assert.deepEqual(bodyFor('CLOSE',1,'  核验凭证一致  ',initial),{version:1,action:'CLOSE',note:'核验凭证一致'});
  assert.equal(bodyFor('SUBMIT',0,'工单已经修正',repaired).row,repaired);
  for(const m of ['','    ','abc','...!','字'.repeat(201),'异常\n换行符'])assert.throws(()=>bodyFor('RETURN',1,m));
  for(const v of [-1,1.1,'2',null])assert.throws(()=>bodyFor('RETURN',v,'请重新复核'));
  assert.throws(()=>bodyFor('SUBMIT',1,'修正字段测试'));
});
test('分页边界不多出空页',()=>{
  assert.deepEqual([0,1,20,21,40,41].map(n=>pages(n,20)),[1,1,1,2,2,3]);
});
