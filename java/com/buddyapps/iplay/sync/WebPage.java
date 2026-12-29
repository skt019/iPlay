package com.buddyapps.iplay.sync;

/**
 * Ultra-refined single-screen (ZERO-scroll, 100dvh) Cinema browser speaker client served over HTTP
 * on the iPlay Music Sync host port. Features ambient bokeh + glass sheen lighting, 3D specular
 * vinyl groove disc around the official iPlay logo (/logo.png), razor-sharp HiDPI 3-mode neon
 * visualizer with peak-hold bars & dual wave, glowing progress thumb, 4-bar Wi-Fi signal meter,
 * Smooth/Balanced/Fast selector, single-row Share Link strip, and tiny pulsing heartbeat footer.
 */
public class WebPage {
    public static final String HTML =
        "<!DOCTYPE html><html lang='en'><head><meta charset='utf-8'>" +
        "<meta name='viewport' content='width=device-width,initial-scale=1,maximum-scale=1,viewport-fit=cover'>" +
        "<meta name='theme-color' content='#03060C'>" +
        "<title>iPlay Music Sync — Live Party Speaker</title>" +
        "<link rel='icon' type='image/png' href='/logo.png'>" +
        "<link rel='apple-touch-icon' href='/logo.png'>" +
        "<meta property='og:type' content='website'>" +
        "<meta property='og:site_name' content='iPlay Music Sync'>" +
        "<meta property='og:title' content='Join my iPlay Music Sync Party'>" +
        "<meta property='og:description' content='Smooth zero-buffer offline Wi-Fi sync — up to 20 speakers, zero login.'>" +
        "<meta property='og:image' content='/logo.png'>" +
        "<meta name='twitter:card' content='summary'>" +
        "<meta name='twitter:title' content='iPlay Music Sync — Live Party Speaker'>" +
        "<meta name='twitter:image' content='/logo.png'>" +
        "<style>" +
        ":root{--bg:#03060C;--card:rgba(11,17,33,.72);--line:rgba(148,163,184,.16);--cyan:#06B6D4;--sky:#38BDF8;--indigo:#6366F1;--pink:#EC4899;--green:#22C55E;--amber:#F59E0B;--rose:#F43F5E;--text:#F8FAFC;--muted:#94A3B8}" +
        "*{box-sizing:border-box;margin:0;padding:0;-webkit-tap-highlight-color:transparent}" +
        "html,body{height:100%;height:100dvh;overflow:hidden}" +
        "body{font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;color:var(--text);" +
        "background:#03060C;position:relative;display:flex;align-items:center;justify-content:center;padding:8px 10px}" +
        ".bg-aura{position:fixed;inset:-24%;z-index:0;pointer-events:none;filter:blur(76px);opacity:.72;" +
        "background:radial-gradient(38% 34% at 16% 14%,rgba(6,182,212,.46),transparent 70%)," +
        "radial-gradient(36% 32% at 86% 12%,rgba(99,102,241,.44),transparent 70%)," +
        "radial-gradient(34% 28% at 50% 90%,rgba(236,72,153,.28),transparent 72%);" +
        "animation:aura 15s ease-in-out infinite alternate}" +
        ".bg-grid{position:fixed;inset:0;z-index:0;pointer-events:none;opacity:.05;" +
        "background-image:linear-gradient(rgba(255,255,255,.55) 1px,transparent 1px),linear-gradient(90deg,rgba(255,255,255,.55) 1px,transparent 1px);background-size:34px 34px;" +
        "mask-image:radial-gradient(circle at 50% 45%,#000 18%,transparent 78%)}" +
        ".orb{position:fixed;border-radius:50%;pointer-events:none;z-index:0;filter:blur(2px);opacity:.22;animation:float 11s ease-in-out infinite alternate}" +
        ".orb.a{width:110px;height:110px;left:-28px;top:24%;background:radial-gradient(circle,#38BDF8,transparent 70%)}" +
        ".orb.b{width:130px;height:130px;right:-36px;bottom:20%;background:radial-gradient(circle,#EC4899,transparent 70%);animation-delay:-4s}" +
        "@keyframes aura{0%{transform:translate3d(-2%,-1%,0) scale(1)}100%{transform:translate3d(2%,2%,0) scale(1.07)}}" +
        "@keyframes float{0%{transform:translateY(-10px)}100%{transform:translateY(14px)}}" +
        ".wrap{position:relative;z-index:1;width:100%;max-width:420px;height:100%;max-height:760px;display:flex;flex-direction:column;justify-content:space-between;gap:7px}" +
        ".topbar{display:flex;align-items:center;justify-content:space-between;padding:6px 10px;" +
        "background:linear-gradient(135deg,rgba(19,28,50,.82),rgba(9,14,26,.76));backdrop-filter:blur(24px);border:1px solid var(--line);border-radius:16px;" +
        "box-shadow:0 8px 24px rgba(0,0,0,.38),inset 0 1px 0 rgba(255,255,255,.08);flex-shrink:0}" +
        ".brand{display:flex;align-items:center;gap:8px;font-weight:800;font-size:15px;letter-spacing:.2px}" +
        ".brand img{width:28px;height:28px;border-radius:9px;box-shadow:0 0 16px rgba(6,182,212,.48);object-fit:cover}" +
        ".brand span{background:linear-gradient(90deg,#38BDF8,#818CF8,#F472B6);-webkit-background-clip:text;color:transparent}" +
        ".tb-right{display:flex;align-items:center;gap:6px}" +
        ".sig{display:flex;align-items:flex-end;gap:2px;height:12px}" +
        ".sig i{width:2.5px;border-radius:2px;background:rgba(148,163,184,.28)}" +
        ".sig i:nth-child(1){height:4px}.sig i:nth-child(2){height:6.5px}.sig i:nth-child(3){height:9px}.sig i:nth-child(4){height:12px}" +
        ".sig.g i{background:#22C55E;box-shadow:0 0 6px rgba(34,197,94,.5)}.sig.y i:nth-child(-n+3){background:#F59E0B}.sig.r i:nth-child(1){background:#F43F5E}" +
        ".pill{display:inline-flex;align-items:center;gap:4px;padding:4px 9px;border-radius:99px;font-size:10.5px;font-weight:800;" +
        "background:rgba(6,182,212,.15);color:var(--sky);border:1px solid rgba(56,189,248,.32);font-variant-numeric:tabular-nums}" +
        ".card{position:relative;background:linear-gradient(155deg,rgba(18,26,48,.78),rgba(8,13,26,.82));backdrop-filter:blur(26px);" +
        "border:1px solid rgba(148,163,184,.18);border-radius:24px;padding:12px 14px 11px;overflow:hidden;" +
        "box-shadow:0 26px 64px rgba(0,0,0,.62),inset 0 1px 0 rgba(255,255,255,.10);text-align:center;flex:1;min-height:0;display:flex;flex-direction:column;justify-content:space-evenly;gap:5px}" +
        ".card::before{content:'';position:absolute;top:-40%;left:-20%;width:140%;height:70%;pointer-events:none;" +
        "background:linear-gradient(120deg,rgba(255,255,255,.06),transparent 52%);transform:rotate(-8deg)}" +
        ".statusrow{position:relative;display:flex;align-items:center;justify-content:center;gap:6px;font-size:10.5px;color:var(--muted)}" +
        ".dot{width:7px;height:7px;border-radius:50%;background:var(--amber);box-shadow:0 0 8px var(--amber)}" +
        ".dot.on{background:var(--green);box-shadow:0 0 12px var(--green)}.dot.off{background:var(--rose);box-shadow:0 0 10px var(--rose)}" +
        ".stage{position:relative;width:124px;height:124px;margin:0 auto;display:flex;align-items:center;justify-content:center;flex-shrink:0}" +
        ".halo{position:absolute;inset:-12px;border-radius:50%;background:radial-gradient(circle,rgba(6,182,212,.42),rgba(99,102,241,.24) 44%,rgba(236,72,153,.10) 64%,transparent 76%);opacity:.4}" +
        ".stage.playing .halo{opacity:1;animation:pulse 2.2s ease-in-out infinite}" +
        ".ring{position:absolute;inset:0;border-radius:50%;padding:3px;opacity:.7;" +
        "background:conic-gradient(from 0deg,#06B6D4,#6366F1,#EC4899,#F59E0B,#22C55E,#06B6D4);box-shadow:0 0 22px rgba(6,182,212,.28)}" +
        ".stage.playing .ring{opacity:1;animation:spin 7.5s linear infinite}" +
        ".ring-inner{width:100%;height:100%;border-radius:50%;background:repeating-radial-gradient(circle,#070C18 0,#070C18 3px,#131D34 4px,#070C18 5.5px)}" +
        ".disc{position:relative;width:96px;height:96px;border-radius:50%;overflow:hidden;border:2px solid rgba(255,255,255,.22);" +
        "box-shadow:0 14px 32px rgba(0,0,0,.7),0 0 26px rgba(56,189,248,.26);background:#070B14}" +
        ".disc img{width:100%;height:100%;object-fit:cover}" +
        ".disc::after{content:'';position:absolute;inset:0;background:linear-gradient(135deg,rgba(255,255,255,.24),transparent 42%,rgba(0,0,0,.18))}" +
        ".eq{position:absolute;bottom:4px;left:50%;transform:translateX(-50%);display:flex;align-items:flex-end;gap:2.5px;height:14px;" +
        "padding:2px 7px;border-radius:99px;background:rgba(3,6,12,.85);border:1px solid rgba(255,255,255,.15);z-index:2}" +
        ".eq i{width:2.5px;height:3px;border-radius:3px;background:linear-gradient(180deg,#38BDF8,#818CF8,#EC4899)}" +
        ".stage.playing .eq i{animation:bounce .78s ease-in-out infinite alternate}" +
        ".stage.playing .eq i:nth-child(2){animation-delay:.15s}.stage.playing .eq i:nth-child(3){animation-delay:.30s}" +
        ".stage.playing .eq i:nth-child(4){animation-delay:.08s}.stage.playing .eq i:nth-child(5){animation-delay:.38s}" +
        "@keyframes spin{to{transform:rotate(360deg)}}" +
        "@keyframes pulse{0%,100%{transform:scale(.95);opacity:.65}50%{transform:scale(1.08);opacity:1}}" +
        "@keyframes bounce{0%{height:3px}100%{height:9px}}" +
        ".viz-box{position:relative;width:100%;cursor:pointer;border-radius:12px;background:rgba(3,6,12,.52);border:1px solid rgba(56,189,248,.14);padding:3px 7px;flex-shrink:0}" +
        "#viz{width:100%;height:30px;display:block}" +
        ".viz-tag{position:absolute;top:2px;right:7px;font-size:7.5px;font-weight:800;color:rgba(148,163,184,.72);text-transform:uppercase;letter-spacing:.4px}" +
        ".title{font-size:15.5px;font-weight:800;line-height:1.2;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}" +
        ".artist{font-size:11px;color:var(--muted);white-space:nowrap;overflow:hidden;text-overflow:ellipsis}" +
        ".badge{display:inline-flex;align-self:center;align-items:center;gap:5px;padding:3px 10px;border-radius:99px;font-size:9.5px;font-weight:800;letter-spacing:.35px;" +
        "background:rgba(6,182,212,.14);color:var(--sky);border:1px solid rgba(56,189,248,.28)}" +
        ".badge.live{background:rgba(34,197,94,.16);color:#4ADE80;border-color:rgba(74,222,128,.36);box-shadow:0 0 14px rgba(34,197,94,.18)}" +
        ".badge.mic{background:rgba(244,63,94,.2);color:#FB7185;border-color:rgba(251,113,133,.40)}" +
        ".buf-row{display:flex;gap:4px;background:rgba(4,8,16,.74);border:1px solid var(--line);border-radius:11px;padding:3px}" +
        ".buf-row button{flex:1;border:0;background:none;color:var(--muted);font-size:10px;font-weight:800;padding:5px 2px;border-radius:8px;cursor:pointer;transition:all .18s}" +
        ".buf-row button.on{background:linear-gradient(90deg,rgba(6,182,212,.34),rgba(99,102,241,.34));color:#F8FAFC;border:1px solid rgba(56,189,248,.42);box-shadow:0 2px 10px rgba(6,182,212,.18)}" +
        ".chips{display:grid;grid-template-columns:repeat(3,1fr);gap:5px}" +
        ".chip{background:rgba(4,8,16,.68);border:1px solid var(--line);border-radius:10px;padding:4px 4px}" +
        ".chip b{display:block;font-size:10.5px;color:var(--sky);font-variant-numeric:tabular-nums}.chip b.ok{color:#4ADE80}.chip b.warn{color:#FBBF24}" +
        ".chip small{font-size:8px;color:var(--muted);text-transform:uppercase;letter-spacing:.4px}" +
        ".bar{position:relative;width:100%;height:6px;background:rgba(148,163,184,.20);border-radius:99px}" +
        ".bar i{position:relative;display:block;height:100%;width:0%;background:linear-gradient(90deg,var(--cyan),var(--indigo),var(--pink));border-radius:99px;transition:width .35s linear;box-shadow:0 0 10px rgba(56,189,248,.45)}" +
        ".bar i::after{content:'';position:absolute;right:-4px;top:50%;transform:translateY(-50%);width:10px;height:10px;border-radius:50%;background:#fff;box-shadow:0 0 10px #38BDF8}" +
        ".times{display:flex;justify-content:space-between;font-size:9.5px;color:var(--muted);margin-top:4px;font-variant-numeric:tabular-nums}" +
        ".vol{display:flex;align-items:center;gap:8px;background:rgba(4,8,16,.72);border:1px solid var(--line);border-radius:12px;padding:6px 10px}" +
        ".vol button{background:none;border:0;color:var(--text);font-size:15px;cursor:pointer;line-height:1}" +
        "input[type=range]{flex:1;accent-color:#06B6D4;height:5px}" +
        "#volLbl{font-size:11px;font-weight:800;color:var(--sky);min-width:32px;text-align:right;font-variant-numeric:tabular-nums}" +
        ".actions{display:grid;grid-template-columns:repeat(4,1fr);gap:5px}" +
        ".act{background:rgba(255,255,255,.05);border:1px solid var(--line);border-radius:11px;padding:6px 2px;color:var(--text);" +
        "font-size:9.5px;font-weight:700;cursor:pointer;display:flex;flex-direction:column;align-items:center;gap:2px;transition:transform .12s,background .18s}" +
        ".act:active{transform:scale(.94)}" +
        ".act.on{background:rgba(6,182,212,.18);border-color:rgba(56,189,248,.46);color:var(--sky);box-shadow:0 0 12px rgba(6,182,212,.16)}" +
        ".act small{font-size:13px;line-height:1}" +
        ".share-bar{display:flex;align-items:center;gap:7px;background:linear-gradient(135deg,rgba(18,26,48,.82),rgba(8,13,26,.80));backdrop-filter:blur(22px);" +
        "border:1px solid rgba(56,189,248,.26);border-radius:15px;padding:7px 9px;box-shadow:0 10px 26px rgba(0,0,0,.38);flex-shrink:0}" +
        ".share-bar img{width:28px;height:28px;border-radius:8px;object-fit:cover;flex-shrink:0;box-shadow:0 0 14px rgba(6,182,212,.38)}" +
        ".share-url{flex:1;min-width:0;font-size:10px;color:var(--sky);white-space:nowrap;overflow:hidden;text-overflow:ellipsis;font-family:ui-monospace,monospace}" +
        ".sb{border:0;border-radius:9px;padding:6px 9px;font-size:10px;font-weight:800;cursor:pointer;text-decoration:none;white-space:nowrap;flex-shrink:0}" +
        ".sb.p{background:linear-gradient(90deg,var(--cyan),var(--indigo));color:#fff;box-shadow:0 4px 12px rgba(6,182,212,.28)}" +
        ".sb.g{background:rgba(255,255,255,.07);color:var(--text);border:1px solid var(--line)}" +
        ".dev-foot{text-align:center;padding:2px 4px 0;font-size:8.5px;letter-spacing:.3px;color:rgba(148,163,184,.58);user-select:none;flex-shrink:0;display:flex;align-items:center;justify-content:center;gap:4px}" +
        ".rainbow-dev{font-size:9px;font-weight:800;letter-spacing:.3px;" +
        "background:linear-gradient(90deg,#FF4D4D,#FFA938,#FFE94A,#39E58C,#38BDF8,#8B5CF6,#EC4899,#FF4D4D);" +
        "background-size:260% 100%;-webkit-background-clip:text;background-clip:text;color:transparent;animation:rb 4.5s linear infinite}" +
        ".hb{display:inline-block;font-size:9.5px;color:#FF2D55;text-shadow:0 0 8px rgba(255,45,85,.9);animation:hb 1.25s ease-in-out infinite;transform-origin:center}" +
        "@keyframes hb{0%,100%{transform:scale(1);opacity:.72;text-shadow:0 0 4px rgba(255,45,85,.5)}18%{transform:scale(1.36);opacity:1;text-shadow:0 0 12px rgba(255,45,85,1)}34%{transform:scale(.96);opacity:.82}50%{transform:scale(1.26);opacity:1;text-shadow:0 0 10px rgba(255,45,85,.95)}}" +
        "@keyframes rb{0%{background-position:0% 50%}100%{background-position:260% 50%}}" +
        "#overlay{position:fixed;inset:0;background:radial-gradient(620px 420px at 50% 34%,rgba(6,182,212,.28),rgba(3,6,12,.95) 72%);" +
        "backdrop-filter:blur(22px);display:flex;align-items:center;justify-content:center;z-index:20;padding:24px}" +
        ".ov-card{width:100%;max-width:330px;background:rgba(12,18,34,.90);border:1px solid rgba(56,189,248,.34);border-radius:26px;padding:26px 20px;text-align:center;" +
        "box-shadow:0 30px 80px rgba(0,0,0,.74)}" +
        ".ov-card img{width:76px;height:76px;border-radius:22px;margin-bottom:14px;box-shadow:0 12px 36px rgba(6,182,212,.48)}" +
        ".ov-card h2{font-size:19.5px;font-weight:800;margin-bottom:6px}" +
        ".ov-card p{color:var(--muted);font-size:12px;line-height:1.45;margin-bottom:18px}" +
        "#joinBtn{width:100%;background:linear-gradient(90deg,var(--cyan),var(--indigo));color:#fff;border:0;border-radius:14px;padding:14px 20px;" +
        "font-size:15px;font-weight:800;box-shadow:0 12px 30px rgba(6,182,212,.42);cursor:pointer}" +
        "#toast{position:fixed;bottom:18px;left:50%;transform:translateX(-50%) translateY(60px);background:#0F172A;color:#F8FAFC;" +
        "border:1px solid rgba(56,189,248,.40);padding:7px 14px;border-radius:99px;font-size:11px;font-weight:700;opacity:0;transition:all .22s;z-index:40;pointer-events:none}" +
        "#toast.show{opacity:1;transform:translateX(-50%) translateY(0)}" +
        "</style></head><body><div class='bg-aura'></div><div class='bg-grid'></div><div class='orb a'></div><div class='orb b'></div><div class='wrap'>" +

