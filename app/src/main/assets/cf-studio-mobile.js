/* ClipForge Android — adapt the actual PC editor without forking its rendering/export code. */
(function(root){
'use strict';
const doc=root.document;
function style(id,css){
 let el=doc.getElementById(id);
 if(!el){el=doc.createElement('style');el.id=id;doc.head.append(el);}
 el.textContent=css;
}
function node(tag,cls,text){const el=doc.createElement(tag);if(cls)el.className=cls;if(text)el.textContent=text;return el;}
function theme(cfg){
 const c=cfg||{};
 const colors=[c.bg,c.panel,c.edge,c.accent];
 if(!colors.every(x=>typeof x==='string'&&/^#[\da-f]{6}$/i.test(x)))return '';
 return 'html:root,html[data-cf-theme]{--studio-bg:'+c.bg+'!important;--studio-panel:'+c.panel+'!important;--studio-edge:'+c.edge+'!important;--studio-track:'+c.edge+'!important;--studio-accent:'+c.accent+'!important;--bg:'+c.bg+'!important;--panel:'+c.panel+'!important;--panel2:'+c.edge+'!important;--line:'+c.edge+'!important;--acc:'+c.accent+'!important;--track:'+c.panel+'!important;--txt:#f0effa!important;--mut:#b9b9c8!important;--studio-ink:#f0effa!important;--studio-muted:#b9b9c8!important;--cf-ink:#f0effa!important;--cf-on:#16151d!important}';
}
const studioCSS=`
html.cf-android-studio,html.cf-android-studio body{height:100%;min-height:0;max-width:100%;overflow:hidden}
html.cf-android-studio body{font-size:13px}
html.cf-android-studio body>header{display:flex;flex-direction:column;align-items:stretch;gap:6px;padding:7px 8px;flex:none;max-width:100%;overflow:hidden}
.cf-mobile-primary,.cf-mobile-tools{display:flex;align-items:center;gap:6px;min-width:0;overflow-x:auto;overflow-y:hidden;scrollbar-width:thin;overscroll-behavior-x:contain;padding-bottom:2px}
.cf-mobile-primary>button,.cf-mobile-tools>button,.cf-mobile-tools>.seg{flex:none;white-space:nowrap}
.cf-mobile-primary>button{min-height:40px;padding:7px 10px}
.cf-mobile-primary #exportBtn{margin-left:auto;color:var(--cf-on,#16151d)}
.cf-mobile-tools button{min-height:36px;padding:6px 9px}
.cf-mobile-tools .seg button{border-radius:0}
.cf-mobile-tools .cf-theme-picker{display:none!important}
.cf-mobile-tools #resHint{white-space:nowrap;flex:none}
#saveState{padding:0 2px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;max-width:100%}
#saveState:empty{display:none}
html.cf-android-studio main{flex:1;min-height:0;position:relative;overflow:hidden}
html.cf-android-studio .stage{flex:1;min-width:0;min-height:0}
html.cf-android-studio .canvas-wrap{min-height:0;padding:5px;overflow:hidden}
html.cf-android-studio #preview{max-width:100%;max-height:100%;width:auto;height:auto;object-fit:contain;touch-action:none}
html.cf-android-studio .transport{padding:5px 7px;gap:6px;flex-wrap:wrap}
html.cf-android-studio .transport button{min-height:38px;min-width:42px}
html.cf-android-studio .transport .time{min-width:0;white-space:nowrap;font-size:12px}
html.cf-android-studio #scrub{min-height:24px;min-width:64px;flex:1 1 100px!important}
html.cf-android-studio .timeline{height:clamp(144px,28vh,218px);min-height:0;flex:none}
html.cf-android-studio .tl-toolbar{padding:5px 7px;min-height:40px;gap:5px;overflow-x:auto;white-space:nowrap;scrollbar-width:thin}
html.cf-android-studio .tl-toolbar>button{min-height:34px;flex:none;padding:5px 8px}
html.cf-android-studio .tl-toolbar label,html.cf-android-studio #ppsVal{flex:none}
html.cf-android-studio #tlZoom{width:75px!important;min-width:65px;flex:0 0 75px}
html.cf-android-studio .tl-toolbar .spacer{display:none}
html.cf-android-studio .tl-toolbar>.hint:last-child{display:none}
html.cf-android-studio #tlScroll{overflow-x:auto;overflow-y:auto;overscroll-behavior:contain}
html.cf-android-studio #tlScroll.cf-touch-edit{touch-action:none}
html.cf-android-studio #tlScroll.cf-touch-scroll{touch-action:pan-x pan-y}
html.cf-android-studio .clip .handle,html.cf-android-studio .txtbar .handle{width:17px;background:color-mix(in srgb,var(--acc) 65%,transparent)}
html.cf-android-studio .clip .handle.l,html.cf-android-studio .txtbar .handle.l{border-right:2px solid var(--acc)}
html.cf-android-studio .clip .handle.r,html.cf-android-studio .txtbar .handle.r{border-left:2px solid var(--acc)}
html.cf-android-studio .clip,.cf-android-studio .txtbar{touch-action:inherit}
html.cf-android-studio .clip .thumbs img{flex:1 1 0;width:0;min-width:0;height:100%;object-fit:cover}
html.cf-android-studio .clip .label{left:19px;right:19px}
html.cf-android-studio #cfMobileGesture[aria-pressed=true],html.cf-android-studio #cfMobileInspector[aria-expanded=true]{background:var(--acc);color:var(--cf-on,#16151d);border-color:var(--acc)}
html.cf-android-studio #inspector{display:none;position:absolute;inset:0 0 0 auto;width:min(100%,320px);z-index:10;overflow-y:auto;box-shadow:-10px 0 24px #0008;padding:12px}
html.cf-android-studio #inspector.cf-mobile-open{display:block}
html.cf-android-studio #inspector button,html.cf-android-studio #inspector input:not([type=range]),html.cf-android-studio #inspector select{min-height:34px}
html.cf-android-studio body.cf-panel-open #inspector{display:none!important}
html.cf-android-studio #cfPanel{inset:auto 6px 6px 6px!important;width:auto!important;max-width:520px;margin:0 auto!important;max-height:calc(100dvh - 12px)!important;overflow:auto;z-index:80;border-radius:14px}
html.cf-android-studio #cfPanel header{position:sticky;top:0;z-index:3}
html.cf-android-studio #cfPanel .cf-footer{position:sticky;bottom:0;z-index:3}
html.cf-android-studio #cfPanel button,html.cf-android-studio #cfPanel select,html.cf-android-studio #cfPanel input:not([type=range]):not([type=checkbox]):not([type=color]){min-height:40px}
html.cf-android-studio #cfPanel input[type=range]{min-height:28px}
html.cf-android-studio #cfPanel .cf-file{max-width:100%}
@media(max-width:420px){.cf-mobile-primary{gap:4px}.cf-mobile-primary>button{font-size:11px;padding:6px 7px;min-height:40px}}
html.cf-android-studio .modal{max-width:calc(100vw - 16px)}
html.cf-android-studio .toast{max-width:calc(100vw - 16px);white-space:normal}
@media (orientation:landscape) and (min-width:620px){
 html.cf-android-studio body>header{flex-direction:row;gap:6px;align-items:center}
 .cf-mobile-primary{flex:none;max-width:58%}.cf-mobile-tools{flex:1}
 html.cf-android-studio .timeline{height:clamp(110px,29vh,190px)}
 html.cf-android-studio #cfPanel{inset:6px 6px 6px auto!important;width:min(410px,55vw)!important;max-height:calc(100dvh - 12px)!important}
 html.cf-android-studio #saveState{display:none}
}
@media(max-height:430px) and (orientation:landscape){
 html.cf-android-studio .timeline{height:120px}
 html.cf-android-studio .transport{flex-wrap:nowrap}
}
@media(prefers-reduced-motion:reduce){html.cf-android-studio *{animation:none!important}}
`;
const mainCSS=`
/* Use the same real studio layout and controls as PC, in a touch-first single column. */
html.cf-android-main.cf2-workspace{--cf2-rail:0px}
html.cf-android-main.cf2-workspace body{padding:0 0 12px!important;max-width:100%;overflow-x:hidden}
html.cf-android-main.cf2-workspace body>header,html.cf-android-main.cf2-workspace .cf-studio-footer{display:none!important}
html.cf-android-main.cf2-workspace #cfEditorMain:not([hidden]):not(.hidden){
 width:100%!important;max-width:100%!important;margin:0!important;padding:10px!important;
 grid-template-columns:minmax(0,1fr)!important;grid-template-areas:"upload" "player" "settings" "advanced"!important;gap:10px!important;
}
html.cf-android-main.cf2-workspace #cfEditorMain>.cf2-heading{display:none!important}
html.cf-android-main.cf2-workspace #cfEditorMain>.cf2-upload{grid-template-columns:minmax(0,1fr)!important;gap:7px!important}
html.cf-android-main.cf2-workspace .cf2-drop{display:none!important}
html.cf-android-main.cf2-workspace .cf2-upload>button,.cf-android-main.cf2-workspace .cf2-file{min-height:46px;font-size:13px}
html.cf-android-main.cf2-workspace #cfEditorMain>aside{grid-area:player!important;order:0!important;min-width:0!important;max-width:100%!important}
html.cf-android-main.cf2-workspace #cfEditorMain>aside>.studio-card{overflow:hidden!important;padding:0!important}
html.cf-android-main.cf2-workspace #previewBox:not(:fullscreen){height:clamp(170px,37vh,340px)!important;min-height:0!important;max-height:none!important;background:var(--studio-bg)!important}
html.cf-android-main.cf2-workspace.cfCompactPreview #previewBox:not(:fullscreen){height:clamp(140px,30vh,260px)!important}
html.cf-android-main.cf2-workspace .cf2-ambient{display:none!important}
html.cf-android-main.cf2-workspace .cf2-playerbar{display:grid!important;grid-template-columns:36px minmax(0,1fr) 36px;gap:5px 9px;padding:7px 9px}
html.cf-android-main.cf2-workspace .cf2-playerbar #btnTogglePlay{grid-column:1;grid-row:1}
html.cf-android-main.cf2-workspace .cf2-playerbar .cf2-time{grid-column:2;grid-row:1;text-align:center;font-size:12px}
html.cf-android-main.cf2-workspace .cf2-playerbar .cf2-full{grid-column:3;grid-row:1}
html.cf-android-main.cf2-workspace .cf2-playerbar #previewScrubRange{grid-column:1/-1;grid-row:2;width:100%!important;min-height:30px}
html.cf-android-main.cf2-workspace .cf3-volume{grid-column:1/-1;grid-row:3;justify-content:flex-end;min-height:26px}
html.cf-android-main.cf2-workspace .cf3-volume input{width:100px!important;max-width:none!important;min-height:29px}
html.cf-android-main.cf2-workspace #cfEditorMain>.cf2-quick{grid-area:settings!important;gap:9px!important;padding:12px!important}
html.cf-android-main.cf2-workspace .cf2-quick .cf2-field input:not([type=checkbox]),html.cf-android-main.cf2-workspace .cf2-quick select{height:42px;font-size:15px}
html.cf-android-main.cf2-workspace .cf2-quick .cf2-toggle{min-height:40px}
html.cf-android-main.cf2-workspace .cf2-quick button{min-height:42px}
html.cf-android-main.cf2-workspace .cf2-quick #btnExportVideo{position:static!important;min-height:48px}
html.cf-android-main.cf2-workspace #cfEditorMain.cf2-advanced-open>section{grid-area:advanced!important;grid-template-columns:minmax(0,1fr)!important;min-width:0!important;max-width:100%!important}
html.cf-android-main.cf2-workspace .cf3-settings-tabs{display:flex!important;flex-wrap:nowrap!important;overflow-x:auto;gap:6px;max-width:100%;padding:4px 0}
html.cf-android-main.cf2-workspace .cf3-settings-tabs[hidden]{display:none!important}
html.cf-android-main.cf2-workspace .cf3-settings-tabs button{flex:none;min-height:40px;white-space:nowrap}
html.cf-android-main.cf2-workspace #cfStandalone:not([hidden]){width:100%!important;max-width:100%!important;margin:0!important;padding:10px!important}
html.cf-android-main #cfStandalone .studio-card{padding:13px!important;border-radius:12px!important}
html.cf-android-main .studio-card :is(input,select,textarea):not([type=checkbox]):not([type=range]):not([type=color]){font-size:16px;max-width:100%}
/* Defensive layout for old and new PC builds in Android WebView. */
html.cf-android-main #cfCompact{display:none!important}
html.cf-android-main #aiPanel .cf-ai-grid,html.cf-android-main #cfExportShared .cf-ai-grid{grid-template-columns:minmax(0,1fr)!important;gap:8px}
html.cf-android-main #aiPanel .cf-ai-option:has(>input[type=checkbox]),html.cf-android-main #cfExportShared .cf-ai-option:has(>input[type=checkbox]),html.cf-android-main #cfProjectPanel .cf-ai-option:has(>input[type=checkbox]){
 display:grid!important;grid-template-columns:20px minmax(0,1fr)!important;align-items:center!important;gap:10px;min-width:0;max-width:100%!important;
 min-height:48px!important;height:auto!important;box-sizing:border-box;padding:10px 12px!important;word-break:normal!important;overflow-wrap:normal!important;white-space:normal!important;line-height:1.4;
}
html.cf-android-main .cf-ai-option>input[type=checkbox],html.cf-android-main #cfExportShared input[type=checkbox],html.cf-android-main #cfExportShared input[type=radio]{
 width:20px!important;min-width:20px!important;max-width:20px!important;height:20px!important;min-height:20px!important;max-height:20px!important;margin:0!important;padding:0!important;flex:0 0 20px!important;accent-color:var(--studio-accent)
}
html.cf-android-main .cf-ai-option>span{min-width:0;white-space:normal!important;word-break:normal!important;overflow-wrap:break-word!important;line-height:1.4}
html.cf-android-main #aiPanel .cf-ai-model,html.cf-android-main #aiPanel .cf-ai-option:has(>select){display:grid!important;grid-template-columns:minmax(0,1fr)!important;gap:8px;min-width:0}
html.cf-android-main #aiPanel #aiModel{width:100%!important;min-width:0;min-height:44px}

html.cf-android-main #proStudio .pe-precision{gap:6px}
html.cf-android-main #proStudio .pe-precision button{min-height:40px}
html.cf-android-main #proStudio .pe-jump input{min-width:90px}
@media(orientation:landscape) and (min-width:620px){
 html.cf-android-main.cf2-workspace #cfEditorMain:not([hidden]):not(.hidden){grid-template-columns:minmax(0,1fr) minmax(230px,38vw)!important;grid-template-areas:"upload upload" "player settings" "advanced advanced"!important}
 html.cf-android-main.cf2-workspace #previewBox:not(:fullscreen){height:clamp(135px,44vh,280px)!important}
}

html.cf-android-main #proStudio:not([hidden]){gap:8px!important}
html.cf-android-main #proStudio #peSettingsToggle,html.cf-android-main #proStudio #peSettingsDone,html.cf-android-main #proStudio #peFormat button,html.cf-android-main #proStudio #peFormat select{min-height:40px}
html.cf-android-main #proStudio #peFormatTop,html.cf-android-main #proStudio #peSegmentCard{max-width:100%;min-width:0}
html.cf-android-main #proStudio #peSegmentCard input{width:100%!important;min-width:0!important}
html.cf-android-main #proStudio #peTrack{touch-action:none}
html.cf-android-main #proStudio .toolbar{row-gap:6px!important}
html.cf-android-main #proStudio .toolbar button{min-height:38px}
html.cf-android-main #cfYT #ytLinks{width:100%;min-width:0;font-size:16px;min-height:100px;box-sizing:border-box}
html.cf-android-main #cfYT #ytQueue{max-height:55vh;overflow:auto}
html.cf-android-main #cfYT .yt-queue-row{min-width:0;flex-wrap:wrap;gap:8px}
html.cf-android-main #cfYT .yt-queue-info{min-width:0;overflow-wrap:anywhere}
html.cf-android-main #cfYT button,html.cf-android-main #cfYT select{min-height:42px}
html.cf-android-main #cfYT #ytQueueNotice,html.cf-android-main #cfYT #ytQueueStatus{overflow-wrap:anywhere}
html.cf-android-main #proStudio #pePreviewStatus,html.cf-android-main #proStudio #peProxyStatus{white-space:normal;text-align:center;overflow-wrap:anywhere;font-size:12px}
html.cf-android-main #proStudio #peTrack .edge{min-width:20px;touch-action:none}
html.cf-android-main #proStudio #peCursor{touch-action:none}
html.cf-android-main #proStudio #peTime{font-variant-numeric:tabular-nums;white-space:nowrap}
html.cf-android-main #proStudio #peSegmentCard input{font-size:16px;min-height:40px}
html.cf-android-main #proStudio #peFormatTop{position:relative;z-index:3}


@media(orientation:portrait){
 html.cf-android-main #proStudio:not([hidden]){display:flex!important;flex-direction:column!important;overflow-y:auto!important}
 html.cf-android-main #proStudio:not([hidden])>div:nth-child(2){display:contents!important}
 html.cf-android-main #proStudio:not([hidden])>div:first-child{order:0;flex:none}
 html.cf-android-main #proStudio:not([hidden])>div:nth-child(2)>div:first-child{order:1;height:min(38vh,320px)!important;min-height:140px!important;flex:none}
 html.cf-android-main #proStudio:not([hidden])>div:last-child{order:2;flex:none}
 html.cf-android-main #proStudio:not([hidden])>div:nth-child(2)>aside{order:3;max-height:none!important;overflow:visible!important;flex:none;padding:8px!important}
}
@media(orientation:landscape) and (min-width:620px){
 html.cf-android-main #proStudio:not([hidden]){display:grid!important;grid-template-rows:auto minmax(120px,1fr) auto!important;overflow-y:auto!important;overflow-x:hidden!important;padding:6px!important}
 html.cf-android-main #proStudio:not([hidden])>div:nth-child(2){display:grid!important;grid-template-columns:minmax(0,1fr) minmax(240px,39vw)!important;min-height:0!important;gap:7px!important}
 html.cf-android-main #proStudio:not([hidden])>div:nth-child(2)>div:first-child{height:100%!important;min-height:0!important}
 html.cf-android-main #proStudio:not([hidden])>div:nth-child(2)>aside{max-height:none!important;min-height:0!important;overflow:auto!important;padding:7px!important}
 html.cf-android-main #proStudio #pePreview{max-height:100%!important}
 html.cf-android-main #proStudio #peTrack{height:115px!important}
 html.cf-android-main #proStudio #peTrack .segment{height:52px!important}
 html.cf-android-main #proStudio #peTrack canvas{top:83px!important;height:30px!important}
}
/* ClipForge 7.1.2: actual PC editor controls, independently scrolling mobile sheet.
   Nothing here affects the standalone Windows desktop. */
html.cf-android-main.cf2-workspace.cf73-mobile-sheet:not(.cf73-sheet-open) #cfEditorMain>.cf2-quick{display:none!important}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet #cfEditorMain:not([hidden]):not(.hidden){
 width:100%!important;max-width:100%!important;margin:0!important;box-sizing:border-box!important;
 grid-template-columns:minmax(0,1fr)!important;grid-template-areas:"upload" "player"!important;
 grid-template-rows:auto auto!important;align-content:start!important;height:auto!important;min-height:0!important;max-height:none!important;gap:8px!important;
 padding:8px 9px 78px!important;overflow:visible!important;
}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet body{padding:0!important;overflow-x:hidden!important}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet #cfEditorMain>.cf2-upload{
 display:grid!important;grid-template-columns:minmax(110px,.85fr) minmax(0,1.15fr)!important;gap:6px!important;align-items:stretch!important;
}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet #cfEditorMain>.cf2-upload>.cf2-pick{min-height:42px!important;padding:7px 8px!important;font-size:12px!important;line-height:1.2!important;color:#071a13!important;background:var(--studio-accent)!important}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet #cfEditorMain>.cf2-upload>.cf2-file{grid-column:auto!important;min-height:42px!important;min-width:0!important;padding:4px 6px!important;gap:5px!important}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet .cf2-file-icon{width:21px!important;height:21px!important;flex:0 0 21px!important;background:transparent!important}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet .cf2-file-copy{font-size:11px!important;overflow:hidden!important;display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow-wrap:anywhere}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet .cf2-file-close{min-width:30px;min-height:36px;padding:3px!important}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet #cfEditorMain>aside{grid-area:player!important;gap:7px!important;min-width:0!important;max-width:100%!important}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet .cf2-playerbar{gap:3px 6px!important;min-height:0!important;padding:4px 7px!important}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet .cf2-playerbar #previewScrubRange{min-height:22px!important}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet .cf3-volume{min-height:22px!important}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet .cf3-volume input{min-height:22px!important}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet .cf2-timeline #clipsContainer{overflow-x:auto!important;overflow-y:hidden!important;overscroll-behavior-x:contain;max-width:100%!important}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet #cfEditorMain>.cf73-dock {
 position:fixed!important;z-index:65;left:0;right:0;bottom:0;width:100%;box-sizing:border-box;
 display:grid;grid-template-columns:minmax(0,1fr) minmax(0,1.5fr);gap:7px;
 align-items:stretch;background:var(--studio-panel);border-top:1px solid var(--studio-edge);padding:7px 9px max(7px,env(safe-area-inset-bottom));
}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet #cfEditorMain>.cf73-dock[hidden]{display:none!important}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet #cfEditorMain>.cf73-dock>*,html.cf-android-main.cf2-workspace.cf73-mobile-sheet .cf73-dock .cf2-export-target{min-width:0;max-width:100%}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet #cf73SettingsToggle,html.cf-android-main.cf2-workspace.cf73-mobile-sheet .cf73-dock #btnExportVideo{
 position:static!important;width:100%!important;min-width:0!important;min-height:46px!important;height:100%!important;max-width:100%!important;
 display:flex!important;align-items:center;justify-content:center;text-align:center;box-sizing:border-box;padding:7px 5px!important;line-height:1.2!important;font-size:12px!important;font-weight:700!important;white-space:normal!important;border-radius:9px!important;
}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet #cf73SettingsToggle{background:var(--studio-bg)!important;color:var(--studio-ink)!important;border:1px solid var(--studio-edge)!important}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet .cf73-dock #btnExportVideo{background:var(--studio-accent)!important;color:#081d16!important;border:1px solid var(--studio-accent)!important}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet .cf73-dock #btnExportVideo:disabled{opacity:.45}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet .cf73-dock #btnExportVideo[hidden]{display:none!important}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet #cfEditorMain>.cf73-shade{display:none!important}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet.cf73-sheet-open,
html.cf-android-main.cf2-workspace.cf73-mobile-sheet.cf73-sheet-open body{overflow:hidden!important;overscroll-behavior:none!important}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet.cf73-sheet-open #cfEditorMain>.cf73-shade{display:block!important;position:fixed;inset:0;z-index:70;background:#0002;touch-action:none}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet.cf73-sheet-open #cfEditorMain>.cf2-quick {
 display:flex!important;position:fixed!important;flex-flow:column nowrap!important;align-items:stretch!important;justify-content:flex-start!important;
 z-index:71!important;inset:auto 0 0 0!important;margin:0!important;width:100%!important;max-width:100%!important;
 height:min(62dvh,560px)!important;max-height:calc(100dvh - 52px)!important;min-height:0!important;box-sizing:border-box!important;
 padding:0 10px max(10px,env(safe-area-inset-bottom))!important;gap:8px!important;border:1px solid var(--studio-edge)!important;
 border-radius:14px 14px 0 0!important;background:var(--studio-panel)!important;box-shadow:0 -8px 28px #0006!important;
 overflow-y:auto!important;overflow-x:hidden!important;overscroll-behavior:contain!important;scrollbar-width:thin;touch-action:pan-x pan-y;
}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet #cfEditorMain>.cf2-quick>*{flex:0 0 auto!important;min-width:0!important;max-width:100%!important}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet #cfEditorMain>.cf2-quick>h3{display:none!important}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet .cf73-sheet-head{
 position:sticky!important;top:0!important;z-index:10!important;display:flex!important;justify-content:space-between;align-items:center;gap:8px;
 background:var(--studio-panel)!important;padding:6px 0;border-bottom:1px solid var(--studio-edge);color:var(--studio-ink);font-size:15px;font-weight:750;
}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet #cf73SettingsClose{flex:0 0 auto;min-height:44px!important;min-width:70px!important;padding:7px 10px!important;background:var(--studio-bg)!important;color:var(--studio-ink)!important;border:1px solid var(--studio-edge);border-radius:8px;font-size:12px;font-weight:650}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet .cf2-quick .cf7-inspector-scroll{
 display:block!important;flex:none!important;max-height:none!important;min-height:0!important;overflow:visible!important;padding:0!important;scrollbar-gutter:auto!important;
}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet .cf2-quick .cf7-inspector-scroll>section{min-width:0!important;max-width:100%!important;gap:6px!important}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet .cf2-quick .cf3-settings-tabs{
 position:static!important;display:flex!important;flex-flow:row nowrap!important;align-items:stretch!important;min-width:0!important;max-width:100%!important;gap:5px!important;overflow-x:auto!important;overflow-y:hidden!important;z-index:auto!important;padding:2px 0 6px!important;overscroll-behavior-x:contain;touch-action:pan-x pan-y;
}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet .cf2-quick .cf3-settings-tabs[hidden]{display:none!important}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet .cf2-quick .cf3-settings-tabs>button{
 flex:0 0 auto!important;min-height:42px!important;max-width:180px!important;padding:7px 10px!important;font-size:12px!important;line-height:1.2!important;white-space:normal!important;overflow-wrap:normal!important;
}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet .cf2-quick .cf3-active-group{min-width:0!important;max-width:100%!important;width:100%!important;box-sizing:border-box!important;padding:10px!important;overflow:visible!important}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet .cf2-quick .cf3-active-group :is(input,textarea,select,button,label){min-width:0!important;max-width:100%!important;box-sizing:border-box!important}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet .cf2-quick .cf3-active-group input[type=range]{touch-action:pan-x}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet .cf2-quick .cf3-active-group label{overflow-wrap:break-word}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet .cf2-quick .cf71-mode-grid{grid-template-columns:repeat(2,minmax(0,1fr))!important;gap:6px!important}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet .cf2-quick .cf71-mode-grid button{min-height:48px!important;padding:6px!important;display:flex!important;align-items:center;justify-content:center;gap:5px;white-space:normal;font-size:12px;line-height:1.2}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet .cf2-quick .cf71-mode-grid svg{width:17px;height:17px;flex:0 0 17px}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet .cf2-quick>.cf2-action-row{gap:6px!important}
html.cf-android-main.cf2-workspace.cf73-mobile-sheet.cf73-sheet-open #toastBox{z-index:1000!important}
@media(orientation:landscape) and (min-width:620px){
 html.cf-android-main.cf2-workspace.cf73-mobile-sheet #cfEditorMain:not([hidden]):not(.hidden){grid-template-columns:minmax(0,1fr)!important;grid-template-areas:"upload" "player"!important}
 html.cf-android-main.cf2-workspace.cf73-mobile-sheet.cf73-sheet-open #cfEditorMain>.cf2-quick{height:100dvh!important;max-height:100dvh!important;left:auto!important;width:min(390px,57vw)!important;border-radius:12px 0 0 12px!important}
}
`;
function synthMouse(target,type,e,buttons){
 target.dispatchEvent(new MouseEvent(type,{bubbles:true,cancelable:true,view:root,clientX:e.clientX,clientY:e.clientY,screenX:e.screenX||0,screenY:e.screenY||0,button:0,buttons}));
}
function touchBridge(surface,enabled){
 let drag=null;
 function finish(e){
  if(!drag||e.pointerId!==drag.id)return;
  const old=drag;drag=null;
  synthMouse(doc,'mouseup',e,0);
  try{if(surface.hasPointerCapture(old.id))surface.releasePointerCapture(old.id);}catch(_){}
 }
 surface.addEventListener('pointerdown',e=>{
  if(e.pointerType!=='touch'||!e.isPrimary||drag||!enabled())return;
  e.preventDefault();drag={id:e.pointerId};
  // The desktop handlers may rebuild the target node immediately; capture on the stable surface.
  try{surface.setPointerCapture(e.pointerId);}catch(_){}
  synthMouse(e.target,'mousedown',e,1);
 },{passive:false});
 surface.addEventListener('pointermove',e=>{if(!drag||e.pointerId!==drag.id)return;e.preventDefault();synthMouse(doc,'mousemove',e,1);},{passive:false});
 for(const event of ['pointerup','pointercancel','lostpointercapture'])surface.addEventListener(event,finish);
 return ()=>{if(drag){const id=drag.id;drag=null;synthMouse(doc,'mouseup',{clientX:0,clientY:0},0);try{surface.releasePointerCapture(id);}catch(_){}}};
}
function mobileStudio(cfg){
 if(cfg&&cfg.lang&&typeof root.cfSetLanguage==="function")root.cfSetLanguage(cfg.lang);
 if(!doc.getElementById('preview')||!doc.getElementById('cfPanel')||!doc.getElementById('tlScroll'))return false;
 style('cfAndroidStudioStyle',theme(cfg)+studioCSS);
 doc.documentElement.classList.add('cf-android-studio');
 if(root.cfAndroidStudioReady)return true;
 const header=doc.querySelector('body>header'),primary=node('div','cf-mobile-primary'),tools=node('div','cf-mobile-tools');
 const original=Array.from(header.children);
 const mainIds=['addBtn','cfFormatBtn','cfCanvasBtn','cfLayers','exportBtn'];
 for(const id of mainIds){const el=doc.getElementById(id);if(el){if(id==='addBtn'){el.textContent='＋ Видео';el.setAttribute('aria-label','Добавить видео');}if(id==='exportBtn'){el.textContent='Экспорт';el.setAttribute('aria-label','Экспорт MP4 на ПК');}primary.append(el);}}
 for(const child of original){
  if(mainIds.includes(child.id)||child.id==='fileInput'||child.id==='saveState')continue;
  if(child.classList.contains('logo')||child.classList.contains('spacer')||(!child.id&&child.tagName==='BUTTON'&&child.textContent.includes('ClipForge'))){child.hidden=true;continue;}
  tools.append(child);
 }
 const inspector=doc.getElementById('inspector');
 const inspectorButton=node('button','','Настройки клипа');inspectorButton.id='cfMobileInspector';inspectorButton.type='button';inspectorButton.setAttribute('aria-controls','inspector');inspectorButton.setAttribute('aria-expanded','false');
 function toggleInspector(open){inspector.classList.toggle('cf-mobile-open',open);inspectorButton.setAttribute('aria-expanded',String(open));}
 inspectorButton.onclick=()=>toggleInspector(!inspector.classList.contains('cf-mobile-open'));
 tools.prepend(inspectorButton);
 header.prepend(primary,tools);
 const timeline=doc.getElementById('tlScroll'),bar=doc.querySelector('.tl-toolbar'),switcher=node('button','','Прокрутка');
 switcher.id='cfMobileGesture';switcher.type='button';switcher.setAttribute('aria-label','Переключить жесты таймлайна: монтаж или прокрутка');
 let edit=true;
 function setEdit(value){edit=value;timeline.classList.toggle('cf-touch-edit',edit);timeline.classList.toggle('cf-touch-scroll',!edit);switcher.textContent=edit?'Монтаж':'Прокрутка';switcher.setAttribute('aria-pressed',String(edit));switcher.title=edit?'Перетаскивайте клипы и края. Нажмите для прокрутки.':'Листайте таймлайн. Нажмите для монтажа.';}
 setEdit(true);switcher.onclick=()=>setEdit(!edit);bar.prepend(switcher);
 const stopTimeline=touchBridge(timeline,()=>edit),stopPreview=touchBridge(doc.getElementById('preview'),()=>true);
 // Fit new clips to a phone-width timeline once, and keep later user zoom unchanged.
 let lastDuration=0;
 const resizeStrip=()=>{try{const d=projDur();if(lastDuration===0&&d>0){lastDuration=d;doc.getElementById('fitBtn').click();}else if(!d)lastDuration=0;}catch(_){}};
 const observer=new MutationObserver(resizeStrip);observer.observe(doc.getElementById('track0'),{childList:true});resizeStrip();
 // The PC engine exports original media. If trimming created only empty gaps, compact them
 // after explicit confirmation rather than requiring WebCodecs in an HTTP Android WebView.
 const exportButton=doc.getElementById('exportBtn');
 exportButton.addEventListener('click',e=>{
  try{
   if(typeof cfCanServerExport!=='function'||cfCanServerExport())return;
   const clips=State.clips;
   const onlyGaps=clips.length>0&&!State.texts.length&&clips.every(c=>c.kind!=='color'&&c.url===clips[0].url&&c.speed===1&&!c.fadeIn&&!c.fadeOut&&!c.keyframes.length&&(!c.transType||c.transType==='none'));
   if(onlyGaps){if(root.confirm('Для экспорта на ПК убрать пустые промежутки между участками?')){reflow();return;}e.preventDefault();e.stopImmediatePropagation();return;}
   if(!root.VideoEncoder){e.preventDefault();e.stopImmediatePropagation();root.alert('Для этого сложного проекта нужен браузер ПК с WebCodecs или локальный редактор. Обычная нарезка, холст и наложения экспортируются через FFmpeg на ПК.');}
  }catch(error){console.warn(error);}
 },true);
 root.cfAndroidStudioBack=()=>{
  const panel=doc.getElementById('cfPanel');if(panel&&panel.open){doc.getElementById('cfClose').click();return true;}
  if(inspector.classList.contains('cf-mobile-open')){toggleInspector(false);return true;}
  return false;
 };
 root.cfAndroidStudioPause=()=>{stopTimeline();stopPreview();if(typeof pause==='function')pause();};
 root.cfAndroidStudioReady=true;
 return true;
}
function youtubeId(value){
 const token=String(value).trim();
 if(/^[A-Za-z0-9_-]{11}$/.test(token))return token;
 try{const u=new URL(/^[a-z]+:\/\//i.test(token)?token:'https://'+token);
 if(!['https:','http:'].includes(u.protocol)||u.username||u.password||u.port)return null;
 const p=u.pathname.split('/').filter(Boolean);let id=null;
 if(u.hostname==='youtu.be'&&p.length===1)id=p[0];
 else if(['youtube.com','www.youtube.com','m.youtube.com'].includes(u.hostname)){
 if(u.pathname==='/watch')id=u.searchParams.get('v');
 else if(['shorts','live','embed','v'].includes(p[0])&&p.length===2)id=p[1];}
 return /^[A-Za-z0-9_-]{11}$/.test(id||'')?id:null;
 }catch(_){return null;}
}
root.cfAndroidAddYouTubeLinks=links=>{
 const input=doc.getElementById('ytLinks');if(!input)return -1;
 const ids=new Set(input.value.trim().split(/[\s,;]+/).map(youtubeId).filter(Boolean));const add=[];
 for(const value of links||[]){const id=youtubeId(value);if(id&&!ids.has(id)){ids.add(id);add.push('https://www.youtube.com/watch?v='+id);}}
 if(add.length){input.value=[input.value.trim(),...add].filter(Boolean).join('\n');input.dispatchEvent(new Event('input',{bubbles:true}));}
 input.scrollIntoView({block:'center',behavior:'smooth'});return add.length;
};
root.cfAndroidScrollYouTubeQueue=()=>{const el=doc.getElementById('ytQueueStatus');if(!el)return false;el.scrollIntoView({block:'start',behavior:'smooth'});return true;};
/* Install once per real WebView document; uses the PC's existing inputs and handlers. */
function installMobileSheet(){
 const main=doc.getElementById('cfEditorMain'),quick=main?.querySelector(':scope > .cf2-quick'),target=quick?.querySelector(':scope > .cf2-export-target');
 if(root.cfAndroidMainSheet&&root.cfAndroidMainSheet.main===main&&root.cfAndroidMainSheet.quick===quick){
  root.cfAndroidMainSheet.close();return true;
 }
 if(!main||!quick||!target||!target.querySelector('#btnExportVideo'))return false;
 const cls=doc.documentElement.classList;
 const makeButton=(id,label)=>{const b=node('button','',label);b.type='button';b.id=id;return b;};
 const dock=node('div','cf73-dock'),toggle=makeButton('cf73SettingsToggle','Настройки');
 const shade=node('div','cf73-shade');shade.setAttribute('aria-hidden','true');
 const head=node('div','cf73-sheet-head'),title=node('span','','Настройки'),close=makeButton('cf73SettingsClose','Закрыть ×');
 quick.id=quick.id||'cf73SettingsPanel';
 toggle.setAttribute('aria-controls',quick.id);toggle.setAttribute('aria-expanded','false');
 close.setAttribute('aria-label','Закрыть настройки');
 head.append(title,close);quick.prepend(head);dock.append(toggle,target);main.append(dock,shade);
 cls.add('cf73-mobile-sheet');
 let opened=false;
 const isEditor=()=>!main.hidden&&!main.classList.contains('hidden');
 function setOpen(value,restoreFocus=false){
  const next=!!value&&isEditor();
  const changed=opened!==next;opened=next;
  cls.toggle('cf73-sheet-open',opened);toggle.setAttribute('aria-expanded',String(opened));
  quick.setAttribute('aria-hidden',String(!opened));if('inert' in quick)quick.inert=!opened;
  if(changed&&opened){quick.scrollTop=0;close.focus({preventScroll:true});}
  if(changed&&!opened&&restoreFocus&&isEditor())toggle.focus({preventScroll:true});
  return changed;
 }
 function dismiss(){return opened?setOpen(false,true):false;}
 toggle.addEventListener('click',()=>setOpen(!opened,true));
 close.addEventListener('click',dismiss);
 shade.addEventListener('click',dismiss);
 doc.addEventListener('keydown',e=>{if(e.key==='Escape'&&opened){e.preventDefault();dismiss();}});
 quick.addEventListener('click',e=>{
  if(e.target.closest?.('.cf3-settings-tabs button'))root.requestAnimationFrame(()=>{quick.scrollTop=0;});
 });
 const checkRoute=()=>{if(!isEditor()||doc.fullscreenElement||doc.getElementById('proStudio')?.matches(':not([hidden])'))setOpen(false);};
 const watch=new MutationObserver(checkRoute);watch.observe(main,{attributes:true,attributeFilter:['hidden','class']});
 const pro=doc.getElementById('proStudio');if(pro)watch.observe(pro,{attributes:true,attributeFilter:['hidden','class']});
 doc.addEventListener('fullscreenchange',checkRoute);
 root.cfAndroidMainSheet={main,quick,close:()=>setOpen(false),dismiss};
 root.cfAndroidMainCloseSettings=dismiss;
 setOpen(false);return true;
}

function mobileMain(cfg){
 if(cfg&&cfg.lang&&typeof root.cfSetLanguage==="function")root.cfSetLanguage(cfg.lang);
 if(!doc.getElementById('cfEditorMain'))return false;
 style('cfAndroidMainStyle',theme(cfg)+mainCSS);doc.documentElement.classList.add('cf-android-main');root.cfUseMobileStudio?.();installMobileSheet();
 const links=doc.getElementById('ytLinks');if(links){links.spellcheck=false;links.setAttribute('autocapitalize','off');links.setAttribute('autocomplete','off');}
 if(!root.cfAndroidMainReady){
  doc.addEventListener('click',e=>{
   if(e.target.closest&&e.target.closest('#peSettingsToggle'))root.setTimeout(()=>{const panel=doc.getElementById('peFormatTop');if(panel&&!panel.hidden&&root.matchMedia('(orientation:portrait)').matches)panel.scrollIntoView({block:'start',behavior:'smooth'});},50);
  });root.cfAndroidMainReady=true;
 }
 return true;
}
root.cfAndroidStudioInit=mobileStudio;
root.cfAndroidMainInit=mobileMain;
})(window);
