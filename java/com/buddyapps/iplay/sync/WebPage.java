package com.buddyapps.iplay.sync;

/**
 * Built-in Cinema browser speaker client served over HTTP on the iPlay Music Sync host port.
 * Includes the real iPlay logo (/logo.png) in favicon, OG share preview, header, hero player disc,
 * lock-screen MediaSession artwork, join overlay, and the dedicated Invite / Share Link card.
 */
public class WebPage {
    public static final String HTML =
        "<!DOCTYPE html><html lang='en'><head><meta charset='utf-8'>" +
        "<meta name='viewport' content='width=device-width,initial-scale=1,maximum-scale=1,viewport-fit=cover'>" +
        "<meta name='theme-color' content='#070B14'>" +
        "<title>iPlay Music Sync — Live Party Speaker</title>" +
        "<link rel='icon' type='image/png' href='/logo.png'>" +
        "<link rel='apple-touch-icon' href='/logo.png'>" +
        "<meta property='og:type' content='website'>" +
        "<meta property='og:site_name' content='iPlay Music Sync'>" +
        "<meta property='og:title' content='Join my iPlay Music Sync Party'>" +
        "<meta property='og:description' content='Listen live in perfect offline sync — up to 20 speakers with zero login or ads.'>" +
        "<meta property='og:image' content='/logo.png'>" +
        "<meta name='twitter:card' content='summary'>" +
        "<meta name='twitter:title' content='iPlay Music Sync — Live Party Speaker'>" +
        "<meta name='twitter:image' content='/logo.png'>" +
        "<style>" +
        ":root{--bg:#060911;--card:rgba(16,23,39,.78);--line:rgba(148,163,184,.16);--cyan:#06B6D4;--sky:#38BDF8;--indigo:#6366F1;--green:#22C55E;--amber:#F59E0B;--rose:#F43F5E;--text:#F8FAFC;--muted:#94A3B8}" +
        "*{box-sizing:border-box;margin:0;padding:0;-webkit-tap-highlight-color:transparent}" +
        "body{font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;color:var(--text);min-height:100vh;" +
        "background:radial-gradient(900px 520px at 15% -5%,rgba(6,182,212,.22),transparent 62%)," +
        "radial-gradient(760px 460px at 90% 10%,rgba(99,102,241,.20),transparent 60%)," +
        "linear-gradient(180deg,#05080F 0%,#080D1A 55%,#05070D 100%);" +
        "display:flex;flex-direction:column;align-items:center;padding:18px 14px 36px;overflow-x:hidden}" +
        ".wrap{width:100%;max-width:440px;display:flex;flex-direction:column;gap:14px}" +
        ".topbar{display:flex;align-items:center;justify-content:space-between;padding:8px 10px;" +
        "background:rgba(13,19,34,.72);backdrop-filter:blur(16px);border:1px solid var(--line);border-radius:20px}" +
        ".brand{display:flex;align-items:center;gap:10px;font-weight:800;font-size:17px;letter-spacing:.2px}" +
        ".brand img{width:34px;height:34px;border-radius:10px;box-shadow:0 4px 16px rgba(6,182,212,.32);object-fit:cover}" +
        ".brand span{background:linear-gradient(90deg,var(--sky),#A5B4FC);-webkit-background-clip:text;color:transparent}" +
        ".pill{display:inline-flex;align-items:center;gap:6px;padding:6px 11px;border-radius:99px;font-size:11.5px;font-weight:700;" +
        "background:rgba(6,182,212,.14);color:var(--sky);border:1px solid rgba(56,189,248,.28);white-space:nowrap}" +
        ".card{background:var(--card);backdrop-filter:blur(18px);border:1px solid var(--line);border-radius:26px;padding:22px 20px;" +
        "box-shadow:0 24px 60px rgba(0,0,0,.48);text-align:center}" +
        ".statusrow{display:flex;align-items:center;justify-content:center;gap:8px;font-size:12.5px;color:var(--muted);margin-bottom:18px}" +
        ".dot{width:9px;height:9px;border-radius:50%;background:var(--amber);box-shadow:0 0 10px var(--amber);flex-shrink:0}" +
        ".dot.on{background:var(--green);box-shadow:0 0 10px var(--green)}" +
        ".dot.off{background:var(--rose);box-shadow:0 0 10px var(--rose)}" +
        ".stage{position:relative;width:196px;height:196px;margin:0 auto 20px;display:flex;align-items:center;justify-content:center}" +
        ".ring{position:absolute;inset:0;border-radius:50%;background:conic-gradient(from 0deg,rgba(6,182,212,.85),rgba(99,102,241,.85),rgba(236,72,153,.55),rgba(6,182,212,.85));" +
        "padding:3px;opacity:.55;transition:opacity .35s}" +
        ".stage.playing .ring{opacity:1;animation:spin 10s linear infinite}" +
        ".ring-inner{width:100%;height:100%;border-radius:50%;background:#090E1A}" +
        ".disc{position:relative;width:172px;height:172px;border-radius:50%;overflow:hidden;border:2px solid rgba(255,255,255,.12);" +
        "box-shadow:0 18px 46px rgba(6,182,212,.25),inset 0 0 24px rgba(0,0,0,.45);display:flex;align-items:center;justify-content:center;" +
        "background:radial-gradient(circle at 30% 25%,#13203A,#070B14)}" +
        ".disc img{width:100%;height:100%;object-fit:cover;transition:transform .4s}" +
        ".stage.playing .disc img{transform:scale(1.03)}" +
        ".eq{position:absolute;bottom:10px;left:50%;transform:translateX(-50%);display:flex;align-items:flex-end;gap:4px;height:20px;" +
        "padding:4px 10px;border-radius:99px;background:rgba(5,8,15,.72);backdrop-filter:blur(8px);border:1px solid rgba(255,255,255,.12)}" +
        ".eq i{width:3.5px;height:4px;border-radius:3px;background:linear-gradient(180deg,#38BDF8,#6366F1);transition:height .2s}" +
        ".stage.playing .eq i{animation:bounce .85s ease-in-out infinite alternate}" +
        ".stage.playing .eq i:nth-child(2){animation-delay:.18s}.stage.playing .eq i:nth-child(3){animation-delay:.36s}" +
        ".stage.playing .eq i:nth-child(4){animation-delay:.12s}.stage.playing .eq i:nth-child(5){animation-delay:.44s}" +
        "@keyframes spin{to{transform:rotate(360deg)}}" +
        "@keyframes bounce{0%{height:4px}100%{height:14px}}" +
        ".title{font-size:20px;font-weight:800;line-height:1.25;margin-bottom:5px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}" +
        ".artist{font-size:13.5px;color:var(--muted);margin-bottom:14px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}" +
        ".badge{display:inline-flex;align-items:center;gap:6px;padding:6px 13px;border-radius:99px;font-size:11.5px;font-weight:700;letter-spacing:.3px;" +
        "background:rgba(6,182,212,.12);color:var(--sky);border:1px solid rgba(56,189,248,.24);margin-bottom:16px}" +
        ".badge.live{background:rgba(34,197,94,.14);color:#4ADE80;border-color:rgba(74,222,128,.3)}" +
        ".badge.mic{background:rgba(244,63,94,.16);color:#FB7185;border-color:rgba(251,113,133,.35)}" +
        ".prog{margin:2px 0 16px}" +
        ".bar{width:100%;height:6px;background:rgba(148,163,184,.18);border-radius:99px;overflow:hidden}" +
        ".bar i{display:block;height:100%;width:0%;background:linear-gradient(90deg,var(--cyan),var(--indigo));border-radius:99px;transition:width .35s linear}" +
        ".times{display:flex;justify-content:space-between;font-size:11px;color:var(--muted);margin-top:6px;font-variant-numeric:tabular-nums}" +
        ".vol{display:flex;align-items:center;gap:10px;background:rgba(9,14,26,.65);border:1px solid var(--line);border-radius:16px;padding:10px 12px;margin-bottom:14px}" +
        ".vol button{background:none;border:0;color:var(--text);font-size:18px;cursor:pointer;padding:2px 4px;line-height:1}" +
        "input[type=range]{flex:1;accent-color:#06B6D4;height:6px}" +
        "#volLbl{font-size:12px;font-weight:700;color:var(--sky);min-width:36px;text-align:right;font-variant-numeric:tabular-nums}" +
        ".actions{display:grid;grid-template-columns:repeat(3,1fr);gap:8px}" +
        ".act{background:rgba(255,255,255,.045);border:1px solid var(--line);border-radius:14px;padding:10px 6px;color:var(--text);" +
        "font-size:11.5px;font-weight:700;cursor:pointer;display:flex;flex-direction:column;align-items:center;gap:4px;transition:transform .12s,background .2s}" +
        ".act:active{transform:scale(.96)}" +
        ".act.on{background:rgba(6,182,212,.15);border-color:rgba(56,189,248,.38);color:var(--sky)}" +
        ".act small{font-size:15px;line-height:1}" +
        ".share-card{background:var(--card);backdrop-filter:blur(18px);border:1px solid rgba(56,189,248,.22);border-radius:22px;padding:15px 16px;" +
        "box-shadow:0 16px 40px rgba(0,0,0,.35)}" +
        ".share-top{display:flex;align-items:center;gap:12px;margin-bottom:12px}" +
        ".share-top img{width:44px;height:44px;border-radius:13px;box-shadow:0 6px 20px rgba(6,182,212,.30);object-fit:cover;flex-shrink:0}" +
        ".share-top h3{font-size:14.5px;font-weight:800;margin-bottom:2px}" +
        ".share-top p{font-size:11.5px;color:var(--muted)}" +
        ".url-box{display:flex;align-items:center;gap:8px;background:rgba(5,8,15,.72);border:1px solid var(--line);border-radius:12px;padding:8px 10px;margin-bottom:10px}" +
        ".url-box span{flex:1;font-size:12px;color:var(--sky);overflow:hidden;text-overflow:ellipsis;white-space:nowrap;font-family:ui-monospace,monospace}" +
        ".share-btns{display:flex;gap:8px}" +
        ".sbtn{flex:1;border:0;border-radius:12px;padding:10px 12px;font-size:12.5px;font-weight:800;cursor:pointer;display:flex;align-items:center;justify-content:center;gap:6px}" +
        ".sbtn.primary{background:linear-gradient(90deg,var(--cyan),var(--indigo));color:#fff;box-shadow:0 8px 22px rgba(6,182,212,.28)}" +
        ".sbtn.ghost{background:rgba(255,255,255,.06);color:var(--text);border:1px solid var(--line)}" +
        ".hint{font-size:11.5px;color:#64748B;text-align:center;line-height:1.5;padding:0 6px}" +
        "#overlay{position:fixed;inset:0;background:radial-gradient(600px 400px at 50% 35%,rgba(6,182,212,.22),rgba(5,8,15,.95) 70%);" +
        "backdrop-filter:blur(16px);display:flex;align-items:center;justify-content:center;z-index:20;padding:24px}" +
        ".ov-card{width:100%;max-width:340px;background:rgba(15,23,42,.86);border:1px solid rgba(56,189,248,.28);border-radius:28px;padding:30px 24px;text-align:center;" +
        "box-shadow:0 30px 80px rgba(0,0,0,.65)}" +
        ".ov-card img{width:84px;height:84px;border-radius:24px;margin-bottom:16px;box-shadow:0 12px 34px rgba(6,182,212,.38)}" +
        ".ov-card h2{font-size:21px;font-weight:800;margin-bottom:6px}" +
        ".ov-card p{color:var(--muted);font-size:13px;line-height:1.45;margin-bottom:22px}" +
        "#joinBtn{width:100%;background:linear-gradient(90deg,var(--cyan),var(--indigo));color:#fff;border:0;border-radius:16px;padding:15px 22px;" +
        "font-size:16px;font-weight:800;box-shadow:0 12px 30px rgba(6,182,212,.38);cursor:pointer}" +
        "#toast{position:fixed;bottom:22px;left:50%;transform:translateX(-50%) translateY(80px);background:#0F172A;color:#F8FAFC;" +
        "border:1px solid rgba(56,189,248,.35);padding:10px 18px;border-radius:99px;font-size:12.5px;font-weight:700;opacity:0;" +
        "transition:all .25s;z-index:40;pointer-events:none;box-shadow:0 12px 30px rgba(0,0,0,.5)}" +
        "#toast.show{opacity:1;transform:translateX(-50%) translateY(0)}" +
        "</style></head><body><div class='wrap'>" +

