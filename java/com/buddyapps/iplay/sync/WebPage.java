package com.buddyapps.iplay.sync;

/** Built-in browser speaker client served over HTTP on the iPlay Music Sync host port. */
public class WebPage {
    public static final String HTML =
        "<!DOCTYPE html><html><head><meta charset='utf-8'>" +
        "<meta name='viewport' content='width=device-width,initial-scale=1,maximum-scale=1'>" +
        "<title>iPlay Music Sync Speaker</title>" +
        "<style>" +
        "*{box-sizing:border-box;margin:0;padding:0;-webkit-tap-highlight-color:transparent}" +
        "body{font-family:-apple-system,Roboto,Segoe UI,sans-serif;background:#070B14;color:#F8FAFC;min-height:100vh;display:flex;flex-direction:column;align-items:center;padding:28px 18px}" +
        ".brand{display:flex;align-items:center;gap:10px;font-weight:800;font-size:22px;letter-spacing:.3px}" +
        ".bars{display:flex;gap:3px;align-items:center;height:26px}" +
        ".bars i{width:4px;background:linear-gradient(180deg,#06B6D4,#6366F1);border-radius:3px;display:block}" +
        ".card{background:#111827;border:1px solid #243047;border-radius:22px;padding:22px;width:100%;max-width:420px;margin-top:24px;text-align:center;box-shadow:0 20px 50px rgba(0,0,0,.45)}" +
        ".dot{width:10px;height:10px;border-radius:50%;background:#f59e0b;display:inline-block;margin-right:7px}" +
        ".dot.on{background:#22c55e}" +
        ".status{font-size:13px;color:#94A3B8;margin-bottom:20px}" +
        ".art{width:168px;height:168px;border-radius:22px;margin:0 auto 20px;background:radial-gradient(circle at 30% 30%,#06B6D4,#1E293B 60%,#0B1120);display:flex;align-items:center;justify-content:center;font-size:58px;box-shadow:0 14px 40px rgba(6,182,212,.22)}" +
        ".title{font-size:20px;font-weight:700;margin-bottom:6px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}" +
        ".artist{font-size:14px;color:#94A3B8;margin-bottom:22px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}" +
        ".badge{display:inline-block;background:rgba(6,182,212,.14);color:#38BDF8;font-size:12px;font-weight:600;padding:6px 12px;border-radius:20px;margin-bottom:18px}" +
        ".vol{display:flex;align-items:center;gap:10px;margin-top:12px;color:#94A3B8;font-size:13px}" +
        "input[type=range]{flex:1;accent-color:#06B6D4}" +
        "#overlay{position:fixed;inset:0;background:rgba(7,11,20,.90);backdrop-filter:blur(8px);display:flex;align-items:center;justify-content:center;z-index:10;padding:24px}" +
        "#overlay button{background:linear-gradient(90deg,#06B6D4,#6366F1);color:#fff;border:none;border-radius:30px;padding:18px 34px;font-size:18px;font-weight:700;box-shadow:0 10px 35px rgba(6,182,212,.35);cursor:pointer}" +
        ".hint{font-size:12px;color:#64748B;margin-top:22px;max-width:360px;line-height:1.5;text-align:center}" +
        "</style></head><body>" +
        "<div class='brand'><div class='bars'><i style='height:12px'></i><i style='height:22px'></i><i style='height:16px'></i><i style='height:26px'></i><i style='height:13px'></i></div>iPlay <span style='color:#38BDF8'>Music Sync</span></div>" +
        "<div class='card'>" +
        "<div class='status'><span class='dot' id='dot'></span><span id='conn'>Connecting...</span></div>" +
        "<div class='art'>&#9835;</div>" +
        "<div class='title' id='title'>Waiting for music</div>" +
        "<div class='artist' id='artist'>Connect to the iPlay party host</div>" +
        "<div class='badge' id='badge'>Party Speaker &bull; Up to 20 Devices</div>" +
        "<div class='vol'><span>&#128266;</span><input type='range' id='vol' min='0' max='100' value='85'><span id='volLbl'>85%</span></div>" +
        "</div>" +
        "<div class='hint'>Keep this screen on while listening. Your browser plays in real-time sync with the iPlay host.</div>" +
        "<div id='overlay'><div style='text-align:center'><div style='font-size:22px;font-weight:800;margin-bottom:10px'>Join iPlay Music Share</div>" +
        "<div style='color:#94A3B8;font-size:14px;margin-bottom:24px'>Tap below to enable live synced audio</div>" +
        "<button id='joinBtn'>Tap to Enable Sound</button></div></div>" +
        "<script>" +
        "var ws=null,ctx=null,gain=null,micGain=null,enabled=false,stoppedByHost=false,vol=0.85,remoteVol=0.85,muted=false;" +
        "var token=-1,chunks={},nextPts=0,startCtxTime=0,startPts=0,buffering=true,sources=[],playing=false;" +
        "var clockOffset=0,pingId=0,rtts={},lastSyncHostPts=0,lastSyncH=0,syncPlaying=false,lastMicTime=0;" +
        "var SR=44100;" +
        "function ctxNow(){try{if(ctx.getOutputTimestamp){var t=ctx.getOutputTimestamp();if(t&&t.contextTime>0){return t.contextTime+(performance.now()-t.performanceTime)/1000;}}}catch(e){}return ctx.currentTime;}" +
        "document.getElementById('joinBtn').onclick=function(){stoppedByHost=false;if(!ws||ws.readyState>1)connect();" +
        "if(!ctx){var AC=window.AudioContext||window.webkitAudioContext;ctx=new AC();gain=ctx.createGain();gain.value=vol;gain.gain.value=vol;gain.connect(ctx.destination);micGain=ctx.createGain();micGain.gain.value=0.95;micGain.connect(ctx.destination);}" +
        "if(ctx.resume)ctx.resume();enabled=true;document.getElementById('overlay').style.display='none';" +
        "initKeepAlive();" +
        "if(token>=0){restartScheduling(lastTrackPts);}" +
        "};" +
        "var wakeLock=null,kaAudio=null;" +
        "function requestWake(){try{if('wakeLock' in navigator&&navigator.wakeLock){navigator.wakeLock.request('screen').then(function(wl){wakeLock=wl;wl.addEventListener('release',function(){wakeLock=null;});}).catch(function(){});}}catch(e){}}" +
        "function initKeepAlive(){requestWake();try{if(!kaAudio){kaAudio=document.createElement('audio');kaAudio.loop=true;kaAudio.playsInline=true;kaAudio.volume=0.01;kaAudio.src='data:audio/wav;base64,UklGRigAAABXQVZFZm10IBIAAAABAAEARKwAAIhYAQACABAAAABkYXRhAgAAAAEA';kaAudio.play().catch(function(){});}}catch(e){}updateMediaSession();}" +
        "function updateMediaSession(){try{if('mediaSession' in navigator){navigator.mediaSession.metadata=new MediaMetadata({title:curTitle||'iPlay Music Sync',artist:curArtist||'Live Party Speaker',album:'iPlay Party (Up to 20)'});navigator.mediaSession.playbackState=playing?'playing':'paused';}}catch(e){}}" +
        "document.addEventListener('visibilitychange',function(){if(document.visibilityState==='visible'&&enabled){requestWake();if(ctx&&ctx.state==='suspended')ctx.resume().catch(function(){});}});" +
        "document.getElementById('vol').oninput=function(e){vol=e.target.value/100;document.getElementById('volLbl').textContent=e.target.value+'%';applyGain();if(ws&&ws.readyState===1){ws.send(JSON.stringify({t:'myvol',vol:+e.target.value,muted:+e.target.value===0}));}};" +
        "function applyGain(){if(!gain)return;var v=muted?0:vol*remoteVol;gain.gain.setTargetAtTime(v,ctx.currentTime,0.03);}" +
        "var lastTrackPts=0,curTitle='',curArtist='';" +
        "function stopAll(){for(var i=0;i<sources.length;i++){try{sources[i].stop();}catch(e){}}sources=[];}" +
        "function setMeta(title,artist,playingFlag){curTitle=title||curTitle;curArtist=artist||curArtist;document.getElementById('title').textContent=curTitle||'Waiting for music';document.getElementById('artist').textContent=(curArtist?curArtist+' \u2022 ':'')+(playingFlag===false?'Paused':'Live from iPlay Host');updateMediaSession();}" +
        "function restartScheduling(pts){stopAll();chunks={};nextPts=pts;lastTrackPts=pts;buffering=true;}" +
        "function estPlayPts(){if(buffering||!startCtxTime)return nextPts;return Math.floor(startPts+(ctxNow()-startCtxTime)*SR);}" +
        "function prunePlayed(){if(buffering||token<0)return;var ep=estPlayPts();var ks=Object.keys(chunks).map(Number);for(var i=0;i<ks.length;i++){var c=chunks[ks[i]];if(c&&c.pts+c.frames<=ep-4096)delete chunks[ks[i]];}for(var j=sources.length-1;j>=0;j--){if(sources[j]._endT&&sources[j]._endT<ctxNow()-1)sources.splice(j,1);}}" +
        "var lastDriftFix=0;" +
        "function driftCheck(){if(buffering||!lastSyncH||!syncPlaying||token<0)return;var now=Date.now();if(now-lastDriftFix<3000)return;var expPts=lastSyncHostPts+((now+clockOffset-lastSyncH)*44.1);var errMs=(estPlayPts()-expPts)/44.1;if(Math.abs(errMs)>180){lastDriftFix=now;stopAll();nextPts=expPts+13230;lastTrackPts=nextPts;startPts=nextPts;startCtxTime=ctxNow()+0.1;}}" +
        "function scheduleLoop(){" +
        "if(!ctx||!enabled)return;" +
        "if(!playing||token<0)return;prunePlayed();driftCheck();" +
        "if(buffering){var count=0,keys=[];for(var k in chunks){keys.push(+k);count++;}keys.sort(function(a,b){return a-b;});" +
        "if(keys.length>0){if(count>=5||keys.length*2048>=10000){startPts=keys[0];nextPts=keys[0];startCtxTime=ctxNow()+0.08;buffering=false;document.getElementById('badge').textContent='SYNCED \u2022 LIVE PARTY';}}" +
        "if(buffering)return;}" +
        "var keys=Object.keys(chunks).map(Number).sort(function(a,b){return a-b;});" +
        "for(var i=0;i<keys.length;i++){var p=keys[i];var c=chunks[p];" +
        "if(p+c.frames<=nextPts){continue;}" +
        "if(p>nextPts){if(p-nextPts>88200){nextPts=p;startPts=nextPts;startCtxTime=ctxNow()+0.08;}else{var when=Math.max(ctxNow()+0.03,startCtxTime+(nextPts-startPts)/SR);var sb=ctx.createBuffer(2,Math.ceil((p-nextPts)*ctx.sampleRate/SR),ctx.sampleRate);var s=ctx.createBufferSource();s.buffer=sb;s.connect(gain);s._endT=when+sb.duration;s.start(when);sources.push(s);nextPts=p;}}" +
        "var when2=startCtxTime+(nextPts-startPts)/SR;if(when2<ctxNow()+0.015){when2=ctxNow()+0.015;startCtxTime=when2-(nextPts-startPts)/SR;}" +
        "if(when2>ctxNow()+2.5)break;" +
        "var offFrames=nextPts>c.pts?nextPts-c.pts:0;if(offFrames>=c.frames){continue;}" +
        "var len=c.frames-offFrames;if(len<=0){continue;}" +
        "var b=ctx.createBuffer(2,len,SR);var ch0=b.getChannelData(0),ch1=b.getChannelData(1);" +
        "for(var j=0;j<len;j++){ch0[j]=c.l[offFrames+j];ch1[j]=c.r[offFrames+j];}" +
        "var src=ctx.createBufferSource();src.buffer=b;src.connect(gain);src._endT=when2+b.duration;" +
        "try{src.start(when2);}catch(e){}" +
        "sources.push(src);if(sources.length>90)sources.splice(0,20);" +
        "nextPts+=len;}" +
        "}" +
        "setInterval(scheduleLoop,50);" +
        "function decodeAudio(buf){" +
        "var dv=new DataView(buf);var tok=dv.getInt32(0);var pts=bufPtsLegacy(dv,4);" +
        "var frames=dv.getUint16(12);if(frames<=0||frames>2048)return;" +
        "if(tok!==token){token=tok;restartScheduling(pts);}" +
        "var u8=new Uint8Array(buf);var l=new Float32Array(frames),r=new Float32Array(frames);" +
        "for(var b=0;b<2;b++){var base=14+b*1032;var bf=Math.min(1024,frames-b*1024);if(bf<=0)break;" +
        "var lp=dv.getInt16(base,true),li=dv.getUint8(base+2);if(li>88)li=88;" +
        "var rp=dv.getInt16(base+4,true),ri=dv.getUint8(base+6);if(ri>88)ri=88;" +
        "l[b*1024]=lp/32768;r[b*1024]=rp/32768;" +
        "for(var i=1;i<bf;i++){" +
        "var byteOff=base+8+((i-1)>>1);" +
        "var nl=(i&1)?(u8[byteOff]&15):((u8[byteOff]>>4)&15);" +
        "lp=decNib(nl,lp,li);li=nxtIdx(li,nl);l[b*1024+i]=lp/32768;" +
        "var rOff=base+8+512+((i-1)>>1);" +
        "var nr=(i&1)?(u8[rOff]&15):((u8[rOff]>>4)&15);" +
        "rp=decNib(nr,rp,ri);ri=nxtIdx(ri,nr);r[b*1024+i]=rp/32768;" +
        "}}" +
        "chunks[pts]={pts:pts,frames:frames,l:l,r:r};" +
        "prunePlayed();var cnt=0;for(var k in chunks)cnt++;if(cnt>90){var old=Object.keys(chunks).map(Number).sort(function(a,b){return a-b;});for(var z=0;z<cnt-85;z++)delete chunks[old[z]];}" +
        "if(enabled&&playing)scheduleLoop();" +
        "}" +
        "function bufPtsLegacy(dv,o){var hi=dv.getInt32(o),lo=dv.getInt32(o+4)>>>0;return hi*4294967296+lo;}" +
        "var STEP=[7,8,9,10,11,12,13,14,16,17,19,21,23,25,28,31,34,37,41,45,50,55,60,66,73,80,88,97,107,118,130,143,157,173,190,209,230,253,279,307,337,371,408,449,494,544,598,658,724,796,876,963,1060,1166,1282,1411,1552,1707,1878,2066,2272,2499,2749,3024,3327,3660,4026,4428,4871,5358,5894,6484,7132,7845,8630,9493,10442,11487,12635,13899,15289,16818,18500,20350,22385,24623,27086,29794,32767];" +
        "var IDX=[-1,-1,-1,-1,2,4,6,8,-1,-1,-1,-1,2,4,6,8];" +
        "function decNib(n,p,idx){var st=STEP[idx];var dq=st>>3;if(n&4)dq+=st;if(n&2)dq+=st>>1;if(n&1)dq+=st>>2;if(n&8)p-=dq;else p+=dq;if(p>32767)p=32767;if(p<-32768)p=-32768;return p;}" +
        "function nxtIdx(idx,n){idx+=IDX[n&15];if(idx<0)idx=0;if(idx>88)idx=88;return idx;}" +
        "function handleMsg(ev){" +
        "if(typeof ev.data==='string'){try{onJson(JSON.parse(ev.data));}catch(e){}return;}" +
        "ev.data.arrayBuffer().then(function(ab){" +
        "var u8=new Uint8Array(ab);var type=u8[0];var body=ab.slice(1);" +
        "if(type===2){try{var txt=new TextDecoder().decode(new Uint8Array(body));onJson(JSON.parse(txt));}catch(e){}}" +
        "else if(type===16){decodeAudio(body);}" +
        "else if(type===18){playMic(body);}" +
        "});" +
        "}" +
        "function playMic(body){if(!ctx||!enabled)return;var dv=new DataView(body);var n=(body.byteLength-4)>>1;if(n<=0)return;" +
        "lastMicTime=Date.now();if(gain){gain.gain.setTargetAtTime(0.12,ctx.currentTime,0.04);}if(window._micT)clearTimeout(window._micT);window._micT=setTimeout(function(){if(Date.now()-lastMicTime>=680)applyGain();},720);" +
        "var b=ctx.createBuffer(1,n,22050);var d=b.getChannelData(0);for(var i=0;i<n;i++)d[i]=dv.getInt16(4+i*2,true)/32768;" +
        "var s=ctx.createBufferSource();s.buffer=b;s.connect(micGain);var now=ctxNow();if(!window._nextMicT||window._nextMicT<now+0.04||window._nextMicT>now+0.5)window._nextMicT=now+0.08;try{s.start(window._nextMicT);}catch(e){}window._nextMicT+=b.duration;}" +
        "function onJson(m){" +
        "if(m.t==='welcome'){if(m.state){var st=m.state;playing=!!st.playing;setMeta(st.title,st.artist,playing);if(st.token!==undefined){token=st.token;lastTrackPts=st.ptsFrame||0;if(playing){stopAll();chunks={};nextPts=lastTrackPts;buffering=true;startCtxTime=ctxNow()+0.3;startPts=nextPts;}}}}" +
        "else if(m.t==='track'){token=m.token;playing=!!m.playing;setMeta(m.title,m.artist,playing);stopAll();chunks={};nextPts=m.ptsFrame||0;lastTrackPts=nextPts;startPts=nextPts;startCtxTime=ctxNow()+0.25;buffering=true;}" +
        "else if(m.t==='playstate'){var wasP=playing;playing=!!m.playing;setMeta(m.title||curTitle,m.artist||curArtist,playing);if(!playing){var ep=estPlayPts();stopAll();nextPts=ep;lastTrackPts=ep;startPts=ep;startCtxTime=ctxNow()+0.1;buffering=false;}else if(!wasP){startPts=nextPts;startCtxTime=ctxNow()+0.1;}}" +
        "else if(m.t==='setvol'){remoteVol=(typeof m.vol==='number'?m.vol:85)/100;muted=!!m.muted;applyGain();}" +
        "else if(m.t==='full'){stoppedByHost=true;stopAll();document.getElementById('conn').textContent='Party full (20/20 devices connected)';document.getElementById('overlay').style.display='flex';try{ws.close();}catch(e){}}" +
        "else if(m.t==='bye'){stoppedByHost=true;stopAll();document.getElementById('conn').textContent='Disconnected by host';document.getElementById('overlay').style.display='flex';try{ws.close();}catch(e){}}" +
        "else if(m.t==='mic_start'){lastMicTime=Date.now();}" +
        "else if(m.t==='mic_stop'){lastMicTime=0;applyGain();}" +
        "else if(m.t==='pong'){var r=Date.now()-m.c;var off=m.h-(m.c+r/2);if(!rtts[pingId])rtts[pingId]=9999;rtts[pingId]=r;clockOffset=clockOffset*0.7+off*0.3;}" +
        "else if(m.t==='sync'){syncPlaying=!!m.playing;if(token<0)token=m.token;lastSyncHostPts=m.hostPts;lastSyncH=m.h;}" +
        "}" +
        "function connect(){" +
        "var proto=(location.protocol==='https:')?'wss://':'ws://';" +
        "ws=new WebSocket(proto+location.host+'/ws');ws.binaryType='blob';" +
        "ws.onopen=function(){document.getElementById('dot').className='dot on';document.getElementById('conn').textContent='Connected to iPlay Host';" +
        "ws.send(JSON.stringify({t:'hello',name:'Browser '+(navigator.platform||'Speaker')}));};" +
        "ws.onmessage=handleMsg;" +
        "ws.onclose=function(){document.getElementById('dot').className='dot';if(!stoppedByHost){document.getElementById('conn').textContent='Disconnected — reconnecting...';setTimeout(connect,1500);}};" +
        "ws.onerror=function(){try{ws.close();}catch(e){}};" +
        "}" +
        "connect();" +
        "setInterval(function(){if(ws&&ws.readyState===1){pingId++;rtts[pingId]=9999;ws.send(JSON.stringify({t:'ping',c:Date.now()}));}},2000);" +
        "</script></body></html>";
}
