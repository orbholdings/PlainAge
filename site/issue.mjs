// Offline manual issuer. The operator must independently check age and possession first.
import {readFileSync} from 'node:fs'
import {createPublicKey,sign} from 'node:crypto'
const [file,threshold,decision]=process.argv.slice(2)
if(!process.env.ISSUER_PRIVATE||!['16','18','21'].includes(threshold)||decision!=='--age-checked')throw Error('Expected request file, threshold and explicit --age-checked')
const keys=readFileSync(file,'utf8').trim().split('\n')
if(keys.length!==4||new Set(keys).size!==4)throw Error('Expected four distinct keys')
const signer=readFileSync(process.env.ISSUER_PRIVATE)
const tickets=keys.map(s=>{
 const key=createPublicKey({key:Buffer.from(s,'base64url'),type:'spki',format:'der'})
 if(key.asymmetricKeyDetails.namedCurve!=='prime256v1'||key.export({type:'spki',format:'der'}).toString('base64url')!==s)throw Error('Invalid public key')
 const claim='PA0.'+threshold+'.'+(Math.floor(Date.now()/86400000)+7)+'.'+s
 return claim+'.'+sign('sha256',Buffer.from(claim),signer).toString('base64url')
})
console.log(tickets.join('\n'))
