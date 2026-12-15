import {createPublicKey,verify,randomBytes} from 'node:crypto'
const day=86400000
const token=()=>randomBytes(32).toString('base64url')
const decode=s=>Buffer.from(s,'base64url')
export function verifier(issuer,origin,age){
  if(![16,18,21].includes(age)||!/^https:\/\/[a-z0-9.-]+\.[a-z]+$/.test(origin)||new URL(origin).origin!==origin) throw Error('Invalid origin or threshold')
  const sessions=new Map(),used=new Map()
  function prune(){
    for(const [key,{until}] of sessions) if(until<=Date.now())sessions.delete(key)
    for(const [key,until] of used) if(until<=Date.now())used.delete(key)
  }
  function start(){
    prune()
    if(sessions.size>=2048)return null
    const id=token(),nonce=token()
    sessions.set(id,{nonce,until:Date.now()+120000})
    return {id,nonce}
  }
  function accept(id,proof){
    const session=sessions.get(id)
    sessions.delete(id)
    if(!session||session.until<=Date.now()||typeof proof!=='string'||proof.length>800)return false
    try{
      if(!/^PA0\.(16|18|21)\.[0-9]{5}\.[\w-]{122}\.[\w-]{88,100}\.[\w-]{88,100}$/.test(proof))return false
      const parts=proof.split('.'),[,threshold,expiry,pub,cert,sig]=parts
      const until=Number(expiry)*day
      if(String(age)!==threshold||until<=Date.now()||until>Date.now()+7*day||used.has(pub))return false
      if(!verify('sha256',Buffer.from(parts.slice(0,4).join('.')),issuer,decode(cert)))return false
      const key=createPublicKey({key:decode(pub),type:'spki',format:'der'})
      if(key.asymmetricKeyDetails.namedCurve!=='prime256v1'||key.export({type:'spki',format:'der'}).toString('base64url')!==pub)return false
      const msg=parts.slice(0,5).join('.')+'|'+origin+'|'+session.nonce
      if(!verify('sha256',Buffer.from(msg),key,decode(sig)))return false
      used.set(pub,until)
      return true
    }catch{return false}
  }
  return {start,accept}
}