        "<div class='topbar'>" +
        "<div class='brand'><img src='/logo.png' alt='iPlay'><div>iPlay <span>SYNC</span></div></div>" +
        "<div class='tb-right'><div class='sig' id='sigMeter'><i></i><i></i><i></i><i></i></div>" +
        "<div class='pill' id='peersPill'>&#128101; 0/20</div></div>" +
        "</div>" +

        "<div class='card'>" +
        "<div class='statusrow'><span class='dot' id='dot'></span><span id='conn'>Connecting to iPlay Host...</span></div>" +
        "<div class='stage' id='stage'><div class='halo'></div><div class='ring'><div class='ring-inner'></div></div>" +
        "<div class='disc'><img src='/logo.png' alt='iPlay Logo'></div>" +
        "<div class='eq'><i></i><i></i><i></i><i></i><i></i></div></div>" +
        "<div class='viz-box' id='vizBox' title='Tap to switch visualizer'><canvas id='viz'></canvas><span class='viz-tag' id='vizTag'>Bars</span></div>" +
        "<div><div class='title' id='title'>Waiting for music</div><div class='artist' id='artist'>Connected host will stream automatically</div></div>" +
        "<div class='badge' id='badge'>Smooth Zero-Buffer &bull; Ready</div>" +
        "<div class='buf-row'><button id='mSmooth' class='on'>Smooth</button><button id='mBal'>Balanced</button><button id='mFast'>Fast</button></div>" +
        "<div class='chips'>" +
        "<div class='chip'><b id='latVal' class='ok'>0ms</b><small>Drift</small></div>" +
        "<div class='chip'><b id='bufVal'>0 pkts</b><small>Buffer</small></div>" +
        "<div class='chip'><b id='rttVal'>-- ms</b><small>Wi-Fi RTT</small></div>" +
        "</div>" +
        "<div><div class='bar'><i id='progFill'></i></div><div class='times'><span id='curT'>0:00</span><span id='durT'>0:00</span></div></div>" +
        "<div class='vol'><button id='muteBtn' title='Mute'>&#128266;</button><input type='range' id='vol' min='0' max='100' value='85'><span id='volLbl'>85%</span></div>" +
        "<div class='actions'>" +
        "<button class='act' id='actMute'><small>&#128263;</small><span>Mute</span></button>" +
        "<button class='act' id='resyncBtn'><small>&#8635;</small><span>Resync</span></button>" +
        "<button class='act' id='awakeBtn'><small>&#9728;</small><span>Awake</span></button>" +
        "<button class='act' id='topShareBtn'><small>&#10148;</small><span>Share</span></button>" +
        "</div></div>" +

