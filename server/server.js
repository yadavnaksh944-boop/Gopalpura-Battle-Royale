const WebSocket = require('ws');
const wss = new WebSocket.Server({port:8080});
const clients = new Set();
wss.on('connection', ws => {
  clients.add(ws);
  ws.send(JSON.stringify({type:'welcome',message:'Connected to Real World Battle'}));
  ws.on('message', raw => {
    let msg; try { msg = JSON.parse(raw); } catch { return; }
    // Prototype relay only: never trust client positions or award real-world rewards.
    if (!['join','position','ping'].includes(msg.type)) return;
    const packet = JSON.stringify({type:msg.type,playerCount:clients.size,lat:msg.lat,lon:msg.lon});
    for (const peer of clients) if (peer !== ws && peer.readyState === WebSocket.OPEN) peer.send(packet);
  });
  ws.on('close', () => clients.delete(ws));
});
console.log('Real World Battle prototype server listening on :8080');
