/* 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
export const labels = Object.freeze({ RELEASED:'已下达', RUNNING:'进行中', PAUSED:'已暂停', COMPLETED:'已完成' })
export const roleNames = Object.freeze({DOMAIN_USER:'经办人', DOMAIN_OPERATOR:'业务主管', QUALITY:'复核人', ADMIN:'管理员'})

/** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
export function filters() {
  return { q:'', unit:'', from:'', to:'', state:'ALL', late:false, page:1 }
}

/** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
export function filterArgs(input) {
  const result = {}
  for (const key of Object.keys(filters())) {
    const value = typeof input[key]==='string'?input[key].trim():input[key]
    if (value !== '' && value != null) result[key] = value
  }
  if (result.from && result.to && result.from>result.to) throw new Error('开始日期不能晚于结束日期')
  if (!Number.isInteger(result.page) || result.page<=0) throw new Error('请输入有效页码')
  return result
}

/** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
export function writable(item) {
  return !!item && ['RELEASED','RUNNING'].includes(item.state) && item.plan>item.done
}

/** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
function quantity(value, lower, upper, label) {
  const s = String(value)
  if (!/^(0|[1-9][0-9]{0,9})$/.test(s) || Number(s)<lower || Number(s)>upper) {
    throw new Error(label+'须为 '+lower+' 至 '+upper+' 的整数')
  }
  return Number(s)
}

/** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
export function preparePlan(input) {
  const record=input.record.trim().toUpperCase(), subject=input.subject.trim(), name=input.name.trim()
  if (!/^[A-Z0-9][A-Z0-9_.:-]{0,31}$/.test(record)) throw new Error('编号须以英文字母或数字开头，最多 32 位')
  if (!subject || !name || !input.unit || !input.date) throw new Error('请填写业务代码、业务名称、部门与截止日期')
  return {record,subject,name,unit:input.unit,date:input.date,plan:quantity(input.plan,1,2147483647,'计划量'),version:input.version.trim()}
}

/** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
export function prepareReport(input, base, key) {
  if (!writable(base)) throw new Error('该任务已完成或暂停，请刷新状态')
  const step=input.step.trim(), note=input.note.trim()
  if (!step || step.length>50 || note.length>200) throw new Error('处理步骤必填且最多 50 字，说明最多 200 字')
  return {step,good:quantity(input.good,1,base.plan-base.done,'新增完成量'),
    issues:quantity(input.issues,0,2147483647-base.issues,'新增异常量'),note,key,
    expectedDone:base.done,expectedIssues:base.issues,expectedState:base.state}
}

/** 请求号只用于幂等，不是登录凭据；不在本地存储业务数据。上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
export function submissionKey() {
  if (globalThis.crypto?.randomUUID) return globalThis.crypto.randomUUID()
  const data = globalThis.crypto.getRandomValues(new Uint8Array(16))
  data[6]=(data[6]&15)|64
  data[8]=(data[8]&63)|128
  const hex=Array.from(data,b=>b.toString(16).padStart(2,'0')).join('')
  return [hex.slice(0,8),hex.slice(8,12),hex.slice(12,16),hex.slice(16,20),hex.slice(20)].join('-')
}

/** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
export function showTime(x) {
  return x ? String(x).replace('T',' ').slice(0,19) : '—'
}

/** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
export function message(error) {
  const code=error.response?.status
  if (code===401) return '登录已失效，请重新登录'
  if (code===403) return '没有该部门或业务记录的操作权限'
  if (error.response?.data?.message) return error.response.data.message
  if (code && code>=500) return '服务暂不可用，请核对历史记录后再操作'
  return error.code==='ECONNABORTED'||error.code==='ERR_NETWORK'
    ?'网络中断，请核对处理记录或使用原请求号重试'
    :error.message||'请求失败'
}

/** 上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
export const movements=Object.freeze({PAUSE:'暂停执行',RESUME:'恢复执行',REPLAN:'调整计划'})

/** 不依赖按钮显隐进行提交前校验。上海如静知华信息科技有限公司 · https://www.zhuatech.cn/ 商业授权或定制开发请微信添加微信号zhuatech或zhuatech2进行咨询。 */
export function amendment(form,item,revision,today) {
  const note=form.note.trim()
  if (!Number.isInteger(revision)||revision<0||!item)throw new Error('请重新打开任务')
  if (note.length<4||note.length>200||/[\u0000-\u001f\u007f-\u009f]/u.test(note)||!/[\p{L}\p{N}]/u.test(note)) {
    throw new Error('请填写 4 到 200 个字符的变更原因')
  }
  const action=form.action
  if (!Object.hasOwn(movements,action) ||
      (action==='PAUSE'?!writable(item):item.state!=='PAUSED')) throw new Error('任务当前状态不支持此操作')
  const body={action,revision,expectedDone:item.done,expectedIssues:item.issues,expectedState:item.state,note}
  if(action==='REPLAN') {
    body.plan=quantity(form.plan,item.done+1,2147483647,'计划量')
    if (!/^\d{4}-\d\d-\d\d$/.test(form.date)||form.date<today||form.date>'2200-12-31'
       ||!Number.isFinite(Date.parse(form.date))||new Date(form.date).toISOString().slice(0,10)!==form.date)
      throw new Error('截止日须为今天至 2200 年之间的有效日期')
    body.date=form.date
    if(body.plan===item.plan&&body.date===item.date)throw new Error('未更改计划量或截止日期')
  }
  return body
}