        "<div class='topbar'>" +
        "<div class='brand'><img src='/logo.png' alt='iPlay'><div>iPlay <span>SYNC</span></div></div>" +
        "<div class='pill' id='peersPill'>&#128101; 0/20</div>" +
        "</div>" +

        "<div class='card'>" +
        "<div class='statusrow'><span class='dot' id='dot'></span><span id='conn'>Connecting to iPlay Host...</span></div>" +
        "<div class='stage' id='stage'><div class='ring'><div class='ring-inner'></div></div>" +
        "<div class='disc'><img src='/logo.png' alt='iPlay Logo'></div>" +
        "<div class='eq'><i></i><i></i><i></i><i></i><i></i></div></div>" +
        "<div class='title' id='title'>Waiting for music</div>" +
        "<div class='artist' id='artist'>Connected host will stream automatically</div>" +
        "<div class='badge' id='badge'>Connecting &bull; Up to 20 Speakers</div>" +
        "<div class='prog'><div class='bar'><i id='progFill'></i></div>" +
        "<div class='times'><span id='curT'>0:00</span><span id='durT'>0:00</span></div></div>" +
        "<div class='vol'><button id='muteBtn' title='Mute'>&#128266;</button>" +
        "<input type='range' id='vol' min='0' max='100' value='85'><span id='volLbl'>85%</span></div>" +
        "<div class='actions'>" +
        "<button class='act' id='resyncBtn'><small>&#8635;</small><span>Resync</span></button>" +
        "<button class='act' id='awakeBtn'><small>&#9728;</small><span>Wake Lock</span></button>" +
        "<button class='act' id='topShareBtn'><small>&#10148;</small><span>Share</span></button>" +
        "</div></div>" +

