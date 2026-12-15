import {fileURLToPath} from "node:url"
import {spawn,execFileSync} from 'node:child_process'
import {generateKeyPairSync,sign} from 'node:crypto'
import {writeFileSync,mkdtempSync,rmSync} from 'node:fs'
import {tmpdir} from 'node:os'
import assert from 'node:assert/strict'
process.chdir(fileURLToPath(new URL('.',import.meta.url)))
const dir=mkdtempSync(tmpdir()+'/age-')
const origin='https://demo.example.org',url='http://127.0.0.1:18761'
const server=spawn(process.execPath,['server.mjs'],{env:{PATH:process.env.PATH,PORT:'18761',ORIGIN:origin,ISSUER_PUBLIC:'local-demo.pem'}})
try{
 const keys=Array.from({length:4},()=>generateKeyPairSync('ec',{namedCurve:'prime256v1'}))
 writeFileSync(dir+'/keys',keys.map(k=>k.publicKey.export({type:'spki',format:'der'}).toString('base64url')).join('\n'))
 const tickets=execFileSync(process.execPath,['issue.mjs',dir+'/keys','18','--age-checked'],{env:{ISSUER_PRIVATE:'demo.pem'}}).toString().trim().split('\n')
 assert.equal(tickets.length,4)
 let r; for(let i=0;i<40&&!r;i++){try{r=await fetch(url)}catch{await new Promise(done=>setTimeout(done,50))}}
 const cookie=r.headers.get('set-cookie').split(';')[0]
 const nonce=(await r.text()).match(/18\/([\w-]{43})#/)[1]
 const proof=tickets[0]+'.'+sign('sha256',Buffer.from(tickets[0]+'|'+origin+'|'+nonce),keys[0].privateKey).toString('base64url')
 if(process.env.PHP)execFileSync(process.env.PHP,[fileURLToPath(new URL("../tests/php-test.php",import.meta.url)),proof,nonce])
 const post=()=>fetch(url+'/verify',{method:'POST',headers:{origin,cookie},body:proof}).then(r=>r.json())
 assert.deepEqual(await post(),{eligible:true})
 assert.deepEqual(await post(),{eligible:false})
 console.log('HTTP issuance, acceptance and replay test passed')
}finally{server.kill();rmSync(dir,{recursive:true})}
