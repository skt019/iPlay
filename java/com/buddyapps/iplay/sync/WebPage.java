package com.buddyapps.iplay.sync;

/**
 * Built-in Cinema browser speaker client served over HTTP on the iPlay Music Sync host port.
 * Defaults to silky-smooth zero-buffering playback using gentle playbackRate PLL drift correction
 * (no choppy hard-flushes on Wi-Fi jitter!), plus selectable Smooth / Balanced / Fast buffer profiles,
 * 3-mode interactive Web Audio visualizer, live Wi-Fi signal meter, official iPlay logo (/logo.png),
 * Share Party Link card, and tiny animated rainbow developer footer.
 */
public class WebPage {
    public static final String HTML =
        "<!DOCTYPE html><html lang='en'><head><meta charset='utf-8'>" +
        "<meta name='viewport' content='width=device-width,initial-scale=1,maximum-scale=1,viewport-fit=cover'>" +
        "<meta name='theme-color' content='#04070E'>" +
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
        ":root{--bg:#04070E;--card:rgba(12,18,34,.74);--line:rgba(148,163,184,.14);--cyan:#06B6D4;--sky:#38BDF8;--indigo:#6366F1;--pink:#EC4899;--green:#22C55E;--amber:#F59E0B;--rose:#F43F5E;--text:#F8FAFC;--muted:#94A3B8}" +
        "*{box-sizing:border-box;margin:0;padding:0;-webkit-tap-highlight-color:transparent}" +
        "body{font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;color:var(--text);min-height:100vh;" +
        "background:#04070E;position:relative;display:flex;flex-direction:column;align-items:center;padding:15px 13px 18px;overflow-x:hidden}" +
        ".bg-aura{position:fixed;inset:-22%;z-index:0;pointer-events:none;filter:blur(75px);opacity:.68;" +
        "background:radial-gradient(40% 35% at 18% 16%,rgba(6,182,212,.40),transparent 70%)," +
        "radial-gradient(38% 34% at 84% 12%,rgba(99,102,241,.38),transparent 70%)," +
        "radial-gradient(34% 30% at 50% 88%,rgba(236,72,153,.22),transparent 72%);" +
        "animation:aura 16s ease-in-out infinite alternate}" +
        ".bg-grid{position:fixed;inset:0;z-index:0;pointer-events:none;opacity:.045;" +
        "background-image:linear-gradient(rgba(255,255,255,.5) 1px,transparent 1px),linear-gradient(90deg,rgba(255,255,255,.5) 1px,transparent 1px);background-size:42px 42px}" +
        "@keyframes aura{0%{transform:translate3d(-2%,-1%,0) scale(1)}100%{transform:translate3d(2%,2%,0) scale(1.07)}}" +
        ".wrap{position:relative;z-index:1;width:100%;max-width:440px;display:flex;flex-direction:column;gap:12px;flex:1}" +
        ".topbar{display:flex;align-items:center;justify-content:space-between;padding:8px 10px;" +
        "background:var(--card);backdrop-filter:blur(24px);border:1px solid var(--line);border-radius:20px;box-shadow:0 10px 30px rgba(0,0,0,.38)}" +
        ".brand{display:flex;align-items:center;gap:10px;font-weight:800;font-size:16px;letter-spacing:.2px}" +
        ".brand img{width:34px;height:34px;border-radius:10px;box-shadow:0 0 18px rgba(6,182,212,.42);object-fit:cover}" +
        ".brand span{background:linear-gradient(90deg,#38BDF8,#818CF8,#F472B6);-webkit-background-clip:text;color:transparent}" +
        ".tb-right{display:flex;align-items:center;gap:7px}" +
        ".sig{display:flex;align-items:flex-end;gap:2px;height:14px;padding:0 2px}" +
        ".sig i{width:3px;border-radius:2px;background:rgba(148,163,184,.28);transition:background .3s}" +
        ".sig i:nth-child(1){height:5px}.sig i:nth-child(2){height:8px}.sig i:nth-child(3){height:11px}.sig i:nth-child(4){height:14px}" +
        ".sig.g i{background:#22C55E}.sig.y i:nth-child(-n+3){background:#F59E0B}.sig.r i:nth-child(1){background:#F43F5E}" +
        ".pill{display:inline-flex;align-items:center;gap:5px;padding:6px 10px;border-radius:99px;font-size:11px;font-weight:800;" +
        "background:rgba(6,182,212,.14);color:var(--sky);border:1px solid rgba(56,189,248,.30);white-space:nowrap;font-variant-numeric:tabular-nums}" +
        ".card{background:var(--card);backdrop-filter:blur(26px);border:1px solid var(--line);border-radius:28px;padding:18px 17px 16px;" +
        "box-shadow:0 28px 70px rgba(0,0,0,.58),inset 0 1px 0 rgba(255,255,255,.07);text-align:center}" +
        ".statusrow{display:flex;align-items:center;justify-content:center;gap:7px;font-size:11.5px;color:var(--muted);margin-bottom:13px}" +
        ".dot{width:8px;height:8px;border-radius:50%;background:var(--amber);box-shadow:0 0 10px var(--amber);flex-shrink:0}" +
        ".dot.on{background:var(--green);box-shadow:0 0 12px var(--green)}" +
        ".dot.off{background:var(--rose);box-shadow:0 0 10px var(--rose)}" +
        ".stage{position:relative;width:188px;height:188px;margin:0 auto 12px;display:flex;align-items:center;justify-content:center}" +
        ".halo{position:absolute;inset:-10px;border-radius:50%;background:radial-gradient(circle,rgba(6,182,212,.34),rgba(99,102,241,.18) 48%,transparent 72%);" +
        "opacity:.35;transition:opacity .4s}" +
        ".stage.playing .halo{opacity:1;animation:pulse 2.4s ease-in-out infinite}" +
        ".ring{position:absolute;inset:0;border-radius:50%;padding:3px;opacity:.60;" +
        "background:conic-gradient(from 0deg,#06B6D4,#6366F1,#EC4899,#F59E0B,#22C55E,#06B6D4);transition:opacity .35s}" +
        ".stage.playing .ring{opacity:1;animation:spin 8s linear infinite}" +
        ".ring-inner{width:100%;height:100%;border-radius:50%;background:repeating-radial-gradient(circle,#080D1A 0,#080D1A 4px,#11192E 5px,#080D1A 6px)}" +
        ".disc{position:relative;width:146px;height:146px;border-radius:50%;overflow:hidden;border:2.5px solid rgba(255,255,255,.16);" +
        "box-shadow:0 16px 42px rgba(0,0,0,.65),0 0 30px rgba(6,182,212,.22);background:#070B14}" +
        ".disc img{width:100%;height:100%;object-fit:cover}" +
        ".eq{position:absolute;bottom:8px;left:50%;transform:translateX(-50%);display:flex;align-items:flex-end;gap:3.5px;height:19px;" +
        "padding:4px 9px;border-radius:99px;background:rgba(4,7,14,.80);backdrop-filter:blur(8px);border:1px solid rgba(255,255,255,.12)}" +
        ".eq i{width:3px;height:4px;border-radius:3px;background:linear-gradient(180deg,#38BDF8,#818CF8,#EC4899)}" +
        ".stage.playing .eq i{animation:bounce .82s ease-in-out infinite alternate}" +
        ".stage.playing .eq i:nth-child(2){animation-delay:.16s}.stage.playing .eq i:nth-child(3){animation-delay:.32s}" +
        ".stage.playing .eq i:nth-child(4){animation-delay:.10s}.stage.playing .eq i:nth-child(5){animation-delay:.40s}" +
        "@keyframes spin{to{transform:rotate(360deg)}}" +
        "@keyframes pulse{0%,100%{transform:scale(.96);opacity:.62}50%{transform:scale(1.07);opacity:1}}" +
        "@keyframes bounce{0%{height:4px}100%{height:12px}}" +
        ".viz-box{position:relative;width:100%;margin:0 auto 10px;cursor:pointer;border-radius:14px;background:rgba(4,7,14,.42);border:1px solid rgba(148,163,184,.09);padding:5px 8px}" +
        "#viz{width:100%;height:38px;display:block}" +
        ".viz-tag{position:absolute;top:5px;right:8px;font-size:8.5px;font-weight:700;color:rgba(148,163,184,.65);letter-spacing:.4px;text-transform:uppercase}" +
        ".title{font-size:19px;font-weight:800;line-height:1.25;margin-bottom:4px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}" +
        ".artist{font-size:12.5px;color:var(--muted);margin-bottom:10px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}" +
        ".badge{display:inline-flex;align-items:center;gap:6px;padding:5px 13px;border-radius:99px;font-size:10.5px;font-weight:800;letter-spacing:.35px;" +
        "background:rgba(6,182,212,.12);color:var(--sky);border:1px solid rgba(56,189,248,.26);margin-bottom:11px}" +
        ".badge.live{background:rgba(34,197,94,.14);color:#4ADE80;border-color:rgba(74,222,128,.32)}" +
        ".badge.mic{background:rgba(244,63,94,.18);color:#FB7185;border-color:rgba(251,113,133,.36)}" +
        ".buf-row{display:flex;gap:6px;background:rgba(5,9,18,.68);border:1px solid var(--line);border-radius:13px;padding:4px;margin-bottom:11px}" +
        ".buf-row button{flex:1;border:0;background:none;color:var(--muted);font-size:11px;font-weight:800;padding:7px 4px;border-radius:9px;cursor:pointer;transition:all .2s}" +
        ".buf-row button.on{background:linear-gradient(90deg,rgba(6,182,212,.28),rgba(99,102,241,.28));color:#F8FAFC;border:1px solid rgba(56,189,248,.34)}" +
        ".chips{display:grid;grid-template-columns:repeat(3,1fr);gap:7px;margin-bottom:12px}" +
        ".chip{background:rgba(5,9,18,.64);border:1px solid var(--line);border-radius:12px;padding:6px 5px}" +
        ".chip b{display:block;font-size:12px;color:var(--sky);font-variant-numeric:tabular-nums}" +
        ".chip b.ok{color:#4ADE80}.chip b.warn{color:#FBBF24}" +
        ".chip small{font-size:9px;color:var(--muted);text-transform:uppercase;letter-spacing:.5px}" +
        ".prog{margin:2px 0 12px}" +
        ".bar{width:100%;height:6px;background:rgba(148,163,184,.18);border-radius:99px;overflow:hidden}" +
        ".bar i{display:block;height:100%;width:0%;background:linear-gradient(90deg,var(--cyan),var(--indigo),var(--pink));border-radius:99px;transition:width .35s linear}" +
        ".times{display:flex;justify-content:space-between;font-size:10.5px;color:var(--muted);margin-top:5px;font-variant-numeric:tabular-nums}" +
        ".vol{display:flex;align-items:center;gap:10px;background:rgba(5,9,18,.68);border:1px solid var(--line);border-radius:16px;padding:9px 12px;margin-bottom:11px}" +
        ".vol button{background:none;border:0;color:var(--text);font-size:17px;cursor:pointer;padding:2px 4px;line-height:1}" +
        "input[type=range]{flex:1;accent-color:#06B6D4;height:6px}" +
        "#volLbl{font-size:12px;font-weight:800;color:var(--sky);min-width:36px;text-align:right;font-variant-numeric:tabular-nums}" +
        ".actions{display:grid;grid-template-columns:repeat(4,1fr);gap:7px}" +
        ".act{background:rgba(255,255,255,.045);border:1px solid var(--line);border-radius:14px;padding:9px 4px;color:var(--text);" +
        "font-size:10.5px;font-weight:700;cursor:pointer;display:flex;flex-direction:column;align-items:center;gap:3px;transition:transform .12s,background .2s}" +
        ".act:active{transform:scale(.95)}" +
        ".act.on{background:rgba(6,182,212,.16);border-color:rgba(56,189,248,.42);color:var(--sky)}" +
        ".act small{font-size:15px;line-height:1}" +
        ".share-card{background:var(--card);backdrop-filter:blur(24px);border:1px solid rgba(56,189,248,.22);border-radius:22px;padding:14px 15px;" +
        "box-shadow:0 16px 40px rgba(0,0,0,.40),inset 0 1px 0 rgba(255,255,255,.06)}" +
        ".share-top{display:flex;align-items:center;gap:11px;margin-bottom:10px}" +
        ".share-top img{width:42px;height:42px;border-radius:12px;box-shadow:0 6px 20px rgba(6,182,212,.34);object-fit:cover;flex-shrink:0}" +
        ".share-top h3{font-size:13.5px;font-weight:800;margin-bottom:2px}" +
        ".share-top p{font-size:10.5px;color:var(--muted)}" +
        ".url-box{display:flex;align-items:center;gap:8px;background:rgba(4,7,14,.78);border:1px solid var(--line);border-radius:11px;padding:8px 10px;margin-bottom:9px}" +
        ".url-box span{flex:1;font-size:11.5px;color:var(--sky);overflow:hidden;text-overflow:ellipsis;white-space:nowrap;font-family:ui-monospace,monospace}" +
        ".share-btns{display:flex;gap:7px}" +
        ".sbtn{flex:1;border:0;border-radius:11px;padding:10px 8px;font-size:12px;font-weight:800;cursor:pointer;display:flex;align-items:center;justify-content:center;gap:5px;text-decoration:none}" +
        ".sbtn.primary{background:linear-gradient(90deg,var(--cyan),var(--indigo));color:#fff;box-shadow:0 8px 20px rgba(6,182,212,.28)}" +
        ".sbtn.ghost{background:rgba(255,255,255,.06);color:var(--text);border:1px solid var(--line)}" +
        ".hint{font-size:10.5px;color:#64748B;text-align:center;line-height:1.45;padding:0 6px}" +
        ".dev-foot{text-align:center;margin-top:auto;padding:12px 4px 2px;font-size:8.5px;letter-spacing:.3px;color:rgba(148,163,184,.55);user-select:none}" +
        ".rainbow-dev{font-size:9px;font-weight:800;letter-spacing:.3px;" +
        "background:linear-gradient(90deg,#FF4D4D,#FFA938,#FFE94A,#39E58C,#38BDF8,#8B5CF6,#EC4899,#FF4D4D);" +
        "background-size:260% 100%;-webkit-background-clip:text;background-clip:text;color:transparent;" +
        "animation:rb 4.5s linear infinite}" +
        ".rainbow-heart{font-size:8px;-webkit-text-fill-color:initial;color:#FF4D6D}" +
        "@keyframes rb{0%{background-position:0% 50%}100%{background-position:260% 50%}}" +
        "#overlay{position:fixed;inset:0;background:radial-gradient(620px 420px at 50% 34%,rgba(6,182,212,.26),rgba(4,7,14,.95) 72%);" +
        "backdrop-filter:blur(20px);display:flex;align-items:center;justify-content:center;z-index:20;padding:24px}" +
        ".ov-card{width:100%;max-width:340px;background:rgba(12,18,34,.90);border:1px solid rgba(56,189,248,.32);border-radius:28px;padding:28px 22px;text-align:center;" +
        "box-shadow:0 30px 80px rgba(0,0,0,.72)}" +
        ".ov-card img{width:84px;height:84px;border-radius:24px;margin-bottom:15px;box-shadow:0 12px 34px rgba(6,182,212,.45)}" +
        ".ov-card h2{font-size:20.5px;font-weight:800;margin-bottom:6px}" +
        ".ov-card p{color:var(--muted);font-size:12.5px;line-height:1.45;margin-bottom:20px}" +
        "#joinBtn{width:100%;background:linear-gradient(90deg,var(--cyan),var(--indigo));color:#fff;border:0;border-radius:16px;padding:15px 22px;" +
        "font-size:15.5px;font-weight:800;box-shadow:0 12px 30px rgba(6,182,212,.40);cursor:pointer}" +
        "#toast{position:fixed;bottom:20px;left:50%;transform:translateX(-50%) translateY(80px);background:#0F172A;color:#F8FAFC;" +
        "border:1px solid rgba(56,189,248,.38);padding:9px 16px;border-radius:99px;font-size:12px;font-weight:700;opacity:0;" +
        "transition:all .24s;z-index:40;pointer-events:none;box-shadow:0 12px 30px rgba(0,0,0,.55)}" +
        "#toast.show{opacity:1;transform:translateX(-50%) translateY(0)}" +
        "</style></head><body><div class='bg-aura'></div><div class='bg-grid'></div><div class='wrap'>" +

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
        "<div class='viz-box' id='vizBox' title='Tap to change visualizer'><canvas id='viz' width='360' height='60'></canvas><span class='viz-tag' id='vizTag'>Bars</span></div>" +
        "<div class='title' id='title'>Waiting for music</div>" +
        "<div class='artist' id='artist'>Connected host will stream automatically</div>" +
        "<div class='badge' id='badge'>Smooth Zero-Buffer &bull; Ready</div>" +
        "<div class='buf-row'>" +
        "<button id='mSmooth' class='on'>Smooth</button>" +
        "<button id='mBal'>Balanced</button>" +
        "<button id='mFast'>Fast</button>" +
        "</div>" +
        "<div class='chips'>" +
        "<div class='chip'><b id='latVal' class='ok'>Smooth</b><small>Drift</small></div>" +
        "<div class='chip'><b id='bufVal'>0 pkts</b><small>Buffer</small></div>" +
        "<div class='chip'><b id='rttVal'>-- ms</b><small>Wi-Fi RTT</small></div>" +
        "</div>" +
        "<div class='prog'><div class='bar'><i id='progFill'></i></div>" +
        "<div class='times'><span id='curT'>0:00</span><span id='durT'>0:00</span></div></div>" +
        "<div class='vol'><button id='muteBtn' title='Mute'>&#128266;</button>" +
        "<input type='range' id='vol' min='0' max='100' value='85'><span id='volLbl'>85%</span></div>" +
        "<div class='actions'>" +
        "<button class='act' id='actMute'><small>&#128263;</small><span>Mute</span></button>" +
        "<button class='act' id='resyncBtn'><small>&#8635;</small><span>Resync</span></button>" +
        "<button class='act' id='awakeBtn'><small>&#9728;</small><span>Awake</span></button>" +
        "<button class='act' id='topShareBtn'><small>&#10148;</small><span>Share</span></button>" +
        "</div></div>" +

