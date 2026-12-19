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

// Model complete SMTP replies, including several replies in a single TCP read.
// No real credentials, network connection or recipient.
test('OTP SMTP batches only advertised commands and waits for all responses', async t => {
  const tls = require('node:tls');
  const { Duplex } = require('node:stream');
  const template = require('../src/lib/mail-templates');
  const previous = await mailer.current();
  await mailer.save({ provider: 'smtp', host: 'smtp.example.org', port: '465', secure: 'ssl',
    user: 'test', pass: 'fixture', from: 'sender@example.org' });
  t.after(() => mailer.save(previous));
  let response, writes, expired, advertise;
  t.mock.method(tls, 'connect', () => {
    const socket = new Duplex({
      read() {},
      write(buf, enc, done) {
        const line = buf.toString();
        writes.push(line);
        let reply;
        if (line.startsWith('EHLO ')) reply = advertise
          ? '250-example.org\r\n250-AUTH LOGIN PLAIN\r\n250 PIPELINING'
          : '250-example.org\r\n250 AUTH LOGIN';
        else if (line.startsWith('AUTH PLAIN ')) reply = '235 ok';
        else if (line.startsWith('AUTH LOGIN')) reply = '334 username';
        else if (line.startsWith('MAIL FROM:')) {
          if (expired) expired();
          reply = advertise ? response : '250 ok';
        } else if (line.startsWith('RCPT TO:')) reply = '250 ok';
        else if (line.startsWith('DATA')) reply = '354 go';
        else if (line.startsWith('From:')) reply = '250 accepted';
        else if (line.startsWith('QUIT')) reply = '221 bye';
        else reply = writes.length === 3 ? '334 password' : '235 ok';
        setImmediate(() => socket.push(reply + '\r\n'));
        done();
      },
    });
    socket.encrypted = socket.authorized = true;
    setImmediate(() => socket.push('220 hello\r\n'));
    return socket;
  });
  const issue = () => {
    writes = [];
    return mailer.send({ ...template.shopAuthMail({ code: '000031', expiresAt: Date.now() + 60000 }), to: mail.to });
  };
  advertise = false;
  assert.equal((await issue()).delivered, true);
  const serialWrites = writes.length;
  assert.equal(writes[1], 'AUTH LOGIN\r\n');
  advertise = true;
  response = '250 ok\r\n251 forwarded\r\n354 send now';
  assert.equal((await issue()).response, '250 accepted');
  assert.match(writes[1], /^AUTH PLAIN /);
  assert.equal(writes[2], 'MAIL FROM:<sender@example.org>\r\nRCPT TO:<timeout@example.com>\r\nDATA\r\n');
  assert.equal(writes.length, serialWrites - 4);
  response = '250 ok\r\n550 bad recipient\r\n503 no valid recipients';
  await assert.rejects(issue(), e => e.invalidRecipient && e.smtpCode === 550);
  assert.equal(writes.length, 3);
  response = '250 ok\r\n250 ok\r\n354 send now';
  const now = Date.now();
  const clock = t.mock.method(Date, 'now', () => now);
  expired = () => clock.mock.mockImplementation(() => now + 61000);
  await assert.rejects(issue(), e => e.code === 'OTP_EXPIRED');
  assert.equal(writes.length, 3, 'no message body after expiry');
});
