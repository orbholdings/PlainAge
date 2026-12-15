import {verifier} from './verify.mjs'
import {generateKeyPairSync,sign,createPublicKey} from 'node:crypto'
import {readFileSync} from 'node:fs'
import assert from 'node:assert/strict'
const issuer=readFileSync(new URL('demo.pem',import.meta.url))
const origin='https://demo.example.org',v=verifier(createPublicKey(issuer),origin,18)
const {privateKey,publicKey}=generateKeyPairSync('ec',{namedCurve:'prime256v1'})
const key=publicKey.export({format:'der',type:'spki'}).toString('base64url')
const stamp=(k,s)=>sign('sha256',Buffer.from(s),k).toString('base64url')
function proof(n,site=origin,a=18,days=7,k=issuer){
 const p=['PA0',a,Math.floor(Date.now()/86400000)+days,key].join('.')
 const t=p+'.'+stamp(k,p)
 return t+'.'+stamp(privateKey,t+'|'+site+'|'+n)
}
for(const args of [['https://other.example.org'],[origin,16],[origin,18,0],[origin,18,7,privateKey]]){
 const s=v.start();assert.equal(v.accept(s.id,proof(s.nonce,...args)),false)
}
let s=v.start()
assert.equal(v.accept(s.id,proof(v.start().nonce)),false)
s=v.start();assert.equal(v.accept(s.id,'bad'),false)
s=v.start();const p=proof(s.nonce)
assert.equal(v.accept(s.id,p),true)
assert.equal(v.accept(s.id,p),false)
s=v.start();assert.equal(v.accept(s.id,proof(s.nonce)),false)
console.log('9 checks passed')