        "<div class='share-card'>" +
        "<div class='share-top'><img src='/logo.png' alt='iPlay Logo'><div>" +
        "<h3>Share iPlay Party Link</h3>" +
        "<p>Anyone on the same Wi-Fi or Hotspot can join &bull; No app needed</p></div></div>" +
        "<div class='url-box'><span id='shareUrl'>Loading link...</span></div>" +
        "<div class='share-btns'>" +
        "<button class='sbtn primary' id='copyBtn'>&#128203; Copy Link</button>" +
        "<button class='sbtn ghost' id='shareBtn'>&#128279; Share</button>" +
        "</div></div>" +

        "<div class='hint'>Keep this tab open — silent keepalive &amp; MediaSession help music keep playing when your phone screen locks.</div>" +
        "</div>" +

        "<div id='overlay'><div class='ov-card'>" +
        "<img src='/logo.png' alt='iPlay Logo'>" +
        "<h2>Join iPlay Music Sync</h2>" +
        "<p id='ovSub'>Tap below to start real-time offline audio synced with the host (up to 20 speakers).</p>" +
        "<button id='joinBtn'>&#9654; Tap to Enable Sound</button>" +
        "</div></div>" +
        "<div id='toast'></div>" +

        "<script>" +
        "var ws=null,ctx=null,gain=null,micGain=null,enabled=false,stoppedByHost=false,vol=0.85,remoteVol=0.85,muted=false,userMuted=false;" +
        "var token=-1,chunks={},nextPts=0,startCtxTime=0,startPts=0,buffering=true,sources=[],playing=false;" +
        "var clockOffset=0,pingId=0,lastSyncHostPts=0,lastSyncH=0,syncPlaying=false,lastMicTime=0,lastErrMs=0;" +
        "var lastTrackPts=0,curTitle='',curArtist='',hostLabel='iPlay Host',durMs=0,lastPosMs=0,lastPosAt=0;" +
        "var SR=44100,wakeLock=null,kaAudio=null,lastDriftFix=0,lastToastT=null;" +
        "var shareLink=location.origin+'/';document.getElementById('shareUrl').textContent=shareLink;" +
        "function showToast(m){var t=document.getElementById('toast');t.textContent=m;t.className='show';clearTimeout(lastToastT);lastToastT=setTimeout(function(){t.className='';},2200);}" +
        "function fmt(ms){if(!ms||ms<0)ms=0;var s=Math.floor(ms/1000);return Math.floor(s/60)+':'+String(s%60).padStart(2,'0');}" +
        "function setBadge(txt,cls){var b=document.getElementById('badge');b.textContent=txt;b.className='badge'+(cls?' '+cls:'');}" +
        "function updateStage(){document.getElementById('stage').className='stage'+(playing&&enabled?' playing':'');}" +
        "function ctxNow(){try{if(ctx.getOutputTimestamp){var t=ctx.getOutputTimestamp();if(t&&t.contextTime>0){return t.contextTime+(performance.now()-t.performanceTime)/1000;}}}catch(e){}return ctx.currentTime;}" +
        "function copyLink(){if(navigator.clipboard&&navigator.clipboard.writeText){navigator.clipboard.writeText(shareLink).then(function(){showToast('iPlay Party Link copied!');}).catch(fallbackCopy);}else fallbackCopy();}" +
        "function fallbackCopy(){var ta=document.createElement('textarea');ta.value=shareLink;document.body.appendChild(ta);ta.select();try{document.execCommand('copy');showToast('iPlay Party Link copied!');}catch(e){}document.body.removeChild(ta);}" +
        "function doShare(){if(navigator.share){navigator.share({title:'iPlay Music Sync',text:'Join my live iPlay party speaker (up to 20 devices):',url:shareLink}).catch(function(){});}else copyLink();}" +
        "document.getElementById('copyBtn').onclick=copyLink;" +
        "document.getElementById('shareBtn').onclick=doShare;" +
        "document.getElementById('topShareBtn').onclick=doShare;" +
        "function requestWake(){var btn=document.getElementById('awakeBtn');try{if('wakeLock' in navigator&&navigator.wakeLock){navigator.wakeLock.request('screen').then(function(wl){wakeLock=wl;btn.className='act on';wl.addEventListener('release',function(){wakeLock=null;btn.className='act';});}).catch(function(){btn.className='act';});}}catch(e){}}" +
        "document.getElementById('awakeBtn').onclick=function(){if(wakeLock){try{wakeLock.release();}catch(e){}wakeLock=null;this.className='act';showToast('Wake Lock off');}else{requestWake();showToast('Keeping screen awake');}};" +
        "function initKeepAlive(){requestWake();try{if(!kaAudio){kaAudio=document.createElement('audio');kaAudio.loop=true;kaAudio.playsInline=true;kaAudio.volume=0.01;kaAudio.src='data:audio/wav;base64,UklGRigAAABXQVZFZm10IBIAAAABAAEARKwAAIhYAQACABAAAABkYXRhAgAAAAEA';kaAudio.play().catch(function(){});}}catch(e){}updateMediaSession();}" +
        "function updateMediaSession(){try{if('mediaSession' in navigator){navigator.mediaSession.metadata=new MediaMetadata({title:curTitle||'iPlay Music Sync',artist:(curArtist||'Live Party')+' • '+hostLabel,album:'iPlay Music Sync (20 Speakers)',artwork:[{src:'/logo.png',sizes:'256x256',type:'image/png'}]});navigator.mediaSession.playbackState=playing?'playing':'paused';}}catch(e){}}" +
        "document.addEventListener('visibilitychange',function(){if(document.visibilityState==='visible'&&enabled){requestWake();if(ctx&&ctx.state==='suspended')ctx.resume().catch(function(){});}});" +
        "document.getElementById('joinBtn').onclick=function(){stoppedByHost=false;if(!ws||ws.readyState>1)connect();" +
        "if(!ctx){var AC=window.AudioContext||window.webkitAudioContext;ctx=new AC();gain=ctx.createGain();gain.gain.value=vol;gain.connect(ctx.destination);micGain=ctx.createGain();micGain.gain.value=0.95;micGain.connect(ctx.destination);}" +
        "if(ctx.resume)ctx.resume();enabled=true;document.getElementById('overlay').style.display='none';" +
        "initKeepAlive();updateStage();if(token>=0){restartScheduling(lastTrackPts);}applyGain();showToast('Sound enabled — syncing live!');};" +
        "function syncVolToHost(){if(ws&&ws.readyState===1){ws.send(JSON.stringify({t:'myvol',vol:userMuted?0:Math.round(vol*100),muted:userMuted||vol===0}));}}" +
        "document.getElementById('vol').oninput=function(e){vol=e.target.value/100;userMuted=(vol===0);document.getElementById('volLbl').textContent=e.target.value+'%';document.getElementById('muteBtn').innerHTML=userMuted?'&#128263;':'&#128266;';applyGain();syncVolToHost();};" +
        "document.getElementById('muteBtn').onclick=function(){userMuted=!userMuted;this.innerHTML=userMuted?'&#128263;':'&#128266;';applyGain();syncVolToHost();};" +
        "document.getElementById('resyncBtn').onclick=function(){if(!ws||ws.readyState>1){connect();showToast('Reconnecting...');return;}if(ctx&&ctx.state==='suspended')ctx.resume().catch(function(){});restartScheduling(lastSyncHostPts||lastTrackPts);setBadge('RESYNCING…','');showToast('Resynced with host!');};" +
        "function applyGain(){if(!gain||!ctx)return;var v=(muted||userMuted)?0:vol*remoteVol;if(Date.now()-lastMicTime<750)v*=0.12;gain.gain.setTargetAtTime(v,ctx.currentTime,0.03);}" +
        "function stopAll(){for(var i=0;i<sources.length;i++){try{sources[i].stop();}catch(e){}}sources=[];}" +
        "function setMeta(title,artist,playingFlag){if(title)curTitle=title;if(artist)curArtist=artist;document.getElementById('title').textContent=curTitle||'Waiting for music';document.getElementById('artist').textContent=(curArtist?curArtist+' \u2022 ':'')+(playingFlag===false?'Paused':'Live from '+hostLabel);updateMediaSession();updateStage();}" +
        "function restartScheduling(pts){stopAll();chunks={};nextPts=pts||0;lastTrackPts=nextPts;buffering=true;}" +
        "function estPlayPts(){if(buffering||!startCtxTime||!ctx)return nextPts;return Math.floor(startPts+(ctxNow()-startCtxTime)*SR);}" +
        "function prunePlayed(){if(buffering||token<0||!ctx)return;var ep=estPlayPts();var ks=Object.keys(chunks).map(Number);for(var i=0;i<ks.length;i++){var c=chunks[ks[i]];if(c&&c.pts+c.frames<=ep-4096)delete chunks[ks[i]];}for(var j=sources.length-1;j>=0;j--){if(sources[j]._endT&&sources[j]._endT<ctxNow()-1)sources.splice(j,1);}}" +
        "function driftCheck(){if(buffering||!lastSyncH||!syncPlaying||token<0||!ctx)return;var now=Date.now();var expPts=lastSyncHostPts+((now+clockOffset-lastSyncH)*44.1);var errMs=(estPlayPts()-expPts)/44.1;lastErrMs=errMs;" +
        "if(Date.now()-lastMicTime>=750)setBadge('SYNCED \u2022 '+(errMs>=0?'+':'')+Math.round(errMs)+'ms','live');" +
        "if(now-lastDriftFix<3000)return;if(Math.abs(errMs)>180){lastDriftFix=now;stopAll();nextPts=expPts+13230;lastTrackPts=nextPts;startPts=nextPts;startCtxTime=ctxNow()+0.1;}}" +
        "function scheduleLoop(){if(!ctx||!enabled||!playing||token<0)return;prunePlayed();driftCheck();" +
        "if(buffering){var count=0,keys=[];for(var k in chunks){keys.push(+k);count++;}keys.sort(function(a,b){return a-b;});" +
        "if(keys.length>0){if(count>=5||keys.length*2048>=10000){startPts=keys[0];nextPts=keys[0];startCtxTime=ctxNow()+0.08;buffering=false;setBadge('SYNCED \u2022 LIVE PARTY','live');}}if(buffering)return;}" +
        "var keys=Object.keys(chunks).map(Number).sort(function(a,b){return a-b;});" +
        "for(var i=0;i<keys.length;i++){var p=keys[i];var c=chunks[p];if(p+c.frames<=nextPts)continue;" +
        "if(p>nextPts){if(p-nextPts>88200){nextPts=p;startPts=nextPts;startCtxTime=ctxNow()+0.08;}else{var when=Math.max(ctxNow()+0.03,startCtxTime+(nextPts-startPts)/SR);var sb=ctx.createBuffer(2,Math.ceil((p-nextPts)*ctx.sampleRate/SR),ctx.sampleRate);var s=ctx.createBufferSource();s.buffer=sb;s.connect(gain);s._endT=when+sb.duration;s.start(when);sources.push(s);nextPts=p;}}" +
        "var when2=startCtxTime+(nextPts-startPts)/SR;if(when2<ctxNow()+0.015){when2=ctxNow()+0.015;startCtxTime=when2-(nextPts-startPts)/SR;}" +
        "if(when2>ctxNow()+2.5)break;" +
        "var offFrames=nextPts>c.pts?nextPts-c.pts:0;if(offFrames>=c.frames)continue;" +
        "var len=c.frames-offFrames;if(len<=0)continue;" +
        "var b=ctx.createBuffer(2,len,SR);var ch0=b.getChannelData(0),ch1=b.getChannelData(1);" +
        "for(var j=0;j<len;j++){ch0[j]=c.l[offFrames+j];ch1[j]=c.r[offFrames+j];}" +
        "var src=ctx.createBufferSource();src.buffer=b;src.connect(gain);src._endT=when2+b.duration;try{src.start(when2);}catch(e){}" +
        "sources.push(src);if(sources.length>90)sources.splice(0,20);nextPts+=len;}}" +
        "setInterval(scheduleLoop,50);" +
        "setInterval(function(){if(durMs>0){var p=playing?lastPosMs+(Date.now()-lastPosAt):lastPosMs;p=Math.max(0,Math.min(durMs,p));document.getElementById('progFill').style.width=(p*100/durMs)+'%';document.getElementById('curT').textContent=fmt(p);document.getElementById('durT').textContent=fmt(durMs);}},400);" +
        "function decodeAudio(buf){var dv=new DataView(buf);var tok=dv.getInt32(0);var pts=bufPtsLegacy(dv,4);var frames=dv.getUint16(12);if(frames<=0||frames>2048)return;" +
        "if(tok!==token){token=tok;restartScheduling(pts);}" +
        "var u8=new Uint8Array(buf);var l=new Float32Array(frames),r=new Float32Array(frames);" +
        "for(var b=0;b<2;b++){var base=14+b*1032;var bf=Math.min(1024,frames-b*1024);if(bf<=0)break;" +
        "var lp=dv.getInt16(base,true),li=dv.getUint8(base+2);if(li>88)li=88;var rp=dv.getInt16(base+4,true),ri=dv.getUint8(base+6);if(ri>88)ri=88;" +
        "l[b*1024]=lp/32768;r[b*1024]=rp/32768;" +
        "for(var i=1;i<bf;i++){var byteOff=base+8+((i-1)>>1);var nl=(i&1)?(u8[byteOff]&15):((u8[byteOff]>>4)&15);lp=decNib(nl,lp,li);li=nxtIdx(li,nl);l[b*1024+i]=lp/32768;" +
        "var rOff=base+8+512+((i-1)>>1);var nr=(i&1)?(u8[rOff]&15):((u8[rOff]>>4)&15);rp=decNib(nr,rp,ri);ri=nxtIdx(ri,nr);r[b*1024+i]=rp/32768;}}" +
        "chunks[pts]={pts:pts,frames:frames,l:l,r:r};prunePlayed();var cnt=0;for(var k in chunks)cnt++;if(cnt>90){var old=Object.keys(chunks).map(Number).sort(function(a,b){return a-b;});for(var z=0;z<cnt-85;z++)delete chunks[old[z]];}" +
        "if(enabled&&playing)scheduleLoop();}" +
        "function bufPtsLegacy(dv,o){var hi=dv.getInt32(o),lo=dv.getInt32(o+4)>>>0;return hi*4294967296+lo;}" +
        "var STEP=[7,8,9,10,11,12,13,14,16,17,19,21,23,25,28,31,34,37,41,45,50,55,60,66,73,80,88,97,107,118,130,143,157,173,190,209,230,253,279,307,337,371,408,449,494,544,598,658,724,796,876,963,1060,1166,1282,1411,1552,1707,1878,2066,2272,2499,2749,3024,3327,3660,4026,4428,4871,5358,5894,6484,7132,7845,8630,9493,10442,11487,12635,13899,15289,16818,18500,20350,22385,24623,27086,29794,32767];" +
        "var IDX=[-1,-1,-1,-1,2,4,6,8,-1,-1,-1,-1,2,4,6,8];" +
        "function decNib(n,p,idx){var st=STEP[idx];var dq=st>>3;if(n&4)dq+=st;if(n&2)dq+=st>>1;if(n&1)dq+=st>>2;if(n&8)p-=dq;else p+=dq;if(p>32767)p=32767;if(p<-32768)p=-32768;return p;}" +
        "function nxtIdx(idx,n){idx+=IDX[n&15];if(idx<0)idx=0;if(idx>88)idx=88;return idx;}" +
        "function handleMsg(ev){if(typeof ev.data==='string'){try{onJson(JSON.parse(ev.data));}catch(e){}return;}" +
        "ev.data.arrayBuffer().then(function(ab){var u8=new Uint8Array(ab);var type=u8[0];var body=ab.slice(1);" +
        "if(type===2){try{onJson(JSON.parse(new TextDecoder().decode(new Uint8Array(body))));}catch(e){}}else if(type===16){decodeAudio(body);}else if(type===18){playMic(body);}});}" +
        "function playMic(body){if(!ctx||!enabled)return;var dv=new DataView(body);var n=(body.byteLength-4)>>1;if(n<=0)return;" +
        "lastMicTime=Date.now();setBadge('HOST MIC LIVE','mic');applyGain();clearTimeout(window._micT);window._micT=setTimeout(function(){if(Date.now()-lastMicTime>=740){applyGain();setBadge('SYNCED \u2022 LIVE PARTY','live');}},800);" +
        "var b=ctx.createBuffer(1,n,22050);var d=b.getChannelData(0);for(var i=0;i<n;i++)d[i]=dv.getInt16(4+i*2,true)/32768;" +
        "var s=ctx.createBufferSource();s.buffer=b;s.connect(micGain);var now=ctxNow();if(!window._nextMicT||window._nextMicT<now+0.04||window._nextMicT>now+0.5)window._nextMicT=now+0.08;try{s.start(window._nextMicT);}catch(e){}window._nextMicT+=b.duration;}" +
        "function updatePeers(c,m){if(typeof c==='number')document.getElementById('peersPill').innerHTML='&#128101; '+c+'/'+(m||20);}" +
        "function onJson(m){" +
        "if(m.t==='welcome'){if(m.host)hostLabel=m.host;updatePeers(m.clients,m.max);document.getElementById('ovSub').textContent='Connected to '+hostLabel+'. Tap below to enable live synced audio.';" +
        "if(m.state){var st=m.state;playing=!!st.playing;durMs=st.durationMs||durMs;lastPosMs=Math.round((st.ptsFrame||0)/44.1);lastPosAt=Date.now();setMeta(st.title,st.artist,playing);if(st.token!==undefined){token=st.token;lastTrackPts=st.ptsFrame||0;if(playing){restartScheduling(lastTrackPts);if(ctx){startCtxTime=ctxNow()+0.25;startPts=nextPts;}}else setBadge('PAUSED BY HOST','');}}}" +
        "else if(m.t==='track'){token=m.token;playing=!!m.playing;durMs=m.durationMs||0;lastPosMs=Math.round((m.ptsFrame||0)/44.1);lastPosAt=Date.now();setMeta(m.title,m.artist,playing);restartScheduling(m.ptsFrame||0);if(ctx){startPts=nextPts;startCtxTime=ctxNow()+0.25;}setBadge(playing?'BUFFERING\u2026':'PAUSED BY HOST','');}" +
        "else if(m.t==='playstate'){var wasP=playing;playing=!!m.playing;if(m.ptsFrame!==undefined){lastPosMs=Math.round(m.ptsFrame/44.1);lastPosAt=Date.now();}setMeta(m.title||curTitle,m.artist||curArtist,playing);if(!playing){var ep=estPlayPts();stopAll();nextPts=ep;lastTrackPts=ep;startPts=ep;if(ctx)startCtxTime=ctxNow()+0.1;buffering=false;setBadge('PAUSED BY HOST','');}else if(!wasP){if(ctx){startPts=nextPts;startCtxTime=ctxNow()+0.1;}setBadge('SYNCED \u2022 LIVE PARTY','live');}}" +
        "else if(m.t==='setvol'){remoteVol=(typeof m.vol==='number'?m.vol:85)/100;muted=!!m.muted;applyGain();}" +
        "else if(m.t==='full'){stoppedByHost=true;stopAll();document.getElementById('dot').className='dot off';document.getElementById('conn').textContent='Party full (20/20 devices connected)';document.getElementById('overlay').style.display='flex';try{ws.close();}catch(e){}}" +
        "else if(m.t==='bye'){stoppedByHost=true;stopAll();document.getElementById('dot').className='dot off';document.getElementById('conn').textContent='Disconnected by host';document.getElementById('overlay').style.display='flex';try{ws.close();}catch(e){}}" +
        "else if(m.t==='mic_start'){lastMicTime=Date.now();setBadge('HOST MIC LIVE','mic');applyGain();}" +
        "else if(m.t==='mic_stop'){lastMicTime=0;applyGain();setBadge(playing?'SYNCED \u2022 LIVE PARTY':'PAUSED BY HOST',playing?'live':'');}" +
        "else if(m.t==='pong'){var r=Date.now()-m.c;var off=m.h-(m.c+r/2);clockOffset=clockOffset*0.7+off*0.3;}" +
        "else if(m.t==='sync'){syncPlaying=!!m.playing;if(token<0&&m.token!==undefined)token=m.token;lastSyncHostPts=m.hostPts||lastSyncHostPts;lastSyncH=m.h||lastSyncH;if(m.durationMs)durMs=m.durationMs;if(typeof m.posMs==='number'){lastPosMs=m.posMs;lastPosAt=Date.now();}updatePeers(m.clients,m.max);}}" +
        "function connect(){var proto=(location.protocol==='https:')?'wss://':'ws://';ws=new WebSocket(proto+location.host+'/ws');ws.binaryType='blob';" +
        "ws.onopen=function(){document.getElementById('dot').className='dot on';document.getElementById('conn').textContent='Connected to '+hostLabel;" +
        "ws.send(JSON.stringify({t:'hello',name:'Browser '+(navigator.platform||'Speaker')}));};" +
        "ws.onmessage=handleMsg;" +
        "ws.onclose=function(){document.getElementById('dot').className='dot off';if(!stoppedByHost){document.getElementById('conn').textContent='Disconnected \u2014 reconnecting...';setBadge('RECONNECTING\u2026','');setTimeout(connect,1500);}};" +
        "ws.onerror=function(){try{ws.close();}catch(e){}};}" +
        "connect();" +
        "setInterval(function(){if(ws&&ws.readyState===1){pingId++;ws.send(JSON.stringify({t:'ping',c:Date.now()}));}},2000);" +
        "</script></body></html>";
}