        "<div class='share-bar'>" +
        "<img src='/logo.png' alt='iPlay'>" +
        "<span class='share-url' id='shareUrl'>Loading...</span>" +
        "<button class='sb p' id='copyBtn'>Copy</button>" +
        "<button class='sb g' id='shareBtn'>Share</button>" +
        "<a class='sb g' id='waBtn' target='_blank' rel='noopener'>WA</a>" +
        "</div>" +

        "<div class='dev-foot'><span>Developer &middot;</span><span class='rainbow-dev'>Santosh</span><span class='hb'>&#10084;&#65039;</span><span class='rainbow-dev'>Thakur</span></div>" +
        "</div>" +

        "<div id='overlay'><div class='ov-card'>" +
        "<img src='/logo.png' alt='iPlay Logo'>" +
        "<h2>Join iPlay Music Sync</h2>" +
        "<p id='ovSub'>Tap below to start smooth, zero-buffer offline audio synced with the host (up to 20 speakers).</p>" +
        "<button id='joinBtn'>&#9654; Tap to Enable Sound</button>" +
        "</div></div>" +
        "<div id='toast'></div>" +

        "<script>" +
        "var ws=null,ctx=null,gain=null,micGain=null,analyser=null,vizData=null,timeData=null,enabled=false,stoppedByHost=false,vol=0.85,remoteVol=0.85,muted=false,userMuted=false;" +
        "var token=-1,chunks={},nextPts=0,startCtxTime=0,startPts=0,buffering=true,sources=[],playing=false;" +
        "var rttSamples=[],clockOffset=0,lastSyncHostPts=0,lastSyncH=0,syncPlaying=false,lastMicTime=0,filteredErr=0,hasErr=false,curRate=1.0;" +
        "var lastTrackPts=0,curTitle='',curArtist='',hostLabel='iPlay Host',durMs=0,lastPosMs=0,lastPosAt=0;" +
        "var SR=44100,wakeLock=null,kaAudio=null,lastDriftFix=0,lastToastT=null,vizMode=0,peaks=[];" +
        "var PROFILES={0:{pre:6,sec:0.18,ahead:1.2,jump:850,cd:3500,lbl:'Smooth'},1:{pre:4,sec:0.12,ahead:0.85,jump:600,cd:3000,lbl:'Balanced'},2:{pre:3,sec:0.07,ahead:0.55,jump:400,cd:2500,lbl:'Fast'}};" +
        "var profIdx=0,P=PROFILES[0];" +
        "function setProf(i){profIdx=i;P=PROFILES[i];document.getElementById('mSmooth').className=i===0?'on':'';document.getElementById('mBal').className=i===1?'on':'';document.getElementById('mFast').className=i===2?'on':'';setBadge((playing?'SMOOTH LOCK':'READY')+' \u2022 '+P.lbl,playing?'live':'');showToast(P.lbl+' buffer active');if(enabled&&playing)restartScheduling(lastSyncHostPts||lastTrackPts);}" +
        "document.getElementById('mSmooth').onclick=function(){setProf(0);};document.getElementById('mBal').onclick=function(){setProf(1);};document.getElementById('mFast').onclick=function(){setProf(2);};" +
        "var shareLink=location.origin+'/';document.getElementById('shareUrl').textContent=shareLink;" +
        "document.getElementById('waBtn').href='https://wa.me/?text='+encodeURIComponent('Join my live iPlay Music Sync Party (up to 20 speakers): '+shareLink);" +
        "function showToast(m){var t=document.getElementById('toast');t.textContent=m;t.className='show';clearTimeout(lastToastT);lastToastT=setTimeout(function(){t.className='';},2000);}" +
        "function fmt(ms){if(!ms||ms<0)ms=0;var s=Math.floor(ms/1000);return Math.floor(s/60)+':'+String(s%60).padStart(2,'0');}" +
        "function setBadge(txt,cls){var b=document.getElementById('badge');b.textContent=txt;b.className='badge'+(cls?' '+cls:'');}" +
        "function updateStage(){document.getElementById('stage').className='stage'+(playing&&enabled?' playing':'');}" +
        "function updateLatUi(ms){var el=document.getElementById('latVal');var v=Math.round(Math.abs(ms));el.textContent=(ms>=0?'+':'-')+v+'ms';el.className=v<=60?'ok':'warn';}" +
        "function updateSig(rtt){var el=document.getElementById('rttVal');el.textContent=Math.round(rtt)+' ms';var s=document.getElementById('sigMeter');s.className='sig '+(rtt<30?'g':rtt<90?'y':'r');}" +
        "function ctxNow(){try{if(ctx.getOutputTimestamp){var t=ctx.getOutputTimestamp();if(t&&t.contextTime>0){return t.contextTime+(performance.now()-t.performanceTime)/1000;}}}catch(e){}return ctx.currentTime;}" +
        "function copyLink(){if(navigator.clipboard&&navigator.clipboard.writeText){navigator.clipboard.writeText(shareLink).then(function(){showToast('Party link copied!');}).catch(fallbackCopy);}else fallbackCopy();}" +
        "function fallbackCopy(){var ta=document.createElement('textarea');ta.value=shareLink;document.body.appendChild(ta);ta.select();try{document.execCommand('copy');showToast('Party link copied!');}catch(e){}document.body.removeChild(ta);}" +
        "function doShare(){if(navigator.share){navigator.share({title:'iPlay Music Sync',text:'Join my live iPlay party speaker (up to 20 devices):',url:shareLink}).catch(function(){});}else copyLink();}" +
        "document.getElementById('copyBtn').onclick=copyLink;document.getElementById('shareBtn').onclick=doShare;document.getElementById('topShareBtn').onclick=doShare;" +
        "function requestWake(){var btn=document.getElementById('awakeBtn');try{if('wakeLock' in navigator&&navigator.wakeLock){navigator.wakeLock.request('screen').then(function(wl){wakeLock=wl;btn.className='act on';wl.addEventListener('release',function(){wakeLock=null;btn.className='act';});}).catch(function(){btn.className='act';});}}catch(e){}}" +
        "document.getElementById('awakeBtn').onclick=function(){if(wakeLock){try{wakeLock.release();}catch(e){}wakeLock=null;this.className='act';showToast('Wake Lock off');}else{requestWake();showToast('Keeping screen awake');}};" +
        "function initKeepAlive(){requestWake();try{if(!kaAudio){kaAudio=document.createElement('audio');kaAudio.loop=true;kaAudio.playsInline=true;kaAudio.volume=0.01;kaAudio.src='data:audio/wav;base64,UklGRigAAABXQVZFZm10IBIAAAABAAEARKwAAIhYAQACABAAAABkYXRhAgAAAAEA';kaAudio.play().catch(function(){});}}catch(e){}updateMediaSession();}" +
        "function updateMediaSession(){try{if('mediaSession' in navigator){navigator.mediaSession.metadata=new MediaMetadata({title:curTitle||'iPlay Music Sync',artist:(curArtist||'Live Party')+' • '+hostLabel,album:'iPlay Music Sync (20 Speakers)',artwork:[{src:'/logo.png',sizes:'256x256',type:'image/png'}]});navigator.mediaSession.playbackState=playing?'playing':'paused';}}catch(e){}}" +
        "document.addEventListener('visibilitychange',function(){if(document.visibilityState==='visible'&&enabled){requestWake();if(ctx&&ctx.state==='suspended')ctx.resume().catch(function(){});}});" +
        "var vCv=document.getElementById('viz'),vCtx=vCv.getContext('2d'),VMODES=['Bars','Wave','Mirror'];" +
        "function fitViz(){var dpr=Math.min(window.devicePixelRatio||1,2);var r=vCv.getBoundingClientRect();vCv.width=Math.max(120,Math.round(r.width*dpr));vCv.height=Math.max(30,Math.round(r.height*dpr));}" +
        "window.addEventListener('resize',fitViz);fitViz();" +
        "document.getElementById('vizBox').onclick=function(){vizMode=(vizMode+1)%3;document.getElementById('vizTag').textContent=VMODES[vizMode];};" +
        "function drawViz(){requestAnimationFrame(drawViz);var w=vCv.width,h=vCv.height;vCtx.clearRect(0,0,w,h);var active=(analyser&&vizData&&playing&&enabled);" +
        "if(vizMode===1){if(active)analyser.getByteTimeDomainData(timeData);for(var layer=0;layer<2;layer++){vCtx.beginPath();vCtx.lineWidth=(layer===0?3:1.8);var gr=vCtx.createLinearGradient(0,0,w,0);gr.addColorStop(0,'#38BDF8');gr.addColorStop(0.5,'#818CF8');gr.addColorStop(1,'#EC4899');vCtx.strokeStyle=gr;vCtx.globalAlpha=layer===0?0.95:0.42;vCtx.shadowColor='#38BDF8';vCtx.shadowBlur=layer===0?8:0;" +
        "for(var i=0;i<64;i++){var v=active?(timeData[i]-128)/128:Math.sin(Date.now()/380+i*0.28+layer)*0.04;var x=i*w/63,y=h/2+v*(h*(layer===0?0.44:0.28));if(i===0)vCtx.moveTo(x,y);else vCtx.lineTo(x,y);}vCtx.stroke();}vCtx.globalAlpha=1;vCtx.shadowBlur=0;return;}" +
        "if(active)analyser.getByteFrequencyData(vizData);var bars=vizMode===2?26:32,gap=Math.max(3,Math.round(w/95)),bw=(w-(bars-1)*gap)/bars;vCtx.shadowColor='rgba(56,189,248,.45)';vCtx.shadowBlur=6;" +
        "for(var j=0;j<bars;j++){var val=0.07;if(active)val=Math.max(0.07,vizData[Math.floor(j*vizData.length/bars)]/255);" +
        "var bh=Math.max(4,val*(h-8));if(!peaks[j]||bh>peaks[j])peaks[j]=bh;else peaks[j]=Math.max(bh,peaks[j]-1.1);" +
        "var x=j*(bw+gap),y=vizMode===2?(h-bh)/2:(h-bh-2);var g=vCtx.createLinearGradient(0,y,0,y+bh);g.addColorStop(0,'#38BDF8');g.addColorStop(0.55,'#818CF8');g.addColorStop(1,'#EC4899');" +
        "vCtx.fillStyle=g;if(vCtx.roundRect){vCtx.beginPath();vCtx.roundRect(x,y,bw,bh,3);vCtx.fill();}else{vCtx.fillRect(x,y,bw,bh);}" +
        "if(vizMode===0){vCtx.fillStyle='rgba(255,255,255,.78)';vCtx.fillRect(x,Math.max(0,h-peaks[j]-4),bw,2);}}vCtx.shadowBlur=0;}" +
        "drawViz();" +
        "document.getElementById('joinBtn').onclick=function(){stoppedByHost=false;if(!ws||ws.readyState>1)connect();" +
        "if(!ctx){var AC=window.AudioContext||window.webkitAudioContext;ctx=new AC();gain=ctx.createGain();gain.gain.value=vol;" +
        "analyser=ctx.createAnalyser();analyser.fftSize=128;vizData=new Uint8Array(analyser.frequencyBinCount);timeData=new Uint8Array(analyser.frequencyBinCount);" +
        "gain.connect(analyser);analyser.connect(ctx.destination);micGain=ctx.createGain();micGain.gain.value=0.95;micGain.connect(ctx.destination);}" +
        "if(ctx.resume)ctx.resume();enabled=true;document.getElementById('overlay').style.display='none';" +
        "fitViz();initKeepAlive();updateStage();if(token>=0){restartScheduling(lastTrackPts);}applyGain();showToast('Smooth zero-buffer audio active!');};" +
        "function syncVolToHost(){if(ws&&ws.readyState===1){ws.send(JSON.stringify({t:'myvol',vol:userMuted?0:Math.round(vol*100),muted:userMuted||vol===0}));}}" +
        "function setMuteUi(){document.getElementById('muteBtn').innerHTML=userMuted?'&#128263;':'&#128266;';document.getElementById('actMute').className='act'+(userMuted?' on':'');}" +
        "document.getElementById('vol').oninput=function(e){vol=e.target.value/100;userMuted=(vol===0);document.getElementById('volLbl').textContent=e.target.value+'%';setMuteUi();applyGain();syncVolToHost();};" +
        "document.getElementById('muteBtn').onclick=function(){userMuted=!userMuted;setMuteUi();applyGain();syncVolToHost();};" +
        "document.getElementById('actMute').onclick=function(){userMuted=!userMuted;setMuteUi();applyGain();syncVolToHost();};" +
        "document.getElementById('resyncBtn').onclick=function(){if(!ws||ws.readyState>1){connect();showToast('Reconnecting...');return;}if(ctx&&ctx.state==='suspended')ctx.resume().catch(function(){});restartScheduling(lastSyncHostPts||lastTrackPts);setBadge('RESYNCING\u2026','');showToast('Resynced smoothly!');};" +
        "function applyGain(){if(!gain||!ctx)return;var v=(muted||userMuted)?0:vol*remoteVol;if(Date.now()-lastMicTime<750)v*=0.12;gain.gain.setTargetAtTime(v,ctx.currentTime,0.03);}" +
        "function stopAll(){for(var i=0;i<sources.length;i++){try{sources[i].stop();}catch(e){}}sources=[];curRate=1.0;}" +
        "function setMeta(title,artist,playingFlag){if(title)curTitle=title;if(artist)curArtist=artist;document.getElementById('title').textContent=curTitle||'Waiting for music';document.getElementById('artist').textContent=(curArtist?curArtist+' \u2022 ':'')+(playingFlag===false?'Paused':'Live from '+hostLabel);updateMediaSession();updateStage();}" +
        "function restartScheduling(pts){stopAll();chunks={};nextPts=pts||0;lastTrackPts=nextPts;buffering=true;hasErr=false;}" +
        "function estPlayPts(){if(buffering||!startCtxTime||!ctx)return nextPts;return Math.floor(startPts+(ctxNow()-startCtxTime)*SR);}" +
        "function prunePlayed(){if(buffering||token<0||!ctx)return;var ep=estPlayPts();var ks=Object.keys(chunks).map(Number);for(var i=0;i<ks.length;i++){var c=chunks[ks[i]];if(c&&c.pts+c.frames<=ep-4096)delete chunks[ks[i]];}for(var j=sources.length-1;j>=0;j--){if(sources[j]._endT&&sources[j]._endT<ctxNow()-0.8)sources.splice(j,1);}}" +
        "function driftCheck(){if(buffering||!lastSyncH||!syncPlaying||token<0||!ctx)return;var now=Date.now();var expPts=lastSyncHostPts+((now+clockOffset-lastSyncH)*44.1);var raw=(estPlayPts()-expPts)/44.1;" +
        "if(!hasErr){filteredErr=raw;hasErr=true;}else{filteredErr=filteredErr*0.72+raw*0.28;}var errMs=filteredErr;updateLatUi(errMs);" +
        "if(errMs>120)curRate=0.985;else if(errMs>45)curRate=0.992;else if(errMs<-120)curRate=1.015;else if(errMs<-45)curRate=1.008;else curRate=1.0;" +
        "if(Date.now()-lastMicTime>=750)setBadge((Math.abs(errMs)<=120?'SMOOTH LOCK':'SYNCING')+' \u2022 '+P.lbl,Math.abs(errMs)<=120?'live':'');" +
        "if(now-lastDriftFix<P.cd)return;if(Math.abs(raw)>P.jump){lastDriftFix=now;stopAll();nextPts=expPts+Math.round(P.sec*SR);lastTrackPts=nextPts;startPts=nextPts;startCtxTime=ctxNow()+P.sec;hasErr=false;}}" +
        "function scheduleLoop(){if(!ctx||!enabled||!playing||token<0)return;prunePlayed();driftCheck();" +
        "if(buffering){var count=0,keys=[];for(var k in chunks){keys.push(+k);count++;}keys.sort(function(a,b){return a-b;});" +
        "if(keys.length>0){if(count>=P.pre){startPts=keys[0];nextPts=keys[0];startCtxTime=ctxNow()+P.sec;buffering=false;setBadge('SMOOTH LOCK \u2022 '+P.lbl,'live');}}if(buffering)return;}" +
        "var keys=Object.keys(chunks).map(Number).sort(function(a,b){return a-b;});" +
        "for(var i=0;i<keys.length;i++){var p=keys[i];var c=chunks[p];if(p+c.frames<=nextPts)continue;" +
        "if(p>nextPts){if(p-nextPts>22050){nextPts=p;startPts=nextPts;startCtxTime=ctxNow()+P.sec;}else{var when=Math.max(ctxNow()+0.02,startCtxTime+(nextPts-startPts)/SR);var sb=ctx.createBuffer(2,Math.ceil((p-nextPts)*ctx.sampleRate/SR),ctx.sampleRate);var s=ctx.createBufferSource();s.buffer=sb;s.connect(gain);s._endT=when+sb.duration;s.start(when);sources.push(s);nextPts=p;}}" +
        "var when2=startCtxTime+(nextPts-startPts)/SR;if(when2<ctxNow()+0.015){when2=ctxNow()+0.015;startCtxTime=when2-(nextPts-startPts)/SR;}" +
        "if(when2>ctxNow()+P.ahead)break;" +
        "var offFrames=nextPts>c.pts?nextPts-c.pts:0;if(offFrames>=c.frames)continue;" +
        "var len=c.frames-offFrames;if(len<=0)continue;" +
        "var b=ctx.createBuffer(2,len,SR);var ch0=b.getChannelData(0),ch1=b.getChannelData(1);" +
        "for(var j=0;j<len;j++){ch0[j]=c.l[offFrames+j];ch1[j]=c.r[offFrames+j];}" +
        "var src=ctx.createBufferSource();src.buffer=b;src.playbackRate.value=curRate;src.connect(gain);src._endT=when2+(b.duration/curRate);try{src.start(when2);}catch(e){}" +
        "sources.push(src);if(sources.length>75)sources.splice(0,18);nextPts+=len;}}" +
        "setInterval(scheduleLoop,35);" +
        "setInterval(function(){if(durMs>0){var p=playing?lastPosMs+(Date.now()-lastPosAt):lastPosMs;p=Math.max(0,Math.min(durMs,p));document.getElementById('progFill').style.width=(p*100/durMs)+'%';document.getElementById('curT').textContent=fmt(p);document.getElementById('durT').textContent=fmt(durMs);}},350);" +
        "function decodeAudio(buf){var dv=new DataView(buf);var tok=dv.getInt32(0);var pts=bufPtsLegacy(dv,4);var frames=dv.getUint16(12);if(frames<=0||frames>2048)return;" +
        "if(tok!==token){token=tok;restartScheduling(pts);}" +
        "var u8=new Uint8Array(buf);var l=new Float32Array(frames),r=new Float32Array(frames);" +
        "for(var b=0;b<2;b++){var base=14+b*1032;var bf=Math.min(1024,frames-b*1024);if(bf<=0)break;" +
        "var lp=dv.getInt16(base,true),li=dv.getUint8(base+2);if(li>88)li=88;var rp=dv.getInt16(base+4,true),ri=dv.getUint8(base+6);if(ri>88)ri=88;" +
        "l[b*1024]=lp/32768;r[b*1024]=rp/32768;" +
        "for(var i=1;i<bf;i++){var byteOff=base+8+((i-1)>>1);var nl=(i&1)?(u8[byteOff]&15):((u8[byteOff]>>4)&15);lp=decNib(nl,lp,li);li=nxtIdx(li,nl);l[b*1024+i]=lp/32768;" +
        "var rOff=base+8+512+((i-1)>>1);var nr=(i&1)?(u8[rOff]&15):((u8[rOff]>>4)&15);rp=decNib(nr,rp,ri);ri=nxtIdx(ri,nr);r[b*1024+i]=rp/32768;}}" +
        "chunks[pts]={pts:pts,frames:frames,l:l,r:r};prunePlayed();var cnt=0;for(var k in chunks)cnt++;document.getElementById('bufVal').textContent=cnt+' pkts';" +
        "if(cnt>48){var old=Object.keys(chunks).map(Number).sort(function(a,b){return a-b;});for(var z=0;z<cnt-42;z++)delete chunks[old[z]];}" +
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
        "lastMicTime=Date.now();setBadge('HOST MIC LIVE','mic');applyGain();clearTimeout(window._micT);window._micT=setTimeout(function(){if(Date.now()-lastMicTime>=740){applyGain();setBadge('SMOOTH LOCK \u2022 '+P.lbl,'live');}},800);" +
        "var b=ctx.createBuffer(1,n,22050);var d=b.getChannelData(0);for(var i=0;i<n;i++)d[i]=dv.getInt16(4+i*2,true)/32768;" +
        "var s=ctx.createBufferSource();s.buffer=b;s.connect(micGain);var now=ctxNow();if(!window._nextMicT||window._nextMicT<now+0.03||window._nextMicT>now+0.35)window._nextMicT=now+0.06;try{s.start(window._nextMicT);}catch(e){}window._nextMicT+=b.duration;}" +
        "function updatePeers(c,m){if(typeof c==='number')document.getElementById('peersPill').innerHTML='&#128101; '+c+'/'+(m||20);}" +
        "function onJson(m){" +
        "if(m.t==='welcome'){if(m.host)hostLabel=m.host;updatePeers(m.clients,m.max);document.getElementById('ovSub').textContent='Connected to '+hostLabel+'. Tap below for smooth zero-buffer audio.';" +
        "if(m.state){var st=m.state;playing=!!st.playing;durMs=st.durationMs||durMs;lastPosMs=Math.round((st.ptsFrame||0)/44.1);lastPosAt=Date.now();setMeta(st.title,st.artist,playing);if(st.token!==undefined){token=st.token;lastTrackPts=st.ptsFrame||0;if(playing){restartScheduling(lastTrackPts);if(ctx){startCtxTime=ctxNow()+P.sec;startPts=nextPts;}}else setBadge('PAUSED BY HOST','');}}}" +
        "else if(m.t==='track'){token=m.token;playing=!!m.playing;durMs=m.durationMs||0;lastPosMs=Math.round((m.ptsFrame||0)/44.1);lastPosAt=Date.now();setMeta(m.title,m.artist,playing);restartScheduling(m.ptsFrame||0);if(ctx){startPts=nextPts;startCtxTime=ctxNow()+P.sec;}setBadge(playing?'BUFFERING\u2026':'PAUSED BY HOST','');}" +
        "else if(m.t==='playstate'){var wasP=playing;playing=!!m.playing;if(m.ptsFrame!==undefined){lastPosMs=Math.round(m.ptsFrame/44.1);lastPosAt=Date.now();}setMeta(m.title||curTitle,m.artist||curArtist,playing);if(!playing){var ep=estPlayPts();stopAll();nextPts=ep;lastTrackPts=ep;startPts=ep;if(ctx)startCtxTime=ctxNow()+P.sec;buffering=false;setBadge('PAUSED BY HOST','');}else if(!wasP){if(ctx){startPts=nextPts;startCtxTime=ctxNow()+P.sec;}setBadge('SMOOTH LOCK \u2022 '+P.lbl,'live');}}" +
        "else if(m.t==='setvol'){remoteVol=(typeof m.vol==='number'?m.vol:85)/100;muted=!!m.muted;applyGain();}" +
        "else if(m.t==='full'){stoppedByHost=true;stopAll();document.getElementById('dot').className='dot off';document.getElementById('conn').textContent='Party full (20/20 devices connected)';document.getElementById('overlay').style.display='flex';try{ws.close();}catch(e){}}" +
        "else if(m.t==='bye'){stoppedByHost=true;stopAll();document.getElementById('dot').className='dot off';document.getElementById('conn').textContent='Disconnected by host';document.getElementById('overlay').style.display='flex';try{ws.close();}catch(e){}}" +
        "else if(m.t==='mic_start'){lastMicTime=Date.now();setBadge('HOST MIC LIVE','mic');applyGain();}" +
        "else if(m.t==='mic_stop'){lastMicTime=0;applyGain();setBadge(playing?'SMOOTH LOCK \u2022 '+P.lbl:'PAUSED BY HOST',playing?'live':'');}" +
        "else if(m.t==='pong'){var r=Date.now()-m.c;var off=m.h-(m.c+r/2);updateSig(r);rttSamples.push([r,off]);if(rttSamples.length>8)rttSamples.shift();var best=rttSamples[0];for(var i=1;i<rttSamples.length;i++)if(rttSamples[i][0]<best[0])best=rttSamples[i];clockOffset=best[1];}" +
        "else if(m.t==='sync'){syncPlaying=!!m.playing;if(token<0&&m.token!==undefined)token=m.token;lastSyncHostPts=m.hostPts||lastSyncHostPts;lastSyncH=m.h||lastSyncH;if(m.durationMs)durMs=m.durationMs;if(typeof m.posMs==='number'){lastPosMs=m.posMs;lastPosAt=Date.now();}updatePeers(m.clients,m.max);}}" +
        "function connect(){var proto=(location.protocol==='https:')?'wss://':'ws://';ws=new WebSocket(proto+location.host+'/ws');ws.binaryType='blob';" +
        "ws.onopen=function(){document.getElementById('dot').className='dot on';document.getElementById('conn').textContent='Connected to '+hostLabel;" +
        "ws.send(JSON.stringify({t:'hello',name:'Browser '+(navigator.platform||'Speaker')}));};" +
        "ws.onmessage=handleMsg;" +
        "ws.onclose=function(){document.getElementById('dot').className='dot off';if(!stoppedByHost){document.getElementById('conn').textContent='Disconnected \u2014 reconnecting...';setBadge('RECONNECTING\u2026','');setTimeout(connect,1000);}};" +
        "ws.onerror=function(){try{ws.close();}catch(e){}};}" +
        "connect();" +
        "setInterval(function(){if(ws&&ws.readyState===1)ws.send(JSON.stringify({t:'ping',c:Date.now()}));},1000);" +
        "</script></body></html>";
}
