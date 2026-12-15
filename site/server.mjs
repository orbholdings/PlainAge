import {createServer} from 'node:http'
import {readFileSync} from 'node:fs'
import {verifier} from './verify.mjs'
const {ORIGIN,AGE='18',PORT=3000,ISSUER_PUBLIC,BIND='127.0.0.1'}=process.env
const gate=verifier(readFileSync(ISSUER_PUBLIC||new URL('demo-public.pem',import.meta.url)),ORIGIN,Number(AGE))
const host=new URL(ORIGIN).host
const html=`<!doctype html><meta charset=utf-8><meta name=viewport content="width=device-width,initial-scale=1"><title>PlainAge test</title>
<style>body{background:#f3f7f5;color:#103e40;font:18px/1.5 system-ui;margin:12vh auto;max-width:26rem;padding:20px}a{background:#103e40;color:#96efc4;padding:16px 24px;border-radius:16px;display:inline-block;text-decoration:none}</style>
<strong>PlainAge &nbsp; / &nbsp; TEST ONLY</strong>`
createServer(async(req,res)=>{
  res.setHeader('Cache-Control','no-store')
  res.setHeader('Referrer-Policy','no-referrer')
  res.setHeader('Content-Security-Policy',"default-src 'none'; script-src 'self'; style-src 'unsafe-inline'; connect-src 'self'; frame-ancestors 'none'; base-uri 'none'")
  res.setHeader('X-Content-Type-Options','nosniff')
  function send(body,status=200,type='text/html'){res.writeHead(status,{'Content-Type':type+'; charset=utf-8'});res.end(body)}
  if(req.method==='GET'&&req.url==='/'){
    const s=gate.start()
    if(!s)return send('Try later',429)
    res.setHeader('Set-Cookie','__Host-pa='+s.id+'; Secure; HttpOnly; SameSite=Lax; Path=/; Max-Age=120')
    return send(html+`<h1>Are you ${AGE} or older?</h1><p>This demonstration accepts test passes. No birth date is requested.</p><a href="intent://check/${host}/${AGE}/${s.nonce}#Intent;scheme=plainage;package=uk.co.plainage.preview;end">Open PlainAge</a><p>Use your default Android browser within two minutes.</p>`)
  }
  if(req.method==='GET'&&req.url==='/plainage/return')return send(html+'<h1 id="result">Checking…</h1><a href="/">Start again</a><script src="/return.js"></script>')
  if(req.method==='GET'&&req.url==='/return.js')return send(`
    const proof=location.hash.slice(1)
    history.replaceState(null,'','/plainage/return')
    fetch('/verify',{method:'POST',body:proof}).then(r=>r.json()).then(x=>{
      document.getElementById('result').textContent=x.eligible?'Test passed · ${AGE}+':'No valid proof'
    }).catch(()=>document.getElementById('result').textContent='Check unavailable')`,200,'application/javascript')
  if(req.method==='POST'&&req.url==='/verify'&&req.headers.origin===ORIGIN){
    const id=/(?:^|; *)__Host-pa=([\w-]{43})(?:;|$)/.exec(req.headers.cookie||'')?.[1]
    let proof=''
    try{for await(const chunk of req){proof+=chunk;if(proof.length>800)return send('Too large',413)}}catch{return send('Read failed',400)}
    const eligible=gate.accept(id,proof)
    // Apply a verified decision in a server-side session here. Never trust a client flag.
    return send(JSON.stringify({eligible}),200,'application/json')
  }
  send('Unavailable',404)
}).listen(Number(PORT),BIND)