        "<div class='share-card'>" +
        "<div class='share-top'><img src='/logo.png' alt='iPlay Logo'><div>" +
        "<h3>Share iPlay Party Link</h3>" +
        "<p>Up to 20 speakers on Wi-Fi or Hotspot &bull; No app needed</p></div></div>" +
        "<div class='url-box'><span id='shareUrl'>Loading link...</span></div>" +
        "<div class='share-btns'>" +
        "<button class='sbtn primary' id='copyBtn'>&#128203; Copy</button>" +
        "<button class='sbtn ghost' id='shareBtn'>&#128279; Share</button>" +
        "<a class='sbtn ghost' id='waBtn' target='_blank' rel='noopener'>WhatsApp</a>" +
        "</div></div>" +

        "<div class='hint'>Keep this tab open — smooth PLL sync &amp; MediaSession prevent buffering even when your phone locks.</div>" +
        "<div class='dev-foot'>Developer &middot; <span class='rainbow-dev'>Santosh <span class='rainbow-heart'>&#10084;&#65039;</span> Thakur</span></div>" +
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
        "var SR=44100,wakeLock=null,kaAudio=null,lastDriftFix=0,lastToastT=null,vizMode=0;" +
        "var PROFILES={0:{pre:6,sec:0.18,ahead:1.2,jump:850,cd:3500,lbl:'Smooth'},1:{pre:4,sec:0.12,ahead:0.85,jump:600,cd:3000,lbl:'Balanced'},2:{pre:3,sec:0.07,ahead:0.55,jump:400,cd:2500,lbl:'Fast'}};" +
        "var profIdx=0,P=PROFILES[0];" +
        "function setProf(i){profIdx=i;P=PROFILES[i];document.getElementById('mSmooth').className=i===0?'on':'';document.getElementById('mBal').className=i===1?'on':'';document.getElementById('mFast').className=i===2?'on':'';showToast(P.lbl+' buffer active');if(enabled&&playing)restartScheduling(lastSyncHostPts||lastTrackPts);}" +
        "document.getElementById('mSmooth').onclick=function(){setProf(0);};" +
        "document.getElementById('mBal').onclick=function(){setProf(1);};" +
        "document.getElementById('mFast').onclick=function(){setProf(2);};" +
        "var shareLink=location.origin+'/';document.getElementById('shareUrl').textContent=shareLink;" +
        "document.getElementById('waBtn').href='https://wa.me/?text='+encodeURIComponent('Join my live iPlay Music Sync Party (up to 20 speakers): '+shareLink);" +
        "function showToast(m){var t=document.getElementById('toast');t.textContent=m;t.className='show';clearTimeout(lastToastT);lastToastT=setTimeout(function(){t.className='';},2200);}" +
        "function fmt(ms){if(!ms||ms<0)ms=0;var s=Math.floor(ms/1000);return Math.floor(s/60)+':'+String(s%60).padStart(2,'0');}" +
        "function setBadge(txt,cls){var b=document.getElementById('badge');b.textContent=txt;b.className='badge'+(cls?' '+cls:'');}" +
        "function updateStage(){document.getElementById('stage').className='stage'+(playing&&enabled?' playing':'');}" +
        "function updateLatUi(ms){var el=document.getElementById('latVal');var v=Math.round(Math.abs(ms));el.textContent=(ms>=0?'+':'-')+v+'ms';el.className=v<=60?'ok':'warn';}" +
        "function updateSig(rtt){var el=document.getElementById('rttVal');el.textContent=Math.round(rtt)+' ms';var s=document.getElementById('sigMeter');s.className='sig '+(rtt<30?'g':rtt<90?'y':'r');}" +
        "function ctxNow(){try{if(ctx.getOutputTimestamp){var t=ctx.getOutputTimestamp();if(t&&t.contextTime>0){return t.contextTime+(performance.now()-t.performanceTime)/1000;}}}catch(e){}return ctx.currentTime;}" +
        "function copyLink(){if(navigator.clipboard&&navigator.clipboard.writeText){navigator.clipboard.writeText(shareLink).then(function(){showToast('iPlay Party Link copied!');}).catch(fallbackCopy);}else fallbackCopy();}" +
        "function fallbackCopy(){var ta=document.createElement('textarea');ta.value=shareLink;document.body.appendChild(ta);ta.select();try{document.execCommand('copy');showToast('iPlay Party Link copied!');}catch(e){}document.body.removeChild(ta);}" +
        "function doShare(){if(navigator.share){navigator.share({title:'iPlay Music Sync',text:'Join my live iPlay party speaker (up to 20 devices):',url:shareLink}).catch(function(){});}else copyLink();}" +
        "document.getElementById('copyBtn').onclick=copyLink;document.getElementById('shareBtn').onclick=doShare;document.getElementById('topShareBtn').onclick=doShare;" +
        "function requestWake(){var btn=document.getElementById('awakeBtn');try{if('wakeLock' in navigator&&navigator.wakeLock){navigator.wakeLock.request('screen').then(function(wl){wakeLock=wl;btn.className='act on';wl.addEventListener('release',function(){wakeLock=null;btn.className='act';});}).catch(function(){btn.className='act';});}}catch(e){}}" +
        "document.getElementById('awakeBtn').onclick=function(){if(wakeLock){try{wakeLock.release();}catch(e){}wakeLock=null;this.className='act';showToast('Wake Lock off');}else{requestWake();showToast('Keeping screen awake');}};" +
        "function initKeepAlive(){requestWake();try{if(!kaAudio){kaAudio=document.createElement('audio');kaAudio.loop=true;kaAudio.playsInline=true;kaAudio.volume=0.01;kaAudio.src='data:audio/wav;base64,UklGRigAAABXQVZFZm10IBIAAAABAAEARKwAAIhYAQACABAAAABkYXRhAgAAAAEA';kaAudio.play().catch(function(){});}}catch(e){}updateMediaSession();}" +
        "function updateMediaSession(){try{if('mediaSession' in navigator){navigator.mediaSession.metadata=new MediaMetadata({title:curTitle||'iPlay Music Sync',artist:(curArtist||'Live Party')+' • '+hostLabel,album:'iPlay Music Sync (20 Speakers)',artwork:[{src:'/logo.png',sizes:'256x256',type:'image/png'}]});navigator.mediaSession.playbackState=playing?'playing':'paused';}}catch(e){}}" +
        "document.addEventListener('visibilitychange',function(){if(document.visibilityState==='visible'&&enabled){requestWake();if(ctx&&ctx.state==='suspended')ctx.resume().catch(function(){});}});" +
        "var vCv=document.getElementById('viz'),vCtx=vCv.getContext('2d'),VMODES=['Bars','Wave','Mirror'];" +
        "document.getElementById('vizBox').onclick=function(){vizMode=(vizMode+1)%3;document.getElementById('vizTag').textContent=VMODES[vizMode];};" +
        "function drawViz(){requestAnimationFrame(drawViz);var w=vCv.width,h=vCv.height;vCtx.clearRect(0,0,w,h);var active=(analyser&&vizData&&playing&&enabled);" +
        "if(vizMode===1){if(active)analyser.getByteTimeDomainData(timeData);vCtx.beginPath();vCtx.lineWidth=2.5;var gr=vCtx.createLinearGradient(0,0,w,0);gr.addColorStop(0,'#38BDF8');gr.addColorStop(0.5,'#818CF8');gr.addColorStop(1,'#EC4899');vCtx.strokeStyle=gr;" +
        "for(var i=0;i<64;i++){var v=active?(timeData[i]-128)/128:Math.sin(Date.now()/380+i*0.3)*0.04;var x=i*w/63,y=h/2+v*(h*0.44);if(i===0)vCtx.moveTo(x,y);else vCtx.lineTo(x,y);}vCtx.stroke();return;}" +
        "if(active)analyser.getByteFrequencyData(vizData);var bars=vizMode===2?24:30,gap=4,bw=(w-(bars-1)*gap)/bars;" +
        "for(var j=0;j<bars;j++){var val=0.07;if(active)val=Math.max(0.07,vizData[Math.floor(j*vizData.length/bars)]/255);" +
        "var bh=Math.max(4,val*(h-8)),x=j*(bw+gap),y=vizMode===2?(h-bh)/2:(h-bh-2);var g=vCtx.createLinearGradient(0,y,0,y+bh);g.addColorStop(0,'#38BDF8');g.addColorStop(0.55,'#818CF8');g.addColorStop(1,'#EC4899');" +
        "vCtx.fillStyle=g;if(vCtx.roundRect){vCtx.beginPath();vCtx.roundRect(x,y,bw,bh,3);vCtx.fill();}else{vCtx.fillRect(x,y,bw,bh);}}}" +
        "drawViz();" +
        "document.getElementById('joinBtn').onclick=function(){stoppedByHost=false;if(!ws||ws.readyState>1)connect();" +
        "if(!ctx){var AC=window.AudioContext||window.webkitAudioContext;ctx=new AC();gain=ctx.createGain();gain.gain.value=vol;" +
        "analyser=ctx.createAnalyser();analyser.fftSize=128;vizData=new Uint8Array(analyser.frequencyBinCount);timeData=new Uint8Array(analyser.frequencyBinCount);" +
        "gain.connect(analyser);analyser.connect(ctx.destination);micGain=ctx.createGain();micGain.gain.value=0.95;micGain.connect(ctx.destination);}" +
        "if(ctx.resume)ctx.resume();enabled=true;document.getElementById('overlay').style.display='none';" +
        "initKeepAlive();updateStage();if(token>=0){restartScheduling(lastTrackPts);}applyGain();showToast('Smooth zero-buffer audio active!');};" +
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
