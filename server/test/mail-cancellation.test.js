'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const net = require('node:net');
const http = require('node:http');
const h = require('./helpers');
const mailer = require('../src/lib/mailer');
test.before(() => h.start());
test.after(() => h.stop());
const mail = { to:'timeout@example.com', subject:'test', text:'test' };
async function smtpFixture() {
 const sockets = new Set(); let connections=0;
 const server=net.createServer(s=>{ connections++; sockets.add(s); s.on('close',()=>sockets.delete(s)); });
 await new Promise(r=>server.listen(0,'127.0.0.1',r));
 await mailer.save({provider:'smtp',host:'127.0.0.1',port:String(server.address().port),secure:'none',user:'u',pass:'p',from:'test@example.com'});
 return {connections:()=>connections, close:async()=>{ for(const s of sockets)s.destroy(); await new Promise(r=>server.close(r)); }};
}
test('SMTP cancellation releases a stalled connection promptly',async()=>{
 const f=await smtpFixture(); const ctrl=new AbortController();
 const abort=setTimeout(()=>ctrl.abort(),50);
 const safety=setTimeout(()=>f.close(),1200);
 const start=Date.now();
 try { await assert.rejects(mailer.send({...mail,signal:ctrl.signal}),e=>e.name==='AbortError');
 assert.ok(Date.now()-start<700,'must respect caller deadline');
 } finally {clearTimeout(abort);clearTimeout(safety);await f.close();}
});
test('already cancelled SMTP request opens no connection',async()=>{
 const f=await smtpFixture(); const ctrl=new AbortController();ctrl.abort();
 const safety=setTimeout(()=>f.close(),1200);
 try {await assert.rejects(mailer.send({...mail,signal:ctrl.signal}),e=>e.name==='AbortError');
 assert.equal(f.connections(),0);
 } finally {clearTimeout(safety);await f.close();}
});
test('API cancellation cannot report late success',async()=>{
 const server=http.createServer((req,res)=>{setTimeout(()=>{res.writeHead(200);res.end('{}');},1000);});
 await new Promise(r=>server.listen(0,'127.0.0.1',r));
 await mailer.save({provider:'api',url:'http://127.0.0.1:'+server.address().port,key:'',from:'test@example.com'});
 const ctrl=new AbortController();const timer=setTimeout(()=>ctrl.abort(),50);
 const start=Date.now();
 try {await assert.rejects(mailer.send({...mail,signal:ctrl.signal}),e=>e.name==='AbortError');
 assert.ok(Date.now()-start<700);
 } finally {clearTimeout(timer);server.closeAllConnections();await new Promise(r=>server.close(r));}
});

test('API abort during response body is not reported as delivered',async()=>{
 const server=http.createServer((req,res)=>{res.writeHead(200,{'Content-Type':'application/json'});res.flushHeaders();res.write('{');setTimeout(()=>res.end('}'),1000);});
 await new Promise(r=>server.listen(0,'127.0.0.1',r));
 await mailer.save({provider:'api',url:'http://127.0.0.1:'+server.address().port,key:'',from:'test@example.com'});
 const ctrl=new AbortController();const timer=setTimeout(()=>ctrl.abort(),100);
 try {await assert.rejects(mailer.send({...mail,signal:ctrl.signal}),e=>e.name==='AbortError');}
 finally {clearTimeout(timer);server.closeAllConnections();await new Promise(r=>server.close(r));}
});
test('API normal success still returns delivered',async()=>{
 const server=http.createServer((req,res)=>{res.writeHead(200);res.end('{"accepted":true}');});
 await new Promise(r=>server.listen(0,'127.0.0.1',r));
 await mailer.save({provider:'api',url:'http://127.0.0.1:'+server.address().port,key:'',from:'test@example.com'});
 try {const result=await mailer.send(mail);assert.equal(result.delivered,true);assert.equal(result.via,'api');}
 finally {server.closeAllConnections();await new Promise(r=>server.close(r));}
});
